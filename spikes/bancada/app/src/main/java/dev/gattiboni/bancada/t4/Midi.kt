package dev.gattiboni.bancada.t4

// Kotlin puro: nada de android.* aqui. Testado em JVM (app/src/test/.../t4).

/** Tipo da mensagem de canal, como o T4 enxerga. */
enum class TipoMensagem { NOTA_LIGA, NOTA_DESLIGA, CONTROLE, OUTRA }

/** De onde veio a mensagem: nota ou controle, canal (1 a 16) e número. Liga e desliga da mesma nota são a mesma fonte. */
enum class TipoFonte(val chave: String) { NOTA("nota"), CONTROLE("controle"), OUTRA("outra") }

data class Fonte(val tipo: TipoFonte, val canal: Int, val numero: Int) {
    fun descricao(): String = "${tipo.chave} canal $canal n ${hex(numero)}"
}

/** Mensagem MIDI de canal já separada do fluxo de bytes. [bytes] com o status e 1 ou 2 dados. Canal de 1 a 16. */
data class MensagemMidi(val bytes: List<Int>) {
    val status: Int get() = bytes[0]
    val canal: Int get() = (status and 0x0F) + 1
    val numero: Int get() = if (bytes.size > 1) bytes[1] else -1
    val valor: Int get() = if (bytes.size > 2) bytes[2] else -1

    val tipo: TipoMensagem
        get() = when (status and 0xF0) {
            0x90 -> if (valor > 0) TipoMensagem.NOTA_LIGA else TipoMensagem.NOTA_DESLIGA
            0x80 -> TipoMensagem.NOTA_DESLIGA
            0xB0 -> TipoMensagem.CONTROLE
            else -> TipoMensagem.OUTRA
        }

    val fonte: Fonte
        get() = when (tipo) {
            TipoMensagem.NOTA_LIGA, TipoMensagem.NOTA_DESLIGA -> Fonte(TipoFonte.NOTA, canal, numero)
            TipoMensagem.CONTROLE -> Fonte(TipoFonte.CONTROLE, canal, numero)
            TipoMensagem.OUTRA -> Fonte(TipoFonte.OUTRA, canal, status and 0xF0)
        }

    fun hex(): String = bytes.joinToString(" ") { "%02X".format(it) }

    fun descricao(): String = when (tipo) {
        TipoMensagem.NOTA_LIGA -> "nota liga    canal $canal n ${hex(numero)} v $valor"
        TipoMensagem.NOTA_DESLIGA -> "nota desliga canal $canal n ${hex(numero)} v $valor"
        TipoMensagem.CONTROLE -> "controle     canal $canal n ${hex(numero)} v $valor"
        TipoMensagem.OUTRA -> "outra        ${hex()}"
    }

    companion object {
        fun de(vararg b: Int) = MensagemMidi(b.toList())
    }
}

fun hex(v: Int): String = "0x%02X".format(v)

/**
 * Separa o fluxo de bytes em mensagens de canal. Guarda estado entre pacotes (status corrente, "running status").
 * Ignora tempo real (F8 a FF), descarta SysEx (F0 ... F7) e mensagens comuns de sistema (F1 a F6).
 * Uma instância por porta; não é segura entre linhas.
 */
class InterpretadorMidi {
    private var statusCorrente = 0
    private var esperado = 0
    private val dados = IntArray(2)
    private var n = 0
    private var emSysex = false

    fun alimentar(buf: ByteArray, inicio: Int = 0, qtd: Int = buf.size): List<MensagemMidi> {
        val saida = ArrayList<MensagemMidi>(2)
        for (i in inicio until inicio + qtd) byte(buf[i].toInt() and 0xFF, saida)
        return saida
    }

    /** Para os testes: bytes como inteiros. */
    fun alimentar(vararg b: Int): List<MensagemMidi> {
        val saida = ArrayList<MensagemMidi>(2)
        b.forEach { byte(it and 0xFF, saida) }
        return saida
    }

    private fun byte(b: Int, saida: MutableList<MensagemMidi>) {
        when {
            b >= 0xF8 -> Unit // tempo real: não interrompe nada
            b == 0xF0 -> { emSysex = true; statusCorrente = 0; n = 0 }
            b == 0xF7 -> { emSysex = false; statusCorrente = 0; n = 0 }
            b >= 0xF1 -> { emSysex = false; statusCorrente = 0; n = 0 } // comum de sistema: dados descartados
            b >= 0x80 -> {
                emSysex = false
                statusCorrente = b
                esperado = if ((b and 0xF0) == 0xC0 || (b and 0xF0) == 0xD0) 1 else 2
                n = 0
            }
            else -> {
                if (emSysex || statusCorrente == 0) return
                dados[n++] = b
                if (n == esperado) {
                    saida += MensagemMidi(if (esperado == 1) listOf(statusCorrente, dados[0]) else listOf(statusCorrente, dados[0], dados[1]))
                    n = 0
                }
            }
        }
    }
}

/** Regra 6 da instrução: para a SB3 só vão notas e controles (luzes). Nada de SysEx nem configuração. */
object SaidaPermitida {
    fun permitida(b: List<Int>): Boolean =
        b.size == 3 && (b[0] and 0xF0) in setOf(0x80, 0x90, 0xB0) && b[0] in 0x80..0xBF &&
            b[1] in 0..127 && b[2] in 0..127
}
