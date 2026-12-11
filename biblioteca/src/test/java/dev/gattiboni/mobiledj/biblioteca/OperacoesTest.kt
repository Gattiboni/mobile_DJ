package dev.gattiboni.mobiledj.biblioteca

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OperacoesTest {

    /** A tabela inteira (D20). */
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
    fun camelotTabelaInteira() {
        for ((tom, cam) in esperado) assertEquals(tom, cam, Camelot.converter(tom))
        assertEquals(esperado, Camelot.todos)
        assertEquals(24, esperado.values.toSet().size)
        assertEquals("4A", Camelot.converter(" Fm "))
    }

    @Test
    fun camelotForaDaTabelaDevolveOOriginal() {
        for (t in listOf("Fbm", "H", "fm", "Am/C", "", " x ")) {
            assertEquals(t, Camelot.converter(t))
            assertFalse(t, Camelot.naTabela(t))
        }
    }

    @Test
    fun camelotPosicao() {
        val sequencia = (1..12).flatMap { listOf("${it}A", "${it}B") }
        assertEquals((0 until 24).toList(), sequencia.map { Camelot.posicao(it) })
        assertEquals(0, Camelot.posicao(" 1a "))
        for (t in listOf("", "13A", "0B", "4C", "Fm", "A4")) assertNull(t, Camelot.posicao(t))
    }

    private fun f(caminho: String, titulo: String = "", tom: String = "", bpm: Double? = null, dur: Double? = null,
                  artista: String = "", album: String = "", comentario: String = "") =
        FaixaBiblioteca(caminho, titulo = titulo, artista = artista, album = album, tomOriginal = tom,
            tomCamelot = if (tom.isEmpty()) "" else Camelot.converter(tom), bpmBanco = bpm, duracaoS = dur,
            comentario = comentario)

    private fun caminhos(l: List<FaixaBiblioteca>) = l.map { it.caminho }

    @Test
    fun keyEmOrdemCamelotNaoDeTexto() {
        // Bm = 10A, Ebm = 2A, B = 1B, Abm = 1A, E = 12B; "Xyz" fora da tabela; "" vazio.
        val l = listOf(f("bm", tom = "Bm"), f("vazio"), f("ebm", tom = "Ebm"), f("xyz", tom = "Xyz"),
            f("b", tom = "B"), f("abm", tom = "Abm"), f("e", tom = "E"), f("g#m", tom = "G#m"))
        assertEquals(listOf("abm", "g#m", "b", "ebm", "bm", "e", "xyz", "vazio"),
            caminhos(Ordenacao.ordenar(l, Coluna.KEY, Sentido.CRESCENTE)))
        // Decrescente: Camelot ao contrário, empate (1A) mantém a ordem de entrada; fora da tabela e vazio no fim.
        assertEquals(listOf("e", "bm", "ebm", "b", "abm", "g#m", "xyz", "vazio"),
            caminhos(Ordenacao.ordenar(l, Coluna.KEY, Sentido.DECRESCENTE)))
    }

    @Test
    fun numerosComoNumeroEVaziosNoFim() {
        val l = listOf(f("a", bpm = 128.0, dur = 600.0), f("b", bpm = 9.5, dur = 61.0), f("c"),
            f("d", bpm = 100.0, dur = 99.5), f("e", bpm = 100.0, dur = 7.0))
        assertEquals(listOf("b", "d", "e", "a", "c"), caminhos(Ordenacao.ordenar(l, Coluna.BPM, Sentido.CRESCENTE)))
        assertEquals(listOf("a", "d", "e", "b", "c"), caminhos(Ordenacao.ordenar(l, Coluna.BPM, Sentido.DECRESCENTE)))
        assertEquals(listOf("e", "b", "d", "a", "c"), caminhos(Ordenacao.ordenar(l, Coluna.LENGTH, Sentido.CRESCENTE)))
        assertEquals(listOf("a", "d", "b", "e", "c"), caminhos(Ordenacao.ordenar(l, Coluna.LENGTH, Sentido.DECRESCENTE)))
    }

    @Test
    fun textoSemMaiusculaEstavelEComAcento() {
        val l = listOf(f("1", titulo = "beta"), f("2", titulo = "Alfa"), f("3", titulo = ""), f("4", titulo = "alfa"),
            f("5", titulo = "Água"), f("6", titulo = "zebra"))
        assertEquals(listOf("5", "2", "4", "1", "6", "3"), caminhos(Ordenacao.ordenar(l, Coluna.SONG, Sentido.CRESCENTE)))
        assertEquals(listOf("6", "1", "2", "4", "5", "3"), caminhos(Ordenacao.ordenar(l, Coluna.SONG, Sentido.DECRESCENTE)))
    }

    @Test
    fun todasAsColunasDeTexto() {
        val l = listOf(f("x", artista = "b", album = "z", comentario = "m"), f("y", artista = "a", album = "y", comentario = ""))
        assertEquals(listOf("y", "x"), caminhos(Ordenacao.ordenar(l, Coluna.ARTIST, Sentido.CRESCENTE)))
        assertEquals(listOf("y", "x"), caminhos(Ordenacao.ordenar(l, Coluna.ALBUM, Sentido.CRESCENTE)))
        assertEquals(listOf("x", "y"), caminhos(Ordenacao.ordenar(l, Coluna.COMMENT, Sentido.DECRESCENTE)))
        // Lista nova: a de entrada não muda.
        val entrada = l.toList()
        Ordenacao.ordenar(l, Coluna.ARTIST, Sentido.CRESCENTE)
        assertEquals(entrada, l)
        assertTrue(Ordenacao.ordenar(emptyList(), Coluna.KEY, Sentido.CRESCENTE).isEmpty())
    }
}
