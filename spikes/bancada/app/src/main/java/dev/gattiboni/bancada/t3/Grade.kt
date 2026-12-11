package dev.gattiboni.bancada.t3

import kotlin.math.ceil
import kotlin.math.floor

/**
 * Conta das marcas de batida e compasso na onda. Kotlin puro, sem alocação em [marcas].
 *
 * Zoom fixo: [BATIDAS_NA_LARGURA] batidas na largura, metade de cada lado da agulha (centro).
 * Batida n fica em `primeira + n * 60 / bpm` segundos; compasso a cada 4 batidas a partir da batida 0.
 * Marcas só dentro da faixa (0 a duração). Número de compasso só para n >= 0 (compasso 1 = batida 0);
 * antes da primeira batida a marca aparece, sem número.
 */
object Grade {

    const val BATIDAS_NA_LARGURA = 16
    const val BATIDAS_POR_COMPASSO = 4

    /** Máximo de marcas numa tela: 16 batidas + as duas pontas. */
    const val MAX_MARCAS = BATIDAS_NA_LARGURA + 2

    /** Pontos por batida na largura dada. */
    fun pontosPorBatida(largura: Float): Float = largura / BATIDAS_NA_LARGURA

    /** Batida (fracionária) no tempo dado. */
    fun batidaNoTempo(tempoS: Double, bpm: Double, primeiraS: Double): Double = (tempoS - primeiraS) * bpm / 60.0

    /** Tempo da batida n. */
    fun tempoDaBatida(n: Long, bpm: Double, primeiraS: Double): Double = primeiraS + n * 60.0 / bpm

    fun ehCompasso(n: Long): Boolean = Math.floorMod(n, BATIDAS_POR_COMPASSO.toLong()) == 0L

    /** Número do compasso que começa na batida n (1 na batida 0), ou 0 se não houver número. */
    fun numeroCompasso(n: Long): Long = if (n >= 0 && ehCompasso(n)) n / BATIDAS_POR_COMPASSO + 1 else 0

    /**
     * Preenche [xs] e [batidas] com as marcas visíveis; devolve quantas.
     * @param posicaoS posição na agulha (centro), em segundos.
     */
    fun marcas(
        posicaoS: Double, bpm: Double, primeiraS: Double, duracaoS: Double, largura: Float,
        xs: FloatArray, batidas: LongArray,
    ): Int {
        if (!(bpm > 0.0) || largura <= 0f) return 0
        val ppb = pontosPorBatida(largura).toDouble()
        val cx = largura / 2.0
        val bPos = batidaNoTempo(posicaoS, bpm, primeiraS)
        val meia = BATIDAS_NA_LARGURA / 2
        val de = ceil(bPos - meia).toLong()
        val ate = floor(bPos + meia).toLong()
        var k = 0
        var n = de
        while (n <= ate && k < xs.size && k < batidas.size) {
            val t = tempoDaBatida(n, bpm, primeiraS)
            if (t >= 0.0 && t <= duracaoS) {
                xs[k] = (cx + (n - bPos) * ppb).toFloat()
                batidas[k] = n
                k++
            }
            n++
        }
        return k
    }
}
