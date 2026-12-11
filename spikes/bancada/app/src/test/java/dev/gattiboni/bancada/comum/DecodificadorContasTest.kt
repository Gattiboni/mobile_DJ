package dev.gattiboni.bancada.comum

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DecodificadorContasTest {

    @Test
    fun floatParaShortSatura() {
        assertEquals(0.toShort(), Decodificador.floatParaShort(0f))
        assertEquals(32767.toShort(), Decodificador.floatParaShort(1f))
        assertEquals(32767.toShort(), Decodificador.floatParaShort(1.5f))
        assertEquals((-32768).toShort(), Decodificador.floatParaShort(-2f))
    }

    @Test
    fun estimativaCobreADuracao() {
        // 3 minutos estéreo a 44.100 Hz
        val est = Decodificador.estimarAmostras(180_000_000L, 44100, 2)
        assertTrue(est >= 180 * 44100 * 2)
        // sem duração: valor de partida, cresce depois
        assertTrue(Decodificador.estimarAmostras(0, 44100, 2) > 0)
    }
}
