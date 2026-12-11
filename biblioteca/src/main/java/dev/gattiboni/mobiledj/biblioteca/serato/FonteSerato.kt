package dev.gattiboni.mobiledj.biblioteca.serato

import dev.gattiboni.mobiledj.biblioteca.BibliotecaLida
import dev.gattiboni.mobiledj.biblioteca.ContagensLeitura
import dev.gattiboni.mobiledj.biblioteca.Crate
import dev.gattiboni.mobiledj.biblioteca.FonteBiblioteca
import dev.gattiboni.mobiledj.biblioteca.Formato
import dev.gattiboni.mobiledj.biblioteca.Grid
import dev.gattiboni.mobiledj.biblioteca.Volume
import java.io.File
import java.io.FileNotFoundException
import java.io.RandomAccessFile

/**
 * Fonte de biblioteca do Serato (D06, D18): lê `_Serato_/database V2`, os `.crate` de `_Serato_/Subcrates` e o grid
 * dentro de cada arquivo de música. Só leitura: nada é escrito no volume. Sem estado: uma instância serve
 * a todos os volumes e pode ser usada de várias linhas ao mesmo tempo.
 */
class FonteSerato : FonteBiblioteca {

    override val nome: String = "Serato"

    override fun acharBibliotecas(raizes: List<File>): Map<File, Boolean> =
        raizes.associateWith { pastaSerato(it) != null }

    /**
     * Lê a biblioteca do volume. "Todas as faixas" ([BibliotecaLida.faixas]) é o banco inteiro, na ordem da
     * primeira aparição de cada caminho, com os registros duplicados juntados (fica o primeiro completo).
     * Crates em ordem alfabética do nome, cada um com as faixas na ordem do arquivo.
     *
     * Registros pulados (§3.1): blocos truncados e blocos desconhecidos do banco, registros sem caminho,
     * blocos truncados e entradas sem caminho dos crates, e crates que não puderam ser lidos.
     * Campo de faixa que o leitor não usa não conta: o banco traz dezenas por faixa e eles são só ignorados.
     *
     * @throws FileNotFoundException se o volume não tem biblioteca do Serato (ver [acharBibliotecas]).
     * @throws java.io.IOException se o banco não puder ser lido (pendrive retirado, por exemplo).
     */
    override fun lerBiblioteca(volume: Volume): BibliotecaLida {
        val pasta = pastaSerato(File(volume.raiz))
            ?: throw FileNotFoundException("sem biblioteca do Serato em ${volume.raiz}")
        val banco = LeitorBancoSerato.ler(File(pasta, ARQUIVO_BANCO).readBytes())

        val arquivos = File(pasta, PASTA_CRATES)
            .listFiles { f -> f.isFile && f.name.endsWith(".crate", ignoreCase = true) && !f.name.startsWith("._") }
            ?.sortedBy { it.name.lowercase() } ?: emptyList()
        val crates = ArrayList<Crate>(arquivos.size)
        var puladosCrates = 0
        for (a in arquivos) {
            val nome = LeitorCrateSerato.nomeDoArquivo(a.name)
            try {
                val r = LeitorCrateSerato.ler(nome, a.readBytes())
                crates += r.crate
                puladosCrates += r.truncados + r.semCaminho
            } catch (e: Exception) {
                puladosCrates++
            }
        }
        return BibliotecaLida(
            volume = volume,
            faixas = banco.faixas,
            crates = crates,
            contagens = ContagensLeitura(
                faixas = banco.faixas.size,
                crates = crates.size,
                registrosPulados = banco.pulados + puladosCrates,
            ),
        )
    }

    /** Lê só a tag do começo (mp3) ou o átomo `moov` (m4a). [Grid.VAZIO] se não houver grid ou não for entendido. */
    override fun lerGrid(arquivo: File): Grid = lerGridDetalhado(arquivo).gridOuVazio

    internal fun lerGridDetalhado(arquivo: File): ResultadoGrid {
        if (!arquivo.isFile) return ResultadoGrid.Erro("arquivo nao encontrado")
        val formato = Formato.doCaminho(arquivo.name)
        if (formato == Formato.OUTRO) return ResultadoGrid.Erro("formato nao suportado: ${arquivo.name}")
        return try {
            RandomAccessFile(arquivo, "r").use { raf ->
                val bytes = BytesDeArquivo(raf)
                if (formato == Formato.MP3) LeitorGridSerato.deMp3(bytes) else LeitorGridSerato.deM4a(bytes)
            }
        } catch (e: Exception) {
            ResultadoGrid.Erro("${e.javaClass.simpleName}: ${e.message}")
        }
    }

    companion object {
        const val PASTA = "_Serato_"
        const val ARQUIVO_BANCO = "database V2"
        const val PASTA_CRATES = "Subcrates"

        /** A pasta `_Serato_` (sem diferença de maiúscula) na raiz, se tiver o banco dentro. */
        internal fun pastaSerato(raiz: File): File? {
            val pasta = raiz.listFiles()?.firstOrNull { it.isDirectory && it.name.equals(PASTA, ignoreCase = true) }
                ?: return null
            return if (File(pasta, ARQUIVO_BANCO).isFile) pasta else null
        }
    }
}
