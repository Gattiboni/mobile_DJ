package dev.gattiboni.bancada.t3

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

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

    /** Média de uma banda no trecho do meio (fora do transiente dos filtros). */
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
        val o = AnaliseOnda.analisar(ShortArray(taxa * 2), 2, taxa)
        assertTrue(o.grave.all { it == 0f })
        assertTrue(o.medio.all { it == 0f })
        assertTrue(o.agudo.all { it == 0f })
        assertEquals(0f, o.picoGrave)
    }

    @Test
    fun resolucaoFixaECoberturaDaTela() {
        val o = AnaliseOnda.analisar(seno(60.0, 0.5, 3.0, canais = 2), 2, taxa)
        assertEquals(AnaliseOnda.COLUNAS_POR_SEGUNDO, o.colunasPorSegundo)
        assertEquals(3 * AnaliseOnda.COLUNAS_POR_SEGUNDO, o.colunas)
        assertEquals(3.0, o.duracaoS, 1e-9)
        // 2.960 pontos para 16 batidas: até 200 BPM sem repetir coluna.
        val colunasPedidas = 2960.0 / (Grade.BATIDAS_NA_LARGURA * 60.0 / 200.0)
        assertTrue(o.colunasPorSegundo >= colunasPedidas)
    }

    @Test
    fun estereoViraMonoPelaMedia() {
        val o = AnaliseOnda.analisar(seno(60.0, 0.5, 2.0, canais = 2), 2, taxa)
        assertEquals(0.5, meio(o.grave), 0.05)
    }

    @Test
    fun bumboDoSinteticoCaiNaBatida() {
        val pcm = SinalSintetico.gerar(taxa, 128.0, 2)
        val o = AnaliseOnda.analisar(pcm, 1, taxa)
        val spb = 60.0 / 128.0
        // Grave alto logo depois da batida 2 e baixo pouco antes dela (meia batida depois do chimbal).
        val cBatida = (2 * spb * o.colunasPorSegundo).toInt()
        val depois = o.grave[cBatida + 20]
        val antes = o.grave[cBatida - 40]
        assertTrue("depois $depois antes $antes", depois > 5 * antes)
        // Chimbal no contratempo aparece no agudo.
        val cChimbal = (2.5 * spb * o.colunasPorSegundo).toInt()
        assertTrue(o.agudo[cChimbal + 2] > 5 * o.agudo[cChimbal - 40])
    }

    @Test
    fun maximoJanelaCentrada() {
        val v = floatArrayOf(0f, 0f, 1f, 0f, 0f, 0f)
        val r = AnaliseOnda.maximoJanela(v, 1)
        assertEquals(listOf(0f, 1f, 1f, 1f, 0f, 0f), r.toList())
    }
}
