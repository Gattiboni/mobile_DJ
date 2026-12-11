package dev.gattiboni.mobiledj.motor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Os ajustes que vão para o nativo, na ordem e nas faixas que ajustes.h aceita. */
class AfinarTest {
    private val v = Afinar.configNativa()

    @Test
    fun tamanhoIgualAoDoNativo() {
        assertEquals(Afinar.TAMANHO_CONFIG_NATIVA, v.size)
    }

    @Test
    fun ordemDosAjustes() {
        assertEquals(Afinar.EQ_CORTE_GRAVE_HZ, v[0], 0.0)
        assertEquals(Afinar.EQ_CORTE_AGUDO_HZ, v[1], 0.0)
        assertEquals(Afinar.FILTRO_Q, v[2], 0.0)
        assertEquals(Afinar.LIMITADOR_SOLTURA_S, v[4], 0.0)
        assertEquals(Afinar.RAMPA_S, v[5], 0.0)
        assertEquals(Afinar.EMENDA_LOOP_S, v[6], 0.0)
        assertEquals(Afinar.NIVEL_QUEDA_DB_POR_S, v[7], 0.0)
    }

    @Test
    fun limiarDoLimitadorEmAmplitude() {
        assertEquals(Afinar.LIMITADOR_LIMIAR_DB, Conversoes.ganhoParaDb(v[3]), 1e-9)
        assertTrue(v[3] > 0 && v[3] <= 1)
    }

    @Test
    fun faixasQueONativoAceita() {
        // As mesmas conferências de Ajustes::de_vetor (ajustes.h).
        assertTrue(v[0] > 10 && v[1] > v[0] && v[1] < 20_000)
        assertTrue(v[2] > 0.1 && v[2] < 20)
        assertTrue(v[4] > 0)
        assertTrue(v[5] >= 0 && v[5] < 0.04)
        assertTrue(v[6] >= 0 && v[6] < 0.1)
        assertTrue(v[7] > 0)
    }

    @Test
    fun partidaDoContrato() {
        // §4.3: TRIM +12 dB, EQ +6 dB, passa-baixa perto de 100 Hz, passa-alta perto de 10 kHz.
        assertEquals(12.0, Afinar.TRIM_MAX_DB, 0.0)
        assertEquals(6.0, Afinar.EQ_MAX_DB, 0.0)
        assertEquals(100.0, Afinar.FILTRO_PB_MIN_HZ, 0.0)
        assertEquals(10_000.0, Afinar.FILTRO_PA_MAX_HZ, 0.0)
    }
}
