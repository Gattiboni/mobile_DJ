package dev.gattiboni.bancada.t3

import java.util.Locale

/**
 * Resultado de uma medição de quadros. Todos os números saem das contagens feitas durante a medição.
 *
 * Três fontes, lado a lado, para uma conferir a outra:
 *  - **Android (compositor):** cada quadro da janela que o compositor classificou
 *    (`SurfaceControl.JankData`). É a contagem dos quadros apresentados e de onde vem o prazo perdido.
 *  - **FrameMetrics:** cada quadro desenhado pelo app (duração total e prazo de cada um).
 *  - **Choreographer:** cada vsync entregue à tela do teste; dá a taxa de vsync medida.
 */
class ResultadoQuadros(
    val duracaoMedicaoS: Double,
    /** Taxa informada pelo Display no início da medição. */
    val taxaTelaHz: Double,
    /** Taxa de vsync medida pelos carimbos do Choreographer; 0 sem dados. */
    val vsyncMedidoHz: Double,
    val chamadasChoreographer: Int,
    /** Quadros da janela classificados pelo compositor dentro da medição; -1 se não houve nenhum dado. */
    val apresentados: Int,
    /** Desses, quantos o compositor marcou com prazo perdido (qualquer causa). */
    val prazosPerdidos: Int,
    val perdidosApp: Int,
    val perdidosCompositor: Int,
    val perdidosOutros: Int,
    /** Relatos do FrameMetrics guardados (quadros desenhados pelo app). */
    val relatosMetricas: Int,
    /** Identificadores de vsync distintos entre esses relatos. */
    val vsyncsDistintos: Int,
    /** Relatos que não couberam no vetor (não entram nas contas; > 0 indica vetor pequeno). */
    val excedentes: Int,
    val mediaMs: Double,
    val p95Ms: Double,
    val p99Ms: Double,
    val maximoMs: Double,
    /** Quadros do FrameMetrics com duração total acima do prazo dado pelo próprio Android (FrameMetrics.DEADLINE). */
    val estouradosPrazo: Int,
) {
    val apresentadosPorSegundo: Double get() = if (duracaoMedicaoS <= 0 || apresentados < 0) 0.0 else apresentados / duracaoMedicaoS
    val relatosPorSegundo: Double get() = if (duracaoMedicaoS <= 0) 0.0 else relatosMetricas / duracaoMedicaoS
    val pctPerdidos: Double get() = if (apresentados <= 0) 0.0 else prazosPerdidos * 100.0 / apresentados
    val pctPrazo: Double get() = if (relatosMetricas == 0) 0.0 else estouradosPrazo * 100.0 / relatosMetricas

    fun texto(): String {
        val android = if (apresentados < 0) "apresentados (Android): sem dados do compositor"
        else String.format(
            Locale.ROOT,
            "apresentados (Android): %d em %.1f s (%.1f q/s) | prazo perdido (Android): %d (%.2f%%; app %d, compositor %d, outros %d)",
            apresentados, duracaoMedicaoS, apresentadosPorSegundo, prazosPerdidos, pctPerdidos,
            perdidosApp, perdidosCompositor, perdidosOutros,
        )
        return String.format(
            Locale.ROOT,
            "tela %.1f Hz, vsync medido %.1f Hz (%d vsyncs) | %s | desenhados (FrameMetrics): %d (%.1f q/s), " +
                "vsyncs distintos %d, excedentes %d | duracao total: medio %.2f ms, p95 %.2f ms, p99 %.2f ms, max %.2f ms | " +
                "total acima do prazo (FrameMetrics) %.2f%% (%d)",
            taxaTelaHz, vsyncMedidoHz, chamadasChoreographer, android, relatosMetricas, relatosPorSegundo,
            vsyncsDistintos, excedentes, mediaMs, p95Ms, p99Ms, maximoMs, pctPrazo, estouradosPrazo,
        )
    }
}

object EstatisticaQuadros {

    /** Bits do tipo de perda, iguais aos de `SurfaceControl.JankData` (a tela converte um no outro). */
    const val PERDA_COMPOSITOR = 1
    const val PERDA_APP = 2
    const val PERDA_OUTRO = 4

    /**
     * @param totalNs durações totais (FrameMetrics.TOTAL_DURATION), primeiras [n] posições.
     * @param prazoNs prazos (FrameMetrics.DEADLINE), mesmas posições; 0 = sem prazo, o quadro não conta como estouro.
     * @param vsyncIds FrameMetrics.FRAME_TIMELINE_VSYNC_ID, mesmas posições; <= 0 = desconhecido.
     * @param excedentes relatos que não couberam nos vetores.
     * @param jankIds, jankTipos dados do compositor, primeiras [m] posições (tipo com os bits PERDA_*).
     *   Só contam os que caem entre o menor e o maior vsync da medição (os dados chegam em lotes e atrasados);
     *   sem vsyncs conhecidos, contam todos.
     * @param chamadas vsyncs vistos pelo Choreographer; [primeiroVsyncNs] e [ultimoVsyncNs] são o primeiro e o último.
     */
    fun calcular(
        totalNs: LongArray, prazoNs: LongArray, vsyncIds: LongArray, n: Int, excedentes: Int,
        jankIds: LongArray, jankTipos: IntArray, m: Int,
        chamadas: Int, primeiroVsyncNs: Long, ultimoVsyncNs: Long,
        taxaTelaHz: Double, duracaoS: Double,
    ): ResultadoQuadros {
        val vsyncHz = taxaVsync(chamadas, primeiroVsyncNs, ultimoVsyncNs)

        var soma = 0.0
        var estPrazo = 0
        for (i in 0 until n) {
            val t = totalNs[i]
            soma += t
            if (prazoNs[i] > 0 && t > prazoNs[i]) estPrazo++
        }
        val ord = totalNs.copyOf(n.coerceAtLeast(0))
        ord.sort()

        var idMin = Long.MAX_VALUE
        var idMax = Long.MIN_VALUE
        for (i in 0 until n) {
            val id = vsyncIds[i]
            if (id > 0) { if (id < idMin) idMin = id; if (id > idMax) idMax = id }
        }
        val janelaConhecida = idMin <= idMax
        var apresentados = 0
        var perdidos = 0
        var pApp = 0
        var pComp = 0
        var pOutros = 0
        for (i in 0 until m) {
            if (janelaConhecida && (jankIds[i] < idMin || jankIds[i] > idMax)) continue
            apresentados++
            val tipo = jankTipos[i]
            if (tipo != 0) perdidos++
            if (tipo and PERDA_APP != 0) pApp++
            if (tipo and PERDA_COMPOSITOR != 0) pComp++
            if (tipo and PERDA_OUTRO != 0) pOutros++
        }

        return ResultadoQuadros(
            duracaoMedicaoS = duracaoS,
            taxaTelaHz = taxaTelaHz,
            vsyncMedidoHz = vsyncHz,
            chamadasChoreographer = chamadas,
            apresentados = if (m == 0) -1 else apresentados,
            prazosPerdidos = perdidos,
            perdidosApp = pApp,
            perdidosCompositor = pComp,
            perdidosOutros = pOutros,
            relatosMetricas = n,
            vsyncsDistintos = distintos(vsyncIds, n),
            excedentes = excedentes,
            mediaMs = if (n > 0) soma / n / 1e6 else 0.0,
            p95Ms = percentil(ord, n, 0.95) / 1e6,
            p99Ms = percentil(ord, n, 0.99) / 1e6,
            maximoMs = if (n > 0) ord[n - 1] / 1e6 else 0.0,
            estouradosPrazo = estPrazo,
        )
    }

    /** Taxa de vsync pelos carimbos: (chamadas - 1) intervalos entre o primeiro e o último. */
    internal fun taxaVsync(chamadas: Int, primeiroNs: Long, ultimoNs: Long): Double {
        if (chamadas < 2 || ultimoNs <= primeiroNs) return 0.0
        return (chamadas - 1) / ((ultimoNs - primeiroNs) / 1e9)
    }

    /** Quantos valores positivos distintos há nas primeiras [n] posições. */
    internal fun distintos(ids: LongArray, n: Int): Int {
        if (n <= 0) return 0
        val ord = ids.copyOf(n)
        ord.sort()
        var k = 0
        var anterior = Long.MIN_VALUE
        for (v in ord) {
            if (v <= 0 || v == anterior) continue
            k++
            anterior = v
        }
        return k
    }

    /** Percentil pelo método do posto mais próximo, sobre um vetor já ordenado. */
    internal fun percentil(ordenado: LongArray, n: Int, p: Double): Double {
        if (n <= 0) return 0.0
        val posto = Math.ceil(p * n).toInt().coerceIn(1, n)
        return ordenado[posto - 1].toDouble()
    }

    /**
     * Capacidade dos vetores para uma medição de [duracaoS] segundos: o dobro da maior taxa que a tela
     * declara, com folga fixa. Calculada no início da medição (nada é alocado por quadro).
     */
    fun capacidade(maiorTaxaHz: Double, duracaoS: Int): Int {
        val taxa = if (maiorTaxaHz > 0) maiorTaxaHz else 60.0
        return (taxa * 2 * duracaoS).toInt() + 1000
    }
}
