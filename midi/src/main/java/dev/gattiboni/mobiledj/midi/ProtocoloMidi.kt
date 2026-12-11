package dev.gattiboni.mobiledj.midi

/*
 * Protocolo MIDI 1.0 genérico, igual para qualquer controladora. Kotlin puro: nada de android.* aqui.
 * Os números deste arquivo são do protocolo (tipos de status, 7 e 14 bits), não da SB3.
 * O que é da SB3 mora só em MapaSb3.kt.
 * Separador copiado do provado na bancada (spikes/bancada/.../t4/Midi.kt).
 */

/** Constantes do protocolo MIDI 1.0. */
object Protocolo {
    const val NOTA_DESLIGA = 0x80
    const val NOTA_LIGA = 0x90
    const val CONTROLE = 0xB0
    const val TIPO = 0xF0
    const val CANAL = 0x0F
    const val PRIMEIRO_DE_SISTEMA = 0xF0
    const val SYSEX_INICIO = 0xF0
    const val SYSEX_FIM = 0xF7
    const val TEMPO_REAL = 0xF8
    const val PROGRAMA = 0xC0
    const val PRESSAO_CANAL = 0xD0
    const val PRIMEIRO_STATUS = 0x80

    /** Maior valor de um byte de dados (7 bits). */
    const val MAX_7 = 127

    /** Bits de um byte de dados. */
    const val BITS_7 = 7

    /** Maior valor de um par grosso e fino (14 bits). */
    const val MAX_14 = 16383
}

/** Mensagem de canal já separada do fluxo. [dado2] é -1 nas mensagens de um dado só. */
data class MensagemMidi(val status: Int, val dado1: Int, val dado2: Int) {
    val tipo: Int get() = status and Protocolo.TIPO
    val canal: Int get() = status and Protocolo.CANAL

    fun bytes(): ByteArray =
        if (dado2 < 0) byteArrayOf(status.toByte(), dado1.toByte())
        else byteArrayOf(status.toByte(), dado1.toByte(), dado2.toByte())

    override fun toString(): String =
        if (dado2 < 0) "%02X %02X".format(status, dado1) else "%02X %02X %02X".format(status, dado1, dado2)
}

/**
 * Separa o fluxo de bytes em mensagens de canal. Guarda estado entre pacotes (status corrente).
 * Ignora tempo real (F8 a FF), descarta SysEx (F0 ... F7) e mensagens comuns de sistema (F1 a F6).
 * Uma instância por porta; não é segura entre linhas.
 */
class SeparadorMidi {
    private var statusCorrente = 0
    private var esperado = 0
    private val dados = IntArray(2)
    private var n = 0
    private var emSysex = false

    fun reiniciar() {
        statusCorrente = 0; esperado = 0; n = 0; emSysex = false
    }

    fun alimentar(buf: ByteArray, inicio: Int, qtd: Int, saida: (MensagemMidi) -> Unit) {
        for (i in inicio until inicio + qtd) byte(buf[i].toInt() and 0xFF, saida)
    }

    private fun byte(b: Int, saida: (MensagemMidi) -> Unit) {
        when {
            b >= Protocolo.TEMPO_REAL -> Unit // tempo real: não interrompe nada
            b == Protocolo.SYSEX_INICIO -> { emSysex = true; statusCorrente = 0; n = 0 }
            b == Protocolo.SYSEX_FIM -> { emSysex = false; statusCorrente = 0; n = 0 }
            b > Protocolo.PRIMEIRO_DE_SISTEMA -> { emSysex = false; statusCorrente = 0; n = 0 }
            b >= Protocolo.PRIMEIRO_STATUS -> {
                emSysex = false
                statusCorrente = b
                val t = b and Protocolo.TIPO
                esperado = if (t == Protocolo.PROGRAMA || t == Protocolo.PRESSAO_CANAL) 1 else 2
                n = 0
            }
            else -> {
                if (emSysex || statusCorrente == 0) return
                dados[n++] = b
                if (n == esperado) {
                    saida(MensagemMidi(statusCorrente, dados[0], if (esperado == 2) dados[1] else -1))
                    n = 0
                }
            }
        }
    }
}

/** Para a SB3 só vão notas e controles (luzes). Nada de SysEx nem configuração. */
object SaidaPermitida {
    fun permitida(m: MensagemMidi): Boolean =
        m.tipo in setOf(Protocolo.NOTA_DESLIGA, Protocolo.NOTA_LIGA, Protocolo.CONTROLE) &&
            m.dado1 in 0..Protocolo.MAX_7 && m.dado2 in 0..Protocolo.MAX_7
}
