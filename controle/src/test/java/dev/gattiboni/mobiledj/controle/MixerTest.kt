package dev.gattiboni.mobiledj.controle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** MX-01 a MX-10 e os valores seguros de partida (§5.3). */
class MixerTest {
    private fun mexer(b: Bancada, c: Deck, ctl: ControleCanal, n: Float) =
        b.e(CanalMudou(c, ctl, n, Origem.SB3, b.agora))

    @Test
    fun valoresSegurosDePartida() {
        val m = Bancada().r.mixer
        for (c in m.canais) {
            assertEquals(0.5f, c.trim, 0f)
            assertEquals(0.5f, c.hi, 0f)
            assertEquals(0.5f, c.mid, 0f)
            assertEquals(0.5f, c.low, 0f)
            assertEquals(0.5f, c.filtro, 0f)
            assertEquals("faders de canal fechados", 0f, c.fader, 0f)
        }
        assertEquals(0.5f, m.crossfader, 0f)
    }

    @Test
    fun aSaidaAbreComOsValoresSeguros() {
        val b = Bancada()
        b.sb3()
        assertEquals(EstadoCanal(), b.motor.mixer[0])
        assertEquals(EstadoCanal(), b.motor.mixer[1])
        assertEquals(0.5f, b.motor.crossfader!!, 0f)
    }

    @Test
    fun mx01_trimGuardaEMandaAoMotor() = umControle(ControleCanal.TRIM) { it.trim }

    @Test
    fun mx02_hiGuardaEMandaAoMotor() = umControle(ControleCanal.HI) { it.hi }

    @Test
    fun mx02_midGuardaEMandaAoMotor() = umControle(ControleCanal.MID) { it.mid }

    @Test
    fun mx02_lowGuardaEMandaAoMotor() = umControle(ControleCanal.LOW) { it.low }

    @Test
    fun mx03_filtroGuardaEMandaAoMotor() = umControle(ControleCanal.FILTRO) { it.filtro }

    @Test
    fun mx04_faderDeCanalGuardaEMandaAoMotor() = umControle(ControleCanal.FADER) { it.fader }

    /** Cada controle assume a posição real na primeira vez em que é mexido; os outros seguem seguros. */
    private fun umControle(ctl: ControleCanal, ler: (EstadoCanal) -> Float) {
        val b = Bancada()
        b.sb3()
        mexer(b, Deck.DOIS, ctl, 0.8f)
        assertEquals(0.8f, ler(b.r.mixer.canal(Deck.DOIS)), 0f)
        assertEquals(0.8f, ler(b.motor.mixer[1]!!), 0f)
        assertEquals("o outro canal não muda", EstadoCanal(), b.r.mixer.canal(Deck.UM))
        val outros = ControleCanal.entries.filter { it != ctl }
        val esperado = EstadoCanal()
        val atual = b.r.mixer.canal(Deck.DOIS)
        for (o in outros) {
            val campo = when (o) {
                ControleCanal.TRIM -> atual.trim to esperado.trim
                ControleCanal.HI -> atual.hi to esperado.hi
                ControleCanal.MID -> atual.mid to esperado.mid
                ControleCanal.LOW -> atual.low to esperado.low
                ControleCanal.FILTRO -> atual.filtro to esperado.filtro
                ControleCanal.FADER -> atual.fader to esperado.fader
            }
            assertEquals("$o segue no valor seguro", campo.second, campo.first, 0f)
        }
    }

    @Test
    fun mx05_crossfaderGuardaEMandaAoMotor() {
        val b = Bancada()
        b.e(CrossfaderMudou(0.1f, Origem.SB3, b.agora))
        assertEquals(0.1f, b.r.mixer.crossfader, 0f)
        assertEquals(0.1f, b.motor.crossfader!!, 0f)
    }

    @Test
    fun mx06_mx07_naoHaEventoDeMasterLevelNemHeadphonesLevel() {
        // O volume é da placa (D27): o controle não tem o que tratar.
        assertEquals(setOf("TRIM", "HI", "MID", "LOW", "FILTRO", "FADER"), ControleCanal.entries.map { it.name }.toSet())
    }

    @Test
    fun mx08_masterCueAlternaOMasterNoFone() {
        val b = Bancada()
        b.e(MasterCueApertado(Origem.SB3, b.agora))
        assertTrue(b.r.mixer.masterNoFone)
        assertEquals(Triple(false, false, true), b.motor.fone)
        assertTrue(b.r.luzes.masterCue)
        b.e(MasterCueApertado(Origem.SB3, b.agora))
        assertFalse(b.r.mixer.masterNoFone)
        assertEquals(Triple(false, false, false), b.motor.fone)
        assertFalse(b.r.luzes.masterCue)
    }

    @Test
    fun mx09_cueDeFoneAlternaAPreEscutaDoCanalEAsDuasPodemFicarLigadas() {
        val b = Bancada()
        b.e(CueFoneApertado(Deck.UM, Origem.SB3, b.agora))
        b.e(CueFoneApertado(Deck.DOIS, Origem.SB3, b.agora))
        assertTrue(b.r.mixer.canal(Deck.UM).preEscuta)
        assertTrue(b.r.mixer.canal(Deck.DOIS).preEscuta)
        assertEquals(Triple(true, true, false), b.motor.fone)
        assertTrue(b.luz(Deck.UM).cueFone)
        assertTrue(b.luz(Deck.DOIS).cueFone)
        b.e(CueFoneApertado(Deck.UM, Origem.SB3, b.agora))
        assertFalse(b.r.mixer.canal(Deck.UM).preEscuta)
        assertEquals(Triple(false, true, false), b.motor.fone)
    }

    @Test
    fun mx10_leituraPeriodicaPublicaONivelDeCadaCanal() {
        val b = Bancada()
        b.motor.niveis[0] = 0.7f
        b.motor.niveis[1] = 0.2f
        b.tique()
        assertEquals(0.7f, b.luz(Deck.UM).nivel, 0f)
        assertEquals(0.2f, b.luz(Deck.DOIS).nivel, 0f)
    }

    @Test
    fun mx10_naoPassaDeTrintaLeiturasPorSegundo() {
        val b = Bancada()
        // 100 tiques em 1 segundo (mais rápido que o ~30/s do app).
        repeat(100) {
            b.tique()
            b.agora += 10_000_000L
        }
        val leituras = b.motor.leiturasNivel / 2 // duas leituras (dois canais) por vez
        assertTrue("leu $leituras vezes", leituras <= 30)
        assertTrue("leu $leituras vezes", leituras >= 29)
    }

    @Test
    fun mx10_tiqueATrintaPorSegundoComTremidaLeTodasAsVezesSemPassarDoTeto() {
        val b = Bancada()
        var vezes = 0
        repeat(300) { i ->
            b.agora += if (i % 2 == 0) 30_000_000L else 36_666_667L // média 33,3 ms
            val antes = b.motor.leiturasNivel
            b.tique()
            if (b.motor.leiturasNivel > antes) vezes++
        }
        assertTrue("leu $vezes de 300", vezes >= 290)
    }
}
