package dev.gattiboni.mobiledj.faixa

/**
 * Valores [A afinar] do `:faixa` (CONTRATO.md §3.2 e D30), num lugar só. Fecham de ouvido ou na mão,
 * na etapa 5. Plano de reversão de qualquer ajuste: voltar o número aqui.
 */
object AjustesFaixa {

    /**
     * [A afinar] Correção do grid do mp3, em milissegundos, subtraída da posição do Serato.
     *
     * D30: no T3, num mp3 a 44.100 Hz, o bumbo no áudio decodificado pelo Android caiu em 0,18 s e o grid
     * do Serato dizia 0,2131 s, ou seja, o áudio do Android chega cerca de 30 ms ANTES do que o Serato
     * marca. Para o grid cair no bumbo do áudio que o deck toca, a primeira batida anda 30 ms para trás:
     * primeira batida corrigida = posição do Serato − correção. m4a não tem correção (cravou no T3).
     * Medido no olho, com passo de 10 ms; o Mixxx documenta 26 ms (um quadro de mp3, 1.152 amostras).
     */
    const val CORRECAO_GRID_MP3_MS: Double = 30.0

    /** [A afinar] Número de colunas da visão geral (TL-03), para a faixa inteira, qualquer que seja a duração. */
    const val COLUNAS_VISAO_GERAL: Int = 1024
}
