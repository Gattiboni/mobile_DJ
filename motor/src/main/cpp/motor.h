// Motor de áudio do mobile_DJ: dois decks, mixer e a saída de 4 canais (CONTRATO.md §4.3).
//
// Os comandos vêm da linha de controle (uma só); as leituras, de qualquer linha, sem travar o áudio.
// Um motor por processo (motor()), vivo até o fim do processo: a saída pode chamar a função de
// áudio até fechar.
#pragma once

#include <cstdint>
#include <mutex>

#include "ajustes.h"
#include "comum.h"
#include "deck.h"
#include "mixer.h"
#include "saida.h"

namespace motor {

class Motor {
public:
    // Fora da linha de áudio: aplica os ajustes e prepara os esticadores. Só a primeira vale.
    bool iniciar(const Ajustes &ajustes);

    // ---- Linha de controle.
    bool abrir_saida(int32_t dispositivo);
    void fechar_saida();
    // O motor vira dono de pcm (alocado por alocar_audio). O áudio anterior é liberado depois
    // que a linha de áudio largou dele.
    void instalar(int deck, int16_t *pcm, int64_t quadros);
    void tirar(int deck);
    Deck &deck(int i) { return decks_[i]; }
    Mixer &mixer() { return mixer_; }

    // ---- Qualquer linha.
    void ler_posicao(int deck, Posicao &p) const;
    int64_t latencia_ns() { return saida_.latencia_ns(); }
    int64_t falhas() { return saida_.falhas(); }

    // Memória das faixas (fora da linha de áudio).
    static int16_t *alocar_audio(int64_t quadros);
    static void liberar_audio(const int16_t *pcm);

private:
    static void preencher(float *saida, int32_t quadros, int64_t instante_ns, void *contexto);

    std::mutex controle_;  // entre chamadas da linha de controle (nunca com a de áudio)
    bool iniciado_ = false;
    Deck decks_[DECKS];
    Mixer mixer_;
    Saida saida_;

    // Rascunho da linha de áudio: saída de cada deck numa fatia.
    float deck_esq_[DECKS][MAX_FATIA]{};
    float deck_dir_[DECKS][MAX_FATIA]{};
};

Motor &motor();

}  // namespace motor
