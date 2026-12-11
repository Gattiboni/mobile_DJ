package dev.gattiboni.mobiledj.tela

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatosTest {

    private val b = CharArray(32)
    private fun s(n: Int, inicio: Int = 0) = String(b, inicio, n - inicio)

    @Test
    fun tempoComoNoMock() {
        assertEquals("01:03.4", s(Formatos.tempo(63.4, b)))
        assertEquals("00:00.0", s(Formatos.tempo(0.0, b)))
        assertEquals("00:00.0", s(Formatos.tempo(-3.0, b)))
        assertEquals("06:52.9", s(Formatos.tempo(412.99, b)))   // décimo truncado
        assertEquals("123:00.0", s(Formatos.tempo(7380.0, b)))
    }

    @Test
    fun tempoComPrefixo() {
        b[0] = '-'
        assertEquals("-05:00.0", s(Formatos.tempo(300.0, b, 1)))
    }

    @Test
    fun duracaoArredondada() {
        assertEquals("06:53", s(Formatos.duracao(412.6, b)))
        assertEquals("00:00", Formatos.duracao(0.0))
        assertEquals("05:00", Formatos.duracao(299.7))
    }

    @Test
    fun decimalComSinal() {
        assertEquals("128.0", s(Formatos.decimal(128.0, 1, b)))
        assertEquals("127.9", s(Formatos.decimal(127.94, 1, b)))
        assertEquals("+1.2", s(Formatos.decimal(1.234, 1, b, sinal = true)))
        assertEquals("-8.0", s(Formatos.decimal(-8.0, 1, b, sinal = true)))
        assertEquals("+0.0", s(Formatos.decimal(-0.01, 1, b, sinal = true)))
        assertEquals("0.05", s(Formatos.decimal(0.05, 2, b)))
    }

    @Test
    fun pitchEBpm() {
        assertEquals("+1.2% · ±8", s(Formatos.pitch(1.2, b)))
        assertEquals("-3.5% · ±8", s(Formatos.pitch(-3.5, b)))
        assertEquals("131.4", s(Formatos.bpm(131.36, b)))
        assertEquals("···", s(Formatos.bpm(null, b)))
        assertEquals("···", s(Formatos.bpm(0.0, b)))
    }

    @Test
    fun anelETempos() {
        val total = 44_100.0 * 400
        assertEquals(0.25f, Formatos.fracaoAnel(44_100.0 * 100, total), 1e-6f)
        assertEquals(0f, Formatos.fracaoAnel(-5.0, total), 0f)
        assertEquals(1f, Formatos.fracaoAnel(total * 2, total), 0f)
        assertEquals(0f, Formatos.fracaoAnel(100.0, 0.0), 0f)
        assertEquals(100.0, Formatos.decorridoS(44_100.0 * 100), 1e-9)
        assertEquals(300.0, Formatos.restanteS(44_100.0 * 100, total), 1e-9)
        assertEquals(0.0, Formatos.restanteS(total + 10, total), 1e-9)
    }

    @Test
    fun inteiroComZeros() {
        assertEquals("007", s(Formatos.inteiro(7, b, 0, 3)))
        assertEquals("12345", s(Formatos.inteiro(12345, b, 0, 2)))
        assertEquals("0", s(Formatos.inteiro(0, b, 0)))
    }
}
