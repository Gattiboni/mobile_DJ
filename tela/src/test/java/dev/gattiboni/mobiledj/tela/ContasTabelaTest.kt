package dev.gattiboni.mobiledj.tela

import dev.gattiboni.mobiledj.biblioteca.Coluna
import dev.gattiboni.mobiledj.biblioteca.FaixaBiblioteca
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContasTabelaTest {

    @Test
    fun seteColunasNaOrdemFixaComAsLargurasDoMock() {
        assertEquals(Coluna.entries.size, ContasTabela.PESOS.size)
        assertEquals(100, ContasTabela.PESOS.sum())
        assertEquals(listOf("Song", "Key", "BPM", "Artist", "Length", "Comment", "Album"), ContasTabela.TITULOS.toList())
        val b = FloatArray(8)
        ContasTabela.bordas(1000f, b)
        assertEquals(listOf(0f, 270f, 320f, 370f, 550f, 620f, 860f, 1000f), b.toList())
    }

    @Test
    fun colunaSobOToque() {
        assertEquals(Coluna.SONG, ContasTabela.colunaNoX(0f, 1000f))
        assertEquals(Coluna.SONG, ContasTabela.colunaNoX(269f, 1000f))
        assertEquals(Coluna.KEY, ContasTabela.colunaNoX(270f, 1000f))
        assertEquals(Coluna.BPM, ContasTabela.colunaNoX(330f, 1000f))
        assertEquals(Coluna.COMMENT, ContasTabela.colunaNoX(700f, 1000f))
        assertEquals(Coluna.ALBUM, ContasTabela.colunaNoX(999f, 1000f))
        assertNull(ContasTabela.colunaNoX(1000f, 1000f))
        assertNull(ContasTabela.colunaNoX(-1f, 1000f))
    }

    @Test
    fun linhasVisiveis() {
        // Linhas de 30, janela de 300, rolagem 45: aparecem da 1 (em parte) à 11 (em parte).
        assertEquals(1, ContasTabela.primeiraVisivel(45f, 30f))
        assertEquals(11, ContasTabela.ultimaVisivel(45f, 300f, 30f, 500))
        assertEquals(0, ContasTabela.primeiraVisivel(0f, 30f))
        assertEquals(9, ContasTabela.ultimaVisivel(0f, 300f, 30f, 500))
        assertEquals(4, ContasTabela.ultimaVisivel(0f, 300f, 30f, 5))
        assertEquals(-1, ContasTabela.ultimaVisivel(0f, 300f, 30f, 0))
    }

    @Test
    fun selecaoSempreVisivel() {
        // Já visível: não rola.
        assertEquals(0f, ContasTabela.rolagemParaMostrar(3, 0f, 300f, 30f, 500), 0f)
        // Abaixo da janela: rola o mínimo para a linha ficar inteira embaixo.
        assertEquals(330f - 300f + 30f, ContasTabela.rolagemParaMostrar(11, 0f, 300f, 30f, 500), 1e-4f)
        // Acima da janela: a linha fica no topo.
        assertEquals(60f, ContasTabela.rolagemParaMostrar(2, 900f, 300f, 30f, 500), 0f)
        // Última linha: não passa do fim do conteúdo.
        assertEquals(500 * 30f - 300f, ContasTabela.rolagemParaMostrar(499, 0f, 300f, 30f, 500), 0f)
        // Sem seleção: não muda.
        assertEquals(123f, ContasTabela.rolagemParaMostrar(-1, 123f, 300f, 30f, 500), 0f)
    }

    @Test
    fun limitarELinhaNoToque() {
        assertEquals(0f, ContasTabela.limitar(-10f, 300f, 30f, 500), 0f)
        assertEquals(14_700f, ContasTabela.limitar(1e6f, 300f, 30f, 500), 0f)
        assertEquals(0f, ContasTabela.limitar(50f, 300f, 30f, 5), 0f)  // cabe tudo
        assertEquals(3, ContasTabela.linhaNoY(15f, 75f, 30f, 500))
        assertEquals(-1, ContasTabela.linhaNoY(200f, 0f, 30f, 5))
        assertEquals(-1, ContasTabela.linhaNoY(-1f, 0f, 30f, 5))
    }

    @Test
    fun textoDasCelulasVemSoDaFaixaDaBiblioteca() {
        val f = FaixaBiblioteca(
            caminho = "Music/a.mp3", titulo = "Kawasaki", artista = "2000 And One", album = "K",
            tomCamelot = "1A", bpmBanco = 128.0, duracaoS = 413.0, comentario = "YES",
        )
        assertEquals("Kawasaki", ContasTabela.texto(f, Coluna.SONG))
        assertEquals("1A", ContasTabela.texto(f, Coluna.KEY))
        assertEquals("128", ContasTabela.texto(f, Coluna.BPM))
        assertEquals("2000 And One", ContasTabela.texto(f, Coluna.ARTIST))
        assertEquals("06:53", ContasTabela.texto(f, Coluna.LENGTH))
        assertEquals("YES", ContasTabela.texto(f, Coluna.COMMENT))
        assertEquals("K", ContasTabela.texto(f, Coluna.ALBUM))
        val vazia = FaixaBiblioteca(caminho = "x.m4a")
        for (c in Coluna.entries) assertEquals("", ContasTabela.texto(vazia, c))
    }

    @Test
    fun bpmDoBanco() {
        assertEquals("127.5", ContasTabela.bpmBanco(127.5))
        assertEquals("128", ContasTabela.bpmBanco(127.98))
        assertEquals("", ContasTabela.bpmBanco(null))
        assertEquals("", ContasTabela.bpmBanco(0.0))
    }
}
