package dev.gattiboni.bancada.t3

/**
 * Quem desenha as duas ondas. Ponto de extensão: hoje a única implementação é por Canvas
 * ([OndaCanvasView]); se o Canvas não der conta, entra outra (OpenGL) atrás desta mesma interface,
 * sem mexer na tela do teste. NÃO há implementação OpenGL nesta etapa.
 */
interface DesenhistaOnda {

    /**
     * Dados da análise. A segunda onda mostra a mesma faixa adiantada [deslocamentoSegundaS] segundos
     * (só para carregar o desenho em dobro). null limpa.
     */
    fun carregar(onda: Onda?, deslocamentoSegundaS: Double)

    /** Grid: BPM e posição da primeira batida, em segundos. BPM <= 0 desliga as marcas. */
    fun grade(bpm: Double, primeiraBatidaS: Double)

    /**
     * Posição a desenhar na agulha, em segundos, já descontada a compensação. Chamado a cada quadro
     * da tela; pede o desenho. Não pode alocar memória.
     */
    fun posicionar(posicaoS: Double)
}
