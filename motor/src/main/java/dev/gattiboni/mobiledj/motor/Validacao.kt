package dev.gattiboni.mobiledj.motor

/*
 * Validação e saturação dos parâmetros que chegam ao motor. Kotlin puro: testado na JVM.
 *
 * Regra geral: erro de programação (deck inexistente, escrita fora do áudio) lança exceção na
 * linha de quem chamou; valor fora da faixa (nível, andamento, quadro) é saturado, para que um
 * número estranho vindo da SB3 nunca chegue à linha de áudio.
 */
internal object Validacao {
    /** Faixa de andamento aceita pelo motor (igual a ANDAMENTO_MIN e ANDAMENTO_MAX em comum.h). */
    const val ANDAMENTO_MIN = 0.5
    const val ANDAMENTO_MAX = 1.5

    /** Estéreo, 16 bits. */
    const val BYTES_POR_QUADRO = 4L
    const val CANAIS = 2

    /** Maior faixa que cabe num ByteBuffer direto (capacidade Int): cerca de 3 h 22 min. */
    const val MAX_QUADROS = Int.MAX_VALUE / BYTES_POR_QUADRO

    /** Deck ou canal: 0 ou 1. */
    fun deck(indice: Int): Int {
        require(indice == 0 || indice == 1) { "deck/canal inexistente: $indice (0 ou 1)" }
        return indice
    }

    /** Nível de 0 a 1. NaN vira [seNaN]. */
    fun nivel(n: Float, seNaN: Float): Float = if (n.isNaN()) seNaN else n.coerceIn(0f, 1f)

    /** Andamento saturado na faixa do motor. NaN vira 1,00. */
    fun andamento(fator: Double): Double =
        if (fator.isNaN()) 1.0 else fator.coerceIn(ANDAMENTO_MIN, ANDAMENTO_MAX)

    /** Quadro de destino: negativo vira 0. O teto (último quadro da faixa) é aplicado no nativo. */
    fun quadro(q: Long): Long = if (q < 0) 0 else q

    /** Loop com início no primeiro quadro ou depois e fim (exclusivo) depois do início. */
    fun loopValido(inicio: Long, fim: Long): Boolean = inicio >= 0 && fim > inicio

    /** Quantos quadros dá para alocar: positivo e dentro de um ByteBuffer direto. */
    fun alocavel(quadros: Long): Boolean = quadros in 1..MAX_QUADROS

    /** Bytes da faixa na memória. */
    fun bytes(quadros: Long): Long = quadros * BYTES_POR_QUADRO

    /**
     * Confere uma escrita de [quadrosNoBloco] quadros, de um vetor com [tamanhoPcm] amostras
     * intercaladas, a partir de [quadroInicial], numa faixa de [quadrosFaixa] quadros.
     */
    fun conferirEscrita(quadrosFaixa: Long, quadroInicial: Long, tamanhoPcm: Int, quadrosNoBloco: Int) {
        require(quadrosNoBloco >= 0) { "quadrosNoBloco negativo: $quadrosNoBloco" }
        if (tamanhoPcm.toLong() < quadrosNoBloco.toLong() * CANAIS) {
            throw IndexOutOfBoundsException(
                "pcm com $tamanhoPcm amostras não tem $quadrosNoBloco quadros estéreo"
            )
        }
        if (quadroInicial < 0 || quadroInicial + quadrosNoBloco > quadrosFaixa) {
            throw IndexOutOfBoundsException(
                "escrita de $quadrosNoBloco quadros em $quadroInicial passa da faixa de $quadrosFaixa quadros"
            )
        }
    }
}
