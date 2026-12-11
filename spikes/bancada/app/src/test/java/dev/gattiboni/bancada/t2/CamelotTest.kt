package dev.gattiboni.bancada.t2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CamelotTest {

    /** A tabela inteira da instrução (D20). */
    private val esperado = mapOf(
        "Abm" to "1A", "G#m" to "1A", "B" to "1B", "Cb" to "1B",
        "Ebm" to "2A", "D#m" to "2A", "F#" to "2B", "Gb" to "2B",
        "Bbm" to "3A", "A#m" to "3A", "Db" to "3B", "C#" to "3B",
        "Fm" to "4A", "Ab" to "4B", "G#" to "4B",
        "Cm" to "5A", "Eb" to "5B", "D#" to "5B",
        "Gm" to "6A", "Bb" to "6B", "A#" to "6B",
        "Dm" to "7A", "F" to "7B",
        "Am" to "8A", "C" to "8B",
        "Em" to "9A", "G" to "9B",
        "Bm" to "10A", "D" to "10B",
        "F#m" to "11A", "Gbm" to "11A", "A" to "11B",
        "C#m" to "12A", "Dbm" to "12A", "E" to "12B",
    )

    @Test
    fun tabelaInteira() {
        for ((tom, cam) in esperado) assertEquals(tom, cam, Camelot.converter(tom))
        assertEquals(esperado, Camelot.todos)
        assertEquals(24, esperado.values.toSet().size)
        assertEquals("4A", Camelot.converter(" Fm "))
    }

    @Test
    fun foraDaTabelaApareceComoVeio() {
        for (t in listOf("Fbm", "H", "fm", "Am/C", "")) assertNull(t, Camelot.converter(t))
        assertEquals("Fbm", Camelot.mostrar("Fbm"))
        assertEquals("4A", Camelot.mostrar("Fm"))
    }

    @Test
    fun ordemDaColuna() {
        val sequencia = (1..12).flatMap { listOf("${it}A", "${it}B") }
        assertEquals((0 until 24).toList(), sequencia.map { Camelot.posicao(it) })
        val embaralhado = sequencia.shuffled(java.util.Random(7)) + listOf("", "Fbm", "13A", "")
        val ordenado = embaralhado.sortedWith(Camelot.ordem)
        assertEquals(sequencia + listOf("13A", "Fbm", "", ""), ordenado)
        // ordem de texto poria 10A antes de 2A; a de Camelot não
        assertEquals(listOf("2A", "10A"), listOf("10A", "2A").sortedWith(Camelot.ordem))
    }
}
