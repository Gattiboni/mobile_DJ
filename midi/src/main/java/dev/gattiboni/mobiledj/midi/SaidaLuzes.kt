package dev.gattiboni.mobiledj.midi

import dev.gattiboni.mobiledj.controle.Luzes
import dev.gattiboni.mobiledj.controle.LuzesDeck
import kotlin.math.roundToInt

/*
 * Luzes desejadas (§3.5) viram mensagens para a controladora (§4.5). Kotlin puro, testado na JVM.
 * Manda só o que mudou; reenvia tudo quando a controladora entra; apaga tudo ao sair.
 * Escada de nível: no máximo [ESCADA_POR_SEGUNDO] mensagens por segundo por canal; o valor
 * segurado sai quando o intervalo vence (quem chama pergunta [proximoEnvioNs] e chama [pendentes]).
 * Anti-contaminação: nenhum número da controladora aqui; tudo vem do [Mapa].
 */

/** Não é segura entre linhas: quem usa sincroniza. */
class SaidaLuzes(
    private val mapa: Mapa,
    private val relogioNs: () -> Long = System::nanoTime,
    private val intervaloEscadaNs: Long = INTERVALO_ESCADA_NS,
) {
    companion object {
        /** Limite de mensagens da escada de nível, por canal (instrução da trilha MIDI). */
        const val ESCADA_POR_SEGUNDO = 30
        const val INTERVALO_ESCADA_NS = 1_000_000_000L / ESCADA_POR_SEGUNDO
    }

    private val botoes = mapa.botoes.filter { it.temLuz }
    private val escadas = mapa.escadas

    /** Último valor mandado por (status, número). Ausente: a controladora pode estar em qualquer valor. */
    private val enviado = HashMap<Pair<Int, Int>, Int>()

    /** Instante do último envio de cada escada (mesma ordem de [escadas]); nulo se nunca. */
    private val ultimoEnvioEscada = arrayOfNulls<Long>(escadas.size)

    private var desejadas = Luzes()

    /** Novas luzes desejadas. Devolve as mensagens a mandar agora (só o que mudou). */
    fun desejar(luzes: Luzes): List<MensagemMidi> {
        desejadas = luzes
        return diferenca(relogioNs())
    }

    /** O que estava segurado pelo limite da escada e já pode sair. */
    fun pendentes(): List<MensagemMidi> = diferenca(relogioNs())

    /** Quando a próxima escada segurada pode sair (relógio de [relogioNs]); nulo se nada está segurado. */
    fun proximoEnvioNs(): Long? {
        var menor = Long.MAX_VALUE
        escadas.forEachIndexed { i, e ->
            val v = valorEscada(desejadas.deck(e.deck))
            if (enviado[chaveEscada(e)] != v) {
                val quando = ultimoEnvioEscada[i]?.plus(intervaloEscadaNs) ?: relogioNs()
                menor = minOf(menor, quando)
            }
        }
        return if (menor == Long.MAX_VALUE) null else menor
    }

    /** A controladora entrou: esquece o que foi mandado e devolve todas as luzes desejadas. */
    fun reenviarTudo(): List<MensagemMidi> {
        esquecer()
        return diferenca(relogioNs())
    }

    /** A controladora saiu: o que foi mandado deixa de valer. As desejadas ficam guardadas. */
    fun esquecer() {
        enviado.clear()
        ultimoEnvioEscada.fill(null)
    }

    /**
     * Saindo do app: todas as luzes apagadas e as escadas em zero, sem limite. As desejadas ficam
     * guardadas: na volta, [reenviarTudo] reimpõe o estado do app, e não o apagado (o controle só
     * publica retrato novo quando algo muda, então ninguém as mandaria de novo).
     */
    fun apagarTudo(): List<MensagemMidi> {
        val saida = ArrayList<MensagemMidi>()
        val agora = relogioNs()
        botoes.forEach { b -> saida += registrar(Protocolo.NOTA_LIGA or b.canal, b.nota, mapa.luzApagada) }
        escadas.forEachIndexed { i, e ->
            saida += registrar(Protocolo.CONTROLE or e.canal, e.numero, 0)
            ultimoEnvioEscada[i] = agora
        }
        return saida
    }

    private fun diferenca(agora: Long): List<MensagemMidi> {
        val saida = ArrayList<MensagemMidi>()
        botoes.forEach { b ->
            val v = if (acesa(b, desejadas)) mapa.luzAcesa else mapa.luzApagada
            val status = Protocolo.NOTA_LIGA or b.canal
            if (enviado[status to b.nota] != v) saida += registrar(status, b.nota, v)
        }
        escadas.forEachIndexed { i, e ->
            val v = valorEscada(desejadas.deck(e.deck))
            val chave = chaveEscada(e)
            if (enviado[chave] != v) {
                val ultimo = ultimoEnvioEscada[i]
                if (ultimo == null || agora - ultimo >= intervaloEscadaNs) {
                    saida += registrar(chave.first, chave.second, v)
                    ultimoEnvioEscada[i] = agora
                }
            }
        }
        return saida
    }

    private fun registrar(status: Int, numero: Int, valor: Int): MensagemMidi {
        enviado[status to numero] = valor
        return MensagemMidi(status, numero, valor)
    }

    private fun chaveEscada(e: Escada) = (Protocolo.CONTROLE or e.canal) to e.numero

    private fun valorEscada(d: LuzesDeck): Int {
        val n = d.nivel
        if (n.isNaN()) return 0
        return (n.coerceIn(0f, 1f) * mapa.escadaMax).roundToInt()
    }

    private fun acesa(b: Botao, l: Luzes): Boolean {
        if (b.funcao == FuncaoBotao.MASTER_CUE) return l.masterCue
        val d = l.deck(requireNotNull(b.deck) { "Botão ${b.funcao} sem deck no mapa" })
        return when (b.funcao) {
            FuncaoBotao.PLAY -> d.play
            FuncaoBotao.CUE -> d.cue
            FuncaoBotao.SYNC -> d.sync
            FuncaoBotao.KEY_LOCK -> d.keyLock
            FuncaoBotao.AUTO_LOOP -> d.autoLoop
            FuncaoBotao.LOAD -> d.load
            FuncaoBotao.CUE_FONE -> d.cueFone
            FuncaoBotao.METADE, FuncaoBotao.DOBRO, FuncaoBotao.MASTER_CUE -> false // sem luz (D27)
        }
    }
}
