// Mixer: trim → equalização → filtro → [pré-escuta e medição] → fader → crossfader → master,
// e o fone (CONTRATO.md §4.3, D05).
//
// O Kotlin já converteu os níveis de 0 a 1 em ganhos e frequências (Conversoes.kt): aqui só chegam
// ganhos lineares, o tipo do filtro e a frequência dele. Toda mudança é suavizada dentro da fatia,
// em rampa linear do valor anterior ao novo.
//
// Pedidos: atômicos escritos pela linha de controle. O resto é da linha de áudio.
#pragma once

#include <algorithm>
#include <atomic>
#include <cmath>
#include <cstdint>

#include "ajustes.h"
#include "comum.h"

namespace motor {

// Filtro de estado variável (topologia sem atraso, Simper/Zavalishin): estável com a frequência
// variando a cada amostra. Dá passa-baixa e passa-alta da mesma entrada.
struct Svf {
    float a1 = 0, a2 = 0, a3 = 0, k = 0;
    float ic1 = 0, ic2 = 0;

    void coeficientes(double hz, double q);
    inline void passo(float v0, float &lp, float &hp) {
        const float v3 = v0 - ic2;
        const float v1 = a1 * ic1 + a2 * v3;
        const float v2 = ic2 + a2 * ic1 + a3 * v3;
        ic1 = 2.0f * v1 - ic1;
        ic2 = 2.0f * v2 - ic2;
        lp = v2;
        hp = v0 - k * v1 - v2;
    }
    void copiar_coeficientes(const Svf &o) {
        a1 = o.a1;
        a2 = o.a2;
        a3 = o.a3;
        k = o.k;
    }
};

// Divisor Linkwitz-Riley de 4ª ordem (duas Butterworth em cascata): grave + agudo soma plano.
struct DivisorLR4 {
    Svf primeiro, lp2, hp2;
    void coeficientes(double hz);
    inline void passo(float x, float &grave, float &agudo) {
        float lp1, hp1, descarte;
        primeiro.passo(x, lp1, hp1);
        lp2.passo(lp1, grave, descarte);
        hp2.passo(hp1, descarte, agudo);
    }
};

// Equalização de DJ em três bandas (isolador): divide em grave, médio e agudo e soma com ganhos.
// Ganho 0 é corte total da banda. Com os três em 1, a resposta é plana (só fase).
struct Isolador {
    DivisorLR4 corte_grave, corte_agudo, compensa;
    void coeficientes(double hz_grave, double hz_agudo);
    inline void passo(float x, float g_grave, float g_medio, float g_agudo, float &y) {
        float grave, resto, medio, agudo, cg1, cg2;
        corte_grave.passo(x, grave, resto);
        corte_agudo.passo(resto, medio, agudo);
        // O grave passa pelo mesmo divisor do agudo para ficar em fase com médio + agudo.
        compensa.passo(grave, cg1, cg2);
        y = g_grave * (cg1 + cg2) + g_medio * medio + g_agudo * agudo;
    }
};

// Valor suavizado: rampa linear até o alvo dentro de n amostras.
struct Rampa {
    float atual = 0;
    float alvo = 0;
    float passo = 0;
    void iniciar(float novo, int n) {
        alvo = novo;
        passo = (alvo - atual) / static_cast<float>(n);
    }
    inline float proximo() {
        atual += passo;
        return atual;
    }
    // No fim da fatia: crava o alvo (sem acumular erro de arredondamento).
    void terminar() {
        atual = alvo;
        passo = 0;
    }
    void fixar(float v) {
        atual = alvo = v;
        passo = 0;
    }
};

class Mixer {
public:
    void preparar(const Ajustes &ajustes);

    // ---- Linha de controle.
    // filtro_tipo: 0 desligado, 1 passa-baixa, 2 passa-alta.
    void canal(int c, float trim, float hi, float mid, float low, int filtro_tipo, float filtro_hz, float fader);
    void crossfader(float ganho_1, float ganho_2);
    void fone(bool pre_escuta_1, bool pre_escuta_2, bool master);

    // ---- Qualquer linha: pico do canal depois da equalização e do filtro, antes do fader (0 a 1+).
    float pico(int c) const { return pico_pub_[c].load(std::memory_order_relaxed); }

    // ---- Linha de áudio. deck_esq/deck_dir: saída de cada deck (n quadros). Escreve n quadros de
    // 4 canais intercalados em saida (0 e 1 master, 2 e 3 fone).
    void fatia(float *const deck_esq[DECKS], float *const deck_dir[DECKS], int n, float *saida);

private:
    struct Pedido {
        std::atomic<float> trim{1.0f}, hi{1.0f}, mid{1.0f}, low{1.0f};
        std::atomic<int> filtro_tipo{0};
        std::atomic<float> filtro_hz{1000.0f};
        std::atomic<float> fader{0.0f};  // valor seguro de partida: fechado (§5.3)
    };
    struct Canal {
        Isolador eq[CANAIS_FAIXA];
        Svf filtro[CANAIS_FAIXA];
        Rampa trim, hi, mid, low, fader, xf, pfl;
        Rampa seco, baixa, alta;  // pesos do filtro: sem filtro, passa-baixa, passa-alta
        double filtro_hz = 1000.0;
        float pico = 0;
    };
    struct Limitador {
        float env = 0;
        float limiar = 1;
        float soltura = 0;  // coeficiente por amostra
        inline float ganho(float l, float r) {
            const float p = std::max(std::fabs(l), std::fabs(r));
            env = p > env ? p : env * soltura + p * (1.0f - soltura);
            return env > limiar ? limiar / env : 1.0f;
        }
    };

    Pedido pedidos_[DECKS];
    std::atomic<float> xf_[DECKS]{};
    std::atomic<bool> pfl_[DECKS]{};
    std::atomic<bool> master_no_fone_{false};

    Canal canais_[DECKS];
    Rampa master_fone_;
    Limitador lim_master_, lim_fone_;
    double filtro_q_ = 0.7;
    double queda_db_s_ = 20;
    std::atomic<float> pico_pub_[DECKS]{};
};

}  // namespace motor
