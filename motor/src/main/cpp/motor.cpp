// Motor de áudio. Contrato em motor.h.
#include "motor.h"

#include <algorithm>
#include <cstdlib>

namespace motor {

Motor &motor() {
    static Motor *m = new Motor();  // vida do processo, de propósito: nunca destruído
    return *m;
}

bool Motor::iniciar(const Ajustes &ajustes) {
    std::lock_guard<std::mutex> lk(controle_);
    if (iniciado_) return true;
    for (Deck &d : decks_) {
        if (!d.preparar(ajustes)) return false;
    }
    mixer_.preparar(ajustes);
    iniciado_ = true;
    return true;
}

bool Motor::abrir_saida(int32_t dispositivo) {
    std::lock_guard<std::mutex> lk(controle_);
    if (!iniciado_) return false;
    return saida_.abrir(dispositivo, preencher, this);
}

void Motor::fechar_saida() {
    std::lock_guard<std::mutex> lk(controle_);
    saida_.fechar();
    // Sem saída, nada toca: os decks ficam pausados onde estavam e o DJ dá play quando a saída
    // reabrir (§6, SB3 desligada).
    for (Deck &d : decks_) d.parar_sem_saida();
}

void Motor::instalar(int i, int16_t *pcm, int64_t quadros) {
    std::lock_guard<std::mutex> lk(controle_);
    const int16_t *velho = decks_[i].instalar(pcm, quadros);
    liberar_audio(velho);  // a linha de áudio já largou dele (aperto de mão)
}

void Motor::tirar(int i) {
    std::lock_guard<std::mutex> lk(controle_);
    const int16_t *velho = decks_[i].tirar();
    liberar_audio(velho);
}

void Motor::ler_posicao(int i, Posicao &p) const {
    decks_[i].ler_posicao(p);
    // Com a saída fechada a posição não anda.
    if (!saida_.aberta()) p.tocando = false;
}

int16_t *Motor::alocar_audio(int64_t quadros) {
    if (quadros <= 0) return nullptr;
    const auto amostras = static_cast<size_t>(quadros) * CANAIS_FAIXA;
    // calloc: o que não for escrito é silêncio; páginas grandes vêm zeradas e sob demanda.
    return static_cast<int16_t *>(std::calloc(amostras, sizeof(int16_t)));
}

void Motor::liberar_audio(const int16_t *pcm) {
    std::free(const_cast<int16_t *>(pcm));
}

// ------------------------------------------------------------------ linha de áudio

void Motor::preencher(float *saida, int32_t quadros, int64_t instante_ns, void *contexto) {
    auto &m = *static_cast<Motor *>(contexto);
    int32_t feito = 0;
    while (feito < quadros) {
        const int n = std::min<int32_t>(quadros - feito, MAX_FATIA);
        // A posição publicada no fim desta fatia corresponde ao quadro que sai depois dela; o
        // instante é o da entrega do pedaço, descontado o que ainda falta deste pedaço.
        const int32_t restante = quadros - feito - n;
        const int64_t instante = instante_ns - static_cast<int64_t>(restante) * 1000000000LL / TAXA;
        float *esq[DECKS];
        float *dir[DECKS];
        for (int i = 0; i < DECKS; ++i) {
            esq[i] = m.deck_esq_[i];
            dir[i] = m.deck_dir_[i];
            m.decks_[i].fatia(esq[i], dir[i], n, instante);
        }
        m.mixer_.fatia(esq, dir, n, saida + static_cast<size_t>(feito) * CANAIS_SAIDA);
        feito += n;
    }
}

}  // namespace motor
