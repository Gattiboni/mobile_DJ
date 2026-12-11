package dev.gattiboni.bancada.t5

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Contas do andamento (puras, testadas na JVM).
 * O controle deslizante vai de -8% a +8% em passos de 0,1% (161 posições, 0 a 160; 80 = 0%).
 * Os empurrões somam ou tiram 4 pontos percentuais enquanto apertados (o que o jog fará no app).
 */
object Andamento {

    const val FAIXA_PCT = 8.0
    const val PASSO_PCT = 0.1
    const val EMPURRAO_PCT = 4.0

    /** Posições do controle deslizante, de 0 a [PASSOS]. */
    const val PASSOS = 160
    const val CENTRO = PASSOS / 2

    /** Porcentagem para a posição do controle (0..160), em passos de 0,1%. */
    fun pctDoProgresso(progresso: Int): Double =
        (progresso.coerceIn(0, PASSOS) - CENTRO) / 10.0

    /** Posição do controle para a porcentagem, arredondada ao passo e limitada a ±8%. */
    fun progressoDaPct(pct: Double): Int =
        ((pct * 10.0).roundToInt() + CENTRO).coerceIn(0, PASSOS)

    /** Porcentagem para o fator de andamento: +8% = 1,08; -8% = 0,92. */
    fun fator(pct: Double): Double = 1.0 + pct / 100.0

    /**
     * Andamento efetivo com o empurrão: [empurrao] = -1 (tira 4%), 0 ou +1 (soma 4%).
     * Soma em pontos percentuais, sem limitar à faixa do deslizante (de 0,88 a 1,12 no máximo).
     */
    fun efetivo(pct: Double, empurrao: Int): Double =
        fator(pct + empurrao.coerceIn(-1, 1) * EMPURRAO_PCT)

    /**
     * Varredura do teste de esforço: onda triangular entre -8% e +8%, em porcentagem.
     * t = 0 começa em -8%, chega a +8% na metade do período e volta. [fase] desloca em frações do período
     * (0,5 = o outro extremo ao mesmo tempo).
     */
    fun varreduraPct(tMs: Long, periodoMs: Long, fase: Double = 0.0): Double {
        require(periodoMs > 0)
        var x = (tMs.toDouble() / periodoMs + fase) % 1.0
        if (x < 0) x += 1.0
        val tri = 1.0 - 2.0 * abs(2.0 * x - 1.0)  // -1 em x=0, +1 em x=0,5, -1 em x=1
        return tri * FAIXA_PCT
    }

    /** Texto curto da porcentagem: "+1,5%", "-8,0%", "0,0%". */
    fun texto(pct: Double): String {
        val r = (pct * 10.0).roundToInt() / 10.0
        val s = String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.1f%%", abs(r))
        return when {
            r > 0 -> "+$s"
            r < 0 -> "-$s"
            else -> s
        }
    }
}
