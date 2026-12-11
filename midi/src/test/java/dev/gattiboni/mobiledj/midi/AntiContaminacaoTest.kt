package dev.gattiboni.mobiledj.midi

import dev.gattiboni.mobiledj.controle.BrowseGirou
import dev.gattiboni.mobiledj.controle.CanalMudou
import dev.gattiboni.mobiledj.controle.ControleCanal
import dev.gattiboni.mobiledj.controle.CueSolto
import dev.gattiboni.mobiledj.controle.Deck
import dev.gattiboni.mobiledj.controle.JogGirou
import dev.gattiboni.mobiledj.controle.Luzes
import dev.gattiboni.mobiledj.controle.LuzesDeck
import dev.gattiboni.mobiledj.controle.MasterCueApertado
import dev.gattiboni.mobiledj.controle.Origem
import dev.gattiboni.mobiledj.controle.PitchMudou
import dev.gattiboni.mobiledj.controle.PlayApertado
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Anti-contaminação: o interpretador e a saída de luzes não sabem nenhum número da SB3.
 * Com um mapa embaralhado (todos os canais, números, centros e valores trocados) os mesmos
 * gestos, nos bytes embaralhados, dão os mesmos eventos e as mesmas luzes. Se algum número da
 * §4.5 estivesse escrito no código, este teste quebraria.
 */
class AntiContaminacaoTest {

    private fun c(canal: Int) = (canal + 3) % 16
    private fun n(numero: Int) = numero xor 0x55

    private val embaralhado: Mapa = MapaSb3.MAPA.let { m ->
        Mapa(
            nomeDispositivo = "OUTRA",
            botoes = m.botoes.map { it.copy(canal = c(it.canal), nota = n(it.nota)) },
            pares = m.pares.map { it.copy(canal = c(it.canal), grosso = n(it.grosso), fino = n(it.fino)) },
            relativos = m.relativos.map { it.copy(canal = c(it.canal), numero = n(it.numero), centro = (it.centro + 0x11) % 128) },
            ignorados = m.ignorados.map { it.copy(canal = c(it.canal), numero = n(it.numero)) },
            escadas = m.escadas.map { it.copy(canal = c(it.canal), numero = n(it.numero)) },
            valorSolto = 0x05,
            luzAcesa = 0x33,
            luzApagada = 0x11,
            escadaMax = 0x50,
        )
    }

    private val t = 7L
    private val o = Origem.SB3

    @Test
    fun interpretadorSoUsaOMapa() {
        val i = InterpretadorSb3(embaralhado, RelogioFalso(t))
        // PLAY do deck 1: SB3 = 90 0B 7F
        assertEquals(PlayApertado(Deck.UM, o, t), i.bytes(0x90 or c(0), n(0x0B), 0x7F).single())
        // CUE do deck 2 solto: o valor de solto também vem do mapa
        assertEquals(CueSolto(Deck.DOIS, o, t), i.bytes(0x90 or c(1), n(0x0C), 0x05).single())
        // MASTER CUE
        assertEquals(MasterCueApertado(o, t), i.bytes(0x90 or c(6), n(0x5B), 0x7F).single())
        // TEMPO do deck 1, grosso e fino no máximo
        assertEquals(PitchMudou(Deck.UM, 1f, o, t), i.bytes(0xB0 or c(0), n(0x00), 0x7F, 0xB0 or c(0), n(0x20), 0x7F).last())
        // FILTER do canal 2
        assertEquals(
            CanalMudou(Deck.DOIS, ControleCanal.FILTRO, 0f, o, t),
            i.bytes(0xB0 or c(6), n(0x18), 0x00, 0xB0 or c(6), n(0x38), 0x00).last(),
        )
        // Jog borda do deck 2, centro embaralhado (0x40 + 0x11)
        assertEquals(JogGirou(Deck.DOIS, 2, o, t), i.bytes(0xB0 or c(1), n(0x21), 0x51 + 2).single())
        // BROWSE, centro 0x11
        assertEquals(BrowseGirou(-1, o, t), i.bytes(0xB0 or c(6), n(0x40), 0x10).single())
        // MASTER LEVEL embaralhado: em silêncio
        assertTrue(i.bytes(0xB0 or c(6), n(0x08), 0x40).isEmpty())
        assertEquals(0L, i.descartadas)
        // Os bytes da SB3 de verdade já não querem dizer nada
        assertTrue(i.bytes(0x90, 0x0B, 0x7F).isEmpty())
        assertEquals(1L, i.descartadas)
    }

    @Test
    fun saidaDeLuzesSoUsaOMapa() {
        val s = SaidaLuzes(embaralhado, RelogioFalso(t))
        val msgs = s.desejar(Luzes(decks = listOf(LuzesDeck(play = true, nivel = 1f), LuzesDeck()), masterCue = true))
        assertTrue(MensagemMidi(0x90 or c(0), n(0x0B), 0x33) in msgs) // PLAY 1 aceso
        assertTrue(MensagemMidi(0x90 or c(1), n(0x0B), 0x11) in msgs) // PLAY 2 apagado
        assertTrue(MensagemMidi(0x90 or c(6), n(0x5B), 0x33) in msgs) // MASTER CUE aceso
        assertTrue(MensagemMidi(0xB0 or c(0), n(0x02), 0x50) in msgs) // escada 1 no máximo do mapa
        assertTrue(msgs.none { it.status == 0x90 || it.status == 0x91 || it.status == 0x96 })
    }

    @Test
    fun reimposicaoDepoisDeApagarSoUsaOMapa() {
        val s = SaidaLuzes(embaralhado, RelogioFalso(t))
        s.desejar(Luzes(decks = listOf(LuzesDeck(keyLock = true), LuzesDeck()), masterCue = true))
        assertTrue(s.apagarTudo().all { it.dado2 == 0x11 || it.status and 0xF0 == 0xB0 })
        s.esquecer()
        val tudo = s.reenviarTudo()
        assertTrue(MensagemMidi(0x90 or c(6), n(0x5B), 0x33) in tudo) // MASTER CUE aceso
        assertTrue(MensagemMidi(0x90 or c(0), n(0x1A), 0x33) in tudo) // KEY LOCK 1 aceso
        assertTrue(MensagemMidi(0x90 or c(1), n(0x1A), 0x11) in tudo) // KEY LOCK 2 apagado
        assertTrue(tudo.none { it.status == 0x90 || it.status == 0x91 || it.status == 0x96 })
    }
}
