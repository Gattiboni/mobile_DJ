// Saída de áudio. Contrato em saida.h.
#include "saida.h"

#include <android/log.h>

#include <cstring>

#define TAG "MOTOR"

namespace motor {

aaudio_data_callback_result_t Saida::no_audio(AAudioStream *, void *usuario, void *dados, int32_t quadros) {
    auto *s = static_cast<Saida *>(usuario);
    auto *saida = static_cast<float *>(dados);
    const int64_t t0 = agora_ns();
    if (s->preencher_ != nullptr) {
        s->preencher_(saida, quadros, t0, s->contexto_);
    } else {
        std::memset(saida, 0, sizeof(float) * static_cast<size_t>(quadros) * CANAIS_SAIDA);
    }
    const int64_t total = s->entregues_.load(std::memory_order_relaxed) + quadros;
    s->seq_entrega_.comecar_escrita();
    s->entregues_.store(total, std::memory_order_relaxed);
    s->instante_entrega_ns_.store(t0, std::memory_order_relaxed);
    s->seq_entrega_.terminar_escrita();
    return AAUDIO_CALLBACK_RESULT_CONTINUE;
}

void Saida::no_erro(AAudioStream *, void *usuario, aaudio_result_t erro) {
    // Ex.: SB3 desligada (AAUDIO_ERROR_DISCONNECTED). Só registra: fechar e reabrir é do app (§6).
    static_cast<Saida *>(usuario)->erro_.store(erro, std::memory_order_relaxed);
}

void Saida::fechar_com_trava() {
    if (stream_ == nullptr) return;
    aberta_.store(false, std::memory_order_release);
    AAudioStream_requestStop(stream_);
    aaudio_stream_state_t estado = AAUDIO_STREAM_STATE_UNKNOWN;
    AAudioStream_waitForStateChange(stream_, AAUDIO_STREAM_STATE_STOPPING, &estado, 500LL * 1000000LL);
    const int32_t x = AAudioStream_getXRunCount(stream_);
    if (x > 0) falhas_base_ += x;
    falhas_cache_.store(falhas_base_, std::memory_order_relaxed);
    latencia_cache_ns_.store(0, std::memory_order_relaxed);
    AAudioStream_close(stream_);
    stream_ = nullptr;
    preencher_ = nullptr;
    contexto_ = nullptr;
}

bool Saida::abrir(int32_t dispositivo, Preencher preencher, void *contexto) {
    std::lock_guard<std::mutex> lk(trava_);
    fechar_com_trava();
    erro_.store(AAUDIO_OK);
    seq_entrega_.comecar_escrita();
    entregues_.store(0, std::memory_order_relaxed);
    instante_entrega_ns_.store(0, std::memory_order_relaxed);
    seq_entrega_.terminar_escrita();
    preencher_ = preencher;
    contexto_ = contexto;

    AAudioStreamBuilder *b = nullptr;
    aaudio_result_t r = AAudio_createStreamBuilder(&b);
    if (r != AAUDIO_OK) {
        __android_log_print(ANDROID_LOG_ERROR, TAG, "saida: builder: %s", AAudio_convertResultToText(r));
        preencher_ = nullptr;
        contexto_ = nullptr;
        return false;
    }
    AAudioStreamBuilder_setDeviceId(b, dispositivo);
    AAudioStreamBuilder_setDirection(b, AAUDIO_DIRECTION_OUTPUT);
    AAudioStreamBuilder_setSampleRate(b, TAXA);
    AAudioStreamBuilder_setFormat(b, AAUDIO_FORMAT_PCM_FLOAT);
    // Contagem de canais, não máscara: é o que separou master e fone no teste de 08/12 e no T1.
    AAudioStreamBuilder_setChannelCount(b, CANAIS_SAIDA);
    // Pedido apenas: com 4 canais o Android não concede baixa latência (D24). Não contornar.
    AAudioStreamBuilder_setPerformanceMode(b, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
    AAudioStreamBuilder_setSharingMode(b, AAUDIO_SHARING_MODE_SHARED);
    AAudioStreamBuilder_setUsage(b, AAUDIO_USAGE_MEDIA);
    AAudioStreamBuilder_setContentType(b, AAUDIO_CONTENT_TYPE_MUSIC);
    AAudioStreamBuilder_setSpatializationBehavior(b, AAUDIO_SPATIALIZATION_BEHAVIOR_NEVER);
    AAudioStreamBuilder_setFramesPerDataCallback(b, PEDACO);
    AAudioStreamBuilder_setDataCallback(b, no_audio, this);
    AAudioStreamBuilder_setErrorCallback(b, no_erro, this);

    r = AAudioStreamBuilder_openStream(b, &stream_);
    AAudioStreamBuilder_delete(b);
    if (r != AAUDIO_OK) {
        stream_ = nullptr;
        preencher_ = nullptr;
        contexto_ = nullptr;
        __android_log_print(ANDROID_LOG_ERROR, TAG, "saida: abrir: %s", AAudio_convertResultToText(r));
        return false;
    }
    r = AAudioStream_requestStart(stream_);
    if (r != AAUDIO_OK) {
        __android_log_print(ANDROID_LOG_ERROR, TAG, "saida: iniciar: %s", AAudio_convertResultToText(r));
        fechar_com_trava();
        return false;
    }
    aberta_.store(true, std::memory_order_release);
    __android_log_print(ANDROID_LOG_INFO, TAG,
                        "saida aberta: %s, MMAP %s | %d Hz, %d canais, dispositivo %d | pedaco %d, burst %d, "
                        "buffer %d, capacidade %d",
                        AAudioStream_getSharingMode(stream_) == AAUDIO_SHARING_MODE_EXCLUSIVE ? "exclusivo"
                                                                                               : "compartilhado",
                        AAudioStream_isMMapUsed(stream_) ? "sim" : "nao", AAudioStream_getSampleRate(stream_),
                        AAudioStream_getChannelCount(stream_), AAudioStream_getDeviceId(stream_),
                        AAudioStream_getFramesPerDataCallback(stream_), AAudioStream_getFramesPerBurst(stream_),
                        AAudioStream_getBufferSizeInFrames(stream_), AAudioStream_getBufferCapacityInFrames(stream_));
    return true;
}

void Saida::fechar() {
    std::lock_guard<std::mutex> lk(trava_);
    fechar_com_trava();
}

int64_t Saida::latencia_ns() {
    std::unique_lock<std::mutex> lk(trava_, std::try_to_lock);
    if (!lk.owns_lock()) return latencia_cache_ns_.load(std::memory_order_relaxed);
    if (stream_ == nullptr) return 0;

    const int32_t taxa = AAudioStream_getSampleRate(stream_) > 0 ? AAudioStream_getSampleRate(stream_) : TAXA;
    int64_t entregues = 0, instante = 0;
    for (int i = 0; i < 8; ++i) {
        const uint32_t s = seq_entrega_.comecar_leitura();
        entregues = entregues_.load(std::memory_order_relaxed);
        instante = instante_entrega_ns_.load(std::memory_order_relaxed);
        if (seq_entrega_.leitura_valida(s)) break;
    }
    int64_t quadro_ts = 0, tempo_ts = 0;
    int64_t lat = 0;
    if (entregues > 0 &&
        AAudioStream_getTimestamp(stream_, CLOCK_MONOTONIC, &quadro_ts, &tempo_ts) == AAUDIO_OK) {
        // O quadro `entregues` (o primeiro depois do último pedaço) soa em
        // tempo_ts + (entregues - quadro_ts) / taxa. A latência conta a partir da entrega do pedaço.
        lat = tempo_ts + (entregues - quadro_ts) * 1000000000LL / taxa - instante;
    }
    if (lat <= 0) {
        // Sem carimbo ainda (logo depois de abrir): o buffer que o AAudio concedeu é a melhor estimativa.
        lat = static_cast<int64_t>(AAudioStream_getBufferSizeInFrames(stream_)) * 1000000000LL / taxa;
    }
    latencia_cache_ns_.store(lat, std::memory_order_relaxed);
    return lat;
}

int64_t Saida::falhas() {
    std::unique_lock<std::mutex> lk(trava_, std::try_to_lock);
    if (!lk.owns_lock()) return falhas_cache_.load(std::memory_order_relaxed);
    int64_t total = falhas_base_;
    if (stream_ != nullptr) {
        const int32_t x = AAudioStream_getXRunCount(stream_);
        if (x > 0) total += x;
    }
    falhas_cache_.store(total, std::memory_order_relaxed);
    return total;
}

}  // namespace motor
