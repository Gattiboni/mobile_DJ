package dev.gattiboni.mobiledj.midi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtocoloMidiTest {

    private fun separa(sep: SeparadorMidi, vararg b: Int): List<MensagemMidi> {
        val saida = ArrayList<MensagemMidi>()
        sep.alimentar(ByteArray(b.size) { b[it].toByte() }, 0, b.size) { saida += it }
        return saida
    }

    @Test
    fun statusCorrenteEPacoteQuebrado() {
        val s = SeparadorMidi()
        assertTrue(separa(s, 0xB2, 0x30).isEmpty())
        val a = separa(s, 0x01, 0x30, 0x02, 0x30)
        assertEquals(listOf(MensagemMidi(0xB2, 0x30, 0x01), MensagemMidi(0xB2, 0x30, 0x02)), a)
        assertEquals(MensagemMidi(0xB2, 0x30, 0x03), separa(s, 0x03).single())
    }

    @Test
    fun ignoraTempoRealESysex() {
        val m = separa(SeparadorMidi(), 0xB0, 0xF8, 0x05, 0xFE, 0x06, 0xF0, 0x01, 0x02, 0xF7, 0x05, 0x06, 0x91, 0x01, 0x7F)
        assertEquals(listOf(MensagemMidi(0xB0, 0x05, 0x06), MensagemMidi(0x91, 0x01, 0x7F)), m)
    }

    @Test
    fun mensagemDeUmDado() {
        assertEquals(listOf(MensagemMidi(0xC0, 0x05, -1)), separa(SeparadorMidi(), 0xC0, 0x05))
    }

    @Test
    fun reiniciarEsqueceOStatusCorrente() {
        val s = SeparadorMidi()
        separa(s, 0x90, 0x01, 0x7F)
        s.reiniciar()
        assertTrue(separa(s, 0x01, 0x7F).isEmpty())
    }

    @Test
    fun deslocamentoNoBuffer() {
        val buf = byteArrayOf(0x00, 0x90.toByte(), 0x0B, 0x7F, 0x00)
        val saida = ArrayList<MensagemMidi>()
        SeparadorMidi().alimentar(buf, 1, 3) { saida += it }
        assertEquals(listOf(MensagemMidi(0x90, 0x0B, 0x7F)), saida)
    }

    @Test
    fun saidaSoNotaEControle() {
        assertTrue(SaidaPermitida.permitida(MensagemMidi(0x90, 0x10, 0x7F)))
        assertTrue(SaidaPermitida.permitida(MensagemMidi(0x81, 0x10, 0x00)))
        assertTrue(SaidaPermitida.permitida(MensagemMidi(0xB6, 0x02, 0x40)))
        assertFalse(SaidaPermitida.permitida(MensagemMidi(0xF0, 0x10, 0x00))) // SysEx
        assertFalse(SaidaPermitida.permitida(MensagemMidi(0xC0, 0x10, -1))) // programa
        assertFalse(SaidaPermitida.permitida(MensagemMidi(0x90, 0x80, 0x00))) // dado fora de 7 bits
        assertFalse(SaidaPermitida.permitida(MensagemMidi(0xE0, 0x00, 0x40))) // pitch bend
    }

    @Test
    fun bytesDaMensagem() {
        assertEquals(listOf<Byte>(0x96.toByte(), 0x5B, 0x7F), MensagemMidi(0x96, 0x5B, 0x7F).bytes().toList())
    }
}
