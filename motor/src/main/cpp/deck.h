// Um deck: faixa em memória, posição, play e pausa, ir para, andamento com ou sem key lock, loop.
// Caminho do som até "andamento" (CONTRATO.md §4.3); o resto (trim em diante) é do mixer.
//
// Linhas e posse do estado:
//  - Pedidos (tocar, ir para, andamento, key lock, loop): escritos só pela linha de controle,
//    lidos pela de áudio a cada fatia, por atômicos e por gerações. Valem a partir do pedaço seguinte.
//  - Estado de reprodução (faixa, posição, loop em uso, esticador): só a linha de áudio mexe, ou
//    a de controle com o deck segurado (aperto de mão de Dekker, o do motor do T5 da bancada).
//  - Publicações (posição com instante, fim de faixa): escritas pelo áudio, lidas em qualquer linha
//    sem trava (sequência de leitura).
#pragma once

#include <atomic>
#include <cstdint>
#include <memory>
#include <vector>

#include "ajustes.h"
#include "comum.h"
#include "esticador.h"

namespace motor {

// Leitura da posição, como chega ao Kotlin.
struct Posicao {
    double quadro = 0;
    int64_t instante_ns = 0;
    double andamento = 1.0;
    bool tocando = false;
};

class Deck {
public:
    // Fora da linha de áudio: cria e aquece o esticador, dimensiona o rascunho.
    bool preparar(const Ajustes &ajustes);

    // ---- Linha de controle.

    // Instala a faixa parada no quadro 0, loop desligado. Devolve o áudio anterior, que quem chama
    // libera: ao voltar daqui, a linha de áudio já largou dele.
    const int16_t *instalar(const int16_t *pcm, int64_t quadros);
    // Tira a faixa. Devolve o áudio, para liberar (mesma garantia de instalar).
    const int16_t *tirar() { return instalar(nullptr, 0); }

    void tocar(bool tocando);
    // Com a saída já fechada (a linha de áudio parada): pausa no que soava, sem rampa e sem deixar
    // pedido pendente para quando a saída reabrir.
    void parar_sem_saida();
    void ir_para(int64_t quadro);
    void andamento(double fator);
    void key_lock(bool ligado);
    // inicio e fim em quadros, fim exclusivo. Já validados pelo Kotlin (0 <= inicio < fim).
    void loop(bool ligado, int64_t inicio, int64_t fim);

    // ---- Qualquer linha, sem trava.
    void ler_posicao(Posicao &p) const;
    bool fim_de_faixa() const;

    // ---- Linha de áudio. Escreve n quadros (n <= MAX_FATIA) do deck em esq e dir.
    // instante_ns: o instante a publicar com a posição do fim desta fatia.
    void fatia(float *esq, float *dir, int n, int64_t instante_ns);

private:
    // Aperto de mão (Dekker, seq_cst). A linha de áudio só usa o estado de reprodução entre
    // ocupado=true e ocupado=false, e só se liberado.
    void segurar();
    void soltar();

    // Linha de áudio (ou controle com o deck segurado).
    void processar(float *esq, float *dir, int n);
    void render(float *esq, float *dir, int n, double a0, double a1);
    void render_esticador(float *esq, float *dir, int n, double a);
    void render_leitura(float *esq, float *dir, int n, double a0, double a1);
    void reposicionar(double quadro, bool key_lock, double a);
    void parar_no_audivel();
    double audivel() const;
    void armar_loop();
    void esquecer_voltas();
    void alimentar(int n);
    inline void avancar();
    inline void ler(int64_t i, float &l, float &r) const;
    inline void amostra(int64_t i, float &l, float &r) const;
    void publicar(double quadro, int64_t instante_ns);
    void zerar_estado();

    // ---- Pedidos (linha de controle escreve).
    std::atomic<uint32_t> pedido_tocar_{0};    // geração << 1 | tocando
    std::atomic<uint64_t> pedido_ir_{0};       // geração << 40 | quadro
    std::atomic<double> pedido_andamento_{1.0};
    std::atomic<bool> pedido_key_lock_{true};  // toda faixa começa com key lock (decisão 2 do Alan)
    Sequencia seq_loop_;
    std::atomic<bool> pedido_loop_ligado_{false};
    std::atomic<int64_t> pedido_loop_inicio_{0};
    std::atomic<int64_t> pedido_loop_fim_{0};
    // Só a linha de controle lê e escreve: geradores das gerações.
    uint32_t ger_tocar_ = 0;
    uint32_t ger_ir_ = 0;

    // ---- Aperto de mão.
    std::atomic<bool> liberado_{true};
    std::atomic<bool> ocupado_{false};

    // ---- Estado de reprodução (áudio, ou controle segurando).
    const int16_t *pcm_ = nullptr;
    int64_t quadros_ = 0;
    int64_t ip_ = 0;       // próximo quadro da faixa a ler (entrada do esticador ou da leitura)
    double frac_ = 0;      // fração de quadro acumulada
    int64_t lin_ = 0;      // quadros lidos desde o último reposicionamento, sem contar as voltas
    bool tocando_ = false;
    bool fim_ = false;
    bool caminho_kl_ = true;  // key lock em uso agora (pode diferir do pedido durante a pausa)
    double andamento_atual_ = 1.0;
    uint32_t visto_tocar_ = 0;
    uint32_t visto_ir_ = 0;  // geração do ir para já aplicada
    bool loop_ligado_ = false;
    int64_t loop_inicio_ = 0;
    int64_t loop_fim_ = 0;
    bool armado_ = false;    // loop ligado e a leitura ainda antes do fim: na emenda, volta ao início
    int64_t emenda_ = 0;     // quadros de mistura na emenda, já limitados ao loop

    // Voltas do loop ainda dentro do atraso do esticador: para saber a posição que soa.
    struct Volta {
        int64_t lin;
        int64_t tamanho;
    };
    static constexpr int VOLTAS = 32;
    Volta voltas_[VOLTAS]{};
    int n_voltas_ = 0;
    int cab_voltas_ = 0;

    std::unique_ptr<Esticador> esticador_;
    int rampa_ = 0;           // quadros
    int emenda_ajuste_ = 0;   // quadros, antes de limitar ao loop

    // Rascunho pré-alocado.
    std::vector<float> ent_esq_, ent_dir_;   // entrada do esticador
    std::vector<float> velho_esq_, velho_dir_;  // caminho antigo durante a transição

    // ---- Publicações (áudio escreve; controle também, com o deck segurado).
    Sequencia seq_pos_;
    std::atomic<double> pub_quadro_{0};
    std::atomic<int64_t> pub_instante_{0};
    std::atomic<double> pub_andamento_{1.0};
    std::atomic<bool> pub_tocando_{false};
    std::atomic<int64_t> pub_quadros_{0};
    std::atomic<uint32_t> pub_visto_ir_{0};
    std::atomic<bool> pub_fim_{false};
    std::atomic<uint32_t> pub_fim_ger_{0};
};

}  // namespace motor
