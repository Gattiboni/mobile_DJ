// Ajustes do motor que vêm do Kotlin na criação (Afinar.kt, valores [A afinar] num lugar só).
//
// A ordem do vetor é a de Afinar.configNativa(); mudar uma exige mudar a outra.
#pragma once

namespace motor {

struct Ajustes {
    double eq_corte_grave_hz = 0;   // divisão grave/médio da equalização
    double eq_corte_agudo_hz = 0;   // divisão médio/agudo
    double filtro_q = 0;            // ressonância do FILTER
    double limitador_limiar = 0;    // amplitude máxima na saída (0 a 1)
    double limitador_soltura_s = 0; // tempo de volta do ganho do limitador
    double rampa_s = 0;             // play, pausa, pulo e troca de key lock: transição sem estalo
    double emenda_loop_s = 0;       // mistura na emenda do loop
    double nivel_queda_db_s = 0;    // queda do medidor de nível

    static constexpr int TAMANHO = 8;

    // false se algum valor está fora do aceitável.
    bool de_vetor(const double *v, int n) {
        if (n != TAMANHO) return false;
        eq_corte_grave_hz = v[0];
        eq_corte_agudo_hz = v[1];
        filtro_q = v[2];
        limitador_limiar = v[3];
        limitador_soltura_s = v[4];
        rampa_s = v[5];
        emenda_loop_s = v[6];
        nivel_queda_db_s = v[7];
        return eq_corte_grave_hz > 10 && eq_corte_agudo_hz > eq_corte_grave_hz && eq_corte_agudo_hz < 20000 &&
               filtro_q > 0.1 && filtro_q < 20 && limitador_limiar > 0 && limitador_limiar <= 1 &&
               limitador_soltura_s > 0 && rampa_s >= 0 && rampa_s < 0.04 && emenda_loop_s >= 0 &&
               emenda_loop_s < 0.1 && nivel_queda_db_s > 0;
    }
};

}  // namespace motor
