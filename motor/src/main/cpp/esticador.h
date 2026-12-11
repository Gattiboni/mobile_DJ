// Esticador: muda o andamento sem mudar o tom (key lock, D26).
//
// [Extensão] outra biblioteca atrás desta mesma interface (CONTRATO.md §4.3). Hoje só existe a
// Signalsmith Stretch (esticador_signalsmith.cpp). Trocar de biblioteca é trocar a fábrica.
#pragma once

#include <memory>

namespace motor {

class Esticador {
public:
    virtual ~Esticador() = default;

    virtual const char *nome() const = 0;

    // Fora da linha de áudio (aloca e aquece). canais = 2. max_saida: maior pedaço de saída que
    // processar() vai receber. andamento_max: maior razão entrada/saída. false se não preparou.
    virtual bool preparar(int taxa, int canais, int max_saida, double andamento_max) = 0;

    // Maior número de quadros de entrada que processar() ou posicionar() vão pedir de uma vez,
    // dentro dos limites dados a preparar(). Para quem dimensiona o rascunho.
    virtual int max_entrada() const = 0;

    // Linha de áudio: sem alocação (depois do aquecimento), sem trava, sem log.
    // Consome quadros_entrada e escreve exatamente quadros_saida. Planar. A razão é o andamento.
    virtual void processar(const float *const *entrada, int quadros_entrada,
                           float *const *saida, int quadros_saida) = 0;

    // Quantos quadros de entrada separam o último quadro entregue a processar() do quadro que sai
    // agora, no andamento dado. É o que o motor desconta para saber a posição que soa.
    virtual double atraso_entrada(double andamento) const = 0;

    // Quantos quadros de entrada posicionar() precisa, a partir do ponto, no andamento dado.
    virtual int quadros_para_posicionar(double andamento) const = 0;

    // Linha de áudio: prepara a biblioteca com o áudio que vem a seguir, para que a próxima saída
    // de processar() já comece em entrada[c][0], sem o atraso próprio (§4.3, play e pulo).
    // quadros = quadros_para_posicionar(andamento). Esquece o que havia antes (corte seco: quem chama
    // faz a transição).
    virtual void posicionar(const float *const *entrada, int quadros) = 0;

    // Fora da linha de áudio ou com o deck segurado: esquece o passado.
    virtual void reiniciar() = 0;
};

std::unique_ptr<Esticador> criar_signalsmith();

}  // namespace motor
