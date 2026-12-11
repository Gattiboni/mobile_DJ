package dev.gattiboni.mobiledj.biblioteca

import java.io.File

/*
 * Tipos da biblioteca (CONTRATO.md §3.1 e §4.1). Congelados no fim da fase A: só o coordenador muda.
 * Kotlin puro, sem classe do Android.
 */

/** Formato do arquivo de música, pela extensão. */
enum class Formato {
    MP3, M4A, OUTRO;

    companion object {
        fun doCaminho(caminho: String): Formato = when (caminho.substringAfterLast('.', "").lowercase()) {
            "mp3" -> MP3
            "m4a", "mp4", "aac", "alac" -> M4A
            else -> OUTRO
        }
    }
}

/** Uma faixa da biblioteca. Campo ausente é texto vazio (ou nulo, nos números). */
data class FaixaBiblioteca(
    /** Caminho relativo à raiz do volume, com barra normal ('/'). Identifica a faixa. */
    val caminho: String,
    val titulo: String = "",
    val artista: String = "",
    val album: String = "",
    /** Tom como veio do banco (notação musical, ex. "Fm"). */
    val tomOriginal: String = "",
    /** Tom em Camelot (1A..12B); fora da tabela, o texto original (D20). */
    val tomCamelot: String = "",
    /** BPM do banco; nulo se ausente ou ilegível. */
    val bpmBanco: Double? = null,
    /** Duração em segundos; nula se ausente ou ilegível. */
    val duracaoS: Double? = null,
    val comentario: String = "",
    val formato: Formato = Formato.doCaminho(caminho),
)

/** Um crate: nome e caminhos, na ordem do Serato. */
data class Crate(val nome: String, val caminhos: List<String>)

/** Marcador do grid: posição em segundos; o último traz o BPM. */
data class Marcador(val posicaoS: Double, val bpm: Double? = null)

/** Grid lido do arquivo. Vazio quando o arquivo não traz grid ou traz a marca vazia. */
data class Grid(val marcadores: List<Marcador>) {
    val vazio: Boolean get() = marcadores.isEmpty()

    companion object {
        val VAZIO = Grid(emptyList())
    }
}

/** Um volume montado (pendrive): raiz absoluta e nome para mostrar. */
data class Volume(val raiz: String, val nome: String)

/** Contagens da leitura (§3.1). */
data class ContagensLeitura(val faixas: Int, val crates: Int, val registrosPulados: Int)

/** Biblioteca lida de um volume (§3.1). "Todas as faixas" é [faixas], na ordem do banco. */
data class BibliotecaLida(
    val volume: Volume,
    val faixas: List<FaixaBiblioteca>,
    val crates: List<Crate>,
    val contagens: ContagensLeitura,
)

/** As sete colunas fixas da tabela (LB-03), nesta ordem. */
enum class Coluna { SONG, KEY, BPM, ARTIST, LENGTH, COMMENT, ALBUM }

enum class Sentido { CRESCENTE, DECRESCENTE }

/**
 * Fonte de biblioteca plugável (D06). Só o Serato é implementado.
 * [Extensão] outra fonte, como a do rekordbox, entra como outra classe atrás desta interface.
 * Nenhuma operação escreve no volume.
 */
interface FonteBiblioteca {
    /** Nome curto da fonte, para a tela. */
    val nome: String

    /** "Achar bibliotecas": para cada raiz, se ela tem biblioteca desta fonte. */
    fun acharBibliotecas(raizes: List<File>): Map<File, Boolean>

    /** "Ler biblioteca": registro truncado ou campo desconhecido é pulado e contado, sem derrubar a leitura. */
    fun lerBiblioteca(volume: Volume): BibliotecaLida

    /** "Ler grid" de um arquivo de música. [Grid.VAZIO] se não houver. */
    fun lerGrid(arquivo: File): Grid
}
