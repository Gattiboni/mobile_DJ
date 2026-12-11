package dev.gattiboni.mobiledj.tela

/**
 * Contas da visão geral da faixa (TL-03) e das escalas da onda. Kotlin puro.
 */
object ContasVisaoGeral {

    /** Fração da faixa sob o toque, de 0 a 1. */
    fun fracaoDoToque(x: Float, largura: Float): Float {
        if (largura <= 0f) return 0f
        return (x / largura).coerceIn(0f, 1f)
    }

    /**
     * Reduz a visão geral a [n] barras: cada barra pega o máximo das colunas que caem nela, sem
     * repetir coluna; com menos colunas que barras, cada barra pega a coluna mais próxima.
     * Preenche [destino] (tamanho >= n) com valores de 0 a 1.
     */
    fun barras(visaoGeral: FloatArray, n: Int, destino: FloatArray) {
        val m = visaoGeral.size
        for (i in 0 until n) {
            if (m == 0) { destino[i] = 0f; continue }
            var c0 = (i.toLong() * m / n).toInt()
            var c1 = ((i + 1).toLong() * m / n).toInt()
            if (c1 <= c0) c1 = c0 + 1
            if (c0 >= m) c0 = m - 1
            if (c1 > m) c1 = m
            var v = 0f
            for (c in c0 until c1) if (visaoGeral[c] > v) v = visaoGeral[c]
            destino[i] = v.coerceIn(0f, 1f)
        }
    }

    /** Maior valor da série (0 se vazia). */
    fun pico(serie: FloatArray): Float {
        var p = 0f
        for (v in serie) if (v > p) p = v
        return p
    }

    /**
     * Escala de uma banda da onda: cada banda é normalizada pelo seu pico na faixa, como na bancada,
     * com piso de 5% do maior pico das três para uma banda quase vazia não virar ruído gigante.
     * Devolve o fator que leva a amplitude à fração [altura] da meia altura.
     */
    fun escalaBanda(picoBanda: Float, maiorPico: Float, altura: Float): Float {
        val piso = maxOf(maiorPico * 0.05f, 1e-4f)
        return altura / maxOf(picoBanda, piso)
    }
}
