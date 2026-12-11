package dev.gattiboni.mobiledj.biblioteca

import java.text.Collator
import java.util.Locale

/*
 * Operações da §4.1 que não dependem da fonte: converter tom e ordenar.
 * Assinaturas congeladas na fase A. Corpos da trilha biblioteca (Camelot portado da bancada, T2).
 */

object Camelot {

    /** Tom em notação musical para Camelot (D20). Sustenido e bemol, como o banco do Serato mistura. */
    private val tabela: Map<String, String> = buildMap {
        fun m(c: String, vararg tons: String) = tons.forEach { put(it, c) }
        m("1A", "Abm", "G#m"); m("1B", "B", "Cb")
        m("2A", "Ebm", "D#m"); m("2B", "F#", "Gb")
        m("3A", "Bbm", "A#m"); m("3B", "Db", "C#")
        m("4A", "Fm"); m("4B", "Ab", "G#")
        m("5A", "Cm"); m("5B", "Eb", "D#")
        m("6A", "Gm"); m("6B", "Bb", "A#")
        m("7A", "Dm"); m("7B", "F")
        m("8A", "Am"); m("8B", "C")
        m("9A", "Em"); m("9B", "G")
        m("10A", "Bm"); m("10B", "D")
        m("11A", "F#m", "Gbm"); m("11B", "A")
        m("12A", "C#m", "Dbm"); m("12B", "E")
    }

    /** Todos os tons da tabela, com o Camelot de cada um. */
    val todos: Map<String, String> get() = tabela

    /** "Converter tom": texto do tom (ex. "Fm", "G#m") para Camelot (ex. "4A"); fora da tabela, o texto original. */
    fun converter(tom: String): String = tabela[tom.trim()] ?: tom

    /** true se [tom] está na tabela (aceita espaços em volta). */
    fun naTabela(tom: String): Boolean = tabela.containsKey(tom.trim())

    private val regex = Regex("^(\\d{1,2})([AB])$")

    /** Posição na ordem 1A, 1B, 2A, 2B ... 12B (0 a 23); nulo se o texto não for Camelot. */
    fun posicao(camelot: String): Int? {
        val r = regex.find(camelot.trim().uppercase()) ?: return null
        val n = r.groupValues[1].toInt()
        if (n !in 1..12) return null
        return (n - 1) * 2 + if (r.groupValues[2] == "A") 0 else 1
    }
}

object Ordenacao {
    /**
     * "Ordenar": devolve uma lista nova, ordenada por [coluna] no [sentido]. Coluna KEY em ordem Camelot
     * (1A, 1B, 2A ... 12B; D20). Números como número. Vazios no fim, nos dois sentidos.
     * A ordenação é estável: empates mantêm a ordem de entrada.
     *
     * Detalhes: texto sem diferença de maiúscula, com a letra acentuada junto da sem acento (Collator);
     * na KEY, tom fora da tabela vem depois dos Camelot e antes dos vazios, nos dois sentidos,
     * ordenado como texto.
     */
    fun ordenar(faixas: List<FaixaBiblioteca>, coluna: Coluna, sentido: Sentido): List<FaixaBiblioteca> {
        val texto = comparadorTexto()
        fun <T> noSentido(c: Comparator<T>): Comparator<T> = if (sentido == Sentido.CRESCENTE) c else c.reversed()

        val vazias = faixas.filter { vazia(it, coluna) }
        val cheias = faixas.filter { !vazia(it, coluna) }
        if (coluna == Coluna.KEY) {
            val (camelot, fora) = cheias.partition { Camelot.posicao(it.tomCamelot) != null }
            val porPosicao = noSentido(compareBy<FaixaBiblioteca> { Camelot.posicao(it.tomCamelot)!! })
            val porTexto = noSentido(Comparator<FaixaBiblioteca> { a, b -> texto.compare(a.tomCamelot, b.tomCamelot) })
            return camelot.sortedWith(porPosicao) + fora.sortedWith(porTexto) + vazias
        }
        val cmp: Comparator<FaixaBiblioteca> = when (coluna) {
            Coluna.SONG -> Comparator { a, b -> texto.compare(a.titulo, b.titulo) }
            Coluna.ARTIST -> Comparator { a, b -> texto.compare(a.artista, b.artista) }
            Coluna.ALBUM -> Comparator { a, b -> texto.compare(a.album, b.album) }
            Coluna.COMMENT -> Comparator { a, b -> texto.compare(a.comentario, b.comentario) }
            Coluna.BPM -> compareBy { it.bpmBanco!! }
            Coluna.LENGTH -> compareBy { it.duracaoS!! }
            Coluna.KEY -> error("tratada acima")
        }
        return cheias.sortedWith(noSentido(cmp)) + vazias
    }

    /** Collator sem diferença de maiúscula; um por chamada (o Collator não é seguro entre linhas). */
    private fun comparadorTexto(): Comparator<String> {
        val c = Collator.getInstance(Locale.ROOT)
        c.strength = Collator.SECONDARY
        return Comparator { a, b -> c.compare(a.trim(), b.trim()) }
    }

    private fun vazia(f: FaixaBiblioteca, c: Coluna): Boolean = when (c) {
        Coluna.SONG -> f.titulo.isBlank()
        Coluna.ARTIST -> f.artista.isBlank()
        Coluna.ALBUM -> f.album.isBlank()
        Coluna.COMMENT -> f.comentario.isBlank()
        Coluna.BPM -> f.bpmBanco == null || f.bpmBanco.isNaN()
        Coluna.LENGTH -> f.duracaoS == null || f.duracaoS.isNaN()
        Coluna.KEY -> f.tomCamelot.isBlank()
    }
}
