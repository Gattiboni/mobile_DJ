package dev.gattiboni.bancada.t3

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GradeTest {

    private val xs = FloatArray(Grade.MAX_MARCAS)
    private val ns = LongArray(Grade.MAX_MARCAS)

    @Test
    fun batidaNaAgulhaFicaNoCentro() {
        // 120 BPM, primeira batida em 1 s; na posição 5 s a agulha está na batida 8.
        val k = Grade.marcas(5.0, 120.0, 1.0, 300.0, 1600f, xs, ns)
        val i = (0 until k).first { ns[it] == 8L }
        assertEquals(800f, xs[i], 1e-3f)
        // 100 pontos por batida: a batida 9 fica 100 pontos à direita.
        val j = (0 until k).first { ns[it] == 9L }
        assertEquals(900f, xs[j], 1e-3f)
    }

    @Test
    fun dezesseteMarcasNaLarguraComBatidaExata() {
        val k = Grade.marcas(60.0, 128.0, 0.0, 300.0, 2960f, xs, ns)
        assertEquals(17, k)  // de -8 a +8 batidas, pontas inclusas
        assertEquals(0f, xs[0], 1e-2f)
        assertEquals(2960f, xs[k - 1], 1e-2f)
    }

    @Test
    fun marcasAndamParaEsquerdaComOTempo() {
        val k1 = Grade.marcas(10.0, 128.0, 0.0, 300.0, 2960f, xs, ns)
        val x1 = xs[(0 until k1).first { ns[it] == 22L }]
        val k2 = Grade.marcas(10.1, 128.0, 0.0, 300.0, 2960f, xs, ns)
        val x2 = xs[(0 until k2).first { ns[it] == 22L }]
        assertTrue(x2 < x1)
        // 0,1 s a 128 BPM = 0,2133 batida = 39,47 pontos (185 por batida).
        assertEquals(185.0 * 0.1 * 128 / 60, (x1 - x2).toDouble(), 1e-2)
    }

    @Test
    fun semMarcaAntesDoInicioNemDepoisDoFim() {
        val k = Grade.marcas(0.0, 120.0, 0.0, 300.0, 1600f, xs, ns)
        assertEquals(9, k)  // batidas 0 a 8; as negativas cairiam antes de 0 s
        assertTrue((0 until k).all { ns[it] >= 0 })
        val kFim = Grade.marcas(10.0, 120.0, 0.0, 10.0, 1600f, xs, ns)
        assertEquals(9, kFim)  // batidas 12 a 20; depois de 10 s não há faixa
    }

    @Test
    fun compassoANumeracao() {
        assertTrue(Grade.ehCompasso(0)); assertTrue(Grade.ehCompasso(4)); assertTrue(Grade.ehCompasso(-4))
        assertFalse(Grade.ehCompasso(1)); assertFalse(Grade.ehCompasso(-3))
        assertEquals(1L, Grade.numeroCompasso(0))
        assertEquals(2L, Grade.numeroCompasso(4))
        assertEquals(17L, Grade.numeroCompasso(64))
        assertEquals(0L, Grade.numeroCompasso(5))   // batida que não abre compasso
        assertEquals(0L, Grade.numeroCompasso(-4))  // antes da primeira batida: marca sem número
    }

    @Test
    fun primeiraBatidaDeslocaOGrid() {
        // Primeira batida em 0,25 s, 128 BPM: a batida 4 (compasso 2) fica em 0,25 + 4 * 0,46875 = 2,125 s.
        assertEquals(2.125, Grade.tempoDaBatida(4, 128.0, 0.25), 1e-9)
        assertEquals(4.0, Grade.batidaNoTempo(2.125, 128.0, 0.25), 1e-9)
        val k = Grade.marcas(2.125, 128.0, 0.25, 300.0, 2960f, xs, ns)
        val i = (0 until k).first { ns[it] == 4L }
        assertEquals(1480f, xs[i], 1e-2f)
    }

    @Test
    fun bpmInvalidoNaoDesenhaMarca() {
        assertEquals(0, Grade.marcas(5.0, 0.0, 0.0, 300.0, 1600f, xs, ns))
        assertEquals(0, Grade.marcas(5.0, Double.NaN, 0.0, 300.0, 1600f, xs, ns))
    }
}
