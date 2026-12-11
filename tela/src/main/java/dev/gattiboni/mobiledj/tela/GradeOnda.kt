package dev.gattiboni.mobiledj.tela

import dev.gattiboni.mobiledj.controle.QUADROS_POR_SEGUNDO
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Contas da onda detalhada (TL-02), em quadros. Kotlin puro, sem classe do Android e sem alocação.
 *
 * Zoom fixo: [BATIDAS_NA_LARGURA] batidas na largura, metade de cada lado da agulha (centro).
 * A batida n fica em `primeiraBatida + n * quadrosPorBatida`; compasso a cada 4 batidas a partir da
 * batida 0. Marcas só dentro da faixa (0 a total de quadros). Número de compasso só para n >= 0
 * (compasso 1 = batida 0); antes da primeira batida a marca aparece, sem número.
 *
 * Origem: `Grade` da bancada (spikes/bancada/.../t3/Grade.kt), passada de segundos para quadros.
 */
object GradeOnda {

    const val BATIDAS_NA_LARGURA = 16
    const val BATIDAS_POR_COMPASSO = 4

    /** Máximo de marcas numa tela: 16 batidas + as duas pontas. */
    const val MAX_MARCAS = BATIDAS_NA_LARGURA + 2

    /** BPM do zoom quando a faixa não tem grid nem BPM do banco (como o mock: 120). */
    const val BPM_ZOOM_SEM_DADO = 120.0

    /**
     * Quadros por batida usados no zoom. Grid primeiro; sem grid, o BPM do banco; sem os dois, 120.
     * É o BPM original da faixa, não o atual: o zoom é no tempo da faixa, como no mock.
     */
    fun quadrosPorBatidaZoom(bpmGrid: Double?, bpmBanco: Double?): Double {
        val bpm = when {
            bpmGrid != null && bpmGrid > 0.0 -> bpmGrid
            bpmBanco != null && bpmBanco > 0.0 -> bpmBanco
            else -> BPM_ZOOM_SEM_DADO
        }
        return QUADROS_POR_SEGUNDO * 60.0 / bpm
    }

    /** Quadros da faixa que cabem num ponto da tela. */
    fun quadrosPorPonto(quadrosPorBatida: Double, largura: Float): Double =
        quadrosPorBatida * BATIDAS_NA_LARGURA / largura

    /** X do quadro dado, com [posicao] na agulha (centro). */
    fun xDoQuadro(quadro: Double, posicao: Double, quadrosPorPonto: Double, largura: Float): Float =
        (largura / 2.0 + (quadro - posicao) / quadrosPorPonto).toFloat()

    fun ehCompasso(n: Long): Boolean = Math.floorMod(n, BATIDAS_POR_COMPASSO.toLong()) == 0L

    /** Número do compasso que começa na batida n (1 na batida 0), ou 0 se não houver número. */
    fun numeroCompasso(n: Long): Long = if (n >= 0 && ehCompasso(n)) n / BATIDAS_POR_COMPASSO + 1 else 0

    /**
     * Preenche [xs] e [batidas] com as marcas visíveis; devolve quantas.
     * @param posicao quadro na agulha (centro).
     * @param primeiraBatida quadro da batida 0 (grid do deck).
     * @param quadrosPorBatida do grid (BPM original).
     */
    fun marcas(
        posicao: Double, primeiraBatida: Double, quadrosPorBatida: Double, totalQuadros: Double,
        largura: Float, xs: FloatArray, batidas: LongArray,
    ): Int {
        if (!(quadrosPorBatida > 0.0) || largura <= 0f) return 0
        val ppb = largura.toDouble() / BATIDAS_NA_LARGURA
        val cx = largura / 2.0
        val bPos = (posicao - primeiraBatida) / quadrosPorBatida
        val meia = BATIDAS_NA_LARGURA / 2
        val de = ceil(bPos - meia).toLong()
        val ate = floor(bPos + meia).toLong()
        var k = 0
        var n = de
        while (n <= ate && k < xs.size && k < batidas.size) {
            val q = primeiraBatida + n * quadrosPorBatida
            if (q >= 0.0 && q <= totalQuadros) {
                xs[k] = (cx + (n - bPos) * ppb).toFloat()
                batidas[k] = n
                k++
            }
            n++
        }
        return k
    }

    /**
     * Colunas da análise que caem no ponto [x]: de [primeiraColuna] (inclusiva) até o valor devolvido
     * (exclusivo). Pelo menos uma coluna por ponto. Fora da faixa, devolve o mesmo início (vazio).
     * O resultado é empacotado num Long (início nos 32 bits altos, fim nos baixos), para não alocar.
     */
    fun colunasDoPonto(
        x: Int, posicao: Double, quadrosPorPonto: Double, largura: Float,
        colunasPorQuadro: Double, totalColunas: Int,
    ): Long {
        val q0 = posicao + (x - largura / 2.0) * quadrosPorPonto
        var c0 = floor(q0 * colunasPorQuadro).toLong()
        var c1 = floor((q0 + quadrosPorPonto) * colunasPorQuadro).toLong()
        if (c1 <= c0) c1 = c0 + 1
        if (c1 <= 0 || c0 >= totalColunas) return 0L
        if (c0 < 0) c0 = 0
        if (c1 > totalColunas) c1 = totalColunas.toLong()
        return (c0 shl 32) or c1
    }

    fun inicio(empacotado: Long): Int = (empacotado ushr 32).toInt()
    fun fim(empacotado: Long): Int = (empacotado and 0xffffffffL).toInt()
}
