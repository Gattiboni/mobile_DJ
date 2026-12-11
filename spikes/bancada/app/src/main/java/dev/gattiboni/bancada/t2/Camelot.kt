package dev.gattiboni.bancada.t2

/** Conversão de tom em notação musical para Camelot, e ordem da coluna (D20). */
object Camelot {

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

    /** Camelot do tom, ou nulo se fora da tabela. Aceita espaços em volta. */
    fun converter(tom: String): String? = tabela[tom.trim()]

    /** Camelot para mostrar: o convertido, ou o original como veio se estiver fora da tabela. */
    fun mostrar(tom: String): String = converter(tom) ?: tom

    private val regex = Regex("^(\\d{1,2})([AB])$")

    /** Posição na ordem 1A, 1B, 2A, 2B ... 12B (0 a 23); nulo se não for Camelot. */
    fun posicao(camelot: String): Int? {
        val r = regex.find(camelot.trim()) ?: return null
        val n = r.groupValues[1].toInt()
        if (n !in 1..12) return null
        return (n - 1) * 2 + if (r.groupValues[2] == "A") 0 else 1
    }

    /** Ordem da coluna: Camelot em sequência; depois o que não é Camelot, por texto; vazio no fim. */
    val ordem: Comparator<String> = Comparator { a, b ->
        val ca = chave(a)
        val cb = chave(b)
        if (ca.first != cb.first) ca.first.compareTo(cb.first)
        else if (ca.second != cb.second) ca.second.compareTo(cb.second)
        else a.compareTo(b)
    }

    private fun chave(s: String): Pair<Int, Int> {
        if (s.isBlank()) return Pair(2, 0)
        val p = posicao(s) ?: return Pair(1, 0)
        return Pair(0, p)
    }
}
