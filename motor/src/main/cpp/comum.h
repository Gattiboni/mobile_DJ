// Motor de áudio do mobile_DJ: constantes e ferramentas comuns (CONTRATO.md §1, §2, §4.3).
//
// Nada aqui aloca nem trava: tudo pode ser usado na linha de áudio.
#pragma once

#include <atomic>
#include <cstdint>
#include <ctime>

namespace motor {

// Quadros por segundo dentro do app (§1).
constexpr int TAXA = 44100;
// Faixa: estéreo, 16 bits, intercalado (D32).
constexpr int CANAIS_FAIXA = 2;
// Saída: 0 e 1 master, 2 e 3 fone (D05).
constexpr int CANAIS_SAIDA = 4;
// Pedaço pedido ao AAudio: 882 quadros, 20 ms (§1).
constexpr int PEDACO = 882;
// Maior fatia processada de uma vez. Se o AAudio pedir mais que isso, a função de áudio
// processa em fatias deste tamanho.
constexpr int MAX_FATIA = 2048;
constexpr int DECKS = 2;

// Faixa de andamento aceita pelo motor. O controle manda de 0,92 a 1,08 mais o empurrão do jog;
// a folga cobre o empurrão sem limitar o controle. O Kotlin satura antes de chegar aqui.
constexpr double ANDAMENTO_MIN = 0.5;
constexpr double ANDAMENTO_MAX = 1.5;

inline int64_t agora_ns() {
    timespec ts{};
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return static_cast<int64_t>(ts.tv_sec) * 1000000000LL + ts.tv_nsec;
}

// Sequência de leitura sem trava (seqlock): um escritor, leitores em qualquer linha.
// O escritor nunca espera; o leitor tenta de novo se pegou a escrita pela metade.
// Os campos protegidos são atômicos relaxados, então não há corrida de dados no sentido do C++.
class Sequencia {
public:
    void comecar_escrita() {
        const uint32_t s = seq_.load(std::memory_order_relaxed);
        seq_.store(s + 1, std::memory_order_relaxed);
        std::atomic_thread_fence(std::memory_order_release);
    }
    void terminar_escrita() {
        const uint32_t s = seq_.load(std::memory_order_relaxed);
        seq_.store(s + 1, std::memory_order_release);
    }
    uint32_t comecar_leitura() const { return seq_.load(std::memory_order_acquire); }
    bool leitura_valida(uint32_t inicio) const {
        std::atomic_thread_fence(std::memory_order_acquire);
        return (inicio & 1u) == 0 && seq_.load(std::memory_order_relaxed) == inicio;
    }

private:
    std::atomic<uint32_t> seq_{0};
};

}  // namespace motor
