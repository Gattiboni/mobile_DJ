// Preenchimentos simples do módulo comum. Contrato em preenchimentos.h.
#include "preenchimentos.h"

#include <atomic>
#include <cmath>
#include <cstdlib>
#include <cstring>

namespace {

// ---- PCM ----
int16_t *g_pcm = nullptr;
int64_t g_pcm_quadros = 0;
int32_t g_pcm_canais = 0;
std::atomic<int64_t> g_pcm_cursor{0};
std::atomic<bool> g_pcm_tocando{false};

// ---- Tom ----
std::atomic<float> g_freq_master{220.0f};
std::atomic<float> g_amp_master{0.2f};
std::atomic<float> g_freq_fone{880.0f};
std::atomic<float> g_amp_fone{0.2f};
double g_fase_master = 0.0;  // só a linha de áudio mexe
double g_fase_fone = 0.0;

constexpr double DOIS_PI = 6.283185307179586;

}  // namespace

extern "C" int bancada_pcm_carregar(const int16_t *amostras, int64_t quadros, int32_t canais) {
    bancada_pcm_descarregar();
    if (amostras == nullptr || quadros <= 0 || (canais != 1 && canais != 2)) return 1;
    const size_t bytes = static_cast<size_t>(quadros) * canais * sizeof(int16_t);
    auto *mem = static_cast<int16_t *>(std::malloc(bytes));
    if (mem == nullptr) return 2;
    std::memcpy(mem, amostras, bytes);
    g_pcm = mem;
    g_pcm_quadros = quadros;
    g_pcm_canais = canais;
    g_pcm_cursor.store(0);
    return 0;
}

extern "C" void bancada_pcm_descarregar(void) {
    g_pcm_tocando.store(false);
    std::free(g_pcm);
    g_pcm = nullptr;
    g_pcm_quadros = 0;
    g_pcm_canais = 0;
    g_pcm_cursor.store(0);
}

extern "C" void bancada_pcm_tocar(int tocar) {
    g_pcm_tocando.store(tocar != 0);
}

extern "C" void bancada_pcm_posicionar(int64_t quadro) {
    if (quadro < 0) quadro = 0;
    if (quadro > g_pcm_quadros) quadro = g_pcm_quadros;
    g_pcm_cursor.store(quadro);
}

extern "C" int64_t bancada_pcm_posicao(void) {
    return g_pcm_cursor.load(std::memory_order_relaxed);
}

extern "C" void bancada_pcm_preencher(float *saida, int32_t quadros, int32_t canais, void *) {
    std::memset(saida, 0, sizeof(float) * quadros * canais);
    if (!g_pcm_tocando.load(std::memory_order_relaxed) || g_pcm == nullptr) return;
    int64_t cursor = g_pcm_cursor.load(std::memory_order_relaxed);
    constexpr float ESCALA = 1.0f / 32768.0f;
    for (int32_t i = 0; i < quadros && cursor < g_pcm_quadros; ++i, ++cursor) {
        const int16_t *q = g_pcm + cursor * g_pcm_canais;
        const float esq = q[0] * ESCALA;
        const float dir = (g_pcm_canais == 2 ? q[1] : q[0]) * ESCALA;
        saida[i * canais + 0] = esq;  // master
        saida[i * canais + 1] = dir;
        // canais 2 e 3 (fone) ficam em silêncio
    }
    g_pcm_cursor.store(cursor, std::memory_order_relaxed);
}

extern "C" void bancada_tom_configurar(float freq_master, float amp_master, float freq_fone, float amp_fone) {
    g_freq_master.store(freq_master);
    g_amp_master.store(amp_master);
    g_freq_fone.store(freq_fone);
    g_amp_fone.store(amp_fone);
}

extern "C" void bancada_tom_preencher(float *saida, int32_t quadros, int32_t canais, void *) {
    const double passo_m = DOIS_PI * g_freq_master.load(std::memory_order_relaxed) / BANCADA_TAXA;
    const double passo_f = DOIS_PI * g_freq_fone.load(std::memory_order_relaxed) / BANCADA_TAXA;
    const float amp_m = g_amp_master.load(std::memory_order_relaxed);
    const float amp_f = g_amp_fone.load(std::memory_order_relaxed);
    for (int32_t i = 0; i < quadros; ++i) {
        const float m = amp_m * static_cast<float>(std::sin(g_fase_master));
        const float f = amp_f * static_cast<float>(std::sin(g_fase_fone));
        g_fase_master += passo_m;
        g_fase_fone += passo_f;
        if (g_fase_master >= DOIS_PI) g_fase_master -= DOIS_PI;
        if (g_fase_fone >= DOIS_PI) g_fase_fone -= DOIS_PI;
        float *q = saida + i * canais;
        q[0] = m;
        q[1] = m;
        if (canais >= 4) {
            q[2] = f;
            q[3] = f;
        }
    }
}
