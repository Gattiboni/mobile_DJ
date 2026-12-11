/*
 * Dois preenchimentos simples para a saída USB, fornecidos pelo módulo comum:
 *  - PCM: toca um PCM de 16 bits a 44.100 Hz (mono ou estéreo) no master; fone em silêncio. (T3)
 *  - Tom: seno contínuo no master e no fone, com frequência própria em cada um. (T4)
 * Quem tiver preenchimento próprio (T5) chama bancada_saida_abrir direto com a sua função.
 */
#pragma once

#include <stdint.h>

#include "saida_usb.h"

#ifdef __cplusplus
extern "C" {
#endif

/* PCM. Carregar só com a saída fechada: a memória é trocada sem sincronização com a linha de áudio. */
int bancada_pcm_carregar(const int16_t *amostras, int64_t quadros, int32_t canais);
void bancada_pcm_descarregar(void);
void bancada_pcm_tocar(int tocar);       /* 1 toca, 0 pausa (silêncio, cursor parado) */
void bancada_pcm_posicionar(int64_t quadro);
int64_t bancada_pcm_posicao(void);       /* cursor no PCM, em quadros */
void bancada_pcm_preencher(float *saida, int32_t quadros, int32_t canais, void *contexto);

/* Tom. Amplitude de 0 a 1; 0 cala aquela saída. */
void bancada_tom_configurar(float freq_master, float amp_master, float freq_fone, float amp_fone);
void bancada_tom_preencher(float *saida, int32_t quadros, int32_t canais, void *contexto);

#ifdef __cplusplus
}
#endif
