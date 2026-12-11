package dev.gattiboni.mobiledj.midi

import dev.gattiboni.mobiledj.controle.AutoLoopApertado
import dev.gattiboni.mobiledj.controle.BrowseGirou
import dev.gattiboni.mobiledj.controle.CanalMudou
import dev.gattiboni.mobiledj.controle.CrossfaderMudou
import dev.gattiboni.mobiledj.controle.CueApertado
import dev.gattiboni.mobiledj.controle.CueFoneApertado
import dev.gattiboni.mobiledj.controle.CueSolto
import dev.gattiboni.mobiledj.controle.Deck
import dev.gattiboni.mobiledj.controle.Evento
import dev.gattiboni.mobiledj.controle.JogGirou
import dev.gattiboni.mobiledj.controle.KeyLockApertado
import dev.gattiboni.mobiledj.controle.LoadApertado
import dev.gattiboni.mobiledj.controle.LoopDobroApertado
import dev.gattiboni.mobiledj.controle.LoopMetadeApertado
import dev.gattiboni.mobiledj.controle.MasterCueApertado
import dev.gattiboni.mobiledj.controle.Origem
import dev.gattiboni.mobiledj.controle.PitchMudou
import dev.gattiboni.mobiledj.controle.PlayApertado
import dev.gattiboni.mobiledj.controle.SyncApertado

/*
 * Bytes da controladora viram eventos da §3.4. Kotlin puro, testado na JVM.
 * Anti-contaminação: nenhum número da controladora aqui. Tudo vem do [Mapa]; os números que
 * aparecem são do protocolo MIDI (objeto Protocolo).
 */

/**
 * Uma instância por conexão; não é segura entre linhas (a leitura MIDI chega numa linha só).
 * @param relogioNs relógio monotônico do instante dos eventos (System.nanoTime no app).
 */
class InterpretadorSb3(mapa: Mapa, private val relogioNs: () -> Long = System::nanoTime) {

    private data class Chave(val nota: Boolean, val canal: Int, val numero: Int)

    /** Estado de um par de 14 bits: as últimas metades recebidas e o último nível entregue. */
    private class Meias(val par: Par14) {
        var grosso = -1
        var fino = -1
        var ultimo = -1
    }

    private sealed interface Alvo
    private class AlvoBotao(val botao: Botao) : Alvo
    private class AlvoGrosso(val meias: Meias) : Alvo
    private class AlvoFino(val meias: Meias) : Alvo
    private class AlvoRel(val rel: Relativo) : Alvo
    private data object AlvoIgnorado : Alvo

    private val valorSolto = mapa.valorSolto
    private val tabela = HashMap<Chave, Alvo>()
    private val meias = ArrayList<Meias>()
    private val separador = SeparadorMidi()

    /** Mensagens fora do mapa, descartadas desde a criação. Lida de qualquer linha. */
    @Volatile
    var descartadas: Long = 0
        private set

    init {
        fun por(c: Chave, a: Alvo) {
            require(tabela.put(c, a) == null) { "Mapa com endereço repetido: $c" }
        }
        mapa.botoes.forEach { por(Chave(true, it.canal, it.nota), AlvoBotao(it)) }
        mapa.pares.forEach {
            val m = Meias(it)
            meias += m
            por(Chave(false, it.canal, it.grosso), AlvoGrosso(m))
            por(Chave(false, it.canal, it.fino), AlvoFino(m))
        }
        mapa.relativos.forEach { por(Chave(false, it.canal, it.numero), AlvoRel(it)) }
        mapa.ignorados.forEach { por(Chave(false, it.canal, it.numero), AlvoIgnorado) }
    }

    /** Nova conexão: esquece o status corrente e as metades de 14 bits já recebidas. */
    fun reiniciar() {
        separador.reiniciar()
        meias.forEach { it.grosso = -1; it.fino = -1; it.ultimo = -1 }
    }

    /** Interpreta um pacote. Cada evento sai por [saida], na ordem das mensagens. */
    fun receber(buf: ByteArray, inicio: Int, qtd: Int, saida: (Evento) -> Unit) {
        val agora = relogioNs()
        separador.alimentar(buf, inicio, qtd) { tratar(it, agora, saida) }
    }

    private fun tratar(m: MensagemMidi, t: Long, saida: (Evento) -> Unit) {
        val nota = when (m.tipo) {
            Protocolo.NOTA_LIGA, Protocolo.NOTA_DESLIGA -> true
            Protocolo.CONTROLE -> false
            else -> { descartadas++; return }
        }
        when (val a = tabela[Chave(nota, m.canal, m.dado1)]) {
            null -> descartadas++
            is AlvoBotao -> {
                val apertou = m.tipo == Protocolo.NOTA_LIGA && m.dado2 != valorSolto
                botao(a.botao, apertou, t)?.let(saida)
            }
            is AlvoGrosso -> { a.meias.grosso = m.dado2; continuo(a.meias, t)?.let(saida) }
            is AlvoFino -> { a.meias.fino = m.dado2; continuo(a.meias, t)?.let(saida) }
            is AlvoRel -> relativo(a.rel, m.dado2, t)?.let(saida)
            AlvoIgnorado -> Unit // age na placa: descarta em silêncio, sem contar
        }
    }

    private fun botao(b: Botao, apertou: Boolean, t: Long): Evento? {
        val o = Origem.SB3
        if (!apertou) return if (b.funcao == FuncaoBotao.CUE) CueSolto(deckDe(b), o, t) else null
        return when (b.funcao) {
            FuncaoBotao.PLAY -> PlayApertado(deckDe(b), o, t)
            FuncaoBotao.CUE -> CueApertado(deckDe(b), o, t)
            FuncaoBotao.SYNC -> SyncApertado(deckDe(b), o, t)
            FuncaoBotao.KEY_LOCK -> KeyLockApertado(deckDe(b), o, t)
            FuncaoBotao.AUTO_LOOP -> AutoLoopApertado(deckDe(b), o, t)
            FuncaoBotao.METADE -> LoopMetadeApertado(deckDe(b), o, t)
            FuncaoBotao.DOBRO -> LoopDobroApertado(deckDe(b), o, t)
            FuncaoBotao.LOAD -> LoadApertado(deckDe(b), o, t)
            FuncaoBotao.CUE_FONE -> CueFoneApertado(deckDe(b), o, t)
            FuncaoBotao.MASTER_CUE -> MasterCueApertado(o, t)
        }
    }

    private fun deckDe(b: Botao): Deck = requireNotNull(b.deck) { "Botão ${b.funcao} sem deck no mapa" }

    private fun continuo(m: Meias, t: Long): Evento? {
        val g = if (m.grosso < 0) 0 else m.grosso
        val f = if (m.fino < 0) 0 else m.fino
        val v = (g shl Protocolo.BITS_7) or f
        if (v == m.ultimo) return null
        m.ultimo = v
        val bruto = v.toFloat() / Protocolo.MAX_14
        val nivel = if (m.par.sentido == Sentido.INVERTIDO) 1f - bruto else bruto
        val o = Origem.SB3
        return when (val alvo = m.par.alvo) {
            is AlvoContinuo.Pitch -> PitchMudou(alvo.deck, nivel, o, t)
            is AlvoContinuo.Canal -> CanalMudou(alvo.canal, alvo.controle, nivel, o, t)
            AlvoContinuo.Crossfader -> CrossfaderMudou(nivel, o, t)
        }
    }

    private fun relativo(r: Relativo, valor: Int, t: Long): Evento? {
        val passos = desvio(valor, r.centro).let { if (r.sentido == Sentido.INVERTIDO) -it else it }
        if (passos == 0) return null
        return when (val alvo = r.alvo) {
            is AlvoRelativo.Jog -> JogGirou(alvo.deck, passos, Origem.SB3, t)
            AlvoRelativo.Browse -> BrowseGirou(passos, Origem.SB3, t)
        }
    }

    /** Desvio de [v] em relação a [centro], com volta em 128 (7 bits): de -64 a +63. */
    private fun desvio(v: Int, centro: Int): Int {
        val volta = Protocolo.MAX_7 + 1
        val d = Math.floorMod(v - centro, volta)
        return if (d >= volta / 2) d - volta else d
    }
}
