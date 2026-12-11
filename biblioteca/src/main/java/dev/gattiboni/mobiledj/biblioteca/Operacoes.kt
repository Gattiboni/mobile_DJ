package dev.gattiboni.mobiledj.biblioteca

/*
 * Operações da §4.1 que não dependem da fonte: converter tom e ordenar.
 * Assinaturas congeladas na fase A. O corpo é da trilha biblioteca (a casca abaixo já funciona
 * no básico, para o controle poder testar em paralelo).
 */

object Camelot {
    /** "Converter tom": texto do tom (ex. "Fm", "G#m") para Camelot (ex. "4A"); fora da tabela, o texto original. */
    fun converter(tom: String): String = tom
}

object Ordenacao {
    /**
     * "Ordenar": devolve uma lista nova, ordenada por [coluna] no [sentido]. Coluna KEY em ordem Camelot
     * (1A, 1B, 2A ... 12B; D20). Números como número. Vazios no fim, nos dois sentidos.
     * A ordenação é estável: empates mantêm a ordem de entrada.
     */
    fun ordenar(faixas: List<FaixaBiblioteca>, coluna: Coluna, sentido: Sentido): List<FaixaBiblioteca> {
        val cheias = faixas.filter { !vazia(it, coluna) }
        val vazias = faixas.filter { vazia(it, coluna) }
        val cmp: Comparator<FaixaBiblioteca> = when (coluna) {
            Coluna.SONG -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.titulo }
            Coluna.ARTIST -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.artista }
            Coluna.ALBUM -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.album }
            Coluna.COMMENT -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.comentario }
            Coluna.BPM -> compareBy { it.bpmBanco ?: 0.0 }
            Coluna.LENGTH -> compareBy { it.duracaoS ?: 0.0 }
            Coluna.KEY -> compareBy { chaveCamelot(it.tomCamelot) }
        }
        val ordenadas = cheias.sortedWith(if (sentido == Sentido.CRESCENTE) cmp else cmp.reversed())
        return ordenadas + vazias
    }

    private fun vazia(f: FaixaBiblioteca, c: Coluna): Boolean = when (c) {
        Coluna.SONG -> f.titulo.isBlank()
        Coluna.ARTIST -> f.artista.isBlank()
        Coluna.ALBUM -> f.album.isBlank()
        Coluna.COMMENT -> f.comentario.isBlank()
        Coluna.BPM -> f.bpmBanco == null
        Coluna.LENGTH -> f.duracaoS == null
        Coluna.KEY -> f.tomCamelot.isBlank()
    }

    /** 1A=0, 1B=1, 2A=2 ... 12B=23; fora da tabela vai depois dos válidos. */
    private fun chaveCamelot(t: String): Int {
        val s = t.trim().uppercase()
        val letra = s.lastOrNull() ?: return 1000
        val n = s.dropLast(1).toIntOrNull() ?: return 1000
        if (n !in 1..12 || (letra != 'A' && letra != 'B')) return 1000
        return (n - 1) * 2 + if (letra == 'A') 0 else 1
    }
}
