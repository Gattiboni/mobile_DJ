// Saída USB nativa da bancada. Contrato em saida_usb.h.
#include "saida_usb.h"

#include <aaudio/AAudio.h>
#include <android/log.h>

#include <atomic>
#include <cstdio>
#include <cstring>
#include <ctime>
#include <mutex>

#define TAG "BANCADA"

namespace {

std::mutex g_trava;  // só fora da linha de áudio: abrir, fechar, consultas que tocam no stream
AAudioStream *g_stream = nullptr;
bancada_preencher_fn g_preencher = nullptr;
void *g_contexto = nullptr;
std::atomic<int64_t> g_entregues{0};
std::atomic<int32_t> g_erro{AAUDIO_OK};

aaudio_data_callback_result_t no_audio(AAudioStream *, void *, void *dados, int32_t quadros) {
    auto *saida = static_cast<float *>(dados);
    if (g_preencher != nullptr) {
        g_preencher(saida, quadros, BANCADA_CANAIS, g_contexto);
    } else {
        std::memset(saida, 0, sizeof(float) * quadros * BANCADA_CANAIS);
    }
    g_entregues.fetch_add(quadros, std::memory_order_relaxed);
    return AAUDIO_CALLBACK_RESULT_CONTINUE;
}

void no_erro(AAudioStream *, void *, aaudio_result_t erro) {
    // Ex.: SB3 desligada (AAUDIO_ERROR_DISCONNECTED). Só registra; quem usa decide reabrir.
    g_erro.store(erro);
}

const char *nome_compartilhamento(aaudio_sharing_mode_t m) {
    return m == AAUDIO_SHARING_MODE_EXCLUSIVE ? "exclusivo" : "compartilhado";
}

const char *nome_desempenho(aaudio_performance_mode_t m) {
    if (m == AAUDIO_PERFORMANCE_MODE_LOW_LATENCY) return "baixa latencia";
    if (m == AAUDIO_PERFORMANCE_MODE_POWER_SAVING) return "economia";
    return "normal";
}

void fechar_sem_trava() {
    if (g_stream == nullptr) return;
    AAudioStream_requestStop(g_stream);
    aaudio_stream_state_t estado = AAUDIO_STREAM_STATE_UNKNOWN;
    AAudioStream_waitForStateChange(g_stream, AAUDIO_STREAM_STATE_STOPPING, &estado, 500LL * 1000000LL);
    AAudioStream_close(g_stream);
    g_stream = nullptr;
    g_preencher = nullptr;
    g_contexto = nullptr;
}

}  // namespace

extern "C" int bancada_saida_abrir(int32_t dispositivo, bancada_preencher_fn preencher, void *contexto,
                                   char *msg, size_t msg_tam) {
    std::lock_guard<std::mutex> lk(g_trava);
    fechar_sem_trava();
    g_entregues.store(0);
    g_erro.store(AAUDIO_OK);
    g_preencher = preencher;
    g_contexto = contexto;

    AAudioStreamBuilder *b = nullptr;
    aaudio_result_t r = AAudio_createStreamBuilder(&b);
    if (r != AAUDIO_OK) {
        snprintf(msg, msg_tam, "ERRO builder: %s", AAudio_convertResultToText(r));
        return 1;
    }
    AAudioStreamBuilder_setDeviceId(b, dispositivo);
    AAudioStreamBuilder_setDirection(b, AAUDIO_DIRECTION_OUTPUT);
    AAudioStreamBuilder_setSampleRate(b, BANCADA_TAXA);
    AAudioStreamBuilder_setFormat(b, AAUDIO_FORMAT_PCM_FLOAT);
    // Contagem de canais, não máscara: é o que separou master e fone no teste de 08/12 e no T1.
    AAudioStreamBuilder_setChannelCount(b, BANCADA_CANAIS);
    // Pedido apenas: com 4 canais o Android não concede baixa latência (D24). Não contornar.
    AAudioStreamBuilder_setPerformanceMode(b, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
    AAudioStreamBuilder_setSharingMode(b, AAUDIO_SHARING_MODE_SHARED);
    AAudioStreamBuilder_setUsage(b, AAUDIO_USAGE_MEDIA);
    AAudioStreamBuilder_setContentType(b, AAUDIO_CONTENT_TYPE_MUSIC);
    AAudioStreamBuilder_setSpatializationBehavior(b, AAUDIO_SPATIALIZATION_BEHAVIOR_NEVER);
    AAudioStreamBuilder_setFramesPerDataCallback(b, BANCADA_PEDACO);
    AAudioStreamBuilder_setDataCallback(b, no_audio, nullptr);
    AAudioStreamBuilder_setErrorCallback(b, no_erro, nullptr);

    r = AAudioStreamBuilder_openStream(b, &g_stream);
    AAudioStreamBuilder_delete(b);
    if (r != AAUDIO_OK) {
        g_stream = nullptr;
        g_preencher = nullptr;
        g_contexto = nullptr;
        snprintf(msg, msg_tam, "ERRO ao abrir: %s", AAudio_convertResultToText(r));
        __android_log_print(ANDROID_LOG_ERROR, TAG, "saida: %s", msg);
        return 2;
    }
    r = AAudioStream_requestStart(g_stream);
    if (r != AAUDIO_OK) {
        snprintf(msg, msg_tam, "ERRO ao iniciar: %s", AAudio_convertResultToText(r));
        fechar_sem_trava();
        __android_log_print(ANDROID_LOG_ERROR, TAG, "saida: %s", msg);
        return 3;
    }
    const int32_t burst = AAudioStream_getFramesPerBurst(g_stream);
    snprintf(msg, msg_tam,
             "AAudio aberto: %s, desempenho %s, MMAP %s | %d Hz, %d canais, dispositivo %d | "
             "placa %d Hz, %d canais | pedaco %d quadros, burst %d, buffer %d, capacidade %d",
             nome_compartilhamento(AAudioStream_getSharingMode(g_stream)),
             nome_desempenho(AAudioStream_getPerformanceMode(g_stream)),
             AAudioStream_isMMapUsed(g_stream) ? "sim" : "nao",
             AAudioStream_getSampleRate(g_stream), AAudioStream_getChannelCount(g_stream),
             AAudioStream_getDeviceId(g_stream),
             AAudioStream_getHardwareSampleRate(g_stream), AAudioStream_getHardwareChannelCount(g_stream),
             AAudioStream_getFramesPerDataCallback(g_stream), burst,
             AAudioStream_getBufferSizeInFrames(g_stream), AAudioStream_getBufferCapacityInFrames(g_stream));
    __android_log_print(ANDROID_LOG_INFO, TAG, "saida: %s", msg);
    return 0;
}

extern "C" void bancada_saida_fechar(void) {
    std::lock_guard<std::mutex> lk(g_trava);
    fechar_sem_trava();
}

extern "C" int bancada_saida_aberta(void) {
    std::lock_guard<std::mutex> lk(g_trava);
    return g_stream != nullptr;
}

extern "C" int32_t bancada_saida_falhas(void) {
    std::lock_guard<std::mutex> lk(g_trava);
    return g_stream == nullptr ? -1 : AAudioStream_getXRunCount(g_stream);
}

extern "C" int32_t bancada_saida_pedaco(void) {
    std::lock_guard<std::mutex> lk(g_trava);
    if (g_stream == nullptr) return -1;
    const int32_t p = AAudioStream_getFramesPerDataCallback(g_stream);
    return p > 0 ? p : AAudioStream_getFramesPerBurst(g_stream);
}

extern "C" int64_t bancada_saida_quadros_entregues(void) {
    return g_entregues.load(std::memory_order_relaxed);
}

extern "C" int bancada_saida_carimbo(int64_t *quadro, int64_t *tempo_ns) {
    std::lock_guard<std::mutex> lk(g_trava);
    if (g_stream == nullptr) return 1;
    return AAudioStream_getTimestamp(g_stream, CLOCK_MONOTONIC, quadro, tempo_ns) == AAUDIO_OK ? 0 : 2;
}

extern "C" double bancada_saida_latencia_ms(void) {
    std::lock_guard<std::mutex> lk(g_trava);
    if (g_stream == nullptr) return -1.0;
    int64_t quadro = 0, tempo_ns = 0;
    if (AAudioStream_getTimestamp(g_stream, CLOCK_MONOTONIC, &quadro, &tempo_ns) != AAUDIO_OK) return -1.0;
    timespec ts{};
    clock_gettime(CLOCK_MONOTONIC, &ts);
    const int64_t agora_ns = static_cast<int64_t>(ts.tv_sec) * 1000000000LL + ts.tv_nsec;
    const int64_t escritos = AAudioStream_getFramesWritten(g_stream);
    // Mesma conta do T1: o que foi escrito e ainda não tocou, menos o tempo desde o carimbo.
    return static_cast<double>(escritos - quadro) * 1000.0 / BANCADA_TAXA
           - static_cast<double>(agora_ns - tempo_ns) / 1e6;
}

extern "C" int32_t bancada_saida_erro(void) {
    return g_erro.load();
}
