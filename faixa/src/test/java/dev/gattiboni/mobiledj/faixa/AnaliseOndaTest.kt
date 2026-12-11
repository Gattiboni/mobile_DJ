package dev.gattiboni.mobiledj.faixa

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

/** Portado da bancada (T3), mais os blocos e a visão geral. */
class AnaliseOndaTest {

    private val taxa = 44100

    private fun seno(freq: Double, amp: Double, segundos: Double, canais: Int = 1): ShortArray {
        val n = (segundos * taxa).toInt()
        val pcm = ShortArray(n * canais)
        for (i in 0 until n) {
            val v = (amp * 32767 * sin(2 * PI * freq * i / taxa)).toInt().toShort()
            for (c in 0 until canais) pcm[i * canais + c] = v
        }
        return pcm
    }

    private fun meio(v: FloatArray): Double {
        val a = v.size / 4
        val b = v.size * 3 / 4
        var s = 0.0
        for (i in a until b) s += v[i]
        return s / (b - a)
    }

    @Test
    fun senoGraveSoNaFaixaGrave() {
        val o = AnaliseOnda.analisar(seno(60.0, 0.5, 2.0), 1, taxa)
        val g = meio(o.grave); val m = meio(o.medio); val a = meio(o.agudo)
        assertEquals(0.5, g, 0.05)
        assertTrue("medio vazou: $m", m < 0.02 * g)
        assertTrue("agudo vazou: $a", a < 0.005 * g)
    }

    @Test
    fun senoAgudoSoNaFaixaAguda() {
        val o = AnaliseOnda.analisar(seno(8000.0, 0.5, 2.0), 1, taxa)
        val g = meio(o.grave); val m = meio(o.medio); val a = meio(o.agudo)
        assertEquals(0.5, a, 0.05)
        assertTrue("medio vazou: $m", m < 0.02 * a)
        assertTrue("grave vazou: $g", g < 0.005 * a)
    }

    @Test
    fun senoMedioSoNaFaixaMedia() {
        val o = AnaliseOnda.analisar(seno(700.0, 0.5, 2.0), 1, taxa)
        val g = meio(o.grave); val m = meio(o.medio); val a = meio(o.agudo)
        assertEquals(0.5, m, 0.05)
        assertTrue("grave vazou: $g", g < 0.03 * m)
        assertTrue("agudo vazou: $a", a < 0.03 * m)
    }

    @Test
    fun silencioDaZero() {
        val o = AnaliseOnda.analisar(ShortArray(taxa * 2 * 2), 2, taxa)
        assertTrue(o.grave.all { it == 0f } && o.medio.all { it == 0f } && o.agudo.all { it == 0f })
        assertTrue(o.visaoGeral.all { it == 0f })
    }

    @Test
    fun resolucaoFixa() {
        val o = AnaliseOnda.analisar(seno(60.0, 0.5, 3.0, canais = 2), 2, taxa)
        assertEquals(735, o.colunasPorSegundo)
        assertEquals(3 * 735, o.grave.size)
        assertEquals(3 * 735, o.medio.size)
        assertEquals(3 * 735, o.agudo.size)
        // 2.960 pontos para 16 batidas: até 200 BPM sem repetir coluna.
        assertTrue(o.colunasPorSegundo >= 2960.0 / (16 * 60.0 / 200.0))
    }

    @Test
    fun estereoViraMonoPelaMedia() {
        val o = AnaliseOnda.analisar(seno(60.0, 0.5, 2.0, canais = 2), 2, taxa)
        assertEquals(0.5, meio(o.grave), 0.05)
    }

    @Test
    fun blocosDaoOMesmoQueDeUmaVez() {
        // Seno grave nos primeiros 1,5 s, agudo depois, estéreo, com um total que não fecha coluna inteira.
        val a = seno(60.0, 0.6, 1.5, 2)
        val b = seno(5000.0, 0.3, 1.2345, 2)
        val pcm = a + b
        val quadros = pcm.size / 2
        val inteira = AnaliseOnda.analisar(pcm, 2, taxa)
        val an = AnalisadorOnda(quadros.toLong(), 2, taxa)
        var feitos = 0
        val tamanhos = intArrayOf(1, 59, 60, 61, 1000, 4097, 65536)
        var i = 0
        while (feitos < quadros) {
            val n = minOf(tamanhos[i++ % tamanhos.size], quadros - feitos)
            an.alimentar(pcm.copyOfRange(feitos * 2, (feitos + n) * 2), n)
            feitos += n
        }
        assertEquals(1f, an.fracao, 0f)
        val blocos = an.terminar()
        assertArrayEquals(inteira.grave, blocos.grave, 0f)
        assertArrayEquals(inteira.medio, blocos.medio, 0f)
        assertArrayEquals(inteira.agudo, blocos.agudo, 0f)
        assertArrayEquals(inteira.visaoGeral, blocos.visaoGeral, 0f)
        assertEquals(((quadros.toLong() * 735 + taxa - 1) / taxa).toInt(), blocos.grave.size)
    }

    @Test
    fun visaoGeralTemNumeroFixoDeColunas() {
        for (seg in listOf(0.5, 3.0, 10.0)) {
            val o = AnaliseOnda.analisar(seno(440.0, 0.25, seg), 1, taxa)
            assertEquals(AjustesFaixa.COLUNAS_VISAO_GERAL, o.visaoGeral.size)
            assertTrue(o.visaoGeral.all { it in 0f..1f })
            assertEquals(0.25, o.visaoGeral.max().toDouble(), 0.01)
        }
        // Metade em silêncio, metade alta: a visão geral mostra o degrau no meio.
        val pcm = ShortArray(taxa * 2) + seno(440.0, 0.8, 2.0)
        val v = AnaliseOnda.analisar(pcm, 1, taxa, colunasVisaoGeral = 100).visaoGeral
        assertEquals(100, v.size)
        assertTrue(v.take(49).all { it == 0f })
        assertTrue(v.drop(51).all { it > 0.7f })
    }

    @Test
    fun reduzir() {
        val p = floatArrayOf(0.1f, 0.9f, 0.2f, 0.3f, 0.5f, 0.4f)
        assertArrayEquals(floatArrayOf(0.9f, 0.3f, 0.5f), AnaliseOnda.reduzir(p, 3), 0f)
        assertArrayEquals(floatArrayOf(0.9f), AnaliseOnda.reduzir(p, 1), 0f)
        // Mais colunas que dados: repete.
        assertArrayEquals(floatArrayOf(0.1f, 0.1f, 0.9f, 0.9f), AnaliseOnda.reduzir(floatArrayOf(0.1f, 0.9f), 4), 0f)
        assertArrayEquals(FloatArray(5), AnaliseOnda.reduzir(FloatArray(0), 5), 0f)
    }

    @Test
    fun faixaVazia() {
        val o = AnalisadorOnda(0, 2, taxa).terminar()
        assertEquals(0, o.grave.size)
        assertEquals(AjustesFaixa.COLUNAS_VISAO_GERAL, o.visaoGeral.size)
    }

    @Test
    fun maximoJanelaCentrada() {
        val r = AnaliseOnda.maximoJanela(floatArrayOf(0f, 0f, 1f, 0f, 0f, 0f), 1)
        assertEquals(listOf(0f, 1f, 1f, 1f, 0f, 0f), r.toList())
    }
}
