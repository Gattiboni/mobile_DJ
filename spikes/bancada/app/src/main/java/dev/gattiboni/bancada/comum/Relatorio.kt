package dev.gattiboni.bancada.comum

import android.content.Context
import android.util.Log
import java.io.File
import java.io.FileWriter
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Relatório único da bancada. Cada linha sai em dois canais:
 *  - logcat, tag `BANCADA`, com o prefixo do teste ("T2 ...");
 *  - arquivo `<teste>_relatorio.txt` (ex.: `t2_relatorio.txt`) na pasta de arquivos externos do app.
 *
 * O arquivo nunca é apagado nem recriado: cada relatório criado (um por abertura do teste, no onCreate
 * da Activity) acrescenta um cabeçalho de sessão com data e hora, e as linhas seguem depois dele.
 * Seguro para chamar de qualquer linha, menos da linha de áudio.
 */
class Relatorio(context: Context, teste: String) {

    /** Prefixo do teste, em maiúsculas: "T2", "T3"... */
    val prefixo: String = teste.uppercase()

    /** Arquivo do relatório; é por ele (e pelo logcat) que o resultado sai do tablet. */
    val arquivo: File = File(
        context.getExternalFilesDir(null) ?: context.filesDir,
        "${teste.lowercase()}_relatorio.txt",
    )

    private val destino = ArquivoRelatorio(arquivo)
    private val trava = Any()

    init {
        val cab = ArquivoRelatorio.cabecalhoSessao(prefixo, LocalDateTime.now())
        synchronized(trava) {
            cab.forEach { if (it.isNotEmpty()) Log.i(TAG, it) }
            try {
                destino.abrirSessao(cab)
            } catch (e: Exception) {
                Log.e(TAG, "$prefixo falha ao gravar o relatorio: $e")
            }
        }
    }

    /** Registra uma linha (texto com quebras vira várias linhas, cada uma com o prefixo). */
    fun linha(texto: String) {
        val linhas = texto.lines().map { "$prefixo $it" }
        synchronized(trava) {
            linhas.forEach { Log.i(TAG, it) }
            try {
                destino.acrescentar(linhas)
            } catch (e: Exception) {
                Log.e(TAG, "$prefixo falha ao gravar o relatorio: $e")
            }
        }
    }

    companion object {
        const val TAG = "BANCADA"
    }
}

/**
 * Parte do relatório que só mexe no arquivo (Kotlin puro, testável na JVM).
 * Só acrescenta: nada do que já está no arquivo é apagado.
 */
class ArquivoRelatorio(val arquivo: File) {

    /** Acrescenta o cabeçalho de uma sessão nova, depois de uma linha em branco se já havia conteúdo. */
    fun abrirSessao(cabecalho: List<String>) {
        arquivo.parentFile?.mkdirs()
        val separar = arquivo.exists() && arquivo.length() > 0
        acrescentar(if (separar) listOf("") + cabecalho else cabecalho)
    }

    fun acrescentar(linhas: List<String>) {
        arquivo.parentFile?.mkdirs()
        FileWriter(arquivo, true).use { w -> linhas.forEach { w.write(it); w.write("\n") } }
    }

    companion object {
        private val FORMATO = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

        /** Linha do cabeçalho de sessão, já com o prefixo do teste. */
        fun cabecalhoSessao(prefixo: String, agora: LocalDateTime): List<String> =
            listOf("$prefixo ===== sessao ${agora.format(FORMATO)} =====")
    }
}
