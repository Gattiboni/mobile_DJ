// Um deck. Contrato em deck.h.
#include "deck.h"

#include <sched.h>

#include <algorithm>
#include <cmath>
#include <cstring>

namespace motor {
namespace {

constexpr int BITS_QUADRO = 40;
constexpr uint64_t MASCARA_QUADRO = (1ull << BITS_QUADRO) - 1;
constexpr uint32_t MASCARA_GER_IR = (1u << 24) - 1;
constexpr uint32_t MASCARA_GER_TOCAR = 0x7FFFFFFFu;
constexpr float ESCALA_16 = 1.0f / 32768.0f;
// Loop menor que isso não é armado (o menor do controle, 1/8 de batida, tem milhares de quadros).
constexpr int64_t LOOP_MINIMO = 64;

inline void zerar(float *esq, float *dir, int n) {
    if (n <= 0) return;
    std::memset(esq, 0, sizeof(float) * n);
    std::memset(dir, 0, sizeof(float) * n);
}

}  // namespace

bool Deck::preparar(const Ajustes &ajustes) {
    esticador_ = criar_signalsmith();
    if (!esticador_->preparar(TAXA, CANAIS_FAIXA, MAX_FATIA, ANDAMENTO_MAX)) return false;
    const int me = esticador_->max_entrada();
    ent_esq_.assign(me, 0.0f);
    ent_dir_.assign(me, 0.0f);
    velho_esq_.assign(MAX_FATIA, 0.0f);
    velho_dir_.assign(MAX_FATIA, 0.0f);
    rampa_ = std::clamp(static_cast<int>(std::lround(ajustes.rampa_s * TAXA)), 0, MAX_FATIA);
    emenda_ajuste_ = std::max(0, static_cast<int>(std::lround(ajustes.emenda_loop_s * TAXA)));
    return true;
}

// ------------------------------------------------------------------ linha de controle

void Deck::segurar() {
    liberado_.store(false);
    while (ocupado_.load()) sched_yield();
}

void Deck::soltar() { liberado_.store(true); }

void Deck::zerar_estado() {
    ip_ = 0;
    frac_ = 0;
    lin_ = 0;
    tocando_ = false;
    fim_ = false;
    esquecer_voltas();
    loop_ligado_ = false;
    loop_inicio_ = 0;
    loop_fim_ = 0;
    armado_ = false;
    emenda_ = 0;
}

const int16_t *Deck::instalar(const int16_t *pcm, int64_t quadros) {
    // Pedidos de antes da troca não valem para a faixa nova: parada, loop desligado, sem pulo.
    ger_tocar_ = (ger_tocar_ + 1) & MASCARA_GER_TOCAR;
    pedido_tocar_.store(ger_tocar_ << 1);
    seq_loop_.comecar_escrita();
    pedido_loop_ligado_.store(false, std::memory_order_relaxed);
    pedido_loop_inicio_.store(0, std::memory_order_relaxed);
    pedido_loop_fim_.store(0, std::memory_order_relaxed);
    seq_loop_.terminar_escrita();

    segurar();
    const int16_t *velho = pcm_;
    pcm_ = pcm;
    quadros_ = pcm != nullptr ? quadros : 0;
    zerar_estado();
    visto_tocar_ = ger_tocar_;
    visto_ir_ = ger_ir_;
    caminho_kl_ = pedido_key_lock_.load();
    andamento_atual_ = pedido_andamento_.load();
    if (esticador_) esticador_->reiniciar();  // pode alocar: por isso com o deck segurado
    pub_quadros_.store(quadros_);
    pub_fim_.store(false);
    publicar(0.0, 0);
    pub_visto_ir_.store(visto_ir_);
    soltar();
    return velho;
}

void Deck::parar_sem_saida() {
    tocar(false);
    segurar();
    if (tocando_) {
        parar_no_audivel();
        tocando_ = false;
    }
    visto_tocar_ = ger_tocar_;
    if (pcm_ != nullptr) publicar(static_cast<double>(ip_) + frac_, agora_ns());
    soltar();
}

void Deck::tocar(bool tocando) {
    ger_tocar_ = (ger_tocar_ + 1) & MASCARA_GER_TOCAR;
    pedido_tocar_.store((ger_tocar_ << 1) | (tocando ? 1u : 0u), std::memory_order_release);
}

void Deck::ir_para(int64_t quadro) {
    ger_ir_ = (ger_ir_ + 1) & MASCARA_GER_IR;
    const uint64_t q = static_cast<uint64_t>(std::max<int64_t>(0, quadro)) & MASCARA_QUADRO;
    pedido_ir_.store((static_cast<uint64_t>(ger_ir_) << BITS_QUADRO) | q, std::memory_order_release);
}

void Deck::andamento(double fator) {
    pedido_andamento_.store(std::clamp(fator, ANDAMENTO_MIN, ANDAMENTO_MAX), std::memory_order_relaxed);
}

void Deck::key_lock(bool ligado) { pedido_key_lock_.store(ligado, std::memory_order_relaxed); }

void Deck::loop(bool ligado, int64_t inicio, int64_t fim) {
    seq_loop_.comecar_escrita();
    pedido_loop_ligado_.store(ligado, std::memory_order_relaxed);
    pedido_loop_inicio_.store(inicio, std::memory_order_relaxed);
    pedido_loop_fim_.store(fim, std::memory_order_relaxed);
    seq_loop_.terminar_escrita();
}

// ------------------------------------------------------------------ qualquer linha

void Deck::ler_posicao(Posicao &p) const {
    for (int i = 0; i < 16; ++i) {
        const uint32_t s = seq_pos_.comecar_leitura();
        p.quadro = pub_quadro_.load(std::memory_order_relaxed);
        p.instante_ns = pub_instante_.load(std::memory_order_relaxed);
        p.andamento = pub_andamento_.load(std::memory_order_relaxed);
        p.tocando = pub_tocando_.load(std::memory_order_relaxed);
        if (seq_pos_.leitura_valida(s)) break;
    }
    // Pulo pedido e ainda não aplicado (até um pedaço, ou mais com a saída fechada): vale o destino.
    const uint64_t ir = pedido_ir_.load(std::memory_order_acquire);
    if (static_cast<uint32_t>(ir >> BITS_QUADRO) != pub_visto_ir_.load(std::memory_order_acquire)) {
        const int64_t total = pub_quadros_.load(std::memory_order_relaxed);
        const int64_t q = static_cast<int64_t>(ir & MASCARA_QUADRO);
        p.quadro = static_cast<double>(std::clamp<int64_t>(q, 0, std::max<int64_t>(0, total - 1)));
        p.instante_ns = agora_ns();
    }
}

bool Deck::fim_de_faixa() const {
    if (!pub_fim_.load(std::memory_order_acquire)) return false;
    const uint32_t g = static_cast<uint32_t>(pedido_ir_.load(std::memory_order_acquire) >> BITS_QUADRO);
    return g == pub_fim_ger_.load(std::memory_order_relaxed);
}

// ------------------------------------------------------------------ linha de áudio

void Deck::publicar(double quadro, int64_t instante_ns) {
    seq_pos_.comecar_escrita();
    pub_quadro_.store(quadro, std::memory_order_relaxed);
    pub_instante_.store(instante_ns, std::memory_order_relaxed);
    pub_andamento_.store(andamento_atual_, std::memory_order_relaxed);
    pub_tocando_.store(tocando_, std::memory_order_relaxed);
    seq_pos_.terminar_escrita();
}

void Deck::fatia(float *esq, float *dir, int n, int64_t instante_ns) {
    ocupado_.store(true);
    if (liberado_.load() && pcm_ != nullptr) {
        processar(esq, dir, n);
        publicar(tocando_ ? audivel() : static_cast<double>(ip_) + frac_, instante_ns);
        pub_visto_ir_.store(visto_ir_, std::memory_order_release);
    } else {
        zerar(esq, dir, n);
    }
    ocupado_.store(false);
}

inline void Deck::amostra(int64_t i, float &l, float &r) const {
    if (i < 0 || i >= quadros_) {
        l = r = 0.0f;
        return;
    }
    l = static_cast<float>(pcm_[2 * i]) * ESCALA_16;
    r = static_cast<float>(pcm_[2 * i + 1]) * ESCALA_16;
}

// Fonte vista pelo deck: a faixa, com o loop armado dobrado sobre si mesmo. Nos últimos `emenda_`
// quadros antes do fim, mistura a faixa com o que vem antes do início, de modo que, ao voltar ao
// início, o som continue sem salto. O esticador recebe essa fonte já contínua: a volta do loop não
// precisa de reposicionamento.
inline void Deck::ler(int64_t i, float &l, float &r) const {
    if (armado_) {
        const int64_t tam = loop_fim_ - loop_inicio_;
        if (i >= loop_fim_) i -= tam;
        if (emenda_ > 1 && i >= loop_fim_ - emenda_ && i < loop_fim_) {
            const float w = static_cast<float>(i - (loop_fim_ - emenda_) + 1) / static_cast<float>(emenda_ + 1);
            float al, ar, bl, br;
            amostra(i, al, ar);
            amostra(i - tam, bl, br);
            l = al + (bl - al) * w;
            r = ar + (br - ar) * w;
            return;
        }
    }
    amostra(i, l, r);
}

void Deck::esquecer_voltas() {
    n_voltas_ = 0;
    cab_voltas_ = 0;
}

inline void Deck::avancar() {
    ++lin_;
    ++ip_;
    if (armado_ && ip_ >= loop_fim_) {
        const int64_t tam = loop_fim_ - loop_inicio_;
        ip_ -= tam;
        voltas_[cab_voltas_] = Volta{lin_, tam};
        cab_voltas_ = (cab_voltas_ + 1) % VOLTAS;
        if (n_voltas_ < VOLTAS) ++n_voltas_;
    }
}

void Deck::armar_loop() {
    const int64_t tam = loop_fim_ - loop_inicio_;
    armado_ = loop_ligado_ && tam >= LOOP_MINIMO && ip_ < loop_fim_;
    emenda_ = armado_ ? std::max<int64_t>(0, std::min<int64_t>({emenda_ajuste_, tam / 2, loop_inicio_})) : 0;
}

void Deck::alimentar(int n) {
    float *el = ent_esq_.data();
    float *er = ent_dir_.data();
    for (int k = 0; k < n; ++k) {
        ler(ip_, el[k], er[k]);
        avancar();
    }
}

double Deck::audivel() const {
    if (!caminho_kl_) return static_cast<double>(ip_) + frac_;
    // O esticador devolve agora o que entrou `atraso` quadros atrás. Se o loop deu volta dentro
    // desse atraso, o que soa ainda é de antes da volta: soma o tamanho de cada volta pendente.
    const double atraso = esticador_->atraso_entrada(andamento_atual_);
    const double lin_audivel = static_cast<double>(lin_) + frac_ - atraso;
    double p = static_cast<double>(ip_) + frac_ - atraso;
    for (int k = 0; k < n_voltas_; ++k) {
        if (static_cast<double>(voltas_[k].lin) > lin_audivel) p += static_cast<double>(voltas_[k].tamanho);
    }
    return std::max(0.0, p);
}

void Deck::reposicionar(double quadro, bool key_lock, double a) {
    const double maximo = static_cast<double>(std::max<int64_t>(0, quadros_ - 1));
    quadro = std::clamp(quadro, 0.0, maximo);
    ip_ = static_cast<int64_t>(quadro);
    frac_ = quadro - static_cast<double>(ip_);
    lin_ = 0;
    esquecer_voltas();
    caminho_kl_ = key_lock;
    armar_loop();
    if (key_lock) {
        // Prepara a biblioteca com o áudio que vem a seguir: a saída já começa no ponto (§4.3).
        frac_ = 0;
        const int q = std::min(esticador_->quadros_para_posicionar(a), static_cast<int>(ent_esq_.size()));
        alimentar(q);
        const float *ent[CANAIS_FAIXA] = {ent_esq_.data(), ent_dir_.data()};
        esticador_->posicionar(ent, q);
    }
}

void Deck::parar_no_audivel() {
    const double p = audivel();
    ip_ = static_cast<int64_t>(p);
    frac_ = p - static_cast<double>(ip_);
    lin_ = 0;
    esquecer_voltas();
    armar_loop();
}

void Deck::render_leitura(float *esq, float *dir, int n, double a0, double a1) {
    // Leitura mais rápida ou mais lenta, o tom acompanha. Interpolação cúbica (Catmull-Rom) entre
    // quatro quadros; o andamento muda em rampa dentro da fatia.
    const double da = (a1 - a0) / n;
    double a = a0;
    for (int k = 0; k < n; ++k) {
        float l0, r0, l1, r1, l2, r2, l3, r3;
        ler(ip_ - 1, l0, r0);
        ler(ip_, l1, r1);
        ler(ip_ + 1, l2, r2);
        ler(ip_ + 2, l3, r3);
        const float x = static_cast<float>(frac_);
        esq[k] = l1 + 0.5f * x * (l2 - l0 + x * (2.0f * l0 - 5.0f * l1 + 4.0f * l2 - l3 + x * (3.0f * (l1 - l2) + l3 - l0)));
        dir[k] = r1 + 0.5f * x * (r2 - r0 + x * (2.0f * r0 - 5.0f * r1 + 4.0f * r2 - r3 + x * (3.0f * (r1 - r2) + r3 - r0)));
        a += da;
        frac_ += a;
        while (frac_ >= 1.0) {
            frac_ -= 1.0;
            avancar();
        }
    }
}

void Deck::render_esticador(float *esq, float *dir, int n, double a) {
    // Key lock: a biblioteca recebe n * andamento quadros e devolve n, com o tom parado.
    // Passa por ela mesmo com andamento 1,00 (§4.3).
    const double alvo = frac_ + n * a;
    int n_ent = static_cast<int>(alvo);
    n_ent = std::min(n_ent, static_cast<int>(ent_esq_.size()));
    frac_ = alvo - n_ent;
    if (frac_ < 0) frac_ = 0;
    alimentar(n_ent);
    const float *ent[CANAIS_FAIXA] = {ent_esq_.data(), ent_dir_.data()};
    float *sai[CANAIS_FAIXA] = {esq, dir};
    esticador_->processar(ent, n_ent, sai, n);
}

void Deck::render(float *esq, float *dir, int n, double a0, double a1) {
    if (n <= 0) return;
    if (caminho_kl_) {
        render_esticador(esq, dir, n, a1);
    } else {
        render_leitura(esq, dir, n, a0, a1);
    }
}

void Deck::processar(float *esq, float *dir, int n) {
    // ---- Pedidos.
    bool loop_mudou = false;
    bool novo_ligado = loop_ligado_;
    int64_t novo_inicio = loop_inicio_, novo_fim = loop_fim_;
    for (int i = 0; i < 4; ++i) {
        const uint32_t s = seq_loop_.comecar_leitura();
        const bool l = pedido_loop_ligado_.load(std::memory_order_relaxed);
        const int64_t a = pedido_loop_inicio_.load(std::memory_order_relaxed);
        const int64_t b = pedido_loop_fim_.load(std::memory_order_relaxed);
        if (seq_loop_.leitura_valida(s)) {
            if (l != loop_ligado_ || (l && (a != loop_inicio_ || b != loop_fim_))) {
                loop_mudou = true;
                novo_ligado = l;
                novo_inicio = a;
                novo_fim = b;
            }
            break;
        }
        // Escrita pela metade: fica o loop de antes neste pedaço.
    }
    auto aplicar_loop = [&]() {
        if (!loop_mudou) return;
        loop_ligado_ = novo_ligado;
        loop_inicio_ = novo_inicio;
        loop_fim_ = novo_fim;
        armar_loop();
    };

    const double a = pedido_andamento_.load(std::memory_order_relaxed);
    const bool kl = pedido_key_lock_.load(std::memory_order_relaxed);
    const uint64_t ir = pedido_ir_.load(std::memory_order_acquire);
    const uint32_t g_ir = static_cast<uint32_t>(ir >> BITS_QUADRO);
    const bool tem_ir = g_ir != visto_ir_;
    const double alvo = static_cast<double>(
        std::clamp<int64_t>(static_cast<int64_t>(ir & MASCARA_QUADRO), 0, std::max<int64_t>(0, quadros_ - 1)));
    if (tem_ir) visto_ir_ = g_ir;
    const uint32_t t = pedido_tocar_.load(std::memory_order_acquire);
    bool quer = tocando_;
    if ((t >> 1) != visto_tocar_) {
        visto_tocar_ = t >> 1;
        quer = (t & 1u) != 0;
    }
    auto aplicar_ir = [&]() {
        ip_ = static_cast<int64_t>(alvo);
        frac_ = 0;
        lin_ = 0;
        esquecer_voltas();
        fim_ = false;
        pub_fim_.store(false, std::memory_order_release);
        armar_loop();
    };

    const int m = std::min(rampa_, n);

    // ---- Parado.
    if (!tocando_) {
        aplicar_loop();
        if (tem_ir) aplicar_ir();
        andamento_atual_ = a;
        caminho_kl_ = kl;
        if (quer && !fim_) {
            reposicionar(static_cast<double>(ip_) + frac_, kl, a);
            render(esq, dir, n, a, a);
            for (int k = 0; k < m; ++k) {
                const float w = static_cast<float>(k + 1) / static_cast<float>(m + 1);
                esq[k] *= w;
                dir[k] *= w;
            }
            tocando_ = true;
        } else {
            zerar(esq, dir, n);
            return;
        }
    } else if (!quer) {
        // ---- Pausa: sai em rampa e para no que soava.
        render(esq, dir, m, andamento_atual_, andamento_atual_);
        for (int k = 0; k < m; ++k) {
            const float w = 1.0f - static_cast<float>(k + 1) / static_cast<float>(m + 1);
            esq[k] *= w;
            dir[k] *= w;
        }
        zerar(esq + m, dir + m, n - m);
        parar_no_audivel();
        tocando_ = false;
        aplicar_loop();
        if (tem_ir) aplicar_ir();
        andamento_atual_ = a;
        caminho_kl_ = kl;
        return;
    } else if (tem_ir || kl != caminho_kl_ || (loop_mudou && caminho_kl_)) {
        // ---- Transição tocando: pulo, troca de key lock, ou loop mudado com o esticador cheio
        // de áudio lido com o loop antigo. O caminho antigo sai em rampa enquanto o novo entra.
        const double destino = tem_ir ? alvo : audivel();
        render(velho_esq_.data(), velho_dir_.data(), m, andamento_atual_, andamento_atual_);
        aplicar_loop();
        if (tem_ir) {
            fim_ = false;
            pub_fim_.store(false, std::memory_order_release);
        }
        andamento_atual_ = a;
        reposicionar(destino, kl, a);
        render(esq, dir, n, a, a);
        for (int k = 0; k < m; ++k) {
            const float w = static_cast<float>(k + 1) / static_cast<float>(m + 1);
            esq[k] = esq[k] * w + velho_esq_[k] * (1.0f - w);
            dir[k] = dir[k] * w + velho_dir_[k] * (1.0f - w);
        }
    } else {
        aplicar_loop();
        render(esq, dir, n, andamento_atual_, a);
    }
    andamento_atual_ = a;

    // ---- Fim da faixa: parou no último quadro (DK-01).
    if (!armado_ && audivel() >= static_cast<double>(quadros_)) {
        tocando_ = false;
        fim_ = true;
        ip_ = std::max<int64_t>(0, quadros_ - 1);
        frac_ = 0;
        lin_ = 0;
        esquecer_voltas();
        pub_fim_ger_.store(visto_ir_, std::memory_order_relaxed);
        pub_fim_.store(true, std::memory_order_release);
    }
}

}  // namespace motor
