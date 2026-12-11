/*
 * Saída USB nativa da bancada (módulo comum).
 *
 * Abre por AAudio uma trilha de 4 canais, 44.100 Hz, float, na SB3, no padrão de
 * spikes/sb3-latencia/jni/t1.c. Canais 0 e 1 = master, 2 e 3 = fone (D05).
 * Uma trilha por vez no processo: abrir de novo fecha a anterior.
 *
 * Ponto de extensão: a função de preenchimento é o único acoplamento. Quem usa
 * entrega a função e um ponteiro de contexto; ela é chamada na linha de áudio a
 * cada pedaço e precisa escrever quadros * canais floats intercalados.
 * Dentro dela: sem alocação, sem trava, sem log.
 */
#pragma once

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

#define BANCADA_TAXA 44100
#define BANCADA_CANAIS 4
/* Pedaço pedido ao AAudio: 882 quadros = 20 ms a 44.100 Hz. */
#define BANCADA_PEDACO 882

typedef void (*bancada_preencher_fn)(float *saida, int32_t quadros, int32_t canais, void *contexto);

/*
 * Abre e inicia a trilha no dispositivo dado (id do AudioDeviceInfo da SB3).
 * Devolve 0 se abriu; diferente de 0 se falhou. Em msg sai um texto de diagnóstico
 * (o que o AAudio concedeu, ou o erro), sempre terminado em nulo.
 */
int bancada_saida_abrir(int32_t dispositivo, bancada_preencher_fn preencher, void *contexto,
                        char *msg, size_t msg_tam);

/* Para e fecha a trilha. Ao voltar, a função de preenchimento não será mais chamada. */
void bancada_saida_fechar(void);

int bancada_saida_aberta(void);

/* Falhas de áudio (xrun) contadas pelo AAudio desde a abertura. -1 se fechada. */
int32_t bancada_saida_falhas(void);

/* Quadros por chamada de preenchimento (o pedaço). -1 se fechada. */
int32_t bancada_saida_pedaco(void);

/* Quadros já entregues ao AAudio pela função de preenchimento desde a abertura. */
int64_t bancada_saida_quadros_entregues(void);

/*
 * Último par (quadro tocado, instante em CLOCK_MONOTONIC ns) informado pelo AAudio.
 * Devolve 0 se havia carimbo; diferente de 0 se não havia ainda.
 */
int bancada_saida_carimbo(int64_t *quadro, int64_t *tempo_ns);

/* Latência estimada pelo próprio AAudio (escritos - tocados, pelo carimbo), em ms. -1 sem dado. */
double bancada_saida_latencia_ms(void);

/* Último erro informado pelo AAudio na trilha aberta (0 = nenhum; ex.: SB3 desligada). */
int32_t bancada_saida_erro(void);

#ifdef __cplusplus
}
#endif
