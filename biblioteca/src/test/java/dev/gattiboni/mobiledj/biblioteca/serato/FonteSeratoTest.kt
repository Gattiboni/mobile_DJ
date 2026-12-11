package dev.gattiboni.mobiledj.biblioteca.serato

import dev.gattiboni.mobiledj.biblioteca.Coluna
import dev.gattiboni.mobiledj.biblioteca.Grid
import dev.gattiboni.mobiledj.biblioteca.Ordenacao
import dev.gattiboni.mobiledj.biblioteca.Sentido
import dev.gattiboni.mobiledj.biblioteca.Volume
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileNotFoundException

/**
 * A fonte inteira contra um volume montado em src/test/resources/volume: o banco e três crates reais do
 * pendrive, e dois "arquivos de música" que são só a tag real (mp3) e o `moov` real (m4a).
 */
class FonteSeratoTest {

    private val raiz: File = File(javaClass.getResource("/volume/_Serato_/database V2")!!.toURI()).parentFile.parentFile
    private val fonte = FonteSerato()
    private val bib by lazy { fonte.lerBiblioteca(Volume(raiz.absolutePath, "TESTE")) }

    @Test
    fun achaBibliotecas() {
        val semSerato = File(raiz, "teste")
        val r = fonte.acharBibliotecas(listOf(raiz, semSerato, File(raiz, "nao existe")))
        assertEquals(mapOf(raiz to true, semSerato to false, File(raiz, "nao existe") to false), r)
        assertEquals("Serato", fonte.nome)
    }

    @Test
    fun leABibliotecaInteira() {
        assertEquals("TESTE", bib.volume.nome)
        assertEquals(587, bib.faixas.size)
        assertEquals(587, bib.contagens.faixas)
        assertEquals(3, bib.contagens.crates)
        assertEquals(0, bib.contagens.registrosPulados)
        // Crates em ordem alfabética do nome, faixas na ordem do arquivo.
        assertEquals(listOf("ACID HOUSE", "Heavy House", "Quarantine 20202803"), bib.crates.map { it.nome })
        assertEquals(listOf(34, 265, 1), bib.crates.map { it.caminhos.size })
        // "Todas as faixas" é o banco inteiro: todo caminho de crate está nele.
        val todas = bib.faixas.map { it.caminho }.toSet()
        assertTrue(bib.crates.all { c -> c.caminhos.all { it in todas } })
    }

    @Test
    fun ordenacaoDaBibliotecaRealPorKey() {
        val ord = Ordenacao.ordenar(bib.faixas, Coluna.KEY, Sentido.CRESCENTE)
        val pos = ord.map { requireNotNull(dev.gattiboni.mobiledj.biblioteca.Camelot.posicao(it.tomCamelot)) }
        assertEquals(pos.sorted(), pos)
        assertEquals(587, ord.size)
        assertEquals(bib.faixas.toSet(), ord.toSet())
        // Estável: dentro do mesmo tom, a ordem do banco.
        val indice = bib.faixas.withIndex().associate { it.value.caminho to it.index }
        for (i in 1 until ord.size) {
            if (ord[i].tomCamelot == ord[i - 1].tomCamelot) assertTrue(indice[ord[i].caminho]!! > indice[ord[i - 1].caminho]!!)
        }
    }

    @Test
    fun volumeSemBibliotecaLanca() {
        try {
            fonte.lerBiblioteca(Volume(File(raiz, "teste").absolutePath, "x"))
            throw AssertionError("deveria lançar")
        } catch (_: FileNotFoundException) {
        }
    }

    @Test
    fun gridDoMp3EDoM4a() {
        val mp3 = fonte.lerGrid(File(raiz, "ACID HOUSE/303 AM.mp3"))
        assertEquals(1, mp3.marcadores.size)
        assertEquals(0.0670, mp3.marcadores[0].posicaoS, 0.0005)
        assertEquals(89.82, mp3.marcadores[0].bpm!!, 0.005)

        val m4a = fonte.lerGrid(File(raiz, "teste/do you love me.m4a"))
        assertEquals(1.0529, m4a.marcadores[0].posicaoS, 0.0005)
        assertEquals(127.0, m4a.marcadores[0].bpm!!, 0.005)
    }

    @Test
    fun gridAusenteViraVazio() {
        assertEquals(Grid.VAZIO, fonte.lerGrid(File(raiz, "nao existe.mp3")))
        assertEquals(Grid.VAZIO, fonte.lerGrid(File(raiz, "_Serato_/database V2"))) // formato não suportado
        assertTrue(fonte.lerGridDetalhado(File(raiz, "_Serato_/database V2")) is ResultadoGrid.Erro)
        assertFalse(fonte.lerGrid(File(raiz, "ACID HOUSE/303 AM.mp3")).vazio)
    }
}
