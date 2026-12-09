/*
 * T1 - latencia de audio por USB (D23).
 * Abre uma trilha AAudio na DDJ-SB3 e toca um clique quando o Java avisa.
 * Canais 0-1 = master, canais 2-3 = fone. O clique sai em todos.
 */
#include <aaudio/AAudio.h>
#include <android/log.h>
#include <jni.h>
#include <math.h>
#include <stdatomic.h>
#include <stdio.h>
#include <string.h>
#include <time.h>

#define TAG "T1LAT"
#define RATE 44100
#define CLICK_FRAMES 1323 /* 30 ms */

static AAudioStream *g_stream = NULL;
static _Atomic int g_trigger = 0;
static int g_channels = 2;
static int g_click_pos = -1;   /* so a linha de audio mexe */
static int g_last_xruns = 0;

static aaudio_data_callback_result_t on_audio(AAudioStream *stream, void *user,
                                              void *data, int32_t frames) {
    (void) stream; (void) user;
    float *out = (float *) data;
    if (atomic_exchange(&g_trigger, 0)) g_click_pos = 0;
    for (int i = 0; i < frames; i++) {
        float s = 0.0f;
        if (g_click_pos >= 0) {
            s = 0.5f * sinf(2.0f * (float) M_PI * 1000.0f * (float) g_click_pos / RATE)
                    * expf(-(float) g_click_pos / 300.0f);
            if (++g_click_pos >= CLICK_FRAMES) g_click_pos = -1;
        }
        for (int c = 0; c < g_channels; c++) out[i * g_channels + c] = s;
    }
    return AAUDIO_CALLBACK_RESULT_CONTINUE;
}

static void close_stream(void) {
    if (g_stream != NULL) {
        AAudioStream_requestStop(g_stream);
        AAudioStream_close(g_stream);
        g_stream = NULL;
    }
    g_click_pos = -1;
    g_last_xruns = 0;
}

static const char *sharing_name(aaudio_sharing_mode_t m) {
    return m == AAUDIO_SHARING_MODE_EXCLUSIVE ? "EXCLUSIVO" : "compartilhado";
}

static const char *perf_name(aaudio_performance_mode_t m) {
    if (m == AAUDIO_PERFORMANCE_MODE_LOW_LATENCY) return "BAIXA LATENCIA";
    if (m == AAUDIO_PERFORMANCE_MODE_POWER_SAVING) return "economia";
    return "nenhum (caminho normal)";
}

/* maskMode: 0 = so contagem de canais, 1 = mascara posicional (estereo ou quad) */
JNIEXPORT jstring JNICALL
Java_dev_gattiboni_sb3lat_MainActivity_nStart(JNIEnv *env, jobject thiz, jint deviceId,
                                              jint channels, jboolean exclusive, jint maskMode) {
    (void) thiz;
    char msg[1024];
    close_stream();
    g_channels = channels;

    AAudioStreamBuilder *b = NULL;
    aaudio_result_t r = AAudio_createStreamBuilder(&b);
    if (r != AAUDIO_OK) {
        snprintf(msg, sizeof msg, "ERRO builder: %s", AAudio_convertResultToText(r));
        return (*env)->NewStringUTF(env, msg);
    }
    AAudioStreamBuilder_setDeviceId(b, deviceId);
    AAudioStreamBuilder_setDirection(b, AAUDIO_DIRECTION_OUTPUT);
    AAudioStreamBuilder_setSampleRate(b, RATE);
    AAudioStreamBuilder_setFormat(b, AAUDIO_FORMAT_PCM_FLOAT);
    if (maskMode == 1) {
        AAudioStreamBuilder_setChannelMask(b, channels == 4 ? AAUDIO_CHANNEL_QUAD : AAUDIO_CHANNEL_STEREO);
    } else {
        AAudioStreamBuilder_setChannelCount(b, channels);
    }
    AAudioStreamBuilder_setPerformanceMode(b, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
    AAudioStreamBuilder_setSharingMode(b, exclusive ? AAUDIO_SHARING_MODE_EXCLUSIVE : AAUDIO_SHARING_MODE_SHARED);
    AAudioStreamBuilder_setUsage(b, AAUDIO_USAGE_MEDIA);
    AAudioStreamBuilder_setContentType(b, AAUDIO_CONTENT_TYPE_MUSIC);
    AAudioStreamBuilder_setSpatializationBehavior(b, AAUDIO_SPATIALIZATION_BEHAVIOR_NEVER);
    AAudioStreamBuilder_setDataCallback(b, on_audio, NULL);

    r = AAudioStreamBuilder_openStream(b, &g_stream);
    AAudioStreamBuilder_delete(b);
    if (r != AAUDIO_OK) {
        g_stream = NULL;
        snprintf(msg, sizeof msg, "ERRO ao abrir: %s", AAudio_convertResultToText(r));
        __android_log_print(ANDROID_LOG_ERROR, TAG, "%s", msg);
        return (*env)->NewStringUTF(env, msg);
    }
    int burst = AAudioStream_getFramesPerBurst(g_stream);
    AAudioStream_setBufferSizeInFrames(g_stream, burst * 2);
    r = AAudioStream_requestStart(g_stream);
    if (r != AAUDIO_OK) {
        snprintf(msg, sizeof msg, "ERRO ao iniciar: %s", AAudio_convertResultToText(r));
        close_stream();
        return (*env)->NewStringUTF(env, msg);
    }
    snprintf(msg, sizeof msg,
             "AAudio aberto\n"
             "  modo: %s | desempenho: %s | MMAP: %s\n"
             "  taxa %d Hz | canais %d | formato %d | dispositivo %d\n"
             "  placa: %d Hz, %d canais, formato %d\n"
             "  burst %d quadros (%.1f ms) | buffer %d | capacidade %d",
             sharing_name(AAudioStream_getSharingMode(g_stream)),
             perf_name(AAudioStream_getPerformanceMode(g_stream)),
             AAudioStream_isMMapUsed(g_stream) ? "SIM" : "nao",
             AAudioStream_getSampleRate(g_stream), AAudioStream_getChannelCount(g_stream),
             AAudioStream_getFormat(g_stream), AAudioStream_getDeviceId(g_stream),
             AAudioStream_getHardwareSampleRate(g_stream), AAudioStream_getHardwareChannelCount(g_stream),
             AAudioStream_getHardwareFormat(g_stream),
             burst, burst * 1000.0 / RATE,
             AAudioStream_getBufferSizeInFrames(g_stream),
             AAudioStream_getBufferCapacityInFrames(g_stream));
    __android_log_print(ANDROID_LOG_INFO, TAG, "%s", msg);
    return (*env)->NewStringUTF(env, msg);
}

JNIEXPORT void JNICALL
Java_dev_gattiboni_sb3lat_MainActivity_nTrigger(JNIEnv *env, jobject thiz) {
    (void) env; (void) thiz;
    atomic_store(&g_trigger, 1);
}

JNIEXPORT void JNICALL
Java_dev_gattiboni_sb3lat_MainActivity_nStop(JNIEnv *env, jobject thiz) {
    (void) env; (void) thiz;
    close_stream();
}

JNIEXPORT jstring JNICALL
Java_dev_gattiboni_sb3lat_MainActivity_nStats(JNIEnv *env, jobject thiz) {
    (void) thiz;
    char msg[512];
    if (g_stream == NULL) return (*env)->NewStringUTF(env, "");
    int burst = AAudioStream_getFramesPerBurst(g_stream);
    int xruns = AAudioStream_getXRunCount(g_stream);
    if (xruns > g_last_xruns) {
        /* falhou: abre um burst a mais de folga */
        AAudioStream_setBufferSizeInFrames(g_stream, AAudioStream_getBufferSizeInFrames(g_stream) + burst);
        g_last_xruns = xruns;
    }
    double latency_ms = -1.0;
    int64_t frame_pos = 0, time_ns = 0;
    if (AAudioStream_getTimestamp(g_stream, CLOCK_MONOTONIC, &frame_pos, &time_ns) == AAUDIO_OK) {
        struct timespec ts;
        clock_gettime(CLOCK_MONOTONIC, &ts);
        int64_t now_ns = (int64_t) ts.tv_sec * 1000000000LL + ts.tv_nsec;
        int64_t written = AAudioStream_getFramesWritten(g_stream);
        latency_ms = (double) (written - frame_pos) * 1000.0 / RATE - (double) (now_ns - time_ns) / 1e6;
    }
    int buf = AAudioStream_getBufferSizeInFrames(g_stream);
    snprintf(msg, sizeof msg,
             "  buffer %d quadros (%.1f ms) | falhas %d | latencia informada %.1f ms",
             buf, buf * 1000.0 / RATE, xruns, latency_ms);
    return (*env)->NewStringUTF(env, msg);
}
