package dev.gattiboni.mobiledj.tela

import android.view.View
import dev.gattiboni.mobiledj.controle.EstadoDeck

/**
 * Quem desenha a onda detalhada de um deck (TL-02).
 *
 * [Extensão] Hoje a única implementação é por Canvas ([OndaCanvasView], D29). Se o Canvas não der
 * conta, entra outra (OpenGL) atrás desta mesma interface, sem mexer no resto da tela.
 * NÃO há implementação OpenGL.
 */
interface DesenhistaOnda {

    /** A view que vai no layout. */
    val vista: View

    /** Estado do deck: faixa (onda e grid), ponto de cue, loop. Chamado a cada retrato novo. */
    fun mostrar(estado: EstadoDeck)

    /**
     * Posição na agulha, em quadros, já descontada a latência da saída. Chamado a cada quadro da
     * tela; pede o desenho. Não pode alocar memória.
     */
    fun posicionar(quadro: Double)

    /** Escala da tela (1% da largura, em pontos). */
    fun ajustarEscala(cqw: Float)
}
