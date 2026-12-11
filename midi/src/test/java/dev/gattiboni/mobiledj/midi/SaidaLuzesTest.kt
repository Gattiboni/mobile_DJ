package dev.gattiboni.mobiledj.midi

import dev.gattiboni.mobiledj.controle.Luzes
import dev.gattiboni.mobiledj.controle.LuzesDeck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Luzes da §3.5 contra os bytes da §4.5 (nota do botão com 127 ou 0; escada no controle 0x02). */
class SaidaLuzesTest {

    private val relogio = RelogioFalso(0L)
    private val s = SaidaLuzes(MapaSb3.MAPA, relogio)
    private val apagadas = Luzes()

    private fun luzes(d1: LuzesDeck = LuzesDeck(), d2: LuzesDeck = LuzesDeck(), masterCue: Boolean = false) =
        Luzes(decks = listOf(d1, d2), masterCue = masterCue)

    @Test
    fun primeiraVezMandaTodasAsLuzes() {
        val msgs = s.desejar(apagadas)
        // 7 botões com luz por deck (PLAY, CUE, SYNC, KEY LOCK, AUTO LOOP, CUE de fone, LOAD) + MASTER CUE + 2 escadas
        assertEquals(7 * 2 + 1 + 2, msgs.size)
        assertTrue(msgs.all { SaidaPermitida.permitida(it) })
    }

    @Test
    fun cadaLuzNaNotaDoBotao() {
        s.desejar(apagadas)
        fun so(l: Luzes) = s.desejar(l).single().also { s.desejar(apagadas) }
        assertEquals(MensagemMidi(0x90, 0x0B, 127), so(luzes(d1 = LuzesDeck(play = true))))
        assertEquals(MensagemMidi(0x90, 0x0C, 127), so(luzes(d1 = LuzesDeck(cue = true))))
        assertEquals(MensagemMidi(0x90, 0x58, 127), so(luzes(d1 = LuzesDeck(sync = true))))
        assertEquals(MensagemMidi(0x90, 0x1A, 127), so(luzes(d1 = LuzesDeck(keyLock = true))))
        assertEquals(MensagemMidi(0x90, 0x14, 127), so(luzes(d1 = LuzesDeck(autoLoop = true))))
        assertEquals(MensagemMidi(0x90, 0x54, 127), so(luzes(d1 = LuzesDeck(cueFone = true))))
        assertEquals(MensagemMidi(0x96, 0x46, 127), so(luzes(d1 = LuzesDeck(load = true))))
        assertEquals(MensagemMidi(0x91, 0x0B, 127), so(luzes(d2 = LuzesDeck(play = true))))
        assertEquals(MensagemMidi(0x91, 0x0C, 127), so(luzes(d2 = LuzesDeck(cue = true))))
        assertEquals(MensagemMidi(0x91, 0x58, 127), so(luzes(d2 = LuzesDeck(sync = true))))
        assertEquals(MensagemMidi(0x91, 0x1A, 127), so(luzes(d2 = LuzesDeck(keyLock = true))))
        assertEquals(MensagemMidi(0x91, 0x14, 127), so(luzes(d2 = LuzesDeck(autoLoop = true))))
        assertEquals(MensagemMidi(0x91, 0x54, 127), so(luzes(d2 = LuzesDeck(cueFone = true))))
        assertEquals(MensagemMidi(0x96, 0x47, 127), so(luzes(d2 = LuzesDeck(load = true))))
        assertEquals(MensagemMidi(0x96, 0x5B, 127), so(luzes(masterCue = true)))
    }

    @Test
    fun metadeEDobroNuncaRecebemLuz() {
        val msgs = s.desejar(luzes(LuzesDeck(true, true, true, true, true, true, true, 1f), LuzesDeck(true, true, true, true, true, true, true, 1f), true))
        assertTrue(msgs.none { (it.status == 0x90 || it.status == 0x91) && (it.dado1 == 0x12 || it.dado1 == 0x13) })
    }

    @Test
    fun soMandaODiferente() {
        s.desejar(apagadas)
        assertTrue(s.desejar(apagadas).isEmpty())
        assertEquals(listOf(MensagemMidi(0x90, 0x0B, 127)), s.desejar(luzes(d1 = LuzesDeck(play = true))))
        assertTrue(s.desejar(luzes(d1 = LuzesDeck(play = true))).isEmpty())
        assertEquals(listOf(MensagemMidi(0x90, 0x0B, 0)), s.desejar(apagadas))
    }

    @Test
    fun playPiscandoMandaUmaMensagemPorTroca() {
        s.desejar(apagadas)
        repeat(4) { k ->
            val msgs = s.desejar(luzes(d1 = LuzesDeck(play = k % 2 == 0)))
            assertEquals(MensagemMidi(0x90, 0x0B, if (k % 2 == 0) 127 else 0), msgs.single())
        }
    }

    // ---------------------------------------------------------------- escada

    @Test
    fun escadaDeZeroA127NoControle02DoDeck() {
        s.desejar(apagadas)
        relogio.agora += SaidaLuzes.INTERVALO_ESCADA_NS
        assertEquals(listOf(MensagemMidi(0xB0, 0x02, 127)), s.desejar(luzes(d1 = LuzesDeck(nivel = 1f))))
        assertEquals(listOf(MensagemMidi(0xB1, 0x02, 64)), s.desejar(luzes(d1 = LuzesDeck(nivel = 1f), d2 = LuzesDeck(nivel = 0.5f))))
    }

    @Test
    fun escadaForaDaFaixaFicaNasPontas() {
        s.desejar(apagadas)
        relogio.agora += SaidaLuzes.INTERVALO_ESCADA_NS
        assertEquals(127, s.desejar(luzes(d1 = LuzesDeck(nivel = 3f))).single().dado2)
        relogio.agora += SaidaLuzes.INTERVALO_ESCADA_NS
        assertEquals(0, s.desejar(luzes(d1 = LuzesDeck(nivel = Float.NaN))).single().dado2)
    }

    @Test
    fun escadaNaoPassaDe30PorSegundoPorCanal() {
        s.desejar(apagadas) // t = 0: escadas em 0 mandadas
        val intervalo = SaidaLuzes.INTERVALO_ESCADA_NS
        var mandadas = 0
        // 300 mudanças de nível em 1 segundo, só no canal 1
        for (k in 1..300) {
            relogio.agora = k * 1_000_000_000L / 300
            mandadas += s.desejar(luzes(d1 = LuzesDeck(nivel = (k % 100) / 100f))).count { it.status == 0xB0 }
        }
        assertTrue("mandou $mandadas", mandadas <= 30)
        assertTrue("mandou $mandadas", mandadas >= 29)
        assertEquals(1_000_000_000L / 30, intervalo)
    }

    @Test
    fun escadaSeguradaSaiQuandoOIntervaloVence() {
        s.desejar(apagadas) // t = 0
        relogio.agora = 10_000_000L // 10 ms depois: segura
        assertTrue(s.desejar(luzes(d1 = LuzesDeck(nivel = 1f))).isEmpty())
        assertEquals(SaidaLuzes.INTERVALO_ESCADA_NS, s.proximoEnvioNs())
        assertTrue(s.pendentes().isEmpty())
        relogio.agora = SaidaLuzes.INTERVALO_ESCADA_NS
        assertEquals(listOf(MensagemMidi(0xB0, 0x02, 127)), s.pendentes())
        assertNull(s.proximoEnvioNs())
    }

    @Test
    fun limiteDeUmCanalNaoSeguraOOutro() {
        s.desejar(apagadas)
        relogio.agora = SaidaLuzes.INTERVALO_ESCADA_NS
        s.desejar(luzes(d1 = LuzesDeck(nivel = 1f)))
        relogio.agora += 1_000_000L
        // canal 1 segurado, canal 2 (que não mandou nada desde t = 0) passa
        val msgs = s.desejar(luzes(d1 = LuzesDeck(nivel = 0.5f), d2 = LuzesDeck(nivel = 1f)))
        assertEquals(listOf(MensagemMidi(0xB1, 0x02, 127)), msgs)
    }

    @Test
    fun botoesNaoTemLimite() {
        s.desejar(apagadas)
        repeat(50) { k ->
            relogio.agora += 1_000L
            assertEquals(1, s.desejar(luzes(d1 = LuzesDeck(sync = k % 2 == 0))).size)
        }
    }

    // ---------------------------------------------------------------- entrar e sair

    @Test
    fun reenviaTudoQuandoASb3Entra() {
        val l = luzes(d1 = LuzesDeck(play = true, nivel = 0.5f), masterCue = true)
        s.desejar(l)
        assertTrue(s.desejar(l).isEmpty())
        s.esquecer() // SB3 saiu
        val tudo = s.reenviarTudo() // SB3 entrou
        assertEquals(17, tudo.size)
        assertTrue(MensagemMidi(0x90, 0x0B, 127) in tudo)
        assertTrue(MensagemMidi(0x96, 0x5B, 127) in tudo)
        assertTrue(MensagemMidi(0xB0, 0x02, 64) in tudo)
    }

    @Test
    fun reenviarTudoNaoEsperaOLimiteDaEscada() {
        s.desejar(luzes(d1 = LuzesDeck(nivel = 1f)))
        relogio.agora += 1_000L
        assertTrue(MensagemMidi(0xB0, 0x02, 127) in s.reenviarTudo())
    }

    @Test
    fun apagaTudoAoSair() {
        s.desejar(luzes(LuzesDeck(play = true, cue = true, load = true, nivel = 1f), LuzesDeck(sync = true), masterCue = true))
        relogio.agora += 1_000L
        val msgs = s.apagarTudo()
        assertEquals(17, msgs.size)
        assertTrue(msgs.all { it.dado2 == 0 })
        assertTrue(MensagemMidi(0xB0, 0x02, 0) in msgs)
        assertTrue(MensagemMidi(0xB1, 0x02, 0) in msgs)
        assertTrue(s.desejar(apagadas).isEmpty()) // já está tudo apagado
    }

    @Test
    fun voltaDepoisDeApagarReimpoeOEstadoDoAppComAsApagadas() {
        // Correções 1, item 3: o app sai da frente (apaga tudo, fecha as portas) e volta sem que o
        // controle publique retrato novo. A reimposição manda o estado do app, não o apagado.
        val l = luzes(d1 = LuzesDeck(keyLock = true, nivel = 0.5f), d2 = LuzesDeck(keyLock = true), masterCue = true)
        s.desejar(l)
        s.apagarTudo()
        s.esquecer()
        relogio.agora += 1_000L
        val tudo = s.reenviarTudo()
        assertEquals("todas as luzes e as duas escadas", 17, tudo.size)
        assertTrue(MensagemMidi(0x96, 0x5B, 127) in tudo) // MASTER CUE aceso
        assertTrue(MensagemMidi(0x90, 0x1A, 127) in tudo) // KEY LOCK 1
        assertTrue(MensagemMidi(0x91, 0x1A, 127) in tudo) // KEY LOCK 2
        assertTrue(MensagemMidi(0xB0, 0x02, 64) in tudo) // escada 1
        assertTrue("as apagadas também vão", MensagemMidi(0x90, 0x0B, 0) in tudo)
        assertTrue(MensagemMidi(0xB1, 0x02, 0) in tudo)
    }

    @Test
    fun luzesDesejadasSemSb3SaemInteirasQuandoElaEntra() {
        // O app deseja antes de a SB3 estar conectada (nada sai); quando ela entra, vai tudo,
        // sem presumir o que a SB3 guardou da sessão anterior.
        s.desejar(luzes(masterCue = true))
        s.desejar(apagadas) // master saiu do fone, ainda sem SB3
        val tudo = s.reenviarTudo()
        assertEquals(17, tudo.size)
        assertTrue(MensagemMidi(0x96, 0x5B, 0) in tudo)
    }
}
