package dev.gattiboni.bancada.t3

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class RelogioEQuadrosTest {

    @Test
    fun posicaoEmSaltosViraMovimentoContinuo() {
        val taxa = 44100
        val r = RelogioPosicao(taxa)
        val pedaco = 882L
        val quadroNs = 11_111_111L  // tela de 90 Hz
        var anterior = r.atualizar(0, true, 0)
        var maiorPasso = 0.0
        var menorPasso = Double.MAX_VALUE
        var t = 0L
        var ultimaDiferenca = 0.0
        for (k in 1..900) {  // 10 s
            t += quadroNs
            // Cursor entregue: anda um pedaço a cada 20 ms.
            val lido = (t / 20_000_000L) * pedaco
            val est = r.atualizar(lido, true, t)
            val passo = est - anterior
            if (k > 90) { maiorPasso = maxOf(maiorPasso, passo); menorPasso = minOf(menorPasso, passo) }
            anterior = est
            ultimaDiferenca = est - t * taxa / 1e9
        }
        val ideal = quadroNs * taxa / 1e9  // 490 quadros de áudio por quadro de tela
        assertTrue("passo maximo $maiorPasso", maiorPasso < ideal * 1.2)
        assertTrue("passo minimo $menorPasso", menorPasso > ideal * 0.8)
        // Converge para perto da posição real (dentro de um pedaço).
        assertTrue("diferenca $ultimaDiferenca", abs(ultimaDiferenca) < pedaco)
    }

    @Test
    fun paradoFicaNaPosicaoLidaESaltoReancora() {
        val r = RelogioPosicao(44100)
        assertEquals(1000.0, r.atualizar(1000, false, 0), 0.0)
        assertEquals(1000.0, r.atualizar(1000, false, 1_000_000_000L), 0.0)
        r.atualizar(1000, true, 1_000_000_000L)
        // Reposicionamento para longe: reancora na hora.
        assertEquals(500_000.0, r.atualizar(500_000, true, 1_010_000_000L), 0.0)
    }

    /** Chamada com só o FrameMetrics (sem dados do compositor nem do Choreographer). */
    private fun soMetricas(tot: LongArray, prazo: LongArray, ids: LongArray, dur: Double) =
        EstatisticaQuadros.calcular(tot, prazo, ids, tot.size, 0, LongArray(0), IntArray(0), 0, 0, 0, 0, 90.0, dur)

    @Test
    fun estatisticaDoFrameMetrics() {
        // 10 quadros: 8 de 5 ms, 1 de 12 ms, 1 de 20 ms; prazo do Android de 10 ms.
        val tot = LongArray(10) { 5_000_000L }
        tot[3] = 12_000_000L
        tot[7] = 20_000_000L
        val prazo = LongArray(10) { 10_000_000L }
        val r = soMetricas(tot, prazo, LongArray(10) { it + 1L }, 0.1)
        assertEquals(10, r.relatosMetricas)
        assertEquals(7.2, r.mediaMs, 1e-9)
        assertEquals(20.0, r.p95Ms, 1e-9)
        assertEquals(20.0, r.p99Ms, 1e-9)
        assertEquals(20.0, r.maximoMs, 1e-9)
        assertEquals(2, r.estouradosPrazo)
        assertEquals(20.0, r.pctPrazo, 1e-9)
        assertEquals(100.0, r.relatosPorSegundo, 1e-9)
        assertEquals(10, r.vsyncsDistintos)
        // Sem nenhum dado do compositor, a contagem dele aparece como ausente, não como zero.
        assertEquals(-1, r.apresentados)
    }

    @Test
    fun duracaoLongaNaoEEstouroSemPrazo() {
        // Duração total maior que um período da tela não é prazo perdido: só conta contra o prazo do Android.
        val tot = LongArray(4) { 30_000_000L }
        val prazo = longArrayOf(40_000_000L, 40_000_000L, 0L, 20_000_000L)
        val r = soMetricas(tot, prazo, LongArray(4), 1.0)
        assertEquals(1, r.estouradosPrazo)
    }

    @Test
    fun compositorContaSoOsQuadrosDaMedicao() {
        // FrameMetrics viu os vsyncs 100 a 104; o compositor mandou também 98, 99 (antes) e 105 (depois).
        val ids = longArrayOf(100, 101, 102, 103, 104)
        val tot = LongArray(5) { 1_000_000L }
        val jIds = longArrayOf(98, 99, 100, 101, 102, 103, 104, 105)
        val ap = EstatisticaQuadros.PERDA_APP
        val co = EstatisticaQuadros.PERDA_COMPOSITOR
        val jTipos = intArrayOf(ap, 0, 0, ap, 0, co or ap, 0, ap)
        val r = EstatisticaQuadros.calcular(
            tot, LongArray(5), ids, 5, 0, jIds, jTipos, jIds.size,
            0, 0, 0, 90.0, 0.05,
        )
        assertEquals(5, r.apresentados)
        assertEquals(2, r.prazosPerdidos)
        assertEquals(2, r.perdidosApp)
        assertEquals(1, r.perdidosCompositor)
        assertEquals(0, r.perdidosOutros)
        assertEquals(40.0, r.pctPerdidos, 1e-9)
        assertEquals(100.0, r.apresentadosPorSegundo, 1e-9)
    }

    @Test
    fun compositorSemVsyncConhecidoContaTudo() {
        val r = EstatisticaQuadros.calcular(
            LongArray(2), LongArray(2), LongArray(2), 2, 0,
            longArrayOf(7, 8, 9), intArrayOf(0, 0, EstatisticaQuadros.PERDA_OUTRO), 3,
            0, 0, 0, 90.0, 1.0,
        )
        assertEquals(3, r.apresentados)
        assertEquals(1, r.perdidosOutros)
    }

    @Test
    fun excedentesERepetidosAparecem() {
        // Dois relatos do mesmo vsync contam como um vsync distinto; os que não couberam aparecem à parte.
        val r = EstatisticaQuadros.calcular(
            LongArray(4), LongArray(4), longArrayOf(5, 5, 6, 0), 4, 3,
            LongArray(0), IntArray(0), 0, 0, 0, 0, 90.0, 1.0,
        )
        assertEquals(2, r.vsyncsDistintos)
        assertEquals(3, r.excedentes)
    }

    @Test
    fun taxaDeVsyncPelosCarimbos() {
        // 91 vsyncs igualmente espaçados em 1 s: 90 intervalos, 90 Hz.
        assertEquals(90.0, EstatisticaQuadros.taxaVsync(91, 0L, 1_000_000_000L), 1e-9)
        assertEquals(0.0, EstatisticaQuadros.taxaVsync(1, 0L, 0L), 0.0)
    }

    @Test
    fun capacidadeCobreODobroDaMaiorTaxa() {
        val cap = EstatisticaQuadros.capacidade(90.0, 60)
        assertTrue(cap >= 90 * 60 * 2)
    }

    @Test
    fun percentilPostoMaisProximo() {
        val v = LongArray(100) { (it + 1).toLong() }
        assertEquals(95.0, EstatisticaQuadros.percentil(v, 100, 0.95), 0.0)
        assertEquals(99.0, EstatisticaQuadros.percentil(v, 100, 0.99), 0.0)
        val vazio = EstatisticaQuadros.calcular(
            LongArray(0), LongArray(0), LongArray(0), 0, 0, LongArray(0), IntArray(0), 0, 0, 0, 0, 60.0, 0.0,
        )
        assertEquals(0, vazio.relatosMetricas)
    }
}
