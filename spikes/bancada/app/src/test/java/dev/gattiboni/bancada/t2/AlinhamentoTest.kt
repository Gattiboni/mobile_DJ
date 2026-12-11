package dev.gattiboni.bancada.t2

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class AlinhamentoTest {

    @Test
    fun batidasDeUmMarcador() {
        val g = Grid(listOf(Marcador(0.5f, bpm = 120f)))
        val b = Alinhamento.batidas(g, 3.0)
        assertArrayEquals(doubleArrayOf(0.5, 1.0, 1.5, 2.0, 2.5, 3.0), b, 1e-6)
    }

    @Test
    fun batidasDeVariosMarcadores() {
        // 4 batidas de 1,0 a 3,0 (passo 0,5); depois 60 BPM a partir de 3,0.
        val g = Grid(listOf(Marcador(1.0f, batidasAteProximo = 4), Marcador(3.0f, bpm = 60f)))
        val b = Alinhamento.batidas(g, 5.5)
        assertArrayEquals(doubleArrayOf(1.0, 1.5, 2.0, 2.5, 3.0, 4.0, 5.0), b, 1e-6)
    }

    /** Sinal sintético: bumbo (senoide grave com ataque curto e decaimento) + chimbal (ruído agudo). */
    private fun sinal(taxa: Int, bpm: Double, inicio: Double, deslocS: Double, durS: Double, canais: Int): ShortArray {
        val n = (durS * taxa).toInt()
        val x = DoubleArray(n)
        val passo = 60.0 / bpm
        var t0 = inicio + deslocS
        val rnd = Random(3)
        while (t0 < durS) {
            val i0 = (t0 * taxa).toInt()
            for (k in 0 until (0.25 * taxa).toInt()) {
                val i = i0 + k
                if (i >= n) break
                val t = k.toDouble() / taxa
                val ataque = minOf(1.0, t / 0.002)
                x[i] += 0.6 * ataque * exp(-t / 0.08) * sin(2 * PI * 55.0 * t)
            }
            // chimbal no contratempo
            val ih = ((t0 + passo / 2) * taxa).toInt()
            for (k in 0 until (0.03 * taxa).toInt()) {
                val i = ih + k
                if (i >= n) break
                x[i] += 0.2 * (rnd.nextDouble() * 2 - 1) * exp(-k.toDouble() / taxa / 0.01)
            }
            t0 += passo
        }
        val pcm = ShortArray(n * canais)
        for (i in 0 until n) for (c in 0 until canais) pcm[i * canais + c] = (x[i] * 30000).toInt().coerceIn(-32768, 32767).toShort()
        return pcm
    }

    @Test
    fun medeDeslocamentoConhecido() {
        val taxa = 44100
        val g = Grid(listOf(Marcador(0.3f, bpm = 125f)))
        val zero = Alinhamento.medir(sinal(taxa, 125.0, 0.3, 0.0, 20.0, 2), 2, taxa, g)
        val mais = Alinhamento.medir(sinal(taxa, 125.0, 0.3, 0.020, 20.0, 2), 2, taxa, g)
        val menos = Alinhamento.medir(sinal(taxa, 125.0, 0.3, -0.025, 20.0, 2), 2, taxa, g)
        assertNotNull(zero.diferencaMs)
        // O ponto de subida mais forte fica poucos ms depois do começo do bumbo (ataque de 2 ms).
        assertTrue("zero=${zero.diferencaMs}", zero.diferencaMs!! in -1.0..6.0)
        assertEquals(20.0, mais.diferencaMs!! - zero.diferencaMs, 0.6)
        assertEquals(-25.0, menos.diferencaMs!! - zero.diferencaMs, 0.6)
        assertTrue(zero.iqrMs!! < 1.0)
        assertTrue(zero.batidasMedidas > 30)
        assertEquals(0, zero.naBorda)
    }

    @Test
    fun medeA48kHzMono() {
        val taxa = 48000
        val g = Grid(listOf(Marcador(1.0f, bpm = 100f)))
        val a = Alinhamento.medir(sinal(taxa, 100.0, 1.0, 0.0, 15.0, 1), 1, taxa, g)
        val b = Alinhamento.medir(sinal(taxa, 100.0, 1.0, 0.012, 15.0, 1), 1, taxa, g)
        assertEquals(12.0, b.diferencaMs!! - a.diferencaMs!!, 0.6)
    }

    @Test
    fun silencioNaoQuebra() {
        val m = Alinhamento.medir(ShortArray(44100 * 4), 2, 44100, Grid(listOf(Marcador(0.2f, bpm = 120f))))
        assertEquals(null, m.diferencaMs)
        assertEquals(0, m.batidasMedidas)
    }

    @Test
    fun estatistica() {
        assertEquals(2.0, Alinhamento.mediana(listOf(3.0, 1.0, 2.0)), 0.0)
        assertEquals(2.5, Alinhamento.mediana(listOf(4.0, 1.0, 2.0, 3.0)), 0.0)
        assertEquals(1.0, Alinhamento.desvioPadrao(listOf(1.0, 2.0, 3.0)), 1e-9)
    }

    @Test
    fun loteDeterministicoEEspalhado() {
        val lista = (0 until 100).toList()
        val a = Alinhamento.escolherLote(lista, 10) { true }
        assertEquals((0 until 10).map { it * 10 }, a)
        // itens que não servem são trocados pelo próximo que serve
        val b = Alinhamento.escolherLote(lista, 10) { it % 10 != 0 }
        assertEquals((0 until 10).map { it * 10 + 1 }, b)
        assertEquals(b, Alinhamento.escolherLote(lista, 10) { it % 10 != 0 })
        // lista menor que o lote
        assertEquals(listOf(0, 1, 2), Alinhamento.escolherLote(listOf(5, 6, 7), 10) { true })
    }
}
