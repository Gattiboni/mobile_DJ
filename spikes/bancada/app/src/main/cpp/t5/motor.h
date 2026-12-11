// T5 · motor de teste: dois decks, cada um com andamento próprio e tom preservado.
//
// Deck A sai no master (canais 0 e 1), deck B no fone (canais 2 e 3). Com "somar" ligado, o master
// leva A + B (o fone continua com B). Cada deck tem a faixa em memória (PCM 16 bits, 44.100 Hz,
// 1 ou 2 canais), posição, andamento e modo: desligado (toca direto, velocidade normal, sem
// biblioteca), Bungee ou Signalsmith. Com o modo ligado a biblioteca processa sempre, inclusive em
// andamento 1,00: o teste mede o pior caso.
//
// Medição dentro da função de áudio (preencher): tempo por pedaço (soma, máximo, histograma),
// tempo por deck e latência declarada pela biblioteca, tudo em variáveis atômicas.
#pragma once

#include <array>
#include <atomic>
#include <cstdint>
#include <memory>
#include <mutex>

#include "esticador.h"

namespace t5 {

enum Modo : int { MODO_DESLIGADO = 0, MODO_BUNGEE = 1, MODO_SIGNALSMITH = 2, MODOS = 3 };

constexpr int TAXA = 44100;
constexpr int CANAIS_FAIXA = 2;
// Maior fatia processada de uma vez. O pedaço pedido é 882 quadros; se o AAudio mandar mais,
// a função de áudio processa em fatias deste tamanho.
constexpr int MAX_FATIA = 2048;
constexpr double ANDAMENTO_MIN = 0.5;
constexpr double ANDAMENTO_MAX = 1.5;
constexpr int MAX_ENTRADA = static_cast<int>(MAX_FATIA * ANDAMENTO_MAX) + 4;

// Histograma do tempo por pedaço: caixas de 10 µs até 50 ms; a última junta tudo acima.
constexpr int HIST_CAIXAS = 5001;
constexpr int64_t HIST_LARGURA_NS = 10000;

struct Deck {
    // --- Só a linha de controle mexe, com o deck segurado (ver segurar/soltar).
    std::array<std::unique_ptr<Esticador>, MODOS> esticadores{};
    const int16_t *pcm = nullptr;  // dono: Deck (liberado em descarregar)
    int64_t quadros = 0;
    int canais = 0;
    int modo = MODO_DESLIGADO;
    Esticador *ativo = nullptr;  // esticadores[modo], ou nullptr no desligado
    int64_t pos = 0;             // próximo quadro de entrada a ler
    double fase = 0.0;           // fração de quadro de entrada acumulada

    // --- Aperto de mão entre a linha de controle e a de áudio (Dekker, seq_cst).
    // A de áudio só toca no estado acima entre ocupado=true e ocupado=false, e só se liberado.
    std::atomic<bool> liberado{false};
    std::atomic<bool> ocupado{false};

    // --- Mudam a qualquer momento, sem segurar.
    std::atomic<bool> tocando{false};
    std::atomic<double> andamento{1.0};

    // --- Saída da medição (escritas pela linha de áudio).
    std::atomic<int64_t> posicao{0};
    std::atomic<double> latencia{-1.0};  // quadros, declarada pela biblioteca em uso; -1 no desligado
    std::atomic<int64_t> soma_ns{0};     // tempo gasto neste deck, acumulado

    // --- Rascunho da linha de áudio, pré-alocado.
    float entrada[CANAIS_FAIXA][MAX_ENTRADA]{};
    float saida[CANAIS_FAIXA][MAX_FATIA]{};

    void segurar();
    void soltar();
};

struct Medicao {
    std::atomic<int64_t> chamadas{0};
    std::atomic<int64_t> soma_ns{0};
    std::atomic<int64_t> soma_quadros{0};
    std::atomic<int64_t> ultimo_quadros{0};
    std::atomic<int64_t> max_ns{0};  // zerado pela linha de controle (zerar_maximo)
    std::array<std::atomic<uint32_t>, HIST_CAIXAS> hist{};
};

class Motor {
public:
    // Fora da linha de áudio: cria e prepara as bibliotecas dos dois decks.
    bool iniciar(char *msg, size_t msg_tam);

    // Função de preenchimento para a saída comum (bancada_preencher_fn).
    static void preencher(float *saida, int32_t quadros, int32_t canais, void *contexto);

    // Linha de controle.
    // Instala a faixa no deck; o motor vira dono de pcm (alocado com new[]). Devolve os bytes ou < 0.
    int64_t instalar(int deck, int16_t *pcm, int64_t quadros, int canais);
    void descarregar_tudo();
    void tocar(int deck, bool tocar);
    void inicio(int deck);
    bool modo(int deck, int modo);
    void andamento(int deck, double andamento);
    void somar(bool somar) { somar_.store(somar); }
    int64_t memoria_bytes();

    Deck &deck(int i) { return decks_[i]; }
    Medicao &medicao() { return medicao_; }

private:
    void processar_fatia(Deck &d, int n);

    std::mutex controle_;  // só entre chamadas da linha de controle
    std::array<Deck, 2> decks_{};
    std::atomic<bool> somar_{false};
    Medicao medicao_{};
    bool iniciado_ = false;
};

Motor &motor();

}  // namespace t5
