package dev.gattiboni.mobiledj.tela

import dev.gattiboni.mobiledj.controle.QUADROS_POR_SEGUNDO

/**
 * A posição que está soando agora, de um deck, a partir da leitura do motor (§4.4, D24, D29).
 * Kotlin puro, sem alocação. Um objeto por deck, chamado a cada quadro da tela.
 *
 * Tocando: `quadro + (agora - instante) * andamento * 44100 / 1e9 - latência * andamento * 44100 / 1e9`.
 * O motor mede a cada pedaço (20 ms); entre medições a posição corre pelo relógio, e a latência da
 * saída é descontada para a agulha bater com o que se ouve.
 *
 * Pausado: o quadro lido, sem desconto. Desligar o desconto de uma vez daria um salto de cerca de
 * 150 ms na agulha a cada play e a cada pausa; por isso há duas transições suaves:
 * - **ao dar play**, a agulha fica no ponto de partida até o som novo chegar (o cálculo daria um
 *   ponto atrás dele durante a latência);
 * - **ao pausar**, a agulha segue andando até o ponto em que parou (o que estava no caminho ainda
 *   soa durante a latência).
 * Um salto de verdade (cue, toque na visão geral, jog parado) cancela a transição e vale na hora.
 *
 * Tocando, a agulha nunca volta para trás por tremida da medição: recuo menor que [limiteSalto]
 * quadros é ignorado; recuo maior é salto e vale.
 */
class PosicaoNaTela(private val limiteSalto: Double = LIMITE_SALTO_PADRAO) {

    private var mostrada = 0.0
    private var tocavaAntes = false
    private var temAnterior = false

    /** Ponto em que o deck estava parado quando o play veio; vale até o som novo chegar a ele. */
    private var segurarAte = Double.NaN

    /** Andamento da última conta tocando, para a cauda depois da pausa. */
    private var andamentoAntes = 1.0
    private var instanteMostradaNs = 0L

    /** Logo depois da pausa, enquanto a agulha anda até o ponto de parada. */
    private var emCauda = false

    fun reiniciar() {
        temAnterior = false
        tocavaAntes = false
        segurarAte = Double.NaN
        emCauda = false
    }

    /**
     * @param quadro posição medida pelo motor, no instante [instanteNs] em que o pedaço foi entregue.
     * @param totalQuadros tamanho da faixa; o resultado fica entre 0 e ele. 0 ou menos: sem limite em cima.
     * @return posição a desenhar, em quadros.
     */
    fun calcular(
        quadro: Double, instanteNs: Long, andamento: Double, tocando: Boolean,
        latenciaNs: Long, agoraNs: Long, totalQuadros: Double,
    ): Double {
        val porNs = QUADROS_POR_SEGUNDO / 1e9
        var p: Double
        if (tocando) {
            val decorrido = if (instanteNs > 0L) (agoraNs - instanteNs).coerceAtLeast(0L) else 0L
            p = quadro + (decorrido - latenciaNs) * andamento * porNs
            if (temAnterior && !tocavaAntes) {
                // Play agora: segura no ponto de partida enquanto o som novo não chega.
                segurarAte = mostrada
            }
            if (!segurarAte.isNaN()) {
                val folga = latenciaNs * andamento * porNs + limiteSalto
                if (p < segurarAte && segurarAte - p <= folga) p = segurarAte else segurarAte = Double.NaN
            } else if (temAnterior && tocavaAntes && p < mostrada && mostrada - p <= limiteSalto) {
                p = mostrada
            }
            andamentoAntes = andamento
            emCauda = false
        } else {
            p = quadro
            segurarAte = Double.NaN
            if (temAnterior && tocavaAntes) emCauda = true
            if (emCauda && mostrada < quadro) {
                // Pausou (ou segue a cauda da pausa): anda até o ponto de parada pelo relógio.
                val cauda = mostrada + (agoraNs - instanteMostradaNs).coerceAtLeast(0L) * andamentoAntes * porNs
                val folga = latenciaNs * andamentoAntes * porNs + limiteSalto
                if (quadro - mostrada <= folga && cauda < quadro) p = cauda else emCauda = false
            } else {
                emCauda = false
            }
        }
        if (p < 0.0) p = 0.0
        if (totalQuadros > 0.0 && p > totalQuadros) p = totalQuadros
        mostrada = p
        instanteMostradaNs = agoraNs
        tocavaAntes = tocando
        temAnterior = true
        return p
    }

    companion object {
        /** 100 ms: recuo menor que isso, tocando, é tremida; maior é salto. */
        const val LIMITE_SALTO_PADRAO = QUADROS_POR_SEGUNDO * 0.1
    }
}
