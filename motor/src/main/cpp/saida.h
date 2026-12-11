// Saída de áudio: AAudio, 4 canais, 44.100 Hz, float, pedaço de 882 quadros (D05, D24).
//
// Copiada da saída provada na bancada (spikes/bancada/app/src/main/cpp/comum/saida_usb.cpp),
// virada classe e com o que o contrato pede a mais: falhas acumuladas desde a abertura do app e
// latência em nanossegundos, ancorada no instante em que o último pedaço foi entregue.
//
// Linhas: abrir e fechar só da linha de controle. As leituras (latência, falhas) podem vir de
// qualquer linha: usam try_lock e, se a trava estiver com quem abre ou fecha, devolvem o último
// valor conhecido. A linha de áudio nunca toca na trava.
#pragma once

#include <aaudio/AAudio.h>

#include <atomic>
#include <cstdint>
#include <mutex>

#include "comum.h"

namespace motor {

// Chamada na linha de áudio a cada pedaço. Escreve quadros * CANAIS_SAIDA floats intercalados.
// instante_ns: CLOCK_MONOTONIC no começo da chamada (o instante da entrega do pedaço).
using Preencher = void (*)(float *saida, int32_t quadros, int64_t instante_ns, void *contexto);

class Saida {
public:
    // Abre e inicia no dispositivo (id do AudioDeviceInfo). Fecha a anterior, se houver.
    bool abrir(int32_t dispositivo, Preencher preencher, void *contexto);
    // Para e fecha. Ao voltar, preencher não é mais chamada.
    void fechar();

    bool aberta() const { return aberta_.load(std::memory_order_acquire); }

    // Atraso entre entregar o último pedaço e ele soar, informado pelo AAudio, em ns. 0 sem dado.
    int64_t latencia_ns();
    // Falhas (xrun) acumuladas desde a abertura do app, somando as saídas já fechadas.
    int64_t falhas();
    // Último erro informado pelo AAudio (ex.: SB3 desligada). 0 = nenhum.
    int32_t erro() const { return erro_.load(std::memory_order_relaxed); }

private:
    static aaudio_data_callback_result_t no_audio(AAudioStream *, void *usuario, void *dados, int32_t quadros);
    static void no_erro(AAudioStream *, void *usuario, aaudio_result_t erro);
    void fechar_com_trava();

    std::mutex trava_;  // só fora da linha de áudio
    AAudioStream *stream_ = nullptr;
    Preencher preencher_ = nullptr;
    void *contexto_ = nullptr;
    std::atomic<bool> aberta_{false};
    std::atomic<int32_t> erro_{AAUDIO_OK};

    // Escritos pela linha de áudio: quadros entregues até o fim do último pedaço e o instante dele.
    Sequencia seq_entrega_;
    std::atomic<int64_t> entregues_{0};
    std::atomic<int64_t> instante_entrega_ns_{0};

    // Falhas das saídas já fechadas e últimos valores lidos (para quem não pegou a trava).
    int64_t falhas_base_ = 0;  // com trava_
    std::atomic<int64_t> falhas_cache_{0};
    std::atomic<int64_t> latencia_cache_ns_{0};
};

}  // namespace motor
