package dev.gattiboni.mobiledj.motor

import java.nio.ByteBuffer

/*
 * API pública do `:motor` (CONTRATO.md §4.3). Assinaturas congeladas na fase A: o `:faixa` usa
 * [AudioNativo] e o `:app` liga [Motor] à porta do controle. O corpo é da trilha motor.
 *
 * O motor não conhece Serato, MIDI nem tela (§2, regra 2). Decks e canais são 0 e 1.
 */

/**
 * Áudio de uma faixa em memória nativa (D32): estéreo, 16 bits, 44.100 Hz, intercalado.
 * Alocado pelo `:faixa` durante a carga e entregue ao motor por [Motor.instalar], que vira o dono.
 */
class AudioNativo private constructor(
    /** Endereço nativo (uso interno do motor). */
    internal val ponteiro: Long,
    val quadros: Long,
) {
    /**
     * Memória direta para escrever o PCM (quadros * 2 canais * 2 bytes, ordem nativa).
     * Válida até [liberar] ou até o motor liberar a faixa instalada.
     */
    fun buffer(): ByteBuffer = throw UnsupportedOperationException("casca: trilha motor")

    /** Escreve [quadrosNoBloco] quadros estéreo de [pcm] (intercalado) a partir de [quadroInicial]. */
    fun escrever(quadroInicial: Long, pcm: ShortArray, quadrosNoBloco: Int) {
        throw UnsupportedOperationException("casca: trilha motor")
    }

    /** Libera a memória. Só para áudio nunca instalado num deck. Chamar duas vezes não faz nada. */
    fun liberar() {}

    companion object {
        /** Aloca espaço para [quadros] quadros estéreo. Nulo se não couber na memória (§6). */
        fun alocar(quadros: Long): AudioNativo? = null
    }
}

/** Leitura da posição de um deck. Objeto mutável, reaproveitado: nenhuma alocação por leitura. */
class PosicaoDeck {
    /** Posição em quadros no instante em que o pedaço foi entregue à saída. */
    @JvmField var quadro: Double = 0.0

    /** Instante da medição, CLOCK_MONOTONIC em ns (o mesmo de System.nanoTime). 0 sem medição. */
    @JvmField var instanteNs: Long = 0

    @JvmField var andamento: Double = 1.0
    @JvmField var tocando: Boolean = false
}

/**
 * Os comandos e as leituras da §4.3, exatamente. Cada comando vale a partir do pedaço seguinte.
 * Comandos vêm da linha de controle (uma só). Leituras podem vir de qualquer linha, sem travar o áudio.
 * Níveis do mixer de 0 a 1, como chegam da SB3; o motor converte em ganho e frequência.
 */
class Motor {
    fun abrirSaida(dispositivo: Int): Boolean = false
    fun fecharSaida() {}

    /** O motor vira dono de [audio]. O áudio anterior do deck é liberado depois que o áudio largou dele. */
    fun instalar(deck: Int, audio: AudioNativo) {}
    fun tirar(deck: Int) {}
    fun tocar(deck: Int, tocando: Boolean) {}
    fun irPara(deck: Int, quadro: Long) {}
    fun andamento(deck: Int, fator: Double) {}
    fun keyLock(deck: Int, ligado: Boolean) {}
    fun loop(deck: Int, ligado: Boolean, inicio: Long, fim: Long) {}
    fun mixerCanal(canal: Int, trim: Float, hi: Float, mid: Float, low: Float, filtro: Float, fader: Float) {}
    fun crossfader(nivel: Float) {}
    fun fone(preEscuta1: Boolean, preEscuta2: Boolean, master: Boolean) {}

    fun lerPosicao(deck: Int, destino: PosicaoDeck) {}
    fun latenciaSaidaNs(): Long = 0
    fun nivel(canal: Int): Float = 0f
    fun falhas(): Long = 0
    fun fimDeFaixa(deck: Int): Boolean = false

    companion object {
        @JvmStatic
        external fun versaoNativa(): Int
    }
}
