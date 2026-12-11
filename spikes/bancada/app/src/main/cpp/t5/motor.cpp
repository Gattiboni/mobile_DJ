// T5 · motor de teste. Contrato em motor.h.
#include "motor.h"

#include <sched.h>

#include <algorithm>
#include <cstdio>
#include <cstring>
#include <ctime>

namespace t5 {
namespace {

inline int64_t agora_ns() {
    timespec ts{};
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return static_cast<int64_t>(ts.tv_sec) * 1000000000LL + ts.tv_nsec;
}

inline void maximo_atomico(std::atomic<int64_t> &m, int64_t v) {
    int64_t atual = m.load(std::memory_order_relaxed);
    while (v > atual && !m.compare_exchange_weak(atual, v, std::memory_order_relaxed)) {
    }
}

constexpr float ESCALA_16 = 1.0f / 32768.0f;

}  // namespace

void Deck::segurar() {
    liberado.store(false);
    while (ocupado.load()) sched_yield();
}

void Deck::soltar() { liberado.store(true); }

Motor &motor() {
    static Motor *m = new Motor();  // vida do processo; a saída comum pode chamar preencher até fechar
    return *m;
}

bool Motor::iniciar(char *msg, size_t msg_tam) {
    std::lock_guard<std::mutex> lk(controle_);
    if (iniciado_) {
        snprintf(msg, msg_tam, "motor ja iniciado");
        return true;
    }
    for (int i = 0; i < 2; ++i) {
        Deck &d = decks_[i];
        d.esticadores[MODO_BUNGEE] = criar_bungee();
        d.esticadores[MODO_SIGNALSMITH] = criar_signalsmith();
        for (int m = MODO_BUNGEE; m < MODOS; ++m) {
            if (!d.esticadores[m]->preparar(TAXA, CANAIS_FAIXA, MAX_ENTRADA, MAX_FATIA)) {
                snprintf(msg, msg_tam, "ERRO ao preparar %s no deck %c", d.esticadores[m]->nome(), 'A' + i);
                return false;
            }
        }
    }
    iniciado_ = true;
    snprintf(msg, msg_tam, "motor pronto: Bungee %s, Signalsmith; fatia max %d quadros",
             versao_bungee(), MAX_FATIA);
    return true;
}

int64_t Motor::instalar(int i, int16_t *copia, int64_t quadros, int canais) {
    if (canais != 1 && canais != 2) {
        delete[] copia;
        return -1;
    }
    const size_t amostras = static_cast<size_t>(quadros) * canais;

    std::lock_guard<std::mutex> lk(controle_);
    Deck &d = decks_[i];
    d.tocando.store(false);
    d.segurar();
    const int16_t *antigo = d.pcm;
    d.pcm = copia;
    d.quadros = quadros;
    d.canais = canais;
    d.pos = 0;
    d.fase = 0.0;
    if (d.ativo != nullptr) d.ativo->reiniciar();
    d.posicao.store(0);
    d.soltar();
    delete[] antigo;
    return static_cast<int64_t>(amostras * sizeof(int16_t));
}

void Motor::descarregar_tudo() {
    std::lock_guard<std::mutex> lk(controle_);
    for (Deck &d : decks_) {
        d.tocando.store(false);
        d.segurar();
        delete[] d.pcm;
        d.pcm = nullptr;
        d.quadros = 0;
        d.canais = 0;
        d.pos = 0;
        d.posicao.store(0);
        // fica segurado (liberado = false) até a próxima carga
    }
}

void Motor::tocar(int i, bool tocar) { decks_[i].tocando.store(tocar); }

void Motor::inicio(int i) {
    std::lock_guard<std::mutex> lk(controle_);
    Deck &d = decks_[i];
    if (d.pcm == nullptr) return;
    d.segurar();
    d.pos = 0;
    d.fase = 0.0;
    if (d.ativo != nullptr) d.ativo->reiniciar();
    d.posicao.store(0);
    d.soltar();
}

bool Motor::modo(int i, int m) {
    if (m < 0 || m >= MODOS) return false;
    std::lock_guard<std::mutex> lk(controle_);
    Deck &d = decks_[i];
    const bool tinha_faixa = d.pcm != nullptr;
    d.segurar();
    d.modo = m;
    d.ativo = (m == MODO_DESLIGADO) ? nullptr : d.esticadores[m].get();
    if (d.ativo != nullptr) d.ativo->reiniciar();  // pode alocar (Bungee recria): por isso segurado
    d.fase = 0.0;
    d.latencia.store(-1.0);
    if (tinha_faixa) d.soltar();
    return true;
}

void Motor::andamento(int i, double a) {
    decks_[i].andamento.store(std::clamp(a, ANDAMENTO_MIN, ANDAMENTO_MAX));
}

int64_t Motor::memoria_bytes() {
    std::lock_guard<std::mutex> lk(controle_);
    int64_t total = 0;
    for (Deck &d : decks_) total += d.quadros * d.canais * static_cast<int64_t>(sizeof(int16_t));
    return total;
}

// ---------------------------------------------------------------- linha de áudio

// Lê n quadros da faixa a partir de d.pos para d.entrada (planar, float). Fora da faixa: zero.
static inline void ler_faixa(Deck &d, int n) {
    const int16_t *p = d.pcm;
    const int64_t total = d.quadros;
    int64_t q = d.pos;
    if (d.canais == 2) {
        for (int k = 0; k < n; ++k, ++q) {
            if (q < total) {
                d.entrada[0][k] = p[2 * q] * ESCALA_16;
                d.entrada[1][k] = p[2 * q + 1] * ESCALA_16;
            } else {
                d.entrada[0][k] = 0.0f;
                d.entrada[1][k] = 0.0f;
            }
        }
    } else {
        for (int k = 0; k < n; ++k, ++q) {
            const float v = q < total ? p[q] * ESCALA_16 : 0.0f;
            d.entrada[0][k] = v;
            d.entrada[1][k] = v;
        }
    }
}

void Motor::processar_fatia(Deck &d, int n) {
    if (d.ativo == nullptr) {
        // Desligado: toca direto, velocidade normal. Mesmo caminho de cópia, para a linha de base.
        ler_faixa(d, n);
        std::memcpy(d.saida[0], d.entrada[0], sizeof(float) * n);
        std::memcpy(d.saida[1], d.entrada[1], sizeof(float) * n);
        d.pos += n;
        return;
    }
    // Andamento lido a cada fatia: a mudança vale no pedaço seguinte. A biblioteca suaviza a transição.
    const double a = d.andamento.load(std::memory_order_relaxed);
    const double alvo = d.fase + n * a;
    int n_entrada = static_cast<int>(alvo);
    if (n_entrada > MAX_ENTRADA) n_entrada = MAX_ENTRADA;
    d.fase = alvo - n_entrada;
    ler_faixa(d, n_entrada);
    const float *ent[CANAIS_FAIXA] = {d.entrada[0], d.entrada[1]};
    float *sai[CANAIS_FAIXA] = {d.saida[0], d.saida[1]};
    d.ativo->processar(ent, n_entrada, sai, n);
    d.pos += n_entrada;
    d.latencia.store(d.ativo->latencia_quadros(), std::memory_order_relaxed);
}

void Motor::preencher(float *saida, int32_t quadros, int32_t canais, void *contexto) {
    auto &m = *static_cast<Motor *>(contexto);
    const int64_t t0 = agora_ns();
    const bool somar = m.somar_.load(std::memory_order_relaxed);

    int32_t feito = 0;
    while (feito < quadros) {
        const int n = std::min<int32_t>(quadros - feito, MAX_FATIA);
        bool tem[2] = {false, false};
        for (int i = 0; i < 2; ++i) {
            Deck &d = m.decks_[i];
            const int64_t td = agora_ns();
            d.ocupado.store(true);
            if (d.liberado.load() && d.pcm != nullptr && d.tocando.load(std::memory_order_relaxed)) {
                if (d.pos >= d.quadros) {
                    d.tocando.store(false);  // fim da faixa
                } else {
                    m.processar_fatia(d, n);
                    d.posicao.store(d.pos, std::memory_order_relaxed);
                    tem[i] = true;
                }
            }
            d.ocupado.store(false);
            d.soma_ns.fetch_add(agora_ns() - td, std::memory_order_relaxed);
        }
        // Roteamento: A no master, B no fone; somar manda A + B ao master.
        const Deck &a = m.decks_[0];
        const Deck &b = m.decks_[1];
        float *o = saida + static_cast<size_t>(feito) * canais;
        for (int k = 0; k < n; ++k, o += canais) {
            const float al = tem[0] ? a.saida[0][k] : 0.0f;
            const float ar = tem[0] ? a.saida[1][k] : 0.0f;
            const float bl = tem[1] ? b.saida[0][k] : 0.0f;
            const float br = tem[1] ? b.saida[1][k] : 0.0f;
            float ml = al, mr = ar;
            if (somar) {
                ml = std::clamp(al + bl, -1.0f, 1.0f);
                mr = std::clamp(ar + br, -1.0f, 1.0f);
            }
            o[0] = ml;
            o[1] = mr;
            if (canais >= 4) {
                o[2] = bl;
                o[3] = br;
            }
            for (int c = 4; c < canais; ++c) o[c] = 0.0f;
        }
        feito += n;
    }

    const int64_t dt = agora_ns() - t0;
    Medicao &me = m.medicao_;
    me.chamadas.fetch_add(1, std::memory_order_relaxed);
    me.soma_ns.fetch_add(dt, std::memory_order_relaxed);
    me.soma_quadros.fetch_add(quadros, std::memory_order_relaxed);
    me.ultimo_quadros.store(quadros, std::memory_order_relaxed);
    maximo_atomico(me.max_ns, dt);
    int64_t caixa = dt / HIST_LARGURA_NS;
    if (caixa >= HIST_CAIXAS) caixa = HIST_CAIXAS - 1;
    me.hist[caixa].fetch_add(1, std::memory_order_relaxed);
}

}  // namespace t5
