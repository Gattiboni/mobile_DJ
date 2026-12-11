package dev.gattiboni.bancada.t2

import java.io.File
import java.io.RandomAccessFile

/**
 * Fonte de biblioteca do Serato (D06, D18): lê `_Serato_/database V2`, `_Serato_/Subcrates/` e o grid
 * dentro de cada arquivo de música. Só leitura: nada é escrito no volume.
 * Usa apenas java.io, sem classe do Android.
 */
class FonteSerato(val raizVolume: File, val pastaSerato: File) : FonteBiblioteca {

    override val nome: String = "Serato"

    override fun lerBiblioteca(): Biblioteca {
        val banco = LeitorBancoSerato.ler(File(pastaSerato, ARQUIVO_BANCO).readBytes())
        val arquivos = File(pastaSerato, PASTA_CRATES).listFiles { f -> f.isFile && f.name.endsWith(".crate", ignoreCase = true) }
            ?.sortedBy { it.name.lowercase() } ?: emptyList()
        val crates = ArrayList<Crate>()
        val erros = ArrayList<Pair<String, String>>()
        var truncados = 0
        for (a in arquivos) {
            val nome = LeitorCrateSerato.nomeDoArquivo(a.name)
            try {
                val r = LeitorCrateSerato.ler(nome, a.readBytes())
                crates += r.crate
                truncados += r.truncados
            } catch (e: Exception) {
                erros += nome to "${e.javaClass.simpleName}: ${e.message}"
            }
        }
        return Biblioteca(banco.faixas, crates, banco, truncados, erros)
    }

    fun arquivo(faixa: Faixa): File = File(raizVolume, faixa.caminho)

    override fun lerGrid(faixa: Faixa): ResultadoGrid {
        val f = arquivo(faixa)
        if (!f.isFile) return ResultadoGrid.Erro("arquivo nao encontrado")
        return try {
            RandomAccessFile(f, "r").use { raf ->
                val bytes = BytesDeArquivo(raf)
                when (faixa.formato) {
                    "mp3" -> LeitorGridSerato.deMp3(bytes)
                    "m4a", "mp4", "aac", "alac" -> LeitorGridSerato.deM4a(bytes)
                    else -> ResultadoGrid.Erro("formato nao suportado: ${faixa.formato}")
                }
            }
        } catch (e: Exception) {
            ResultadoGrid.Erro("${e.javaClass.simpleName}: ${e.message}")
        }
    }

    companion object {
        const val PASTA = "_Serato_"
        const val ARQUIVO_BANCO = "database V2"
        const val PASTA_CRATES = "Subcrates"

        /** Procura `_Serato_` (com o banco dentro) na raiz do volume. */
        fun encontrar(raizVolume: File): FonteSerato? {
            val pasta = raizVolume.listFiles()?.firstOrNull { it.isDirectory && it.name.equals(PASTA, ignoreCase = true) }
                ?: return null
            if (!File(pasta, ARQUIVO_BANCO).isFile) return null
            return FonteSerato(raizVolume, pasta)
        }
    }
}
