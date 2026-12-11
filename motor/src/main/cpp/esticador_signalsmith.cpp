// Esticador sobre a Signalsmith Stretch 1.4.0 (só cabeçalhos, MIT). Base: a ponte provada no T5
// da bancada (spikes/bancada/app/src/main/cpp/t5/esticador_signalsmith.cpp).
//
// Escolhas locais:
//  - presetDefault(canais, taxa), como no T5: bloco de 120 ms, intervalo de 30 ms;
//  - transposição 1 (tom preservado): o andamento vem só da razão entrada/saída;
//  - posicionar() usa outputSeek(), que a própria biblioteca oferece para a saída começar alinhada
//    ao ponto pedido; o atraso para o motor descontar vem de inputLatency() e outputLatency().
//
// A biblioteca redimensiona vetores internos dentro de process(), seek() e outputSeek(), que só
// alocam enquanto crescem. preparar() aquece os três caminhos nos extremos de andamento, para que
// os vetores cheguem ao tamanho de regime fora da linha de áudio, e depois reinicia.
#include "esticador.h"

#include <signalsmith-stretch/signalsmith-stretch.h>

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <vector>

namespace motor {
namespace {

class EsticadorSignalsmith final : public Esticador {
public:
    // Semente fixa: o resultado não depende de std::random_device.
    EsticadorSignalsmith() : stretch_(12345L) {}

    const char *nome() const override { return "Signalsmith Stretch"; }

    bool preparar(int taxa, int canais, int max_saida, double andamento_max) override {
        canais_ = canais;
        stretch_.presetDefault(canais, static_cast<float>(taxa));
        const int por_fatia = static_cast<int>(std::ceil(max_saida * andamento_max)) + 4;
        max_entrada_ = std::max(por_fatia, quadros_para_posicionar(andamento_max) + 4);
        aquecer(taxa, max_saida, andamento_max);
        stretch_.reset();
        return true;
    }

    int max_entrada() const override { return max_entrada_; }

    void processar(const float *const *entrada, int quadros_entrada,
                   float *const *saida, int quadros_saida) override {
        stretch_.process(entrada, quadros_entrada, saida, quadros_saida);
    }

    double atraso_entrada(double andamento) const override {
        return static_cast<double>(stretch_.inputLatency()) + andamento * stretch_.outputLatency();
    }

    int quadros_para_posicionar(double andamento) const override {
        return stretch_.outputSeekLength(static_cast<float>(andamento));
    }

    void posicionar(const float *const *entrada, int quadros) override {
        stretch_.outputSeek(entrada, quadros);
    }

    void reiniciar() override { stretch_.reset(); }

private:
    // Dois segundos de ruído em pedaços do tamanho máximo, alternando os extremos de andamento,
    // com um posicionamento a cada meio segundo.
    void aquecer(int taxa, int max_saida, double andamento_max) {
        const int saida_n = max_saida;
        std::vector<std::vector<float>> ent(canais_, std::vector<float>(max_entrada_));
        std::vector<std::vector<float>> sai(canais_, std::vector<float>(saida_n));
        std::vector<const float *> pe(canais_);
        std::vector<float *> ps(canais_);
        for (int c = 0; c < canais_; ++c) {
            pe[c] = ent[c].data();
            ps[c] = sai[c].data();
        }
        uint32_t x = 1u;
        for (auto &canal : ent)
            for (float &v : canal) {
                x = x * 1664525u + 1013904223u;
                v = (static_cast<float>(x >> 8) / 16777216.0f - 0.5f) * 0.5f;
            }
        const double andamento_min = 1.0 / andamento_max;
        const int pedacos = std::max(8, 2 * taxa / saida_n);
        for (int k = 0; k < pedacos; ++k) {
            const double andamento = (k % 2 == 0) ? andamento_max : andamento_min;
            if (k % std::max(1, pedacos / 4) == 0) {
                const int n = std::min(quadros_para_posicionar(andamento), max_entrada_);
                stretch_.outputSeek(pe.data(), n);
            }
            int entrada_n = static_cast<int>(saida_n * andamento);
            entrada_n = std::min(entrada_n, max_entrada_);
            stretch_.process(pe.data(), entrada_n, ps.data(), saida_n);
            // Pedaços menores também (transições de poucos ms).
            stretch_.process(pe.data(), entrada_n / 8, ps.data(), saida_n / 8);
        }
    }

    int canais_ = 2;
    int max_entrada_ = 0;
    signalsmith::stretch::SignalsmithStretch<float> stretch_;
};

}  // namespace

std::unique_ptr<Esticador> criar_signalsmith() { return std::make_unique<EsticadorSignalsmith>(); }

}  // namespace motor
