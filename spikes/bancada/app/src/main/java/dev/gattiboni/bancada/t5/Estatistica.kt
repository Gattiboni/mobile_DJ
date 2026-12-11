package dev.gattiboni.bancada.t5

/**
 * Resumo de uma janela de medição do tempo por pedaço, calculado da diferença entre dois retratos
 * dos contadores e do histograma nativos (puro, testado na JVM).
 */
class Janela(
    val chamadas: Long,
    val mediaMs: Double,
    val p99Ms: Double,
    val maxMs: Double,
    /** Duração média do pedaço nesta janela, em ms (quadros / 44.100). */
    val pedacoMs: Double,
    val quadrosPorPedaco: Double,
    /** Pedaços cujo tempo passou da duração do pedaço (pela caixa do histograma). */
    val acimaDoPedaco: Long,
) {
    fun pct(ms: Double): Double = if (pedacoMs > 0) ms * 100.0 / pedacoMs else 0.0
}

/** Retrato dos números nativos num instante. */
class Retrato(val contadores: LongArray, val hist: IntArray, val larguraNs: Long, val decksNs: LongArray) {
    val chamadas get() = contadores[0]
    val somaNs get() = contadores[1]
    val somaQuadros get() = contadores[2]
}

object Estatistica {

    /**
     * Percentil q (0..1) do histograma: devolve a borda superior, em ns, da primeira caixa em que a
     * contagem acumulada alcança q do total (lado conservador). 0 se vazio.
     */
    fun percentilNs(hist: LongArray, larguraNs: Long, q: Double): Long {
        val total = hist.sum()
        if (total == 0L) return 0
        val alvo = kotlin.math.ceil(q * total).toLong().coerceAtLeast(1)
        var acum = 0L
        for (i in hist.indices) {
            acum += hist[i]
            if (acum >= alvo) return (i + 1) * larguraNs
        }
        return hist.size * larguraNs
    }

    /** Borda superior da maior caixa não vazia, em ns. 0 se vazio. */
    fun maximoNs(hist: LongArray, larguraNs: Long): Long {
        for (i in hist.indices.reversed()) if (hist[i] > 0) return (i + 1) * larguraNs
        return 0
    }

    /** Contagem das caixas cuja borda inferior já passa de [limiteNs]. */
    fun acimaDe(hist: LongArray, larguraNs: Long, limiteNs: Long): Long {
        var n = 0L
        for (i in hist.indices) if (i * larguraNs >= limiteNs) n += hist[i]
        return n
    }

    fun diferenca(depois: IntArray, antes: IntArray): LongArray =
        LongArray(depois.size) { (depois[it].toLong() - antes[it].toLong()).coerceAtLeast(0) }

    /**
     * Janela entre dois retratos. [maxExatoNs]: máximo exato medido na janela, se houver
     * (senão usa a caixa do histograma). [taxa] em Hz.
     */
    fun janela(antes: Retrato, depois: Retrato, taxa: Int, maxExatoNs: Long? = null): Janela {
        val chamadas = depois.chamadas - antes.chamadas
        val somaNs = depois.somaNs - antes.somaNs
        val quadros = depois.somaQuadros - antes.somaQuadros
        val h = diferenca(depois.hist, antes.hist)
        val largura = depois.larguraNs
        val qPorPedaco = if (chamadas > 0) quadros.toDouble() / chamadas else 0.0
        val pedacoMs = qPorPedaco * 1000.0 / taxa
        val maxNs = maxExatoNs ?: maximoNs(h, largura)
        return Janela(
            chamadas = chamadas,
            mediaMs = if (chamadas > 0) somaNs / 1e6 / chamadas else 0.0,
            p99Ms = percentilNs(h, largura, 0.99) / 1e6,
            maxMs = maxNs / 1e6,
            pedacoMs = pedacoMs,
            quadrosPorPedaco = qPorPedaco,
            acimaDoPedaco = acimaDe(h, largura, (pedacoMs * 1e6).toLong()),
        )
    }

    /** Média por pedaço do tempo gasto em um deck, em ms. */
    fun mediaDeckMs(antes: Retrato, depois: Retrato, deck: Int): Double {
        val chamadas = depois.chamadas - antes.chamadas
        if (chamadas <= 0) return 0.0
        return (depois.decksNs[deck] - antes.decksNs[deck]) / 1e6 / chamadas
    }
}
