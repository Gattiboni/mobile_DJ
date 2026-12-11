package dev.gattiboni.bancada.comum

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager

/**
 * Lado Kotlin da saída USB nativa (app/src/main/cpp/comum). Uma trilha por vez no processo:
 * 4 canais, 44.100 Hz, canais 0 e 1 master, 2 e 3 fone, pedaço de 882 quadros (20 ms).
 *
 * Dois preenchimentos simples prontos: [abrirPcm] (toca um PCM de 44.100 Hz no master) e
 * [abrirTom] (tom contínuo no master e no fone). Preenchimento próprio em código nativo
 * (T5) liga a biblioteca `comum` e chama `bancada_saida_abrir` de `saida_usb.h`; as consultas
 * daqui ([falhas], [pedaco], [latenciaMs]...) valem para qualquer preenchimento.
 *
 * Os métodos que abrem devolvem o texto de diagnóstico; começa com "ERRO" se falhou.
 */
object SaidaUsb {

    const val TAXA = 44100
    const val CANAIS = 4

    init {
        System.loadLibrary("comum")
    }

    /** Primeira saída de áudio USB conectada (a SB3), ou null. */
    fun acharSb3(context: Context): AudioDeviceInfo? {
        val am = context.getSystemService(AudioManager::class.java)
        return am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
    }

    /**
     * Carrega o PCM (16 bits, 1 ou 2 canais, 44.100 Hz) e abre a saída tocando-o no master; o fone fica mudo.
     * Começa pausado, no quadro 0: use [pcmTocar]. Converter taxa não é papel da bancada: outra taxa é recusada.
     */
    fun abrirPcm(dispositivo: Int, pcm: ShortArray, canais: Int, taxa: Int): String {
        if (taxa != TAXA) return "ERRO: PCM a $taxa Hz; a saida so toca $TAXA Hz"
        if (canais != 1 && canais != 2) return "ERRO: PCM com $canais canais; aceita 1 ou 2"
        return nAbrirPcm(dispositivo, pcm, canais)
    }

    /** Abre a saída com um seno contínuo: [freqMaster] nos canais 0 e 1, [freqFone] nos canais 2 e 3. */
    fun abrirTom(dispositivo: Int, freqMaster: Float = 220f, freqFone: Float = 880f, amplitude: Float = 0.2f): String =
        nAbrirTom(dispositivo, freqMaster, amplitude, freqFone, amplitude)

    /** Muda o tom com a saída aberta. Amplitude 0 cala aquela saída. */
    fun tom(freqMaster: Float, ampMaster: Float, freqFone: Float, ampFone: Float) =
        nTom(freqMaster, ampMaster, freqFone, ampFone)

    /** Fecha a saída e libera o PCM carregado. */
    fun fechar() = nFechar()

    fun aberta(): Boolean = nAberta()

    fun pcmTocar(tocar: Boolean) = nPcmTocar(tocar)
    fun pcmPosicionar(quadro: Long) = nPcmPosicionar(quadro)

    /** Cursor de reprodução no PCM carregado, em quadros (o que já foi entregue ao AAudio). */
    fun pcmPosicao(): Long = nPcmPosicao()

    /** Falhas de áudio (xrun) desde a abertura; -1 se fechada. */
    fun falhas(): Int = nFalhas()

    /** Quadros por chamada de preenchimento; -1 se fechada. */
    fun pedaco(): Int = nPedaco()

    /** Quadros já entregues ao AAudio desde a abertura. */
    fun quadrosEntregues(): Long = nQuadrosEntregues()

    /** Latência estimada pelo AAudio, em ms; -1 sem dado. */
    fun latenciaMs(): Double = nLatenciaMs()

    /** Último erro do AAudio na trilha (0 = nenhum; ex.: SB3 desligada). */
    fun erro(): Int = nErro()

    /**
     * Último carimbo do AAudio: [0] = quadro tocado, [1] = instante em ns (CLOCK_MONOTONIC,
     * o mesmo de System.nanoTime). Base para interpolar a posição pelo relógio. null se ainda não há.
     */
    fun carimbo(): LongArray? {
        val v = LongArray(2)
        return if (nCarimbo(v)) v else null
    }

    @JvmStatic private external fun nAbrirPcm(dispositivo: Int, pcm: ShortArray, canais: Int): String
    @JvmStatic private external fun nAbrirTom(dispositivo: Int, freqMaster: Float, ampMaster: Float, freqFone: Float, ampFone: Float): String
    @JvmStatic private external fun nTom(freqMaster: Float, ampMaster: Float, freqFone: Float, ampFone: Float)
    @JvmStatic private external fun nFechar()
    @JvmStatic private external fun nAberta(): Boolean
    @JvmStatic private external fun nPcmTocar(tocar: Boolean)
    @JvmStatic private external fun nPcmPosicionar(quadro: Long)
    @JvmStatic private external fun nPcmPosicao(): Long
    @JvmStatic private external fun nFalhas(): Int
    @JvmStatic private external fun nPedaco(): Int
    @JvmStatic private external fun nQuadrosEntregues(): Long
    @JvmStatic private external fun nLatenciaMs(): Double
    @JvmStatic private external fun nErro(): Int
    @JvmStatic private external fun nCarimbo(saida: LongArray): Boolean
}
