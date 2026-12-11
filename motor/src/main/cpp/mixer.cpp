// Mixer. Contrato em mixer.h.
#include "mixer.h"

#include <algorithm>
#include <cmath>

namespace motor {
namespace {

constexpr double PI = 3.14159265358979323846;
constexpr double Q_BUTTERWORTH = 0.70710678118654752440;
// Sub-bloco em que os coeficientes do filtro são recalculados durante uma varredura.
constexpr int SUB_BLOCO_FILTRO = 16;

inline float limitar(float v) { return std::clamp(v, -1.0f, 1.0f); }

}  // namespace

void Svf::coeficientes(double hz, double q) {
    hz = std::clamp(hz, 10.0, 0.49 * TAXA);
    const double g = std::tan(PI * hz / TAXA);
    const double kk = 1.0 / q;
    const double aa1 = 1.0 / (1.0 + g * (g + kk));
    a1 = static_cast<float>(aa1);
    a2 = static_cast<float>(g * aa1);
    a3 = static_cast<float>(g * g * aa1);
    k = static_cast<float>(kk);
}

void DivisorLR4::coeficientes(double hz) {
    primeiro.coeficientes(hz, Q_BUTTERWORTH);
    lp2.copiar_coeficientes(primeiro);
    hp2.copiar_coeficientes(primeiro);
}

void Isolador::coeficientes(double hz_grave, double hz_agudo) {
    corte_grave.coeficientes(hz_grave);
    corte_agudo.coeficientes(hz_agudo);
    compensa.coeficientes(hz_agudo);
}

void Mixer::preparar(const Ajustes &ajustes) {
    filtro_q_ = ajustes.filtro_q;
    queda_db_s_ = ajustes.nivel_queda_db_s;
    for (Canal &k : canais_) {
        for (int c = 0; c < CANAIS_FAIXA; ++c) {
            k.eq[c].coeficientes(ajustes.eq_corte_grave_hz, ajustes.eq_corte_agudo_hz);
            k.filtro[c].coeficientes(k.filtro_hz, filtro_q_);
        }
        k.trim.fixar(1.0f);
        k.hi.fixar(1.0f);
        k.mid.fixar(1.0f);
        k.low.fixar(1.0f);
        k.fader.fixar(0.0f);
        k.xf.fixar(1.0f);
        k.pfl.fixar(0.0f);
        k.seco.fixar(1.0f);
        k.baixa.fixar(0.0f);
        k.alta.fixar(0.0f);
    }
    for (auto &x : xf_) x.store(1.0f);
    const float soltura = static_cast<float>(std::exp(-1.0 / (ajustes.limitador_soltura_s * TAXA)));
    for (Limitador *l : {&lim_master_, &lim_fone_}) {
        l->limiar = static_cast<float>(ajustes.limitador_limiar);
        l->soltura = soltura;
        l->env = 0;
    }
}

void Mixer::canal(int c, float trim, float hi, float mid, float low, int filtro_tipo, float filtro_hz, float fader) {
    Pedido &p = pedidos_[c];
    p.trim.store(trim, std::memory_order_relaxed);
    p.hi.store(hi, std::memory_order_relaxed);
    p.mid.store(mid, std::memory_order_relaxed);
    p.low.store(low, std::memory_order_relaxed);
    p.filtro_hz.store(filtro_hz, std::memory_order_relaxed);
    p.filtro_tipo.store(filtro_tipo, std::memory_order_relaxed);
    p.fader.store(fader, std::memory_order_relaxed);
}

void Mixer::crossfader(float ganho_1, float ganho_2) {
    xf_[0].store(ganho_1, std::memory_order_relaxed);
    xf_[1].store(ganho_2, std::memory_order_relaxed);
}

void Mixer::fone(bool pre_escuta_1, bool pre_escuta_2, bool master) {
    pfl_[0].store(pre_escuta_1, std::memory_order_relaxed);
    pfl_[1].store(pre_escuta_2, std::memory_order_relaxed);
    master_no_fone_.store(master, std::memory_order_relaxed);
}

void Mixer::fatia(float *const deck_esq[DECKS], float *const deck_dir[DECKS], int n, float *saida) {
    if (n <= 0) return;

    // ---- Canal: trim → equalização → filtro, no lugar. O resultado é o ponto de pré-escuta e medição.
    for (int c = 0; c < DECKS; ++c) {
        Canal &k = canais_[c];
        const Pedido &p = pedidos_[c];
        k.trim.iniciar(p.trim.load(std::memory_order_relaxed), n);
        k.hi.iniciar(p.hi.load(std::memory_order_relaxed), n);
        k.mid.iniciar(p.mid.load(std::memory_order_relaxed), n);
        k.low.iniciar(p.low.load(std::memory_order_relaxed), n);
        k.fader.iniciar(p.fader.load(std::memory_order_relaxed), n);
        k.xf.iniciar(xf_[c].load(std::memory_order_relaxed), n);
        k.pfl.iniciar(pfl_[c].load(std::memory_order_relaxed) ? 1.0f : 0.0f, n);
        const int tipo = p.filtro_tipo.load(std::memory_order_relaxed);
        k.seco.iniciar(tipo == 0 ? 1.0f : 0.0f, n);
        k.baixa.iniciar(tipo == 1 ? 1.0f : 0.0f, n);
        k.alta.iniciar(tipo == 2 ? 1.0f : 0.0f, n);
        // Desligado, a frequência fica onde estava: nada de varredura enquanto o filtro sai.
        const double hz0 = k.filtro_hz;
        const double hz1 = tipo == 0 ? hz0 : std::clamp(static_cast<double>(p.filtro_hz.load(std::memory_order_relaxed)),
                                                        10.0, 0.49 * TAXA);
        const bool varre = hz1 != hz0;
        const double lh0 = std::log(hz0), lh1 = std::log(hz1);

        float *l = deck_esq[c];
        float *r = deck_dir[c];
        float pico = 0;
        for (int b = 0; b < n; b += SUB_BLOCO_FILTRO) {
            const int e = std::min(n, b + SUB_BLOCO_FILTRO);
            if (varre) {
                const double hz = std::exp(lh0 + (lh1 - lh0) * static_cast<double>(e) / n);
                k.filtro[0].coeficientes(hz, filtro_q_);
                k.filtro[1].copiar_coeficientes(k.filtro[0]);
            }
            for (int i = b; i < e; ++i) {
                const float tr = k.trim.proximo();
                const float gh = k.hi.proximo();
                const float gm = k.mid.proximo();
                const float gl = k.low.proximo();
                const float ws = k.seco.proximo();
                const float wb = k.baixa.proximo();
                const float wa = k.alta.proximo();
                float y, lp, hp;
                k.eq[0].passo(l[i] * tr, gl, gm, gh, y);
                k.filtro[0].passo(y, lp, hp);
                l[i] = ws * y + wb * lp + wa * hp;
                k.eq[1].passo(r[i] * tr, gl, gm, gh, y);
                k.filtro[1].passo(y, lp, hp);
                r[i] = ws * y + wb * lp + wa * hp;
                pico = std::max(pico, std::max(std::fabs(l[i]), std::fabs(r[i])));
            }
        }
        k.filtro_hz = hz1;
        k.trim.terminar();
        k.hi.terminar();
        k.mid.terminar();
        k.low.terminar();
        k.seco.terminar();
        k.baixa.terminar();
        k.alta.terminar();
        // Medidor de pico com queda suave.
        const float queda = static_cast<float>(std::pow(10.0, -queda_db_s_ * n / TAXA / 20.0));
        k.pico = std::max(pico, k.pico * queda);
        pico_pub_[c].store(k.pico, std::memory_order_relaxed);
    }

    // ---- Fader → crossfader → master; pré-escutas → fone; master no fone; limitadores.
    master_fone_.iniciar(master_no_fone_.load(std::memory_order_relaxed) ? 1.0f : 0.0f, n);
    float *o = saida;
    for (int i = 0; i < n; ++i, o += CANAIS_SAIDA) {
        float ml = 0, mr = 0, fl = 0, fr = 0;
        for (int c = 0; c < DECKS; ++c) {
            Canal &k = canais_[c];
            const float g = k.fader.proximo() * k.xf.proximo();
            const float pf = k.pfl.proximo();
            const float l = deck_esq[c][i];
            const float r = deck_dir[c][i];
            ml += l * g;
            mr += r * g;
            fl += l * pf;
            fr += r * pf;
        }
        const float gm = lim_master_.ganho(ml, mr);
        ml *= gm;
        mr *= gm;
        const float mf = master_fone_.proximo();
        fl += ml * mf;
        fr += mr * mf;
        const float gf = lim_fone_.ganho(fl, fr);
        o[0] = limitar(ml);
        o[1] = limitar(mr);
        o[2] = limitar(fl * gf);
        o[3] = limitar(fr * gf);
    }
    for (Canal &k : canais_) {
        k.fader.terminar();
        k.xf.terminar();
        k.pfl.terminar();
    }
    master_fone_.terminar();
}

}  // namespace motor
