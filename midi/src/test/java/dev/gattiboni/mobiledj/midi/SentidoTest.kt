package dev.gattiboni.mobiledj.midi

import dev.gattiboni.mobiledj.controle.BrowseGirou
import dev.gattiboni.mobiledj.controle.Deck
import dev.gattiboni.mobiledj.controle.JogGirou
import dev.gattiboni.mobiledj.controle.Origem
import dev.gattiboni.mobiledj.controle.PitchMudou
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** [A afinar] o sentido: partida "como chega"; o campo do mapa inverte sem tocar no interpretador. */
class SentidoTest {

    @Test
    fun partidaEComoChegaEmTudo() {
        val m = MapaSb3.MAPA
        assertTrue(m.pares.all { it.sentido == Sentido.COMO_CHEGA })
        assertTrue(m.relativos.all { it.sentido == Sentido.COMO_CHEGA })
    }

    @Test
    fun invertidoTrocaAPontaEOSinal() {
        val m = MapaSb3.MAPA.let { mp ->
            mp.copy(
                pares = mp.pares.map { it.copy(sentido = Sentido.INVERTIDO) },
                relativos = mp.relativos.map { it.copy(sentido = Sentido.INVERTIDO) },
            )
        }
        val i = InterpretadorSb3(m, RelogioFalso(5L))
        assertEquals(PitchMudou(Deck.UM, 0f, Origem.SB3, 5L), i.bytes(0xB0, 0x00, 0x7F, 0xB0, 0x20, 0x7F).last())
        assertEquals(JogGirou(Deck.UM, -1, Origem.SB3, 5L), i.bytes(0xB0, 0x23, 0x41).single())
        assertEquals(BrowseGirou(-1, Origem.SB3, 5L), i.bytes(0xB6, 0x40, 0x01).single())
    }
}
