package dev.gattiboni.bancada.t4

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import dev.gattiboni.bancada.comum.Relatorio
import dev.gattiboni.bancada.comum.SaidaUsb
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private enum class Aba(val rotulo: String) {
    CAPTURA("Captura"), JOG("Jog"), LUZES("Luzes"), VOLUMES("Volumes"), MONITOR("Monitor"), MAPA("Mapa")
}

private enum class TipoLuz { BOTAO, NIVEL }

/** Luz a testar. Num botão sem captura, [liga] e [desliga] ficam nulos até o passo capturar o botão. */
private data class TarefaLuz(
    val item: ItemControle, val tipo: TipoLuz, val liga: List<Int>?, val desliga: List<Int>?,
    val fonte: FonteLuz, val obs: String,
)

private enum class FaseLuz { CAPTURAR, ACENDEU, APAGOU, VARRER, ACOMPANHOU, FIM }

/**
 * O que o T4 já obteve e onde a tela estava. Vive no processo, fora da Activity: sair do T4 e voltar
 * não perde captura, voltas do jog, luzes nem volumes (enquanto o processo viver).
 */
private object MemoriaT4 {
    val estado = EstadoT4()
    var aba = Aba.CAPTURA
    var idx = 0
    var deckJog = 1
    var idxVol = 0
    var tarefas: List<TarefaLuz> = emptyList()
    var idxLuz = 0
    var faseLuz = FaseLuz.FIM
}

/**
 * T4 · Mapa MIDI da DDJ-SB3.
 * Abas: captura guiada (2.1), jog (voltas), luzes (2.2), volumes (2.3), monitor livre e mapa (2.4).
 * A interpretação e a classificação são Kotlin puro (Midi.kt, Classificador.kt); aqui só a tela e o Android.
 * O estado fica em [MemoriaT4]; a Activity só o mostra.
 */
class T4Activity : Activity() {

    private val ui = Handler(Looper.getMainLooper())
    private lateinit var relatorio: Relatorio
    private lateinit var conexao: FonteMidi
    private val estado get() = MemoriaT4.estado
    private var aba: Aba get() = MemoriaT4.aba; set(v) { MemoriaT4.aba = v }
    private val paineis = HashMap<Aba, View>()
    private val botoesAba = HashMap<Aba, Button>()

    private lateinit var estadoTexto: TextView
    private var estadoConexao = "procurando a SB3..."
    private var conectadaCor = false

    // captura guiada
    private val itensCaptura = Controles.doPasso(Passo.CAPTURA)
    private var idx: Int get() = MemoriaT4.idx; set(v) { MemoriaT4.idx = v }
    private val eventosPasso = ArrayList<Evento>()
    private lateinit var capTitulo: TextView
    private lateinit var capInstrucao: TextView
    private lateinit var capDica: TextView
    private lateinit var capRegistrado: TextView
    private lateinit var capVivo: TextView
    private lateinit var capAvisoLinha: LinearLayout
    private lateinit var capAviso: TextView
    /** Passo de onde o usuário saiu com mensagens e sem confirmar; o aviso oferece voltar a ele. */
    private var naoGravado: Int? = null
    private val eventosNaoGravados = ArrayList<Evento>()

    // jog
    private var deckJog: Int get() = MemoriaT4.deckJog; set(v) { MemoriaT4.deckJog = v }
    private var voltaArmada = false
    private val eventosVolta = ArrayList<Evento>()
    private lateinit var jogResumo: TextView
    private lateinit var jogVolta: TextView
    private lateinit var jogVivo: TextView

    // luzes
    private var tarefas: List<TarefaLuz> get() = MemoriaT4.tarefas; set(v) { MemoriaT4.tarefas = v }
    private var idxLuz: Int get() = MemoriaT4.idxLuz; set(v) { MemoriaT4.idxLuz = v }
    private var faseLuz: FaseLuz get() = MemoriaT4.faseLuz; set(v) { MemoriaT4.faseLuz = v }
    private var varrendo = false
    /** Bytes para apagar a luz que a Bancada deixou acesa; null se nenhuma está acesa. */
    private var luzAcesa: List<Int>? = null
    /** Mensagens que chegaram no passo de apertar o botão (luz de botão sem captura). */
    private val eventosLuz = ArrayList<Evento>()
    private val tokenVarredura = Any()
    private lateinit var luzTitulo: TextView
    private lateinit var luzTexto: TextView
    private lateinit var luzR1: Button
    private lateinit var luzR2: Button
    private lateinit var luzR3: Button
    private lateinit var luzLista: TextView

    // volumes
    private val itensVolume = Controles.doPasso(Passo.VOLUME)
    private var idxVol: Int get() = MemoriaT4.idxVol; set(v) { MemoriaT4.idxVol = v }
    private val eventosVol = ArrayList<Evento>()
    private var tomLigado = false
    private lateinit var volTom: TextView
    private lateinit var volTitulo: TextView
    private lateinit var volVivo: TextView

    // monitor
    private val linhasMonitor = ArrayDeque<String>()
    private var monitorPausado = false
    private lateinit var monitorTexto: TextView
    private lateinit var monitorRolagem: ScrollView
    private val relogio = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")

    // mapa
    private lateinit var mapaTexto: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        relatorio = Relatorio(this, "t4")
        relatorio.linha("T4 mapa MIDI da DDJ-SB3; ${itensCaptura.size} controles na captura guiada, ${Controles.LISTA.size} na lista")
        val ja = estado.capturas.size + estado.luzes.size + estado.volumes.size + estado.voltas.values.sumOf { it.size }
        if (ja > 0) relatorio.linha("estado retomado da abertura anterior: ${estado.capturas.size} capturas, " +
            "${estado.voltas.values.sumOf { it.size }} voltas, ${estado.luzes.size} luzes, ${estado.volumes.size} volumes")

        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            setPadding(24, 16, 24, 16)
        }
        estadoTexto = TextView(this).apply { textSize = 15f }
        raiz.addView(estadoTexto)
        val abas = linha()
        Aba.entries.forEach { a -> botoesAba[a] = botao(a.rotulo) { mostrar(a) }.also { abas.addView(it, peso()) } }
        raiz.addView(abas)
        val conteudo = FrameLayout(this)
        raiz.addView(conteudo, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        paineis[Aba.CAPTURA] = painelCaptura()
        paineis[Aba.JOG] = painelJog()
        paineis[Aba.LUZES] = painelLuzes()
        paineis[Aba.VOLUMES] = painelVolumes()
        paineis[Aba.MONITOR] = painelMonitor()
        paineis[Aba.MAPA] = painelMapa()
        paineis.values.forEach { conteudo.addView(it) }
        setContentView(raiz)

        conexao = ConexaoMidi(this, ui, ::aoReceber) { texto, ok ->
            estadoConexao = texto
            conectadaCor = ok
            relatorio.linha("conexao: $texto")
            atualizarEstado()
        }
        conexao.iniciar()
        mostrar(aba)
        ui.post(tique)
    }

    override fun onResume() {
        super.onResume()
        // Volta para a tela das luzes no meio de um botão: acende de novo (a luz foi apagada ao sair).
        if (aba == Aba.LUZES && (faseLuz == FaseLuz.ACENDEU || faseLuz == FaseLuz.APAGOU)) iniciarTarefa()
    }

    override fun onPause() {
        sairDasLuzes()
        super.onPause()
    }

    override fun onDestroy() {
        sairDasLuzes()
        ui.removeCallbacksAndMessages(null)
        if (tomLigado) SaidaUsb.fechar()
        conexao.encerrar()
        salvarMapa(false)
        relatorio.linha("fim do T4; chegada: ${textoChegada()}")
        super.onDestroy()
    }

    private val tique = object : Runnable {
        override fun run() {
            atualizarEstado()
            if (aba == Aba.VOLUMES) atualizarTom()
            ui.postDelayed(this, 500)
        }
    }

    // ---------------------------------------------------------------- recepção

    private fun aoReceber(bruto: String, eventos: List<Evento>, chegadaMs: Double?) {
        if (chegadaMs != null) eventos.forEach { _ -> estado.chegada.somar(chegadaMs) }
        if (!monitorPausado) {
            val hora = LocalTime.now().format(relogio)
            if (eventos.isEmpty()) adicionarMonitor("$hora  $bruto")
            else eventos.forEach { adicionarMonitor("$hora  ${it.msg.hex().padEnd(9)}  ${it.msg.descricao()}") }
            if (aba == Aba.MONITOR) atualizarMonitor()
        }
        when (aba) {
            Aba.CAPTURA -> { eventosPasso += eventos; atualizarCaptura() }
            Aba.JOG -> if (voltaArmada) { eventosVolta += eventos; atualizarJog() }
            Aba.VOLUMES -> { eventosVol += eventos; atualizarVolumes() }
            Aba.LUZES -> if (faseLuz == FaseLuz.CAPTURAR) { eventosLuz += eventos; processarCapturaLuz() }
            else -> Unit
        }
    }

    private fun mostrar(a: Aba) {
        val anterior = aba
        if (anterior == Aba.CAPTURA && a != Aba.CAPTURA) avisarSeNaoGravado("a aba ${a.rotulo}")
        if (anterior == Aba.LUZES && a != Aba.LUZES) sairDasLuzes()
        aba = a
        paineis.forEach { (k, v) -> v.visibility = if (k == a) View.VISIBLE else View.GONE }
        botoesAba.forEach { (k, b) -> b.alpha = if (k == a) 1f else 0.55f }
        when (a) {
            Aba.CAPTURA -> { eventosPasso.clear(); atualizarCaptura() }
            Aba.JOG -> { voltaArmada = false; eventosVolta.clear(); atualizarJog() }
            Aba.LUZES -> if (anterior != Aba.LUZES && (faseLuz == FaseLuz.ACENDEU || faseLuz == FaseLuz.APAGOU)) iniciarTarefa() else atualizarLuzes()
            Aba.VOLUMES -> { eventosVol.clear(); atualizarVolumes(); atualizarTom() }
            Aba.MONITOR -> atualizarMonitor()
            Aba.MAPA -> atualizarMapa()
        }
    }

    private fun atualizarEstado() {
        estadoTexto.text = "$estadoConexao   ·   chegada: ${textoChegada()}"
        estadoTexto.setTextColor(if (conectadaCor) Color.rgb(120, 220, 120) else Color.rgb(255, 120, 100))
    }

    private fun textoChegada(): String {
        val c = estado.chegada
        val m = c.mediaMs ?: return "sem mensagens"
        return "média %.2f ms, pior %.2f ms (%d msgs)".format(m, c.piorMs, c.mensagens)
    }

    // ---------------------------------------------------------------- captura guiada (2.1)

    private fun painelCaptura(): View {
        val p = coluna()
        capTitulo = texto(16f).also { p.addView(it) }
        capInstrucao = texto(26f).also { it.setTextColor(Color.WHITE); p.addView(it) }
        capDica = texto(13f).also { it.setTextColor(Color.GRAY); p.addView(it) }
        capRegistrado = texto(15f).also { p.addView(it) }
        val b = linha()
        b.addView(botao("Anterior") { sairDoPasso(idx - 1, "Anterior") }, peso())
        b.addView(botao("Repetir") { eventosPasso.clear(); atualizarCaptura() }, peso())
        // Confirmar é a ação principal: maior, verde e em negrito.
        b.addView(botao("Confirmar e gravar") { confirmarCaptura() }.apply {
            backgroundTintList = ColorStateList.valueOf(COR_PRINCIPAL)
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            textSize = 19f
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2f))
        b.addView(botao("Pular") {
            if (eventosPasso.isEmpty()) relatorio.linha("captura ${itensCaptura[idx].id}: pulado")
            sairDoPasso(idx + 1, "Pular")
        }, peso())
        b.addView(botao("Próximo pendente") { proximoPendente() }, peso())
        p.addView(b)
        capAvisoLinha = linha().apply {
            setBackgroundColor(COR_AVISO)
            setPadding(16, 8, 16, 8)
            visibility = View.GONE
        }
        capAviso = texto(17f).apply { setTextColor(Color.WHITE); setTypeface(typeface, Typeface.BOLD) }
        capAvisoLinha.addView(capAviso, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 3f))
        capAvisoLinha.addView(botao("Voltar e confirmar") { voltarAoNaoGravado() }, peso())
        capAvisoLinha.addView(botao("Seguir sem gravar") { esconderAviso() }, peso())
        p.addView(capAvisoLinha)
        capVivo = texto(15f).also { it.typeface = Typeface.MONOSPACE; p.addView(it) }
        return rolar(p)
    }

    private fun irPara(i: Int) {
        idx = Math.floorMod(i, itensCaptura.size)
        eventosPasso.clear()
        atualizarCaptura()
    }

    /** Sai do passo atual. Se chegaram mensagens e não houve Confirmar, avisa que o controle não foi gravado. */
    private fun sairDoPasso(destino: Int, como: String) {
        avisarSeNaoGravado("\"$como\"")
        irPara(destino)
    }

    private fun avisarSeNaoGravado(como: String) {
        val n = eventosPasso.size
        if (n == 0) return
        val item = itensCaptura[idx]
        naoGravado = idx
        eventosNaoGravados.clear()
        eventosNaoGravados += eventosPasso
        relatorio.linha("captura ${item.id}: NAO gravado ($n msgs chegaram; saiu por $como sem confirmar)")
        capAviso.text = "${item.nome} · ${item.onde} NÃO foi gravado. Chegaram $n mensagens e você saiu por $como " +
            "sem tocar em Confirmar. Para gravar, volte e confirme."
        capAvisoLinha.visibility = View.VISIBLE
        Toast.makeText(this, "${item.nome} · ${item.onde} NÃO foi gravado", Toast.LENGTH_LONG).show()
    }

    private fun esconderAviso() {
        naoGravado = null
        eventosNaoGravados.clear()
        capAvisoLinha.visibility = View.GONE
    }

    /** Volta ao passo não gravado com as mensagens que tinham chegado: basta tocar em Confirmar. */
    private fun voltarAoNaoGravado() {
        val i = naoGravado ?: return
        val guardados = ArrayList(eventosNaoGravados)
        esconderAviso()
        if (aba != Aba.CAPTURA) mostrar(Aba.CAPTURA)
        irPara(i)
        eventosPasso += guardados
        atualizarCaptura()
    }

    private fun proximoPendente() {
        val n = itensCaptura.size
        for (k in 1..n) {
            val j = (idx + k) % n
            if (estado.capturas[itensCaptura[j].id] == null) { sairDoPasso(j, "Próximo pendente"); return }
        }
        aviso("Nenhum controle pendente na captura")
    }

    /** O toque do jog registra tudo o que chegar (nota e giro, separados); os outros passos usam a classificação comum. */
    private fun classificarPasso(item: ItemControle): Captura =
        if (item.id.endsWith(".jog.toque")) Classificador.classificarToque(eventosPasso) else Classificador.classificar(eventosPasso)

    private fun atualizarCaptura() {
        val item = itensCaptura[idx]
        val feitos = itensCaptura.count { estado.capturas[it.id] != null }
        capTitulo.text = "Controle ${idx + 1} de ${itensCaptura.size} · ${item.funcao} · ${item.nome} · ${item.onde}" +
            "      (capturados $feitos, pendentes ${itensCaptura.size - feitos})"
        capInstrucao.text = item.instrucao
        val dica = Hipoteses.rotulo(item.id)
        capDica.text = if (dica.isEmpty()) "" else "$dica (só rótulo; não entra no mapa)"
        capRegistrado.text = estado.capturas[item.id]?.let { "Já registrado: ${it.resumo()}" } ?: "Pendente"
        val c = classificarPasso(item)
        val sb = StringBuilder("Chegou agora: ").append(c.resumo())
        if (c.todasAsFontes.size > 1) {
            sb.append("\n\nTodas as fontes, todas entram no registro:")
            c.todasAsFontes.forEach { sb.append("\n  ${it.descricao()}") }
        }
        if (c.intrusas.isNotEmpty()) {
            sb.append("\n\n${c.intrusas.size} intrusa(s), fora do registro:")
            c.intrusas.takeLast(6).forEach { sb.append("\n  ${it.msg.hex().padEnd(9)} ${it.msg.descricao()}") }
        }
        capVivo.text = sb
    }

    private fun confirmarCaptura() {
        val item = itensCaptura[idx]
        val c = classificarPasso(item)
        if (c.tipo == TipoControle.NADA) { aviso("Nada chegou. Mexa no controle ou pule."); return }
        if (naoGravado == idx) esconderAviso()
        estado.capturas[item.id] = c
        relatorio.linha("captura ${item.id} ${item.funcao} ${item.nome} ${item.onde}: ${c.resumo()}" +
            if (c.intrusas.isEmpty()) "" else "; ${c.intrusas.size} intrusa(s) descartada(s)")
        salvarMapa(false)
        irPara(idx + 1)
    }

    // ---------------------------------------------------------------- jog

    private fun painelJog(): View {
        val p = coluna()
        val d = linha()
        d.addView(botao("Deck 1") { deckJog = 1; voltaArmada = false; atualizarJog() }, peso())
        d.addView(botao("Deck 2") { deckJog = 2; voltaArmada = false; atualizarJog() }, peso())
        p.addView(d)
        jogVolta = texto(22f).also { it.setTextColor(Color.WHITE); p.addView(it) }
        val b = linha()
        b.addView(botao("Começar volta") { comecarVolta() }, peso())
        b.addView(botao("Gravar volta") { gravarVolta() }, peso())
        b.addView(botao("Apagar voltas do deck") {
            estado.voltas.getValue(deckJog).clear(); voltaArmada = false
            relatorio.linha("jog deck $deckJog: voltas apagadas"); atualizarJog()
        }, peso())
        p.addView(b)
        jogVivo = texto(18f).also { it.typeface = Typeface.MONOSPACE; p.addView(it) }
        jogResumo = texto(15f).also { it.typeface = Typeface.MONOSPACE; p.addView(it) }
        return rolar(p)
    }

    /** Fonte e centro do giro do jog, vindos da captura (borda, ou topo se a borda não deu relativo). */
    private fun referenciaJog(deck: Int): Captura? =
        listOf("d$deck.jog.borda", "d$deck.jog.topo").firstNotNullOfOrNull { id ->
            estado.capturas[id]?.takeIf { it.tipo == TipoControle.RELATIVO && it.centro != null }
        }

    private fun sentidoDaVolta(k: Int) = if (k < Mapa.VOLTAS_POR_SENTIDO) 1 else -1

    private fun comecarVolta() {
        if (referenciaJog(deckJog) == null) {
            aviso("Capture antes o giro pela borda do jog do deck $deckJog (aba Captura)"); return
        }
        if (estado.voltas.getValue(deckJog).size >= 2 * Mapa.VOLTAS_POR_SENTIDO) {
            aviso("As seis voltas do deck $deckJog já estão gravadas"); return
        }
        eventosVolta.clear()
        voltaArmada = true
        atualizarJog()
    }

    private fun gravarVolta() {
        val ref = referenciaJog(deckJog) ?: return
        if (!voltaArmada) { aviso("Toque em Começar volta antes de girar"); return }
        val (passos, n) = Classificador.contarPassos(eventosVolta, ref.principal!!, ref.centro!!)
        if (n == 0) { aviso("Nenhuma mensagem do jog chegou"); return }
        val lista = estado.voltas.getValue(deckJog)
        val v = Volta(sentidoDaVolta(lista.size), passos, n, ref.principal, ref.centro)
        lista += v
        voltaArmada = false
        relatorio.linha("jog deck $deckJog volta ${lista.size} (${v.sentidoNome}): $passos passos em $n msgs, fonte ${ref.principal.descricao()}")
        salvarMapa(false)
        atualizarJog()
    }

    private fun atualizarJog() {
        val lista = estado.voltas.getValue(deckJog)
        val k = lista.size
        jogVolta.text = if (k >= 2 * Mapa.VOLTAS_POR_SENTIDO) "Deck $deckJog: as seis voltas estão gravadas"
        else "Deck $deckJog · volta ${k + 1} de ${2 * Mapa.VOLTAS_POR_SENTIDO}: gire UMA volta inteira no sentido " +
            (if (sentidoDaVolta(k) > 0) "horário" else "anti-horário") +
            ", devagar, pela borda, usando a marca do prato. Toque Começar antes e Gravar depois."
        val ref = referenciaJog(deckJog)
        jogVivo.text = when {
            ref == null -> "Falta capturar o giro do jog do deck $deckJog (aba Captura)."
            !voltaArmada -> "Parado. Fonte do giro: ${ref.principal!!.descricao()}, centro ${hex(ref.centro!!)}"
            else -> {
                val (p, n) = Classificador.contarPassos(eventosVolta, ref.principal!!, ref.centro!!)
                "Contando: $p passos ($n msgs)"
            }
        }
        val sb = StringBuilder()
        for (d in 1..2) {
            val vs = estado.voltas.getValue(d)
            val h = vs.filter { it.sentidoPedido > 0 }.joinToString(", ") { it.passos.toString() }
            val a = vs.filter { it.sentidoPedido < 0 }.joinToString(", ") { it.passos.toString() }
            sb.append("Deck $d · horário: ${h.ifEmpty { "-" }} · anti-horário: ${a.ifEmpty { "-" }}\n")
            listOf("toque" to "d$d.jog.toque", "topo " to "d$d.jog.topo", "borda" to "d$d.jog.borda").forEach { (r, id) ->
                sb.append("   $r: ${estado.capturas[id]?.resumo() ?: "pendente"}\n")
            }
            val topo = estado.capturas["d$d.jog.topo"]
            val borda = estado.capturas["d$d.jog.borda"]
            sb.append("   borda difere do topo: " +
                (if (topo == null || borda == null) "pendente" else if (topo.fontes != borda.fontes) "sim" else "não") + "\n\n")
        }
        jogResumo.text = sb
    }

    // ---------------------------------------------------------------- luzes (2.2)

    private fun painelLuzes(): View {
        val p = coluna()
        val topo = linha()
        topo.addView(botao("Começar / recomeçar lista") { montarTarefas() }, peso())
        topo.addView(botao("Mandar de novo") { mandarDeNovo() }, peso())
        topo.addView(botao("Pular esta luz") { pularLuz() }, peso())
        p.addView(topo)
        luzTitulo = texto(22f).also { it.setTextColor(Color.WHITE); p.addView(it) }
        luzTexto = texto(18f).also { it.setTextColor(Color.WHITE); p.addView(it) }
        val r = linha()
        luzR1 = botao("") { responderLuz(1) }.also { r.addView(it, peso()) }
        luzR2 = botao("") { responderLuz(2) }.also { r.addView(it, peso()) }
        luzR3 = botao("") { responderLuz(3) }.also { r.addView(it, peso()) }
        p.addView(r)
        luzLista = texto(14f).also { it.typeface = Typeface.MONOSPACE; p.addView(it) }
        return rolar(p)
    }

    /**
     * Uma tarefa por luz. Botão com captura: acende com o liga que chegou e apaga com o desliga.
     * Botão sem captura: o passo pede para apertar e usa o que chegar (não há hipótese para botão).
     * Luz de nível: só de saída, não há o que apertar; é o único caso que usa o número da hipótese.
     */
    private fun montarTarefas() {
        sairDasLuzes()
        val t = ArrayList<TarefaLuz>()
        var aCapturar = 0
        for (item in Controles.LISTA) {
            if (item.testarLuz) {
                val c = estado.capturas[item.id]
                t += if (c != null && botaoUsavel(c)) tarefaDeCaptura(item, c)
                else TarefaLuz(item, TipoLuz.BOTAO, null, null, FonteLuz.CAPTURA, "").also { aCapturar++ }
            } else if (item.passo == Passo.LUZ_NIVEL) {
                val d = item.deck!!
                val canalFader = estado.capturas["m$d.fader"]?.principal?.canal
                val canal = canalFader ?: Hipoteses.canalLuzNivel(d)
                val st = 0xB0 or (canal - 1)
                val n = Hipoteses.NUMERO_LUZ_NIVEL
                t += TarefaLuz(item, TipoLuz.NIVEL, listOf(st, n, 127), listOf(st, n, 0), FonteLuz.HIPOTESE,
                    "número da hipótese (luz só de saída, não há o que capturar); canal " +
                        if (canalFader != null) "capturado do fader do canal $d" else "da hipótese")
            }
        }
        tarefas = t
        idxLuz = 0
        relatorio.linha("luzes: ${t.size} a testar; $aCapturar botao(oes) sem captura, capturados no proprio passo")
        iniciarTarefa()
    }

    private fun botaoUsavel(c: Captura) =
        (c.tipo == TipoControle.BOTAO || c.tipo == TipoControle.BOTAO_SO_LIGA) && c.liga != null

    private fun tarefaDeCaptura(item: ItemControle, c: Captura): TarefaLuz {
        // Números e valores da captura: acende com o liga que chegou, apaga com o desliga que chegou.
        val liga = c.liga!!
        val desliga = c.desliga ?: listOf(liga[0], liga[1], 0)
        return TarefaLuz(item, TipoLuz.BOTAO, liga, desliga, FonteLuz.CAPTURA,
            if (c.desliga == null) "desliga por nota com valor zero (não chegou desliga na captura)" else "")
    }

    private fun iniciarTarefa() {
        ui.removeCallbacks(verificarSoLiga)
        if (idxLuz >= tarefas.size) { faseLuz = FaseLuz.FIM; atualizarLuzes(); return }
        val t = tarefas[idxLuz]
        when {
            t.tipo == TipoLuz.BOTAO && t.liga == null -> { eventosLuz.clear(); faseLuz = FaseLuz.CAPTURAR }
            t.tipo == TipoLuz.BOTAO -> { acender(t); faseLuz = FaseLuz.ACENDEU }
            else -> faseLuz = FaseLuz.VARRER
        }
        atualizarLuzes()
    }

    private fun acender(t: TarefaLuz) {
        val liga = t.liga ?: return
        enviar(liga)
        luzAcesa = t.desliga
    }

    private fun apagar(t: TarefaLuz) {
        t.desliga?.let { enviar(it) }
        luzAcesa = null
    }

    /** Ao recomeçar a lista ou sair do passo: apaga a luz que a Bancada deixou acesa e para a varredura. */
    private fun sairDasLuzes() {
        ui.removeCallbacksAndMessages(tokenVarredura)
        ui.removeCallbacks(verificarSoLiga)
        if (varrendo) {
            varrendo = false
            tarefas.getOrNull(idxLuz)?.let { apagar(it) }
            if (faseLuz == FaseLuz.VARRER) atualizarLuzes()
        }
        luzAcesa?.let { enviar(it) }
        luzAcesa = null
        eventosLuz.clear()
    }

    // Botão sem captura: o que chega no passo.
    private fun processarCapturaLuz() {
        val c = Classificador.classificar(eventosLuz)
        when (c.tipo) {
            TipoControle.BOTAO -> usarCapturaLuz(c)
            // Só o liga até agora: espera um pouco pelo desliga (o soltar do botão) antes de seguir.
            TipoControle.BOTAO_SO_LIGA -> { ui.removeCallbacks(verificarSoLiga); ui.postDelayed(verificarSoLiga, ESPERA_DESLIGA_MS) }
            else -> Unit
        }
        atualizarLuzes()
    }

    private val verificarSoLiga = Runnable {
        if (faseLuz != FaseLuz.CAPTURAR) return@Runnable
        val c = Classificador.classificar(eventosLuz)
        if (botaoUsavel(c)) usarCapturaLuz(c)
    }

    /** Grava o botão como captura (vale também para a aba Captura e o mapa) e segue para o teste da luz. */
    private fun usarCapturaLuz(c: Captura) {
        ui.removeCallbacks(verificarSoLiga)
        val t = tarefas.getOrNull(idxLuz) ?: return
        val item = t.item
        estado.capturas[item.id] = c
        relatorio.linha("captura ${item.id} ${item.funcao} ${item.nome} ${item.onde}: ${c.resumo()}" +
            (if (c.intrusas.isEmpty()) "" else "; ${c.intrusas.size} intrusa(s) descartada(s)") + " (no passo das luzes)")
        salvarMapa(false)
        val nova = tarefaDeCaptura(item, c)
        tarefas = tarefas.toMutableList().also { it[idxLuz] = nova }
        eventosLuz.clear()
        acender(nova)
        faseLuz = FaseLuz.ACENDEU
        atualizarLuzes()
    }

    private fun enviar(b: List<Int>): Boolean {
        val ok = conexao.enviar(b)
        if (!ok) aviso("Não deu para mandar ${b.joinToString(" ") { "%02X".format(it) }} (SB3 desligada ou sem porta de entrada)")
        return ok
    }

    private fun mandarDeNovo() {
        if (idxLuz >= tarefas.size) return
        val t = tarefas[idxLuz]
        when (faseLuz) {
            FaseLuz.ACENDEU -> acender(t)
            FaseLuz.APAGOU -> apagar(t)
            FaseLuz.VARRER, FaseLuz.ACOMPANHOU -> varrer(t)
            FaseLuz.CAPTURAR, FaseLuz.FIM -> Unit
        }
    }

    private fun varrer(t: TarefaLuz) {
        if (varrendo) return
        val liga = t.liga ?: return
        varrendo = true
        val st = liga[0]
        val n = liga[1]
        val max = liga[2]
        luzAcesa = t.desliga
        for (v in 0..max) ui.postDelayed({ enviar(listOf(st, n, v)) }, tokenVarredura, v * 16L)
        ui.postDelayed({
            apagar(t)
            varrendo = false
            faseLuz = FaseLuz.ACOMPANHOU
            atualizarLuzes()
        }, tokenVarredura, max * 16L + 1000L)
        atualizarLuzes()
    }

    private fun pularLuz() {
        if (idxLuz >= tarefas.size) return
        sairDasLuzes()
        relatorio.linha("luz ${tarefas[idxLuz].item.id}: pulada")
        idxLuz++
        iniciarTarefa()
    }

    private fun responderLuz(r: Int) {
        if (idxLuz >= tarefas.size || varrendo) return
        val t = tarefas[idxLuz]
        when (faseLuz) {
            FaseLuz.ACENDEU -> {
                apagar(t)
                if (r == 1) { faseLuz = FaseLuz.APAGOU; atualizarLuzes(); return }
                if (r == 2) registrarLuz(t, "nao_acende") else return
            }
            FaseLuz.APAGOU -> when (r) {
                1 -> registrarLuz(t, "acende_e_apaga")
                2 -> registrarLuz(t, "acende_nao_apaga")
                else -> return
            }
            FaseLuz.VARRER -> if (r == 1) { varrer(t); return } else return
            FaseLuz.ACOMPANHOU -> registrarLuz(t, when (r) { 1 -> "acompanha"; 2 -> "acompanha_em_parte"; else -> "nao_acende" })
            FaseLuz.CAPTURAR, FaseLuz.FIM -> return
        }
        idxLuz++
        iniciarTarefa()
    }

    private fun registrarLuz(t: TarefaLuz, resultado: String) {
        val liga = t.liga ?: return
        estado.luzes[t.item.id] = ResultadoLuz(resultado, t.fonte, liga, t.desliga, t.obs)
        relatorio.linha("luz ${t.item.id} ${t.item.nome} ${t.item.onde}: $resultado (fonte ${t.fonte.chave}, " +
            "liga ${liga.joinToString(" ") { "%02X".format(it) }})" + if (t.obs.isEmpty()) "" else " · ${t.obs}")
        salvarMapa(false)
    }

    /** Onde o controle fica na SB3, para a frase da tela. */
    private fun lugar(item: ItemControle): String = when {
        item.deck == null -> "no mixer, ao centro"
        item.id.startsWith("m") -> "no mixer, canal ${item.deck}"
        item.deck == 1 -> "no deck 1, lado esquerdo"
        else -> "no deck 2, lado direito"
    }

    private fun hexBytes(b: List<Int>?) = b?.joinToString(" ") { "%02X".format(it) } ?: "-"

    private fun atualizarLuzes() {
        val t = tarefas.getOrNull(idxLuz)
        if (tarefas.isEmpty() || t == null || faseLuz == FaseLuz.FIM) {
            luzTitulo.text = if (tarefas.isEmpty()) "Toque em Começar para testar as luzes, uma por vez." else "Lista de luzes terminada"
            luzTexto.text = if (tarefas.isEmpty()) "Se um botão ainda não foi capturado, a própria tela pede para apertá-lo." else ""
            listOf(luzR1, luzR2, luzR3).forEach { it.visibility = View.INVISIBLE }
        } else {
            val nome = t.item.nome
            val onde = lugar(t.item)
            luzTitulo.text = "Luz ${idxLuz + 1} de ${tarefas.size}: $nome · ${t.item.onde}" +
                if (t.fonte == FonteLuz.HIPOTESE) "   [HIPÓTESE]" else ""
            val texto = when (faseLuz) {
                FaseLuz.CAPTURAR -> {
                    val c = Classificador.classificar(eventosLuz)
                    "Este botão ainda não foi capturado. Aperte e solte $nome, $onde. " +
                        "A Bancada usa o que chegar para acender a luz dele.\n\n" +
                        if (eventosLuz.isEmpty()) "Esperando o botão..." else "Chegou: ${c.resumo()}" +
                            if (botaoUsavel(c)) "" else "\nIsso não parece o botão. Aperte e solte $nome."
                }
                FaseLuz.ACENDEU -> "A Bancada mandou acender a luz do botão $nome, $onde (mensagem ${hexBytes(t.liga)}). " +
                    "Olhe o botão: a luz acendeu?"
                FaseLuz.APAGOU -> "A Bancada mandou apagar a mesma luz (mensagem ${hexBytes(t.desliga)}). A luz apagou?"
                FaseLuz.VARRER -> if (varrendo) "Mandando o nível subir de zero ao máximo, em cerca de dois segundos. Olhe os LEDs de nível, $onde."
                    else "Luz de nível: não há botão para apertar, então a Bancada usa o número da hipótese. " +
                        "Toque em Varrer: ela manda o nível subir de zero ao máximo (mensagem ${hexBytes(t.liga)} no fim). " +
                        "Olhe os LEDs de nível, $onde."
                FaseLuz.ACOMPANHOU -> "Os LEDs de nível, $onde, subiram junto com o nível mandado?"
                FaseLuz.FIM -> ""
            }
            luzTexto.text = texto + if (t.obs.isEmpty()) "" else "\n(${t.obs})"
            val (a, b, c) = when (faseLuz) {
                FaseLuz.CAPTURAR -> Triple("", "", "")
                FaseLuz.ACENDEU -> Triple("Sim, acendeu", "Não acendeu", "")
                FaseLuz.APAGOU -> Triple("Sim, apagou", "Não, continua acesa", "")
                FaseLuz.VARRER -> Triple(if (varrendo) "Varrendo..." else "Varrer", "", "")
                FaseLuz.ACOMPANHOU -> Triple("Sim, subiram", "Só uma parte", "Não acenderam")
                FaseLuz.FIM -> Triple("", "", "")
            }
            listOf(luzR1 to a, luzR2 to b, luzR3 to c).forEach { (btn, s) ->
                btn.text = s; btn.visibility = if (s.isEmpty()) View.INVISIBLE else View.VISIBLE
            }
        }
        val sb = StringBuilder("Resultados:\n")
        Controles.LISTA.filter { it.testarLuz || it.passo == Passo.LUZ_NIVEL }.forEach {
            val l = estado.luzes[it.id]
            sb.append("  ${(it.nome + " " + it.onde).padEnd(30)} ${l?.let { r -> r.resultado + if (r.fonte == FonteLuz.HIPOTESE) " (hipótese)" else "" } ?: "pendente"}\n")
        }
        luzLista.text = sb
    }

    // ---------------------------------------------------------------- volumes (2.3)

    private fun painelVolumes(): View {
        val p = coluna()
        val t = linha()
        t.addView(botao("Ligar tom") { ligarTom() }, peso())
        t.addView(botao("Desligar tom") { desligarTom() }, peso())
        p.addView(t)
        volTom = texto(14f).also { it.typeface = Typeface.MONOSPACE; p.addView(it) }
        volTitulo = texto(22f).also { it.setTextColor(Color.WHITE); p.addView(it) }
        val r = linha()
        r.addView(botao("Volume mudou: sim") { responderVolume(true) }, peso())
        r.addView(botao("Volume mudou: não") { responderVolume(false) }, peso())
        r.addView(botao("Repetir") { eventosVol.clear(); atualizarVolumes() }, peso())
        r.addView(botao("Outro botão") { idxVol = (idxVol + 1) % itensVolume.size; eventosVol.clear(); atualizarVolumes() }, peso())
        p.addView(r)
        volVivo = texto(15f).also { it.typeface = Typeface.MONOSPACE; p.addView(it) }
        return rolar(p)
    }

    private fun ligarTom() {
        if (tomLigado) return
        val dev = SaidaUsb.acharSb3(this) ?: run { aviso("SB3 não encontrada como saída de áudio USB"); return }
        val r = SaidaUsb.abrirTom(dev.id)
        tomLigado = !r.startsWith("ERRO")
        relatorio.linha("volumes: abrir tom: $r")
        if (!tomLigado) aviso(r)
        atualizarTom()
    }

    private fun desligarTom() {
        if (!tomLigado) return
        SaidaUsb.fechar()
        tomLigado = false
        relatorio.linha("volumes: tom desligado")
        atualizarTom()
    }

    private fun atualizarTom() {
        volTom.text = if (!tomLigado) "Tom desligado. Ligue: grave (220 Hz) no master, agudo (880 Hz) no fone."
        else "Tom ligado · aberta ${SaidaUsb.aberta()} · falhas ${SaidaUsb.falhas()} · latência %.1f ms · erro ${SaidaUsb.erro()}"
            .format(SaidaUsb.latenciaMs())
    }

    private fun responderVolume(mudou: Boolean) {
        val item = itensVolume[idxVol]
        val fontes = eventosVol.map { it.msg.fonte }.distinct()
        val r = ResultadoVolume(fontes, eventosVol.size, mudou)
        estado.volumes[item.id] = r
        relatorio.linha("volume ${item.funcao} ${item.nome}: mandou MIDI ${if (r.mandouMidi) "sim (${r.mensagens} msgs: ${fontes.joinToString { it.descricao() }})" else "não"}; " +
            "volume mudou sem o app: ${if (mudou) "sim" else "não"}" + if (!tomLigado) " (tom estava desligado)" else "")
        salvarMapa(false)
        idxVol = (idxVol + 1) % itensVolume.size
        eventosVol.clear()
        atualizarVolumes()
    }

    private fun atualizarVolumes() {
        val item = itensVolume[idxVol]
        volTitulo.text = "${item.funcao} · ${item.nome}: ${item.instrucao}"
        val sb = StringBuilder()
        estado.volumes[item.id]?.let { sb.append("Já respondido: MIDI ${if (it.mandouMidi) "sim" else "não"}, volume mudou ${if (it.volumeMudou) "sim" else "não"}\n\n") }
        if (eventosVol.isEmpty()) sb.append("Nenhuma mensagem MIDI neste passo.")
        else {
            sb.append("${eventosVol.size} mensagem(ns) MIDI neste passo:\n")
            eventosVol.map { it.msg.fonte }.distinct().forEach { sb.append("  ${it.descricao()}\n") }
        }
        volVivo.text = sb
    }

    // ---------------------------------------------------------------- monitor livre

    private fun painelMonitor(): View {
        val p = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val b = linha()
        b.addView(botao("Limpar") { linhasMonitor.clear(); atualizarMonitor() }, peso())
        b.addView(botao("Pausar / seguir") { monitorPausado = !monitorPausado; aviso(if (monitorPausado) "Monitor pausado" else "Monitor seguindo") }, peso())
        p.addView(b)
        monitorTexto = texto(14f).also { it.typeface = Typeface.MONOSPACE }
        monitorRolagem = ScrollView(this).apply { addView(monitorTexto) }
        p.addView(monitorRolagem, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        return p
    }

    private fun adicionarMonitor(s: String) {
        linhasMonitor.addLast(s)
        while (linhasMonitor.size > 400) linhasMonitor.removeFirst()
    }

    private fun atualizarMonitor() {
        monitorTexto.text = if (linhasMonitor.isEmpty()) "Toda mensagem que chegar aparece aqui, em hexadecimal." else linhasMonitor.joinToString("\n")
        monitorRolagem.post { monitorRolagem.fullScroll(View.FOCUS_DOWN) }
    }

    // ---------------------------------------------------------------- mapa (2.4)

    private fun painelMapa(): View {
        val p = coluna()
        p.addView(botao("Gravar t4_mapa.json") { salvarMapa(true) })
        mapaTexto = texto(14f).also { it.typeface = Typeface.MONOSPACE; p.addView(it) }
        return rolar(p)
    }

    private fun arvore() = Mapa.montar(estado, LocalDateTime.now().toString(), conexao.nome)

    private fun salvarMapa(avisar: Boolean) {
        val pasta = relatorio.arquivo.parentFile ?: return
        try {
            val a = arvore()
            val f = MapaJson.gravar(pasta, a)
            if (avisar) {
                relatorio.linha("mapa gravado em ${f.absolutePath}; pendentes ${a["pendentes"]}; chegada: ${textoChegada()}")
                aviso("Mapa gravado: ${f.name}")
            }
        } catch (e: Exception) {
            relatorio.linha("ERRO ao gravar o mapa: $e")
            if (avisar) aviso("Erro ao gravar o mapa: $e")
        }
        if (aba == Aba.MAPA) atualizarMapa()
    }

    private fun atualizarMapa() {
        val a = arvore()
        val sb = StringBuilder("Arquivo: ${relatorio.arquivo.parentFile?.absolutePath}/t4_mapa.json (gravado a cada resposta)\n")
        sb.append("Pendentes: ${a["pendentes"]}   ·   chegada: ${textoChegada()}\n\n")
        @Suppress("UNCHECKED_CAST")
        (a["controles"] as List<Map<String, Any?>>).forEach { m ->
            sb.append("${(m["funcao"].toString()).padEnd(12)} ${(m["nome"].toString() + " " + m["deck"]).padEnd(30)} ${m["estado"]}")
            m["tipo"]?.let { sb.append(" · $it") }
            m["numeros_hex"]?.let { sb.append(" $it") }
            sb.append('\n')
        }
        for (d in 1..2) {
            val vs = estado.voltas.getValue(d)
            sb.append("Jog deck $d: ${vs.size} de ${2 * Mapa.VOLTAS_POR_SENTIDO} voltas ${vs.map { it.passos }}\n")
        }
        mapaTexto.text = sb
    }

    // ---------------------------------------------------------------- views

    private fun coluna() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 8, 0, 8) }
    private fun linha() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    private fun peso() = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
    private fun rolar(v: View) = ScrollView(this).apply { addView(v) }
    private fun texto(tam: Float) = TextView(this).apply { textSize = tam; setPadding(0, 8, 0, 8) }
    private fun botao(r: String, acao: () -> Unit) = Button(this).apply {
        text = r; isAllCaps = false; textSize = 16f; setOnClickListener { acao() }
    }
    private fun aviso(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private companion object {
        val COR_PRINCIPAL = Color.rgb(30, 140, 70)
        val COR_AVISO = Color.rgb(170, 40, 30)
        /** Depois do liga, quanto esperar pelo desliga (o soltar do botão) antes de seguir só com o liga. */
        const val ESPERA_DESLIGA_MS = 700L
    }
}
