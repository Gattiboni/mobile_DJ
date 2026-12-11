package dev.gattiboni.mobiledj.controle

import org.junit.Assert.assertEquals
import org.junit.Test

/** Conferências dos tipos congelados na fase A. */
class TiposTest {
    @Test
    fun tamanhoDoLoopVaiDeUmOitavoATrintaEDoisEmPotenciasDeDois() {
        assertEquals(0.125, TamanhoLoop.entries.first().batidas, 0.0)
        assertEquals(32.0, TamanhoLoop.entries.last().batidas, 0.0)
        assertEquals(TamanhoLoop.OITAVO, TamanhoLoop.OITAVO.metade())
        assertEquals(TamanhoLoop.TRINTA_E_DOIS, TamanhoLoop.TRINTA_E_DOIS.dobro())
        assertEquals(TamanhoLoop.QUATRO, TamanhoLoop.PARTIDA)
    }

    @Test
    fun deckTemOOutro() {
        assertEquals(Deck.DOIS, Deck.UM.outro)
        assertEquals(Deck.UM, Deck.DOIS.outro)
    }
}
