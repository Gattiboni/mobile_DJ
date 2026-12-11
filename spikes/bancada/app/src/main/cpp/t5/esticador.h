// T5 · interface interna de esticador (key lock): muda o andamento sem mudar o tom.
//
// Ponto de extensão: Bungee e Signalsmith ficam atrás desta interface. Trocar de biblioteca
// é trocar a fábrica; o SoundTouch, se entrar depois, é mais uma implementação daqui.
#pragma once

#include <memory>

namespace t5 {

class Esticador {
public:
    virtual ~Esticador() = default;

    virtual const char *nome() const = 0;

    // Fora da linha de áudio (aloca). taxa em Hz; canais = 2.
    // max_entrada e max_saida: maior pedaço que processar() vai receber, em quadros.
    // Devolve false se não conseguiu preparar.
    virtual bool preparar(int taxa, int canais, int max_entrada, int max_saida) = 0;

    // Linha de áudio: sem alocação (no nosso código), sem trava, sem log.
    // Consome quadros_entrada quadros de entrada e escreve exatamente quadros_saida quadros.
    // Planar: entrada[c][i], saida[c][i]. A razão entrada/saída é o andamento deste pedaço.
    virtual void processar(const float *const *entrada, int quadros_entrada,
                           float *const *saida, int quadros_saida) = 0;

    // Latência declarada pela biblioteca, em quadros (da entrada ao que sai). < 0 se ainda não há.
    // Seguro na linha de áudio.
    virtual double latencia_quadros() const = 0;

    // Fora da linha de áudio (pode alocar): esquece o passado, como se começasse agora.
    virtual void reiniciar() = 0;
};

std::unique_ptr<Esticador> criar_bungee();
std::unique_ptr<Esticador> criar_signalsmith();

// Versão da Bungee compilada (texto da própria biblioteca).
const char *versao_bungee();

}  // namespace t5
