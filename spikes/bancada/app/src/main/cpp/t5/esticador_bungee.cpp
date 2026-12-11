// T5 · esticador sobre a Bungee (Basic, código aberto), no modo "streaming" (bungee/Stream.h).
//
// Escolhas locais, pelo padrão da documentação da Bungee:
//  - log2SynthesisHopAdjust = 0 (o README e o cabeçalho pedem 0; outros valores degradam a qualidade);
//  - modo streaming, porque a bancada entrega pedaços contíguos e só toca para a frente;
//  - pitch = 1 (tom preservado), reamostragem no padrão (Request zerado = autoOut).
#include "esticador.h"

#include <bungee/Bungee.h>
#include <bungee/Stream.h>

#include <cmath>

namespace t5 {
namespace {

class EsticadorBungee final : public Esticador {
public:
    const char *nome() const override { return "Bungee"; }

    bool preparar(int taxa, int canais, int max_entrada, int max_saida) override {
        taxa_ = taxa;
        canais_ = canais;
        max_entrada_ = max_entrada;
        (void)max_saida;  // a Stream entrega o que pedimos, sem limite próprio de saída
        criar();
        return stream_ != nullptr;
    }

    void processar(const float *const *entrada, int quadros_entrada,
                   float *const *saida, int quadros_saida) override {
        // quadros_saida inteiro: a Stream arredonda o acumulado e entrega exatamente esse número.
        stream_->process(entrada, saida, quadros_entrada, static_cast<double>(quadros_saida), 1.0);
    }

    double latencia_quadros() const override {
        if (stream_ == nullptr) return -1.0;
        const double l = stream_->latency();  // em quadros de entrada; NaN antes da primeira saída
        return std::isnan(l) ? -1.0 : l;
    }

    void reiniciar() override { criar(); }

private:
    void criar() {
        stream_.reset();
        stretcher_.reset();
        stretcher_ = std::make_unique<Bungee::Stretcher<Bungee::Basic>>(
            Bungee::SampleRates{taxa_, taxa_}, canais_, 0);
        stream_ = std::make_unique<Bungee::Stream<Bungee::Basic>>(*stretcher_, max_entrada_, canais_);
    }

    int taxa_ = 44100;
    int canais_ = 2;
    int max_entrada_ = 4096;
    std::unique_ptr<Bungee::Stretcher<Bungee::Basic>> stretcher_;
    std::unique_ptr<Bungee::Stream<Bungee::Basic>> stream_;  // guarda referência ao stretcher_
};

}  // namespace

std::unique_ptr<Esticador> criar_bungee() { return std::make_unique<EsticadorBungee>(); }

const char *versao_bungee() { return Bungee::Stretcher<Bungee::Basic>::version(); }

}  // namespace t5
