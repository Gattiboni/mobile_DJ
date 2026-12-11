package dev.gattiboni.mobiledj.tela

import dev.gattiboni.mobiledj.biblioteca.Coluna
import dev.gattiboni.mobiledj.biblioteca.FaixaBiblioteca
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToLong

/**
 * Contas da tabela da biblioteca (LB-03 a LB-05) e da lista de crates. Kotlin puro.
 *
 * Colunas fixas, na ordem de [Coluna]: Song, Key, BPM, Artist, Length, Comment, Album, com as
 * larguras do mock (27, 5, 5, 18, 7, 24 e 14 por cento).
 */
object ContasTabela {

    /** Larguras em porcentagem, na ordem de [Coluna.entries] (mock, `COLS`). */
    val PESOS = intArrayOf(27, 5, 5, 18, 7, 24, 14)

    /** Títulos do cabeçalho, como no mock e no Serato. */
    val TITULOS = arrayOf("Song", "Key", "BPM", "Artist", "Length", "Comment", "Album")

    /**
     * Preenche [bordas] (tamanho 8) com o x de início de cada coluna e, no fim, a largura.
     */
    fun bordas(largura: Float, bordas: FloatArray) {
        var soma = 0
        bordas[0] = 0f
        for (i in PESOS.indices) {
            soma += PESOS[i]
            bordas[i + 1] = largura * soma / 100f
        }
    }

    /** Coluna sob o x dado, ou nulo fora da tabela. */
    fun colunaNoX(x: Float, largura: Float): Coluna? {
        if (x < 0f || x >= largura || largura <= 0f) return null
        var soma = 0
        for (i in PESOS.indices) {
            soma += PESOS[i]
            if (x < largura * soma / 100f) return Coluna.entries[i]
        }
        return Coluna.entries.last()
    }

    // ------------------------------------------------------------ rolagem

    /** Altura de todas as linhas juntas. */
    fun alturaTotal(total: Int, alturaLinha: Float): Float = total * alturaLinha

    /** Rolagem dentro do possível: de 0 até o conteúdo menos a janela. */
    fun limitar(rolagem: Float, alturaJanela: Float, alturaLinha: Float, total: Int): Float {
        val max = (alturaTotal(total, alturaLinha) - alturaJanela).coerceAtLeast(0f)
        return rolagem.coerceIn(0f, max)
    }

    /** Primeira linha que aparece, mesmo em parte. */
    fun primeiraVisivel(rolagem: Float, alturaLinha: Float): Int =
        floor(rolagem / alturaLinha).toInt().coerceAtLeast(0)

    /** Última linha que aparece, mesmo em parte; -1 sem linhas. */
    fun ultimaVisivel(rolagem: Float, alturaJanela: Float, alturaLinha: Float, total: Int): Int {
        if (total <= 0) return -1
        val u = ceil((rolagem + alturaJanela) / alturaLinha).toInt() - 1
        return u.coerceIn(0, total - 1)
    }

    /**
     * Menor rolagem que deixa a linha [indice] inteira na janela (LB-05: a seleção fica visível).
     * Linha já visível: a rolagem não muda. Índice fora da tabela: não muda.
     */
    fun rolagemParaMostrar(indice: Int, rolagem: Float, alturaJanela: Float, alturaLinha: Float, total: Int): Float {
        if (indice < 0 || indice >= total) return rolagem
        val topo = indice * alturaLinha
        val base = topo + alturaLinha
        var r = rolagem
        if (topo < r) r = topo
        else if (base > r + alturaJanela) r = base - alturaJanela
        return limitar(r, alturaJanela, alturaLinha, total)
    }

    /** Linha sob o y (y medido do topo da janela), ou -1. */
    fun linhaNoY(y: Float, rolagem: Float, alturaLinha: Float, total: Int): Int {
        if (y < 0f) return -1
        val i = floor((y + rolagem) / alturaLinha).toInt()
        return if (i in 0 until total) i else -1
    }

    // ------------------------------------------------------------ células

    /**
     * Texto da célula, a partir só do que a [FaixaBiblioteca] traz (campo ausente: vazio).
     * BPM do banco com uma casa só quando não é inteiro; duração em "mm:ss".
     * A marca "sem grid" (LB-06) não sai daqui: a faixa da biblioteca não diz se tem grid.
     */
    fun texto(faixa: FaixaBiblioteca, coluna: Coluna): String = when (coluna) {
        Coluna.SONG -> faixa.titulo
        Coluna.KEY -> faixa.tomCamelot
        Coluna.BPM -> bpmBanco(faixa.bpmBanco)
        Coluna.ARTIST -> faixa.artista
        Coluna.LENGTH -> faixa.duracaoS?.let { Formatos.duracao(it) } ?: ""
        Coluna.COMMENT -> faixa.comentario
        Coluna.ALBUM -> faixa.album
    }

    /** "128" ou "127.5"; nulo ou não positivo: vazio. */
    fun bpmBanco(bpm: Double?): String {
        if (bpm == null || !(bpm > 0.0)) return ""
        val decimos = (bpm * 10).roundToLong()
        return if (decimos % 10 == 0L) (decimos / 10).toString() else "${decimos / 10}.${decimos % 10}"
    }
}
