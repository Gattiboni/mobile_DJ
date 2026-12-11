package dev.gattiboni.bancada.comum

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.time.LocalDateTime

class RelatorioTest {

    private fun arquivoTemporario(): File {
        val pasta = Files.createTempDirectory("relatorio").toFile()
        pasta.deleteOnExit()
        return File(pasta, "tx_relatorio.txt")
    }

    @Test
    fun duasSessoesFicamNoArquivo() {
        val f = arquivoTemporario()
        val a = ArquivoRelatorio(f)
        a.abrirSessao(ArquivoRelatorio.cabecalhoSessao("TX", LocalDateTime.of(2030, 1, 2, 3, 4, 5)))
        a.acrescentar(listOf("TX primeira"))
        // Segunda abertura do teste: objeto novo sobre o mesmo arquivo.
        val b = ArquivoRelatorio(f)
        b.abrirSessao(ArquivoRelatorio.cabecalhoSessao("TX", LocalDateTime.of(2030, 1, 2, 6, 7, 8)))
        b.acrescentar(listOf("TX segunda"))

        val linhas = f.readLines()
        assertEquals(
            listOf(
                "TX ===== sessao 2030-01-02 03:04:05 =====",
                "TX primeira",
                "",
                "TX ===== sessao 2030-01-02 06:07:08 =====",
                "TX segunda",
            ),
            linhas,
        )
    }

    @Test
    fun arquivoQueJaExisteNaoEApagado() {
        val f = arquivoTemporario()
        f.writeText("conteudo antigo\n")
        ArquivoRelatorio(f).abrirSessao(listOf("TX cabecalho"))
        val linhas = f.readLines()
        assertEquals("conteudo antigo", linhas[0])
        assertTrue(linhas.contains("TX cabecalho"))
    }
}
