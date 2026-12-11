package dev.gattiboni.mobiledj.motor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ConversoesTest {
    private fun db(g: Float) = Conversoes.ganhoParaDb(g.toDouble())

    // ---------------------------------------------------------------- TRIM

    @Test
    fun trimNoMeioNaoMudaOGanho() {
        assertEquals(1f, Conversoes.trimGanho(0.5f), 1e-6f)
    }

    @Test
    fun trimNoMaximoDa12dB() {
        assertEquals(12.0, db(Conversoes.trimGanho(1f)), 1e-4)
    }

    @Test
    fun trimNoMinimoESilencio() {
        assertEquals(0f, Conversoes.trimGanho(0f), 0f)
    }

    @Test
    fun trimAcimaDoMeioELinearEmDb() {
        assertEquals(6.0, db(Conversoes.trimGanho(0.75f)), 1e-4)
    }

    @Test
    fun trimSobeSempre() {
        assertMonotono { Conversoes.trimGanho(it) }
    }

    // ---------------------------------------------------------------- HI, MID, LOW

    @Test
    fun eqNoMeioNaoMuda() {
        assertEquals(1f, Conversoes.eqGanho(0.5f), 1e-6f)
    }

    @Test
    fun eqNoMaximoDa6dB() {
        assertEquals(6.0, db(Conversoes.eqGanho(1f)), 1e-4)
    }

    @Test
    fun eqNoMinimoCortaABanda() {
        assertEquals(0f, Conversoes.eqGanho(0f), 0f)
    }

    @Test
    fun eqAbaixoDoMeioSegueACurva() {
        // (2 * 0,25) ^ 2 = 0,25, cerca de -12 dB.
        assertEquals(0.25f, Conversoes.eqGanho(0.25f), 1e-6f)
    }

    @Test
    fun eqSobeSempre() {
        assertMonotono { Conversoes.eqGanho(it) }
    }

    // ---------------------------------------------------------------- fader e crossfader

    @Test
    fun faderVaiDeSilencioAVolumeCheio() {
        assertEquals(0f, Conversoes.faderGanho(0f), 0f)
        assertEquals(1f, Conversoes.faderGanho(1f), 1e-6f)
        assertMonotono { Conversoes.faderGanho(it) }
    }

    @Test
    fun faderComNaNFecha() {
        assertEquals(0f, Conversoes.faderGanho(Float.NaN), 0f)
    }

    @Test
    fun crossfaderNasPontasSoUmCanal() {
        assertEquals(1f, Conversoes.crossfaderGanho1(0f), 1e-6f)
        assertEquals(0f, Conversoes.crossfaderGanho2(0f), 1e-6f)
        assertEquals(0f, Conversoes.crossfaderGanho1(1f), 1e-6f)
        assertEquals(1f, Conversoes.crossfaderGanho2(1f), 1e-6f)
    }

    @Test
    fun crossfaderSemQuedaNoMeio() {
        assertEquals(1f, Conversoes.crossfaderGanho1(0.5f), 1e-6f)
        assertEquals(1f, Conversoes.crossfaderGanho2(0.5f), 1e-6f)
    }

    @Test
    fun crossfaderSimetrico() {
        var n = 0f
        while (n <= 1f) {
            assertEquals(Conversoes.crossfaderGanho1(n), Conversoes.crossfaderGanho2(1f - n), 1e-6f)
            n += 0.01f
        }
    }

    @Test
    fun crossfaderSuaveSemDegrau() {
        // Passos de 1/1000 do curso nunca mudam o ganho mais que 1%.
        var anterior = Conversoes.crossfaderGanho1(0f)
        for (i in 1..1000) {
            val g = Conversoes.crossfaderGanho1(i / 1000f)
            assertTrue("degrau em ${i / 1000f}", abs(g - anterior) < 0.01f)
            anterior = g
        }
    }

    @Test
    fun crossfaderComNaNValeOMeio() {
        assertEquals(1f, Conversoes.crossfaderGanho1(Float.NaN), 1e-6f)
        assertEquals(1f, Conversoes.crossfaderGanho2(Float.NaN), 1e-6f)
    }

    // ---------------------------------------------------------------- FILTER

    @Test
    fun filtroNoMeioDesligado() {
        assertEquals(Conversoes.FILTRO_DESLIGADO, Conversoes.filtroTipo(0.5f))
        assertEquals(Conversoes.FILTRO_DESLIGADO, Conversoes.filtroTipo(0.51f))
        assertEquals(Conversoes.FILTRO_DESLIGADO, Conversoes.filtroTipo(0.49f))
        assertEquals(0f, Conversoes.filtroFrequenciaHz(0.5f), 0f)
    }

    @Test
    fun filtroParaAEsquerdaEPassaBaixaAte100Hz() {
        assertEquals(Conversoes.FILTRO_PASSA_BAIXA, Conversoes.filtroTipo(0f))
        assertEquals(Conversoes.FILTRO_PASSA_BAIXA, Conversoes.filtroTipo(0.3f))
        assertEquals(100f, Conversoes.filtroFrequenciaHz(0f), 1e-3f)
    }

    @Test
    fun filtroParaADireitaEPassaAltaAte10kHz() {
        assertEquals(Conversoes.FILTRO_PASSA_ALTA, Conversoes.filtroTipo(1f))
        assertEquals(Conversoes.FILTRO_PASSA_ALTA, Conversoes.filtroTipo(0.7f))
        assertEquals(10_000f, Conversoes.filtroFrequenciaHz(1f), 1e-1f)
    }

    @Test
    fun filtroAbreDevagarPertoDoMeio() {
        // Logo fora da zona morta, o filtro quase não corta: passa-baixa no alto, passa-alta no grave.
        val borda = (0.5 - Afinar.FILTRO_ZONA_MORTA).toFloat()
        assertEquals(Afinar.FILTRO_PB_MAX_HZ.toFloat(), Conversoes.filtroFrequenciaHz(borda - 1e-6f), 50f)
        val bordaAlta = (0.5 + Afinar.FILTRO_ZONA_MORTA).toFloat()
        assertEquals(Afinar.FILTRO_PA_MIN_HZ.toFloat(), Conversoes.filtroFrequenciaHz(bordaAlta + 1e-6f), 1f)
    }

    @Test
    fun filtroFechaQuantoMaisLongeDoMeio() {
        // Passa-baixa: frequência sobe de 0 até a borda. Passa-alta: sobe da borda até 1.
        var anterior = 0f
        var n = 0f
        while (n < 0.47f) {
            val f = Conversoes.filtroFrequenciaHz(n)
            assertTrue(f > anterior)
            anterior = f
            n += 0.01f
        }
        anterior = 0f
        n = 0.53f
        while (n <= 1f) {
            val f = Conversoes.filtroFrequenciaHz(n)
            assertTrue(f > anterior)
            anterior = f
            n += 0.01f
        }
    }

    @Test
    fun filtroComNaNDesligado() {
        assertEquals(Conversoes.FILTRO_DESLIGADO, Conversoes.filtroTipo(Float.NaN))
    }

    // ---------------------------------------------------------------- nível da escada de luz

    @Test
    fun nivelDoFundoDeEscalaE1() {
        assertEquals(1f, Conversoes.nivelDoPico(1f), 1e-6f)
        assertEquals(1f, Conversoes.nivelDoPico(2f), 1e-6f)
    }

    @Test
    fun nivelDoSilencioE0() {
        assertEquals(0f, Conversoes.nivelDoPico(0f), 0f)
        assertEquals(0f, Conversoes.nivelDoPico(-1f), 0f)
        assertEquals(0f, Conversoes.nivelDoPico(Float.NaN), 0f)
        val piso = Conversoes.dbParaGanho(Afinar.NIVEL_PISO_DB).toFloat()
        assertEquals(0f, Conversoes.nivelDoPico(piso * 0.5f), 0f)
    }

    @Test
    fun nivelEmEscalaDeDb() {
        // Na metade do piso em dB, metade da escada.
        val meio = Conversoes.dbParaGanho(Afinar.NIVEL_PISO_DB / 2).toFloat()
        assertEquals(0.5f, Conversoes.nivelDoPico(meio), 1e-4f)
    }

    // ---------------------------------------------------------------- saturação

    @Test
    fun niveisForaDaFaixaSaturam() {
        assertEquals(Conversoes.trimGanho(1f), Conversoes.trimGanho(5f), 0f)
        assertEquals(Conversoes.trimGanho(0f), Conversoes.trimGanho(-3f), 0f)
        assertEquals(Conversoes.eqGanho(0.5f), Conversoes.eqGanho(Float.NaN), 0f)
        assertEquals(Conversoes.trimGanho(0.5f), Conversoes.trimGanho(Float.NaN), 0f)
    }

    @Test
    fun dbEGanhoSaoInversos() {
        for (d in listOf(-40.0, -6.0, 0.0, 6.0, 12.0)) {
            assertEquals(d, Conversoes.ganhoParaDb(Conversoes.dbParaGanho(d)), 1e-9)
        }
    }

    private fun assertMonotono(f: (Float) -> Float) {
        var anterior = f(0f)
        for (i in 1..100) {
            val g = f(i / 100f)
            assertTrue("não sobe em ${i / 100f}", g > anterior)
            anterior = g
        }
    }
}
