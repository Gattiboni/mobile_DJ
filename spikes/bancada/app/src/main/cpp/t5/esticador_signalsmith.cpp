// T5 · esticador sobre a Signalsmith Stretch (só cabeçalhos).
//
// Escolhas locais, pelo padrão da documentação da Signalsmith:
//  - presetDefault(canais, taxa): bloco de 120 ms, intervalo de 30 ms, splitComputation desligado
//    (é o padrão do preset; o README diz que ligar pode ajudar em tempo real estrito, ao custo de
//    um intervalo a mais de latência: fica anotado como ajuste possível, não aplicado);
//  - transposição 1 (tom preservado): a mudança de andamento vem só da razão entrada/saída.
//
// A biblioteca redimensiona alguns vetores internos dentro de process() (resize/emplace_back), que só
// alocam enquanto crescem. Para que isso aconteça fora da linha de áudio, preparar() aquece a
// biblioteca com ruído (os vetores chegam ao tamanho de regime) e depois reinicia.
#include "esticador.h"

#include <signalsmith-stretch/signalsmith-stretch.h>

#include <cstdint>
#include <vector>

namespace t5 {
namespace {

class EsticadorSignalsmith final : public Esticador {
public:
    // Semente fixa: o resultado não depende de std::random_device.
    EsticadorSignalsmith() : stretch_(12345L) {}

    const char *nome() const override { return "Signalsmith"; }

    bool preparar(int taxa, int canais, int max_entrada, int max_saida) override {
        canais_ = canais;
        stretch_.presetDefault(canais, static_cast<float>(taxa));
        aquecer(max_entrada, max_saida, taxa);
        stretch_.reset();
        return true;
    }

    void processar(const float *const *entrada, int quadros_entrada,
                   float *const *saida, int quadros_saida) override {
        stretch_.process(entrada, quadros_entrada, saida, quadros_saida);
    }

    double latencia_quadros() const override {
        return static_cast<double>(stretch_.inputLatency() + stretch_.outputLatency());
    }

    void reiniciar() override { stretch_.reset(); }

private:
    // Dois segundos de ruído em pedaços de 20 ms, com andamentos nos extremos (0,88 a 1,12).
    void aquecer(int max_entrada, int max_saida, int taxa) {
        const int saida_n = 882 < max_saida ? 882 : max_saida;
        std::vector<std::vector<float>> ent(canais_, std::vector<float>(max_entrada));
        std::vector<std::vector<float>> sai(canais_, std::vector<float>(max_saida));
        std::vector<const float *> pe(canais_);
        std::vector<float *> ps(canais_);
        for (int c = 0; c < canais_; ++c) { pe[c] = ent[c].data(); ps[c] = sai[c].data(); }
        uint32_t x = 1u;
        const int pedacos = 2 * taxa / saida_n;
        for (int k = 0; k < pedacos; ++k) {
            const double andamento = (k % 2 == 0) ? 1.12 : 0.88;
            int entrada_n = static_cast<int>(saida_n * andamento);
            if (entrada_n > max_entrada) entrada_n = max_entrada;
            for (int c = 0; c < canais_; ++c)
                for (int i = 0; i < entrada_n; ++i) {
                    x = x * 1664525u + 1013904223u;
                    ent[c][i] = (static_cast<float>(x >> 8) / 16777216.0f - 0.5f) * 0.5f;
                }
            stretch_.process(pe.data(), entrada_n, ps.data(), saida_n);
        }
    }

    int canais_ = 2;
    signalsmith::stretch::SignalsmithStretch<float> stretch_;
};

}  // namespace

std::unique_ptr<Esticador> criar_signalsmith() { return std::make_unique<EsticadorSignalsmith>(); }

}  // namespace t5
