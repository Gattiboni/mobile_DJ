package dev.gattiboni.mobiledj.faixa

import java.nio.ByteBuffer

/**
 * Ponte para a parte nativa do `:faixa` (`faixa_jni.cpp`): memória de trabalho fora do heap do Kotlin,
 * liberada na hora (D32), e conversão de taxa pelo r8brain-free-src. Só a linha de carga usa.
 */
internal object Nativo {
    init {
        System.loadLibrary("faixa")
    }

    /** Pergunta da conversão: recebe o progresso (0 a 1) e devolve false para parar. */
    fun interface Aviso {
        fun continuar(fracao: Float): Boolean
    }

    /** Memória nativa de [bytes] bytes, como ByteBuffer direto. Nulo se não couber. Liberar com [liberar]. */
    @JvmStatic external fun alocar(bytes: Long): ByteBuffer?

    /**
     * Troca [buffer] por um maior (ou menor) com o mesmo começo. O antigo deixa de valer se vier um novo;
     * se vier nulo (não coube), o antigo continua valendo.
     */
    @JvmStatic external fun realocar(buffer: ByteBuffer, bytes: Long): ByteBuffer?

    /** Libera memória vinda de [alocar] ou [realocar]. O buffer não pode ser usado depois. */
    @JvmStatic external fun liberar(buffer: ByteBuffer)

    /** Copia para estéreo de 16 bits, sem mudar a taxa. Mono vira os dois lados. */
    @JvmStatic external fun copiarEstereo(entrada: ByteBuffer, quadros: Long, canais: Int, saida: ByteBuffer): Boolean

    /** Converte para exatamente [quadrosSaida] quadros a 44.100 Hz, estéreo. false se [aviso] mandou parar ou deu erro. */
    @JvmStatic external fun converter(
        entrada: ByteBuffer, quadrosEntrada: Long, canais: Int, taxaEntrada: Int,
        saida: ByteBuffer, quadrosSaida: Long, aviso: Aviso,
    ): Boolean
}
