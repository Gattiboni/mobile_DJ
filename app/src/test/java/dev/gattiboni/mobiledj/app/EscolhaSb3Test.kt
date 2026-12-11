package dev.gattiboni.mobiledj.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EscolhaSb3Test {
    @Test
    fun semSaidaUsbNaoHaSb3() {
        assertNull(escolherSb3(listOf(SaidaCandidata(1, false, "Alto-falante"))))
    }

    @Test
    fun preferASaidaUsbComNomeDaSb3() {
        val saidas = listOf(
            SaidaCandidata(1, false, "Alto-falante"),
            SaidaCandidata(2, true, "USB Audio"),
            SaidaCandidata(3, true, "DDJ-SB3"),
        )
        assertEquals(3, escolherSb3(saidas))
    }

    @Test
    fun semNomeConhecidoFicaAPrimeiraUsb() {
        val saidas = listOf(SaidaCandidata(1, false, "Alto-falante"), SaidaCandidata(7, true, "USB Audio"))
        assertEquals(7, escolherSb3(saidas))
    }
}
