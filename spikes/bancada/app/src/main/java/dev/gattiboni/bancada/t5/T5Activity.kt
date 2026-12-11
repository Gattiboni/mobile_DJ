package dev.gattiboni.bancada.t5

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import dev.gattiboni.bancada.comum.Decodificador
import dev.gattiboni.bancada.comum.Relatorio
import dev.gattiboni.bancada.comum.SaidaUsb
import dev.gattiboni.bancada.comum.SeletorFaixaActivity
import java.io.File
import java.util.Locale

/**
 * T5 · Key lock com dois decks.
 *
 * Deck A no master, deck B no fone (chave para somar os dois no master). Cada deck: faixa (só 44.100 Hz),
 * tocar/parar, andamento de -8% a +8% em passos de 0,1%, modo (desligado, Bungee, Signalsmith) e
 * empurrões de ±4% enquanto apertados. Painel ao vivo com os números medidos na função de áudio nativa;
 * teste de esforço de 60 s por modo; nota de ouvido por biblioteca. Tudo vai para o relatório (prefixo T5).
 *
 * Sair da tela, por qualquer caminho (onPause), para os decks e fecha a saída; as faixas continuam
 * carregadas no motor e a saída reabre ao voltar (onResume). Um esforço em andamento é cancelado.
 */
class T5Activity : Activity() {

    private inner class DeckUi(val indice: Int) {
        val letra = if (indice == 0) "A" else "B"
        lateinit var info: TextView
        lateinit var progresso: ProgressBar
        lateinit var tocar: Button
        val botoesModo = ArrayList<Button>()
        lateinit var modoTxt: TextView
        var modo = MotorT5.DESLIGADO
        lateinit var andamentoTxt: TextView
        lateinit var barra: SeekBar
        lateinit var posicao: TextView
        var pct = 0.0
        var empurrao = 0
        var carregada = false
        var carregando = false
        var quadros = 0L
        var cargaMs = -1L
        var nome = ""

        fun aplicarAndamento() {
            val f = Andamento.efetivo(pct, empurrao)
            MotorT5.andamento(indice, f)
            val emp = when (empurrao) { 1 -> "  empurrão +4%"; -1 -> "  empurrão -4%"; else -> "" }
            andamentoTxt.text = if (modo == MotorT5.DESLIGADO)
                "Andamento ${Andamento.texto(pct)}: sem efeito no Desligado (toca em velocidade normal)"
            else "Andamento ${Andamento.texto(pct)} (${fmt("%.3f", f)})$emp"
        }
    }

    private lateinit var rel: Relatorio
    private val ui = Handler(Looper.getMainLooper())
    private val decks = arrayOf(DeckUi(0), DeckUi(1))

    private lateinit var estado: TextView
    private lateinit var painel: TextView
    private lateinit var esforcoTxt: TextView
    private lateinit var esforcoFaixa: TextView
    private lateinit var botaoCancelar: Button
    private val botoesEsforco = mutableListOf<Button>()

    @Volatile private var motorPronto = false
    private var saidaAberta = false
    private var resumida = false

    // Painel ao vivo: retratos a cada 500 ms; a janela é dos últimos 2 s (4 retratos atrás).
    private val retratos = ArrayDeque<Retrato>()
    private var hist = IntArray(0)

    // Teste de esforço.
    private var esforcoModo = -1
    private var esforcoInicio = 0L
    private var esforcoAntes: Retrato? = null
    private var esforcoFalhasAntes = 0
    private var esforcoVoltas = IntArray(2)
    private val esforcoLat = Array(2) { doubleArrayOf(Double.MAX_VALUE, -1.0) }  // min, max (quadros)
    private val resultados = linkedMapOf<String, String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        rel = Relatorio(this, "t5")
        setContentView(montarTela())
        estado.text = "Preparando as bibliotecas..."
        habilitar(false)
        Thread {
            val msg = try {
                MotorT5.iniciar()
            } catch (e: Throwable) {
                "ERRO ao carregar o motor: $e"
            }
            rel.linha("motor: $msg")
            ui.post {
                if (isDestroyed) return@post
                motorPronto = !msg.startsWith("ERRO")
                estado.text = msg
                if (motorPronto) {
                    hist = IntArray(MotorT5.caixas)
                    // O motor nativo vive o processo todo: alinha o estado dele com a tela nova.
                    MotorT5.somar(false)
                    decks.forEach { selecionarModo(it, MotorT5.DESLIGADO, registrar = false) }
                    habilitar(true)
                    if (resumida) abrirSaida()
                    ui.post(tique)
                }
            }
        }.start()
    }

    override fun onResume() {
        super.onResume()
        resumida = true
        // Volta à tela: reabre a saída; as faixas continuam carregadas no motor.
        if (motorPronto && !saidaAberta) abrirSaida()
    }

    /** Saiu da tela (voltar, início, outra tela, seletor de faixa): para os decks e fecha a saída. */
    override fun onPause() {
        resumida = false
        if (motorPronto) {
            if (esforcoModo >= 0) cancelarEsforco("saiu da tela")
            decks.forEach { MotorT5.tocar(it.indice, false); it.tocar.text = "Tocar" }
            if (saidaAberta) {
                MotorT5.fechar()
                saidaAberta = false
                rel.linha("saida fechada: saiu da tela (decks parados, faixas mantidas)")
            }
        }
        super.onPause()
    }

    override fun onDestroy() {
        ui.removeCallbacksAndMessages(null)
        if (motorPronto) {
            if (esforcoModo >= 0) cancelarEsforco("tela fechada")
            MotorT5.fechar()
            MotorT5.descarregarTudo()
        }
        super.onDestroy()
    }

    // ------------------------------------------------------------------ tela

    private fun montarTela(): View {
        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 24)
        }
        raiz.addView(TextView(this).apply { text = "T5 · Key lock com dois decks"; textSize = 20f })
        estado = TextView(this).apply { textSize = 13f }
        raiz.addView(estado)

        val linhaSaida = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        linhaSaida.addView(botao("Reabrir saída") { abrirSaida() })
        linhaSaida.addView(CheckBox(this).apply {
            text = "Somar A + B no master"
            setOnCheckedChangeListener { _, v ->
                MotorT5.somar(v)
                rel.linha("somar A+B no master: ${if (v) "ligado" else "desligado"}")
            }
        })
        raiz.addView(linhaSaida)

        val colunas = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (d in decks) {
            colunas.addView(montarDeck(d), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        raiz.addView(colunas)

        raiz.addView(titulo("Painel ao vivo"))
        painel = TextView(this).apply { typeface = Typeface.MONOSPACE; textSize = 12f }
        raiz.addView(painel)
        raiz.addView(botao("Gravar painel no relatório") { rel.linha("painel:\n${painel.text}") })

        raiz.addView(titulo("Teste de esforço (60 s, dois decks, andamento varrendo de -8% a +8%)"))
        raiz.addView(TextView(this).apply {
            text = "Para ouvir: o deck A sai no master e o deck B só no fone (a não ser que \"Somar A + B no master\" esteja marcado)."
            textSize = 14f
        })
        val linhaEsf = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (m in 0 until 3) {
            val b = botao("Esforço: ${MotorT5.NOMES_MODO[m]}") { iniciarEsforco(m) }
            botoesEsforco += b
            linhaEsf.addView(b)
        }
        botaoCancelar = botao("Cancelar esforço") { cancelarEsforco("cancelado pelo usuário") }.apply {
            visibility = View.GONE
            backgroundTintList = ColorStateList.valueOf(COR_ALERTA)
            setTextColor(Color.WHITE)
        }
        linhaEsf.addView(botaoCancelar)
        raiz.addView(linhaEsf)
        esforcoFaixa = TextView(this).apply {
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setBackgroundColor(COR_ALERTA)
            setPadding(24, 16, 24, 16)
            visibility = View.GONE
        }
        raiz.addView(esforcoFaixa)
        esforcoTxt = TextView(this).apply { typeface = Typeface.MONOSPACE; textSize = 12f }
        raiz.addView(esforcoTxt)

        raiz.addView(titulo("Nota de ouvido (uma biblioteca por linha)"))
        for (m in listOf(MotorT5.BUNGEE, MotorT5.SIGNALSMITH)) raiz.addView(montarNota(MotorT5.NOMES_MODO[m]))

        return ScrollView(this).apply {
            fitsSystemWindows = true
            addView(raiz)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun montarDeck(d: DeckUi): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(8, 16, 8, 16)
        }
        col.addView(titulo("Deck ${d.letra} (${if (d.indice == 0) "master" else "fone"})"))
        col.addView(botao("Escolher faixa") {
            if (d.carregando) return@botao
            @Suppress("DEPRECATION")
            startActivityForResult(SeletorFaixaActivity.intent(this), PEDIDO_BASE + d.indice)
        })
        d.info = TextView(this).apply { text = "sem faixa"; textSize = 13f }
        col.addView(d.info)
        d.progresso = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
        }
        col.addView(d.progresso)

        val linhaTocar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        d.tocar = botao("Tocar") { alternarTocar(d) }
        linhaTocar.addView(d.tocar)
        linhaTocar.addView(botao("Início") {
            MotorT5.inicio(d.indice)
            rel.linha("deck ${d.letra}: volta ao inicio")
        })
        col.addView(linhaTocar)

        // Modo: três botões lado a lado, o escolhido destacado.
        val linhaModo = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (m in 0 until 3) {
            val b = botao(MotorT5.NOMES_MODO[m]) {
                if (!motorPronto || esforcoModo >= 0) return@botao
                selecionarModo(d, m, registrar = true)
            }
            d.botoesModo += b
            linhaModo.addView(b, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        col.addView(linhaModo)
        d.modoTxt = TextView(this).apply { textSize = 14f }
        col.addView(d.modoTxt)

        d.andamentoTxt = TextView(this).apply { textSize = 14f }
        col.addView(d.andamentoTxt)
        d.barra = SeekBar(this).apply {
            max = Andamento.PASSOS
            progress = Andamento.CENTRO
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, doUsuario: Boolean) {
                    d.pct = Andamento.pctDoProgresso(p)
                    if (motorPronto && esforcoModo < 0) d.aplicarAndamento()
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {
                    rel.linha("deck ${d.letra}: andamento ${Andamento.texto(d.pct)}")
                }
            })
        }
        col.addView(d.barra)

        val linhaEmp = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for ((rotulo, sentido) in listOf("−4%" to -1, "Zerar" to 0, "+4%" to 1)) {
            val b = Button(this).apply { text = rotulo; isAllCaps = false }
            if (sentido == 0) {
                b.setOnClickListener { d.barra.progress = Andamento.CENTRO }
            } else {
                b.setOnTouchListener { v, ev ->
                    when (ev.actionMasked) {
                        MotionEvent.ACTION_DOWN -> { d.empurrao = sentido; v.isPressed = true }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { d.empurrao = 0; v.isPressed = false }
                        else -> return@setOnTouchListener true
                    }
                    if (motorPronto && esforcoModo < 0) d.aplicarAndamento()
                    true
                }
            }
            linhaEmp.addView(b)
        }
        col.addView(linhaEmp)

        d.posicao = TextView(this).apply { textSize = 13f; typeface = Typeface.MONOSPACE }
        col.addView(d.posicao)
        return col
    }

    /** Uma biblioteca por linha: nome, nota de 1 a 5, texto largo com várias linhas e o botão de gravar. */
    private fun montarNota(biblioteca: String): View {
        val linha = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(0, 8, 0, 8)
        }
        linha.addView(TextView(this).apply {
            text = biblioteca
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            minWidth = (110 * resources.displayMetrics.density).toInt()
        })
        linha.addView(TextView(this).apply { text = "nota"; textSize = 14f })
        val nota = Spinner(this).apply {
            adapter = ArrayAdapter(this@T5Activity, android.R.layout.simple_spinner_dropdown_item, arrayOf("1", "2", "3", "4", "5"))
            setSelection(2)
        }
        linha.addView(nota)
        val texto = EditText(this).apply {
            hint = "como soou $biblioteca"
            isSingleLine = false
            minLines = 2
            maxLines = 5
            textSize = 15f
        }
        linha.addView(texto, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        linha.addView(botao("Gravar nota") {
            val n = nota.selectedItem as String
            val t = texto.text.toString().trim()
            rel.linha("nota de ouvido $biblioteca: $n de 5 | ${t.replace('\n', ' ').ifEmpty { "(sem comentario)" }}")
            Toast.makeText(this, "Nota de $biblioteca gravada", Toast.LENGTH_SHORT).show()
        })
        return linha
    }

    private fun botao(texto: String, acao: () -> Unit) = Button(this).apply {
        text = texto
        isAllCaps = false
        setOnClickListener { acao() }
    }

    private fun titulo(texto: String) = TextView(this).apply {
        text = texto
        textSize = 16f
        setTypeface(typeface, Typeface.BOLD)
        setPadding(0, 24, 0, 8)
    }

    private fun habilitar(v: Boolean) {
        botoesEsforco.forEach { it.isEnabled = v }
        decks.forEach { d -> d.tocar.isEnabled = v; d.botoesModo.forEach { it.isEnabled = v }; d.barra.isEnabled = v }
    }

    /** Liga o modo no motor, destaca o botão escolhido e explica o modo em uma linha. */
    private fun selecionarModo(d: DeckUi, m: Int, registrar: Boolean) {
        MotorT5.modo(d.indice, m)
        d.modo = m
        d.botoesModo.forEachIndexed { i, b ->
            val sel = i == m
            b.backgroundTintList = if (sel) ColorStateList.valueOf(COR_ESCOLHIDO) else null
            b.setTextColor(if (sel) Color.WHITE else corTextoBotao)
            b.setTypeface(null, if (sel) Typeface.BOLD else Typeface.NORMAL)
        }
        d.modoTxt.text = when (m) {
            MotorT5.DESLIGADO -> "Desligado: velocidade normal, sem key lock."
            else -> "${MotorT5.NOMES_MODO[m]}: key lock ligado; o andamento muda a velocidade sem mudar o tom."
        }
        d.aplicarAndamento()
        if (registrar) rel.linha("deck ${d.letra}: modo ${MotorT5.NOMES_MODO[m]}")
    }

    private val corTextoBotao: Int by lazy { Button(this).currentTextColor }

    // ------------------------------------------------------------------ saída e decks

    private fun abrirSaida() {
        if (!motorPronto) return
        val sb3 = SaidaUsb.acharSb3(this)
        if (sb3 == null) {
            estado.text = "SB3 não encontrada: ligue a placa e toque em Reabrir saída"
            rel.linha("saida: SB3 nao encontrada")
            saidaAberta = false
            return
        }
        val msg = MotorT5.abrir(sb3.id)
        saidaAberta = !msg.startsWith("ERRO")
        estado.text = msg
        rel.linha("saida (${sb3.productName}): $msg")
        if (saidaAberta) rel.linha("pedaco real: ${SaidaUsb.pedaco()} quadros")
    }

    private fun alternarTocar(d: DeckUi) {
        if (!d.carregada) { aviso("Deck ${d.letra}: escolha uma faixa"); return }
        val tocando = MotorT5.deck(d.indice)[1] == 1L
        MotorT5.tocar(d.indice, !tocando)
        rel.linha("deck ${d.letra}: ${if (tocando) "parar" else "tocar"} (${MotorT5.NOMES_MODO[d.modo]}, ${Andamento.texto(d.pct)})")
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        val i = requestCode - PEDIDO_BASE
        if (i !in 0..1 || resultCode != RESULT_OK) return
        val caminho = SeletorFaixaActivity.caminho(data) ?: return
        carregar(decks[i], caminho)
    }

    private fun carregar(d: DeckUi, caminho: String) {
        if (!motorPronto) return
        d.carregando = true
        d.progresso.progress = 0
        d.progresso.visibility = View.VISIBLE
        val nome = File(caminho).name
        d.info.text = "decodificando $nome..."
        Thread {
            val t0 = SystemClock.elapsedRealtime()
            var texto: String
            var ok = false
            var bytes = 0L
            var quadros = 0L
            var total = 0L
            try {
                val dec = Decodificador.decodificar(caminho) { p ->
                    ui.post { d.progresso.progress = (p * 100).toInt() }
                }
                if (dec.taxa != SaidaUsb.TAXA) {
                    texto = "RECUSADA: $nome está a ${dec.taxa} Hz; o teste só aceita 44.100 Hz"
                } else if (dec.canais != 1 && dec.canais != 2) {
                    texto = "RECUSADA: $nome tem ${dec.canais} canais; aceita 1 ou 2"
                } else {
                    bytes = MotorT5.carregar(d.indice, dec.pcm, dec.canais)
                    total = SystemClock.elapsedRealtime() - t0
                    quadros = dec.quadros.toLong()
                    if (bytes < 0) {
                        texto = "ERRO ao carregar no motor ($bytes): sem memória?"
                    } else {
                        ok = true
                        texto = "$nome | ${fmt("%.1f", dec.duracaoS)} s, ${dec.canais} canais, ${mb(bytes)} | " +
                            "carga $total ms (decodificação ${dec.tempoMs} ms, ${dec.decodificador})"
                    }
                }
            } catch (e: Throwable) {
                texto = "ERRO ao decodificar $nome: $e"
            }
            rel.linha("carga deck ${d.letra}: $texto")
            ui.post {
                if (isDestroyed) return@post
                d.carregando = false
                d.progresso.visibility = View.GONE
                d.info.text = texto
                if (ok) {
                    d.carregada = true
                    d.nome = nome
                    d.quadros = quadros
                    d.cargaMs = total
                    d.tocar.text = "Tocar"
                } else if (texto.startsWith("RECUSADA")) {
                    aviso(texto)
                }
            }
        }.start()
    }

    // ------------------------------------------------------------------ painel ao vivo

    private val tique = object : Runnable {
        override fun run() {
            if (isDestroyed) return
            atualizarPainel()
            ui.postDelayed(this, PAINEL_MS)
        }
    }

    private fun retratar(): Retrato {
        val h = IntArray(hist.size)
        val largura = MotorT5.histograma(h)
        return Retrato(
            contadores = MotorT5.contadores(),
            hist = h,
            larguraNs = largura,
            decksNs = longArrayOf(MotorT5.deck(0)[2], MotorT5.deck(1)[2]),
        )
    }

    private fun atualizarPainel() {
        val agora = retratar()
        retratos.addLast(agora)
        while (retratos.size > JANELA_RETRATOS + 1) retratos.removeFirst()
        val antes = retratos.first()
        val j = Estatistica.janela(antes, agora, SaidaUsb.TAXA)
        val sb = StringBuilder()
        sb.append("Tempo por pedaço, A+B (últimos ${fmt("%.1f", (retratos.size - 1) * PAINEL_MS / 1000.0)} s, ${j.chamadas} pedaços)\n")
        sb.append("  média ${ms(j.mediaMs)} (${pc(j.pct(j.mediaMs))}) | p99 ${ms(j.p99Ms)} (${pc(j.pct(j.p99Ms))}) | máx ${ms(j.maxMs)} (${pc(j.pct(j.maxMs))})\n")
        sb.append("  pedaço ${fmt("%.0f", j.quadrosPorPedaco)} quadros = ${ms(j.pedacoMs)} | acima do pedaço: ${j.acimaDoPedaco}\n")
        sb.append("  deck A ${ms(Estatistica.mediaDeckMs(antes, agora, 0))} | deck B ${ms(Estatistica.mediaDeckMs(antes, agora, 1))} (média por pedaço)\n")
        val maxExato = agora.contadores[4] / 1e6
        sb.append("  máximo exato desde o último zerar: ${ms(maxExato)}\n")
        sb.append("Falhas de áudio: ${SaidaUsb.falhas()} | latência da saída (AAudio): ${fmt("%.0f", SaidaUsb.latenciaMs())} ms\n")
        for (d in decks) {
            val m = if (esforcoModo >= 0) esforcoModo else d.modo
            val lq = MotorT5.latenciaQuadros(d.indice)
            val lat = if (m == MotorT5.DESLIGADO) "sem biblioteca"
            else if (lq < 0) "sem dado ainda" else "${ms(lq * 1000.0 / SaidaUsb.TAXA)} (${fmt("%.0f", lq)} quadros)"
            sb.append("Latência deck ${d.letra} (${MotorT5.NOMES_MODO[m]}): $lat\n")
        }
        sb.append("Memória das faixas: ${mb(MotorT5.memoria())}")
        for (d in decks) sb.append(" | carga ${d.letra}: ${if (d.cargaMs >= 0) "${d.cargaMs} ms" else "-"}")
        painel.text = sb.toString()

        for (d in decks) {
            val e = MotorT5.deck(d.indice)
            val tocando = e[1] == 1L
            d.tocar.text = if (tocando) "Parar" else "Tocar"
            if (d.carregada) {
                d.posicao.text = "${tempo(e[0])} / ${tempo(d.quadros)}"
            }
        }
        if (esforcoModo >= 0) passoEsforco()
    }

    // ------------------------------------------------------------------ teste de esforço

    private fun iniciarEsforco(modo: Int) {
        if (esforcoModo >= 0) return
        if (!saidaAberta) { aviso("Saída fechada: ligue a SB3 e reabra"); return }
        if (decks.any { !it.carregada }) { aviso("Carregue as duas faixas antes"); return }
        esforcoModo = modo
        botoesEsforco.forEach { it.isEnabled = false }
        botaoCancelar.visibility = View.VISIBLE
        esforcoFaixa.visibility = View.VISIBLE
        esforcoFaixa.text = "TESTE DE ESFORÇO EM ANDAMENTO · ${MotorT5.NOMES_MODO[modo]} · 0 de ${ESFORCO_MS / 1000} s"
        for (d in decks) {
            d.botoesModo.forEach { it.isEnabled = false }
            d.barra.isEnabled = false
            d.tocar.isEnabled = false
            MotorT5.modo(d.indice, modo)
            MotorT5.inicio(d.indice)
            MotorT5.tocar(d.indice, true)
            esforcoLat[d.indice][0] = Double.MAX_VALUE
            esforcoLat[d.indice][1] = -1.0
        }
        esforcoVoltas = IntArray(2)
        esforcoInicio = SystemClock.elapsedRealtime()
        MotorT5.zerarMaximo()
        esforcoAntes = retratar()
        esforcoFalhasAntes = SaidaUsb.falhas()
        rel.linha("esforco ${MotorT5.NOMES_MODO[modo]}: inicio (60 s, deck A varre de -8% a +8%, deck B em oposicao)")
        ui.post(varredura)
    }

    /** Varre o andamento a cada 20 ms: A e B em extremos opostos, período de 8 s. */
    private val varredura = object : Runnable {
        override fun run() {
            if (esforcoModo < 0 || isDestroyed) return
            val t = SystemClock.elapsedRealtime() - esforcoInicio
            for (d in decks) {
                val pct = Andamento.varreduraPct(t, VARREDURA_PERIODO_MS, if (d.indice == 0) 0.0 else 0.5)
                MotorT5.andamento(d.indice, Andamento.fator(pct))
                // No Desligado o andamento não tem efeito: o texto não mostra porcentagens variando.
                d.andamentoTxt.text = if (esforcoModo == MotorT5.DESLIGADO) "Esforço no Desligado: velocidade normal, andamento sem efeito"
                else "Esforço: andamento ${Andamento.texto(pct)}"
            }
            ui.postDelayed(this, 20)
        }
    }

    private fun passoEsforco() {
        val t = SystemClock.elapsedRealtime() - esforcoInicio
        for (d in decks) {
            // Faixa acabou no meio do teste: volta ao início e segue (anotado no resultado).
            if (MotorT5.deck(d.indice)[1] == 0L) {
                MotorT5.inicio(d.indice)
                MotorT5.tocar(d.indice, true)
                esforcoVoltas[d.indice]++
            }
            val lq = MotorT5.latenciaQuadros(d.indice)
            if (lq >= 0) {
                esforcoLat[d.indice][0] = minOf(esforcoLat[d.indice][0], lq)
                esforcoLat[d.indice][1] = maxOf(esforcoLat[d.indice][1], lq)
            }
        }
        val nome = MotorT5.NOMES_MODO[esforcoModo]
        esforcoFaixa.text = "TESTE DE ESFORÇO EM ANDAMENTO · $nome · ${minOf(t, ESFORCO_MS) / 1000} de ${ESFORCO_MS / 1000} s"
        esforcoTxt.text = resultados.values.joinToString("\n")
        if (t >= ESFORCO_MS) terminarEsforco(t)
    }

    private fun terminarEsforco(duracaoMs: Long) {
        val modo = esforcoModo
        val nome = MotorT5.NOMES_MODO[modo]
        val depois = retratar()
        val antes = esforcoAntes!!
        val maxExato = MotorT5.contadores()[4]
        val j = Estatistica.janela(antes, depois, SaidaUsb.TAXA, maxExato)
        val falhas = SaidaUsb.falhas()
        val dFalhas = falhas - esforcoFalhasAntes
        val latTxt = if (modo == MotorT5.DESLIGADO) "sem biblioteca" else decks.joinToString(", ") { d ->
            val (mn, mx) = esforcoLat[d.indice][0] to esforcoLat[d.indice][1]
            if (mx < 0) "${d.letra} sem dado" else
                "${d.letra} ${ms(mn * 1000.0 / SaidaUsb.TAXA)} a ${ms(mx * 1000.0 / SaidaUsb.TAXA)}"
        }
        val resumo = "$nome: ${fmt("%.1f", duracaoMs / 1000.0)} s, ${j.chamadas} pedaços de ${fmt("%.0f", j.quadrosPorPedaco)} quadros (${ms(j.pedacoMs)})\n" +
            "  tempo por pedaço A+B: média ${ms(j.mediaMs)} (${pc(j.pct(j.mediaMs))}), p99 ${ms(j.p99Ms)} (${pc(j.pct(j.p99Ms))}), máx ${ms(j.maxMs)} (${pc(j.pct(j.maxMs))})\n" +
            "  deck A ${ms(Estatistica.mediaDeckMs(antes, depois, 0))}, deck B ${ms(Estatistica.mediaDeckMs(antes, depois, 1))} (média) | acima do pedaço: ${j.acimaDoPedaco}\n" +
            "  falhas de áudio: +$dFalhas (total $falhas) | latência da biblioteca: $latTxt" +
            (if (esforcoVoltas.any { it > 0 }) "\n  faixa acabou e voltou ao início: A ${esforcoVoltas[0]}x, B ${esforcoVoltas[1]}x" else "")
        resultados[nome] = resumo
        rel.linha("esforco $resumo".replace("  ", ""))
        rel.linha("esforco $nome csv;modo=$nome;s=${fmt("%.1f", duracaoMs / 1000.0)};pedacos=${j.chamadas};" +
            "quadros=${fmt("%.0f", j.quadrosPorPedaco)};media_ms=${fmt("%.3f", j.mediaMs)};p99_ms=${fmt("%.3f", j.p99Ms)};" +
            "max_ms=${fmt("%.3f", j.maxMs)};pedaco_ms=${fmt("%.3f", j.pedacoMs)};acima=${j.acimaDoPedaco};falhas=$dFalhas")

        devolverControles()
    }

    /** Cancela o esforço em andamento: registra "cancelado", sem resultado, e devolve os controles. */
    private fun cancelarEsforco(motivo: String) {
        if (esforcoModo < 0) return
        val nome = MotorT5.NOMES_MODO[esforcoModo]
        val s = (SystemClock.elapsedRealtime() - esforcoInicio) / 1000.0
        rel.linha("esforco $nome: cancelado ($motivo) aos ${fmt("%.1f", s)} s, sem resultado")
        devolverControles()
        aviso("Esforço $nome cancelado")
    }

    private fun devolverControles() {
        esforcoModo = -1
        ui.removeCallbacks(varredura)
        for (d in decks) {
            MotorT5.tocar(d.indice, false)
            MotorT5.modo(d.indice, d.modo)
            d.botoesModo.forEach { it.isEnabled = true }
            d.barra.isEnabled = true
            d.tocar.isEnabled = true
            d.aplicarAndamento()
        }
        botoesEsforco.forEach { it.isEnabled = true }
        botaoCancelar.visibility = View.GONE
        esforcoFaixa.visibility = View.GONE
        esforcoTxt.text = resultados.values.joinToString("\n")
    }

    // ------------------------------------------------------------------ formatação

    private fun aviso(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()

    private fun fmt(f: String, v: Double) = String.format(BR, f, v)
    private fun ms(v: Double) = fmt("%.2f", v) + " ms"
    private fun pc(v: Double) = fmt("%.1f", v) + "%"
    private fun mb(bytes: Long) = fmt("%.1f", bytes / 1048576.0) + " MB"
    private fun tempo(quadros: Long): String {
        val s = quadros / SaidaUsb.TAXA
        return String.format(BR, "%d:%02d", s / 60, s % 60)
    }

    companion object {
        private const val PEDIDO_BASE = 50
        private const val PAINEL_MS = 500L
        private const val JANELA_RETRATOS = 4  // 4 x 500 ms = 2 s
        private const val ESFORCO_MS = 60_000L
        private const val VARREDURA_PERIODO_MS = 8_000L
        private val BR: Locale = Locale.forLanguageTag("pt-BR")
        private val COR_ESCOLHIDO = Color.rgb(30, 110, 200)
        private val COR_ALERTA = Color.rgb(190, 90, 20)
    }
}
