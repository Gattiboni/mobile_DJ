package dev.gattiboni.bancada.t4

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InterpretadorMidiTest {

    @Test
    fun separaNotaEControle() {
        val m = InterpretadorMidi().alimentar(0x93, 0x11, 0x7F, 0xB4, 0x22, 0x05)
        assertEquals(2, m.size)
        assertEquals(TipoMensagem.NOTA_LIGA, m[0].tipo)
        assertEquals(4, m[0].canal)
        assertEquals(0x11, m[0].numero)
        assertEquals(TipoMensagem.CONTROLE, m[1].tipo)
        assertEquals(5, m[1].canal)
        assertEquals(Fonte(TipoFonte.CONTROLE, 5, 0x22), m[1].fonte)
    }

    @Test
    fun notaComValorZeroENotaOffSaoDesliga() {
        val m = InterpretadorMidi().alimentar(0x90, 0x10, 0x00, 0x80, 0x10, 0x40)
        assertEquals(TipoMensagem.NOTA_DESLIGA, m[0].tipo)
        assertEquals(TipoMensagem.NOTA_DESLIGA, m[1].tipo)
        assertEquals(m[0].fonte, m[1].fonte) // mesma fonte: nota canal 1 n 0x10
    }

    @Test
    fun statusCorrenteEPacoteQuebrado() {
        val i = InterpretadorMidi()
        assertEquals(0, i.alimentar(0xB2, 0x30).size)            // falta o valor
        val a = i.alimentar(0x01, 0x30, 0x02, 0x30)                // fecha a primeira, segunda por status corrente, terceira incompleta
        assertEquals(2, a.size)
        assertEquals(listOf(0xB2, 0x30, 0x01), a[0].bytes)
        assertEquals(listOf(0xB2, 0x30, 0x02), a[1].bytes)
        assertEquals(listOf(0xB2, 0x30, 0x03), i.alimentar(0x03).single().bytes)
    }

    @Test
    fun ignoraTempoRealESysex() {
        val i = InterpretadorMidi()
        val m = i.alimentar(0xB0, 0xF8, 0x05, 0xFE, 0x06, 0xF0, 0x01, 0x02, 0x03, 0xF7, 0x05, 0x06, 0x91, 0x01, 0x7F)
        assertEquals(2, m.size)
        assertEquals(listOf(0xB0, 0x05, 0x06), m[0].bytes)        // tempo real no meio não atrapalha
        assertEquals(listOf(0x91, 0x01, 0x7F), m[1].bytes)        // dados depois do SysEx sem status são descartados
    }

    @Test
    fun mensagemDeDoisBytes() {
        val m = InterpretadorMidi().alimentar(0xC0, 0x05, 0x06)
        assertEquals(2, m.size)
        assertEquals(TipoMensagem.OUTRA, m[0].tipo)
    }

    @Test
    fun saidaSoNotaEControle() {
        assertTrue(SaidaPermitida.permitida(listOf(0x90, 0x10, 0x7F)))
        assertTrue(SaidaPermitida.permitida(listOf(0x81, 0x10, 0x00)))
        assertTrue(SaidaPermitida.permitida(listOf(0xB1, 0x10, 0x40)))
        assertFalse(SaidaPermitida.permitida(listOf(0xF0, 0x00, 0xF7)))   // SysEx
        assertFalse(SaidaPermitida.permitida(listOf(0xC0, 0x01, 0x00)))   // program change
        assertFalse(SaidaPermitida.permitida(listOf(0x90, 0x80, 0x00)))   // dado fora de 7 bits
        assertFalse(SaidaPermitida.permitida(listOf(0x90, 0x10)))
    }
}
