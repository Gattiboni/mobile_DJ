package dev.gattiboni.mobiledj.tela

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class ContasVisaoGeralTest {

    @Test
    fun fracaoDoToque() {
        assertEquals(0.25f, ContasVisaoGeral.fracaoDoToque(200f, 800f), 1e-6f)
        assertEquals(0f, ContasVisaoGeral.fracaoDoToque(-5f, 800f), 0f)
        assertEquals(1f, ContasVisaoGeral.fracaoDoToque(900f, 800f), 0f)
        assertEquals(0f, ContasVisaoGeral.fracaoDoToque(10f, 0f), 0f)
    }

    @Test
    fun barrasPeganOMaximoSemRepetirColuna() {
        val vg = floatArrayOf(0.1f, 0.5f, 0.2f, 0.9f, 0.3f, 0.3f, 0f, 0.4f)
        val d = FloatArray(4)
        ContasVisaoGeral.barras(vg, 4, d)
        assertArrayEquals(floatArrayOf(0.5f, 0.9f, 0.3f, 0.4f), d, 0f)
    }

    @Test
    fun maisBarrasQueColunas() {
        val d = FloatArray(4)
        ContasVisaoGeral.barras(floatArrayOf(0.2f, 0.8f), 4, d)
        assertArrayEquals(floatArrayOf(0.2f, 0.2f, 0.8f, 0.8f), d, 0f)
        ContasVisaoGeral.barras(FloatArray(0), 4, d)
        assertArrayEquals(FloatArray(4), d, 0f)
    }

    @Test
    fun escalaDasBandas() {
        // Banda com pico 0,5 vai a 0,92 da meia altura no pico.
        assertEquals(0.92f / 0.5f, ContasVisaoGeral.escalaBanda(0.5f, 0.5f, 0.92f), 1e-6f)
        // Banda quase vazia: piso em 5% do maior pico.
        assertEquals(0.26f / 0.05f, ContasVisaoGeral.escalaBanda(0.001f, 1f, 0.26f), 1e-4f)
        assertEquals(0.9f, ContasVisaoGeral.pico(floatArrayOf(0.1f, 0.9f, 0.3f)), 0f)
    }
}
