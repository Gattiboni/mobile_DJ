package dev.gattiboni.bancada.t3

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Choreographer
import android.view.FrameMetrics
import android.view.Gravity
import android.view.SurfaceControl
import android.view.ViewGroup
import android.view.Window
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import dev.gattiboni.bancada.comum.Decodificador
import dev.gattiboni.bancada.comum.Relatorio
import dev.gattiboni.bancada.comum.SaidaUsb
import dev.gattiboni.bancada.comum.SeletorFaixaActivity
import java.io.File
import java.util.Locale
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * T3 · Onda rolando. Duas ondas em três bandas rolando com o áudio no master da SB3; compensação de
 * atraso ajustável e medição de quadros pelo FrameMetrics do Android.
 *
 * Posição desenhada = posição informada pela saída (cursor entregue, `SaidaUsb.pcmPosicao()`,
 * interpolado pelo relógio em [RelogioPosicao]) menos a compensação do controle. Ver [RelogioPosicao]
 * para o porquê do cursor entregue e não do carimbo.
 *
 * Medição de quadros (60 s, tocando), três contagens lado a lado (ver [ResultadoQuadros]):
 *  - quadros apresentados e prazos perdidos, como o compositor do Android os classificou
 *    (`AttachedSurfaceControl.registerOnJankDataListener`, só desta janela);
 *  - quadros desenhados pelo app (FrameMetrics), com duração total e prazo de cada um;
 *  - vsyncs entregues pelo Choreographer, que dão a taxa de vsync medida.
 * Os vetores têm o tamanho calculado no início pela maior taxa da tela; o que não couber é contado
 * como excedente, nunca descartado em silêncio.
 */
class T3Activity : Activity(), Choreographer.FrameCallback {

    private lateinit var rel: Relatorio
    private lateinit var ondaView: OndaCanvasView
    private lateinit var status: TextView
    private lateinit var info: TextView
    private lateinit var rotuloComp: TextView
    private lateinit var botaoTocar: Button
    private lateinit var campoBpm: EditText
    private lateinit var campoPrimeira: EditText

    private val trabalho = Executors.newSingleThreadExecutor()
    private val principal = Handler(Looper.getMainLooper())
    private lateinit var linhaMetricas: HandlerThread
    private lateinit var handlerMetricas: Handler

    // Faixa carregada (guardada para reabrir a saída depois de onPause).
    private var pcm: ShortArray? = null
    private var canais = 0
    private var quadrosFaixa = 0L
    private var nomeFonte = ""
    private var onda: Onda? = null

    @Volatile private var saidaPronta = false
    private var tocando = false
    private var compensacaoMs = COMP_PARTIDA
    private var bpm = BPM_PARTIDA
    private var primeiraS = 0.0
    private val relogio = RelogioPosicao(SaidaUsb.TAXA)
    private var ultimaPosicaoS = 0.0
    private var resumida = false

    // Medição de quadros: vetores alocados no início de cada medição e só tocados na linha das métricas.
    private var totalNs = LongArray(0)
    private var prazoNs = LongArray(0)
    private var vsyncIds = LongArray(0)
    private var nQuadros = 0
    private var excedentes = 0
    private var perdidos = 0
    @Volatile private var medindo = false
    private var inicioMedicaoNs = 0L
    private var taxaTela = 0.0
    private var ultimaMedicao: String = "nenhuma"

    // Dados do compositor (linha das métricas). Coletados do início da medição até a conta final.
    private var jankIds = LongArray(0)
    private var jankTipos = IntArray(0)
    private var nJank = 0
    private var jankExcedentes = 0
    @Volatile private var coletandoJank = false
    @Volatile private var registroJank: SurfaceControl.OnJankDataListenerRegistration? = null
    private val executorMetricas = Executor { handlerMetricas.post(it) }

    // Vsyncs do Choreographer durante a medição (linha de interface).
    private var medindoUi = false
    private var chamadasVsync = 0
    private var primeiroVsyncNs = 0L
    private var ultimoVsyncNs = 0L

    private val ouvinteMetricas = Window.OnFrameMetricsAvailableListener { _, fm, descartados ->
        if (!medindo) return@OnFrameMetricsAvailableListener
        perdidos += descartados
        if (fm.getMetric(FrameMetrics.FIRST_DRAW_FRAME) != 0L) return@OnFrameMetricsAvailableListener
        if (nQuadros < totalNs.size) {
            totalNs[nQuadros] = fm.getMetric(FrameMetrics.TOTAL_DURATION)
            prazoNs[nQuadros] = fm.getMetric(FrameMetrics.DEADLINE)
            vsyncIds[nQuadros] = fm.getMetric(FrameMetrics.FRAME_TIMELINE_VSYNC_ID)
            nQuadros++
        } else {
            excedentes++
        }
    }

    private val ouvinteJank = SurfaceControl.OnJankDataListener { lista ->
        if (!coletandoJank) return@OnJankDataListener
        for (j in lista) {
            if (nJank < jankIds.size) {
                jankIds[nJank] = j.vsyncId
                jankTipos[nJank] = tipoPerda(j.jankType)
                nJank++
            } else {
                jankExcedentes++
            }
        }
    }

    /** Converte os bits do Android nos da estatística (explícito, para não depender de os valores coincidirem). */
    private fun tipoPerda(t: Int): Int {
        var r = 0
        if (t and SurfaceControl.JankData.JANK_COMPOSER != 0) r = r or EstatisticaQuadros.PERDA_COMPOSITOR
        if (t and SurfaceControl.JankData.JANK_APPLICATION != 0) r = r or EstatisticaQuadros.PERDA_APP
        if (t and SurfaceControl.JankData.JANK_OTHER != 0) r = r or EstatisticaQuadros.PERDA_OUTRO
        return r
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        rel = Relatorio(this, "t3")
        linhaMetricas = HandlerThread("t3-metricas").also { it.start() }
        handlerMetricas = Handler(linhaMetricas.looper)
        montarTela()
        rel.linha("T3 onda: cortes ${AnaliseOnda.CORTE_GRAVE_HZ.toInt()} e ${AnaliseOnda.CORTE_AGUDO_HZ.toInt()} Hz (LR4), " +
            "${AnaliseOnda.COLUNAS_POR_SEGUNDO} colunas/s; posicao = cursor entregue interpolado - compensacao")
        rel.linha("tela: largura ${resources.displayMetrics.widthPixels} px, densidade ${resources.displayMetrics.density}, " +
            "taxa ${fmt1(display?.refreshRate?.toDouble() ?: 0.0)} Hz")
    }

    private fun montarTela() {
        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            setBackgroundColor(0xff0b0c0f.toInt())
            setPadding(16, 8, 16, 8)
        }
        val linha1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        linha1.addView(botao("Faixa") { escolherFaixa() })
        linha1.addView(botao("Sintético") { carregarSintetico() })
        linha1.addView(rotulo("BPM"))
        campoBpm = campo(fmtNum(BPM_PARTIDA)) { lerGrade() }
        linha1.addView(campoBpm)
        linha1.addView(rotulo("1ª batida (s)"))
        campoPrimeira = campo("0") { lerGrade() }
        linha1.addView(campoPrimeira)
        botaoTocar = botao("Tocar") { alternarTocar() }
        linha1.addView(botaoTocar)
        linha1.addView(botao("Medir 60 s") { iniciarMedicao() })
        linha1.addView(botao("Registrar") { registrar() })
        raiz.addView(linha1)

        val linha2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        rotuloComp = rotulo("")
        rotuloComp.minWidth = (190 * resources.displayMetrics.density).toInt()
        linha2.addView(rotuloComp)
        val barra = SeekBar(this).apply {
            max = COMP_MAX
            progress = COMP_PARTIDA
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, p: Int, doUsuario: Boolean) {
                    compensacaoMs = p
                    mostrarComp()
                }
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) { rel.linha("compensacao ajustada: $compensacaoMs ms") }
            })
        }
        linha2.addView(barra, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        info = rotulo("")
        linha2.addView(info)
        raiz.addView(linha2)

        status = rotulo("Escolha a fonte do sinal.")
        raiz.addView(status)

        ondaView = OndaCanvasView(this)
        raiz.addView(ondaView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(raiz)
        mostrarComp()
        ondaView.grade(bpm, primeiraS)
    }

    // ---------- fonte do sinal ----------

    private fun escolherFaixa() {
        if (tocando) alternarTocar()
        @Suppress("DEPRECATION")
        startActivityForResult(SeletorFaixaActivity.intent(this), PEDIDO_FAIXA)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != PEDIDO_FAIXA) return
        val caminho = SeletorFaixaActivity.caminho(data) ?: return
        carregarFaixa(caminho)
    }

    private fun carregarFaixa(caminho: String) {
        prepararCarga()
        val nome = File(caminho).name
        aviso("Decodificando $nome…")
        rel.linha("faixa escolhida: $caminho")
        trabalho.execute {
            try {
                val dec = Decodificador.decodificar(caminho) { p -> progresso("Decodificando $nome", p) }
                rel.linha("decodificada: ${dec.taxa} Hz, ${dec.canais} canais, ${fmt1(dec.duracaoS)} s, " +
                    "${dec.tempoMs} ms, ${dec.decodificador}")
                if (dec.taxa != SaidaUsb.TAXA) {
                    val msg = "Faixa a ${dec.taxa} Hz: só ${SaidaUsb.TAXA} Hz (converter não faz parte da bancada)"
                    rel.linha("RECUSADA: $msg")
                    aviso(msg)
                    return@execute
                }
                analisarEAbrir(nome, dec.pcm, dec.canais)
            } catch (e: Exception) {
                rel.linha("ERRO ao carregar $caminho: $e")
                aviso("Erro ao carregar: ${e.message}")
            }
        }
    }

    private fun carregarSintetico() {
        prepararCarga()
        aviso("Gerando sinal sintético…")
        trabalho.execute {
            try {
                val ini = System.nanoTime()
                val s = SinalSintetico.gerar(SaidaUsb.TAXA)
                rel.linha("sintetico: bumbo ${fmtNum(SinalSintetico.BPM_PADRAO)} BPM com chimbal, " +
                    "${SinalSintetico.COMPASSOS_PADRAO} compassos, gerado em ${fmt1((System.nanoTime() - ini) / 1e6)} ms")
                analisarEAbrir("sintético ${fmtNum(SinalSintetico.BPM_PADRAO)} BPM", s, 1)
            } catch (e: Exception) {
                rel.linha("ERRO no sintetico: $e")
                aviso("Erro: ${e.message}")
            }
        }
    }

    /** Para o que estiver tocando e solta a faixa anterior (linha de interface). */
    private fun prepararCarga() {
        if (medindo) cancelarMedicao("nova carga")
        tocando = false
        botaoTocar.text = "Tocar"
        saidaPronta = false
        pcm = null
        onda = null
        ondaView.carregar(null, DESLOCAMENTO_B_S)
        trabalho.execute { SaidaUsb.fechar() }
    }

    /** Linha de trabalho: análise, depois abre a saída. */
    private fun analisarEAbrir(nome: String, amostras: ShortArray, nCanais: Int) {
        val o = AnaliseOnda.analisar(amostras, nCanais, SaidaUsb.TAXA) { p -> progresso("Analisando", p) }
        rel.linha("analise: ${fmt1(o.tempoMs)} ms para ${fmt1(o.duracaoS)} s de audio, ${o.colunas} colunas, " +
            "picos grave ${fmt3(o.picoGrave)} medio ${fmt3(o.picoMedio)} agudo ${fmt3(o.picoAgudo)}")
        val texto = abrirSaida(amostras, nCanais)
        principal.post {
            pcm = amostras
            canais = nCanais
            quadrosFaixa = (amostras.size / nCanais).toLong()
            nomeFonte = nome
            onda = o
            relogio.reiniciar()
            ondaView.carregar(o, DESLOCAMENTO_B_S)
            val base = "$nome · ${fmt1(o.duracaoS)} s · análise ${fmt1(o.tempoMs)} ms"
            status.text = if (texto.startsWith("ERRO")) "$base · $texto" else base
        }
    }

    /** Linha de trabalho. Abre a saída comum com o PCM; devolve o texto de diagnóstico. */
    private fun abrirSaida(amostras: ShortArray, nCanais: Int): String {
        val sb3 = SaidaUsb.acharSb3(this)
        if (sb3 == null) rel.linha("AVISO: SB3 nao encontrada; abrindo na saida padrao")
        val texto = SaidaUsb.abrirPcm(sb3?.id ?: 0, amostras, nCanais, SaidaUsb.TAXA)
        rel.linha("saida: $texto")
        saidaPronta = !texto.startsWith("ERRO")
        if (sb3 == null && saidaPronta) aviso("SB3 não encontrada: tocando na saída padrão")
        return texto
    }

    // ---------- tocar ----------

    private fun alternarTocar() {
        if (!saidaPronta || pcm == null) { aviso("Carregue uma fonte antes"); return }
        tocando = !tocando
        if (tocando) {
            if (SaidaUsb.pcmPosicao() >= quadrosFaixa) SaidaUsb.pcmPosicionar(0)
            SaidaUsb.pcmTocar(true)
            rel.linha("tocar: compensacao $compensacaoMs ms, latencia AAudio ${fmt1(SaidaUsb.latenciaMs())} ms")
        } else {
            SaidaUsb.pcmTocar(false)
            if (medindo) cancelarMedicao("parou de tocar")
            rel.linha("parar: posicao ${fmt3(ultimaPosicaoS)} s, latencia AAudio ${fmt1(SaidaUsb.latenciaMs())} ms, " +
                "falhas ${SaidaUsb.falhas()}")
        }
        botaoTocar.text = if (tocando) "Parar" else "Tocar"
    }

    /** A cada quadro da tela: posição da saída, interpolada, menos a compensação. Sem alocação. */
    override fun doFrame(frameTimeNanos: Long) {
        if (!resumida) return
        if (medindoUi) {
            if (chamadasVsync == 0) primeiroVsyncNs = frameTimeNanos
            ultimoVsyncNs = frameTimeNanos
            chamadasVsync++
        }
        if (saidaPronta && onda != null) {
            val q = SaidaUsb.pcmPosicao()
            val estimado = relogio.atualizar(q, tocando, frameTimeNanos)
            ultimaPosicaoS = estimado / SaidaUsb.TAXA - compensacaoMs / 1000.0
            ondaView.posicionar(ultimaPosicaoS)
        }
        Choreographer.getInstance().postFrameCallback(this)
    }

    private val atualizarInfo = object : Runnable {
        override fun run() {
            if (!resumida) return
            if (saidaPronta) {
                info.text = String.format(Locale.ROOT, "latência AAudio %.1f ms · falhas %d", SaidaUsb.latenciaMs(), SaidaUsb.falhas())
            }
            if (medindo) {
                val s = (System.nanoTime() - inicioMedicaoNs) / 1_000_000_000L
                status.text = "Medindo quadros… $s de ${MEDICAO_S} s"
            }
            principal.postDelayed(this, 1000)
        }
    }

    // ---------- medição de quadros ----------

    private fun iniciarMedicao() {
        if (!tocando) { aviso("Toque antes de medir"); return }
        if (medindo || medindoUi || coletandoJank) return
        val d = display
        taxaTela = d?.refreshRate?.toDouble() ?: 0.0
        val maiorTaxa = maxOf(taxaTela, d?.supportedModes?.maxOfOrNull { it.refreshRate.toDouble() } ?: 0.0)
        val cap = EstatisticaQuadros.capacidade(maiorTaxa, MEDICAO_S)
        medindoUi = true
        chamadasVsync = 0
        handlerMetricas.post {
            if (totalNs.size != cap) {
                totalNs = LongArray(cap); prazoNs = LongArray(cap); vsyncIds = LongArray(cap)
                jankIds = LongArray(cap); jankTipos = IntArray(cap)
            }
            nQuadros = 0
            excedentes = 0
            perdidos = 0
            nJank = 0
            jankExcedentes = 0
            inicioMedicaoNs = System.nanoTime()
            coletandoJank = true
            medindo = true
        }
        rel.linha("medicao iniciada: ${MEDICAO_S} s, tela ${fmt1(taxaTela)} Hz (maior taxa da tela ${fmt1(maiorTaxa)} Hz, " +
            "vetores de $cap), compensacao $compensacaoMs ms, dados do compositor: " +
            if (registroJank != null) "registrados" else "indisponiveis")
        principal.postDelayed(fimMedicao, MEDICAO_S * 1000L)
    }

    /** Fim dos 60 s: para de contar e pede ao Android os dados do compositor que ainda faltam. */
    private val fimMedicao = Runnable {
        medindoUi = false
        val chamadas = chamadasVsync
        val primeiro = primeiroVsyncNs
        val ultimo = ultimoVsyncNs
        handlerMetricas.post {
            if (!medindo) return@post
            medindo = false
            val dur = (System.nanoTime() - inicioMedicaoNs) / 1e9
            registroJank?.flush()
            // Os dados do compositor chegam em lotes, depois da apresentação: espera os últimos antes da conta.
            handlerMetricas.postDelayed({ concluirMedicao(dur, chamadas, primeiro, ultimo) }, ESPERA_COMPOSITOR_MS)
        }
    }

    /** Linha das métricas. */
    private fun concluirMedicao(dur: Double, chamadas: Int, primeiro: Long, ultimo: Long) {
        if (!coletandoJank) return  // cancelada durante a espera
        coletandoJank = false
        val r = EstatisticaQuadros.calcular(
            totalNs, prazoNs, vsyncIds, nQuadros, excedentes,
            jankIds, jankTipos, nJank,
            chamadas, primeiro, ultimo, taxaTela, dur,
        )
        val texto = r.texto() + " | metricas perdidas $perdidos" +
            if (jankExcedentes > 0) " | dados do compositor excedentes $jankExcedentes" else ""
        principal.post {
            val fim = display?.refreshRate?.toDouble() ?: 0.0
            ultimaMedicao = texto
            rel.linha("medicao: $texto | tela no fim ${fmt1(fim)} Hz | falhas de audio ${SaidaUsb.falhas()}")
            status.text = "Medição: $texto"
        }
    }

    private fun cancelarMedicao(motivo: String) {
        principal.removeCallbacks(fimMedicao)
        medindoUi = false
        handlerMetricas.post { medindo = false; coletandoJank = false }
        rel.linha("medicao cancelada: $motivo")
        aviso("Medição cancelada: $motivo")
    }

    // ---------- registrar ----------

    private fun registrar() {
        val lat = if (saidaPronta) fmt1(SaidaUsb.latenciaMs()) else "sem saida"
        val falhas = if (saidaPronta) SaidaUsb.falhas().toString() else "-"
        rel.linha("REGISTRO: compensacao $compensacaoMs ms (controle) | latencia AAudio $lat ms | falhas $falhas | " +
            "fonte ${nomeFonte.ifEmpty { "nenhuma" }} | bpm ${fmtNum(bpm)} | 1a batida ${fmtNum(primeiraS)} s | " +
            "ultima medicao: $ultimaMedicao")
        aviso("Registrado: $compensacaoMs ms, latência AAudio $lat ms")
    }

    // ---------- ciclo de vida ----------

    override fun onResume() {
        super.onResume()
        resumida = true
        window.addOnFrameMetricsAvailableListener(ouvinteMetricas, handlerMetricas)
        registrarJank()
        Choreographer.getInstance().postFrameCallback(this)
        principal.post(atualizarInfo)
        val p = pcm
        if (p != null && !saidaPronta) {
            val c = canais
            trabalho.execute { if (!SaidaUsb.aberta()) abrirSaida(p, c) }
        }
    }

    override fun onPause() {
        super.onPause()
        resumida = false
        if (medindo) cancelarMedicao("tela saiu de cena")
        window.removeOnFrameMetricsAvailableListener(ouvinteMetricas)
        registroJank?.removeAfter(0)
        registroJank = null
        Choreographer.getInstance().removeFrameCallback(this)
        principal.removeCallbacks(atualizarInfo)
        if (tocando) {
            tocando = false
            botaoTocar.text = "Tocar"
        }
        saidaPronta = false
        trabalho.execute { SaidaUsb.fechar() }
    }

    override fun onDestroy() {
        super.onDestroy()
        trabalho.execute { SaidaUsb.fechar() }
        trabalho.shutdown()
        linhaMetricas.quitSafely()
    }

    /** Pede ao Android a classificação de cada quadro desta janela. Sem ela, a medição sai sem a contagem do compositor. */
    private fun registrarJank() {
        if (registroJank != null) return
        val sc = window.rootSurfaceControl
        if (sc == null) {
            // Janela ainda sem superfície (primeira abertura): tenta de novo quando ela existir.
            window.decorView.post { if (resumida) registrarJank() }
            return
        }
        registroJank = try {
            sc.registerOnJankDataListener(executorMetricas, ouvinteJank)
        } catch (e: Exception) {
            rel.linha("AVISO: dados do compositor indisponiveis: $e")
            null
        }
    }

    // ---------- miúdos ----------

    private fun lerGrade() {
        val b = campoBpm.text.toString().replace(',', '.').toDoubleOrNull()
        val p = campoPrimeira.text.toString().replace(',', '.').toDoubleOrNull()
        bpm = if (b != null && b > 0) b else 0.0
        primeiraS = p ?: 0.0
        ondaView.grade(bpm, primeiraS)
    }

    private fun mostrarComp() { rotuloComp.text = "Compensação: $compensacaoMs ms" }

    private var ultimoPct = -1

    /** Chamado da linha de trabalho; atualiza a tela a cada 1%. */
    private fun progresso(rotulo: String, p: Float) {
        val pct = (p * 100).toInt()
        if (pct == ultimoPct) return
        ultimoPct = pct
        principal.post { status.text = "$rotulo… $pct%" }
    }

    private fun aviso(texto: String) {
        principal.post { status.text = texto }
    }

    private fun botao(texto: String, acao: () -> Unit) = Button(this).apply {
        text = texto
        isAllCaps = false
        setOnClickListener { acao() }
    }

    private fun rotulo(texto: String) = TextView(this).apply {
        text = texto
        textSize = 15f
        setTextColor(0xffe8eaf0.toInt())
        setPadding(16, 0, 8, 0)
    }

    private fun campo(inicial: String, mudou: () -> Unit) = EditText(this).apply {
        setText(inicial)
        inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        setTextColor(0xffe8eaf0.toInt())
        minWidth = (80 * resources.displayMetrics.density).toInt()
        setSingleLine()
        addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { mudou() }
        })
    }

    private fun fmt1(v: Double) = String.format(Locale.ROOT, "%.1f", v)
    private fun fmt3(v: Double) = String.format(Locale.ROOT, "%.3f", v)
    private fun fmt3(v: Float) = fmt3(v.toDouble())
    private fun fmtNum(v: Double) = if (v == Math.floor(v)) v.toLong().toString() else v.toString()

    private companion object {
        const val PEDIDO_FAIXA = 31
        const val COMP_PARTIDA = 150
        const val COMP_MAX = 300
        const val BPM_PARTIDA = 128.0
        const val DESLOCAMENTO_B_S = 4.0
        const val MEDICAO_S = 60
        /** Espera depois do fim para os últimos dados do compositor chegarem. */
        const val ESPERA_COMPOSITOR_MS = 1500L
    }
}
