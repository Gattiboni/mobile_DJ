package dev.gattiboni.mobiledj.tela

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GradeOndaTest {

    private val xs = FloatArray(GradeOnda.MAX_MARCAS)
    private val ns = LongArray(GradeOnda.MAX_MARCAS)

    // 120 BPM = 22.050 quadros por batida.
    private val qpb120 = 22_050.0
    private val total = 44_100.0 * 300

    @Test
    fun batidaNaAgulhaFicaNoCentro() {
        // Primeira batida em 1 s; na posição 5 s a agulha está na batida 8.
        val k = GradeOnda.marcas(5 * 44_100.0, 44_100.0, qpb120, total, 1600f, xs, ns)
        assertEquals(800f, xs[(0 until k).first { ns[it] == 8L }], 1e-3f)
        // 100 pontos por batida.
        assertEquals(900f, xs[(0 until k).first { ns[it] == 9L }], 1e-3f)
    }

    @Test
    fun dezesseisBatidasNaLarguraDezesseteMarcasComBatidaExata() {
        val qpb128 = 44_100.0 * 60 / 128
        val k = GradeOnda.marcas(qpb128 * 128, 0.0, qpb128, total, 2960f, xs, ns)
        assertEquals(17, k)
        assertEquals(0f, xs[0], 1e-2f)
        assertEquals(2960f, xs[k - 1], 1e-2f)
        assertEquals(185f, xs[1] - xs[0], 1e-2f)
    }

    @Test
    fun marcasAndamParaEsquerdaComOTempo() {
        val qpb128 = 44_100.0 * 60 / 128
        val k1 = GradeOnda.marcas(441_000.0, 0.0, qpb128, total, 2960f, xs, ns)
        val x1 = xs[(0 until k1).first { ns[it] == 22L }]
        val k2 = GradeOnda.marcas(441_000.0 + 4_410, 0.0, qpb128, total, 2960f, xs, ns)
        val x2 = xs[(0 until k2).first { ns[it] == 22L }]
        assertTrue(x2 < x1)
        // 0,1 s a 128 BPM = 0,2133 batida = 39,47 pontos.
        assertEquals(185.0 * 0.1 * 128 / 60, (x1 - x2).toDouble(), 1e-2)
    }

    @Test
    fun semMarcaAntesDoInicioNemDepoisDoFim() {
        val k = GradeOnda.marcas(0.0, 0.0, qpb120, total, 1600f, xs, ns)
        assertEquals(9, k)
        assertTrue((0 until k).all { ns[it] >= 0 })
        val kFim = GradeOnda.marcas(441_000.0, 0.0, qpb120, 441_000.0, 1600f, xs, ns)
        assertEquals(9, kFim)
    }

    @Test
    fun primeiraBatidaDepoisDoInicioDaMarcasNegativasSemNumero() {
        // Primeira batida em 2 s: na posição 1 s aparecem batidas -2 e -1 (em 1 s e 1,5 s... e 0 s).
        val k = GradeOnda.marcas(44_100.0, 88_200.0, qpb120, total, 1600f, xs, ns)
        assertTrue((0 until k).any { ns[it] < 0 })
        assertEquals(0L, GradeOnda.numeroCompasso(-4))
    }

    @Test
    fun semGridNaoHaMarcas() {
        assertEquals(0, GradeOnda.marcas(1000.0, 0.0, 0.0, total, 1600f, xs, ns))
        assertEquals(0, GradeOnda.marcas(1000.0, 0.0, qpb120, total, 0f, xs, ns))
    }

    @Test
    fun compassoENumeracao() {
        assertTrue(GradeOnda.ehCompasso(0)); assertTrue(GradeOnda.ehCompasso(4)); assertTrue(GradeOnda.ehCompasso(-4))
        assertFalse(GradeOnda.ehCompasso(1)); assertFalse(GradeOnda.ehCompasso(-3))
        assertEquals(1L, GradeOnda.numeroCompasso(0))
        assertEquals(2L, GradeOnda.numeroCompasso(4))
        assertEquals(17L, GradeOnda.numeroCompasso(64))
        assertEquals(0L, GradeOnda.numeroCompasso(5))
    }

    @Test
    fun zoomPeloGridPeloBancoOu120() {
        assertEquals(44_100.0 * 60 / 128, GradeOnda.quadrosPorBatidaZoom(128.0, 100.0), 1e-9)
        assertEquals(44_100.0 * 60 / 100, GradeOnda.quadrosPorBatidaZoom(null, 100.0), 1e-9)
        assertEquals(qpb120, GradeOnda.quadrosPorBatidaZoom(null, null), 1e-9)
        assertEquals(qpb120, GradeOnda.quadrosPorBatidaZoom(0.0, -1.0), 1e-9)
    }

    @Test
    fun xDoQuadroCentroEDistancia() {
        val qpp = GradeOnda.quadrosPorPonto(qpb120, 1600f)  // 16 batidas em 1600 pontos
        assertEquals(qpb120 / 100, qpp, 1e-9)
        assertEquals(800f, GradeOnda.xDoQuadro(10_000.0, 10_000.0, qpp, 1600f), 1e-3f)
        assertEquals(900f, GradeOnda.xDoQuadro(10_000.0 + qpb120, 10_000.0, qpp, 1600f), 1e-3f)
        assertEquals(700f, GradeOnda.xDoQuadro(10_000.0 - qpb120, 10_000.0, qpp, 1600f), 1e-3f)
    }

    @Test
    fun colunasDoPontoCobremSemBuracoESemRepetir() {
        // 735 colunas/s = 1 coluna a cada 60 quadros; 120 BPM em 1600 pontos = 220,5 quadros por ponto.
        val qpp = GradeOnda.quadrosPorPonto(qpb120, 1600f)
        val cpq = 735.0 / 44_100
        val cols = 735 * 300
        val pos = 44_100.0 * 60
        var fimAnterior = -1
        for (x in 0 until 1600) {
            val e = GradeOnda.colunasDoPonto(x, pos, qpp, 1600f, cpq, cols)
            val c0 = GradeOnda.inicio(e); val c1 = GradeOnda.fim(e)
            assertTrue(c1 > c0)
            if (fimAnterior >= 0) assertEquals(fimAnterior, c0)
            fimAnterior = c1
        }
        // No centro, a coluna da posição.
        val centro = GradeOnda.colunasDoPonto(800, pos, qpp, 1600f, cpq, cols)
        assertEquals((pos * cpq).toInt(), GradeOnda.inicio(centro))
    }

    @Test
    fun colunasDoPontoForaDaFaixaVazio() {
        val qpp = GradeOnda.quadrosPorPonto(qpb120, 1600f)
        val e = GradeOnda.colunasDoPonto(0, 0.0, qpp, 1600f, 735.0 / 44_100, 1000)
        assertEquals(GradeOnda.inicio(e), GradeOnda.fim(e))
    }
}
