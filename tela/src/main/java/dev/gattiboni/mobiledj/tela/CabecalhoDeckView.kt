package dev.gattiboni.mobiledj.tela

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.MotionEvent
import dev.gattiboni.mobiledj.controle.Deck
import dev.gattiboni.mobiledj.controle.EntradaControle
import dev.gattiboni.mobiledj.controle.EstadoDeck
import dev.gattiboni.mobiledj.controle.FaixaCarregada
import dev.gattiboni.mobiledj.controle.Origem
import dev.gattiboni.mobiledj.controle.Situacao
import dev.gattiboni.mobiledj.controle.SyncDesligarTocado
import dev.gattiboni.mobiledj.controle.VisaoGeralTocada
import kotlin.math.abs
import kotlin.math.ceil

/**
 * Cabeçalho do deck (`.deck` do mock): número, nome, tom, BPM original e duração (TL-04), artista,
 * visão geral da faixa (TL-03) e a linha de indicadores SYNC, KEY, LOOP n (TL-06) e situação.
 *
 * Toques: na visão geral manda [VisaoGeralTocada] com a fração; no SYNC manda [SyncDesligarTocado].
 * Quem decide o que fazer é o controle. Carregando: nome da faixa nova, porcentagem e barra de progresso.
 */
class CabecalhoDeckView(
    context: Context,
    private val deck: Deck,
    private val eventos: EntradaControle,
) : VistaTela(context) {

    private val corDeck = Visual.corDeck(deck.indice)

    private val pNumero = Visual.pincel(Visual.PRETO, negrito = true).apply { textAlign = Paint.Align.CENTER }
    private val pFundoNumero = Visual.pincel(corDeck)
    private val pTitulo = Visual.pincel(Visual.TXT, negrito = true)
    private val pTituloVazio = Visual.pincel(Visual.DIM)
    private val pTom = Visual.pincel(Visual.OK, negrito = true, tabular = true)
    private val pMeta = Visual.pincel(Visual.TXT, negrito = true, tabular = true)
    private val pMetaDim = Visual.pincel(Visual.DIM, tabular = true)
    private val pArtista = Visual.pincel(Visual.DIM)
    private val pFlag = Visual.pincel(Visual.OFF, negrito = true)
    private val pFlagBorda = Visual.pincel(Visual.LINHA).apply { style = Paint.Style.STROKE; strokeWidth = 1f }
    private val pFlagFundo = Visual.pincel(Visual.OK)
    private val pSituacao = Visual.pincel(Visual.DIM)
    private val pFundoVisao = Visual.pincel(Visual.FUNDO_VISAO)
    private val pTocado = Visual.pincel(Visual.TOCADO_VISAO).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.BUTT }
    private val pFuturo = Visual.pincel(corDeck).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.BUTT }
    private val pBranco = Visual.pincel(0xffffffff.toInt())
    private val pProgressoFundo = Visual.pincel(Visual.LINHA)
    private val pProgresso = Visual.pincel(corDeck)

    // Estado vindo do retrato e textos já cortados.
    private var estado = EstadoDeck()
    private var faixa: FaixaCarregada? = null
    private var titulo = ""
    private var tituloCortado = ""
    private var artista = ""
    private var artistaCortado = ""
    private var tom = ""
    private var bpmOriginal = ""
    private var duracao = ""
    private var rotuloLoop = ""
    private var situacao = ""
    private var vazio = true

    // Geometria (em onLayout/aoMudarEscala).
    private val retVisao = RectF()
    private val retSync = RectF()
    private val retFlag = RectF()
    private var yLinha1 = 0f
    private var yArtista = 0f
    private var yFlags = 0f
    private var hFlag = 0f

    // Visão geral: barras guardadas, só a divisão tocado/futuro muda a cada quadro.
    private var barras = FloatArray(0)
    private var linhas = FloatArray(0)
    private var nBarras = 0
    private var passo = 2f
    private val triangulo = Path()

    private var posicao = 0.0
    private var xDesenhado = Float.NaN

    override fun aoMudarEscala() {
        val t = Visual.TEXTO * cqw
        pNumero.textSize = cqw
        pTitulo.textSize = 1.45f * cqw; pTituloVazio.textSize = 1.45f * cqw
        pTom.textSize = t; pMeta.textSize = t; pMetaDim.textSize = t; pArtista.textSize = t
        pFlag.textSize = 0.85f * cqw; pFlag.letterSpacing = 0.05f
        pSituacao.textSize = 0.85f * cqw; pSituacao.letterSpacing = 0.08f
        requestLayout()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        geometria()
    }

    private fun geometria() {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val vao = 0.4f * cqw
        val h1 = 1.45f * cqw * 1.45f
        val hArt = Visual.TEXTO * cqw * 1.45f
        hFlag = 0.85f * cqw * 1.45f + 0.3f * cqw
        yLinha1 = h1
        yArtista = h1 + vao + hArt
        val topoVisao = yArtista + vao
        val baseVisao = h - hFlag - vao
        retVisao.set(0f, topoVisao, w, baseVisao.coerceAtLeast(topoVisao + 1f))
        yFlags = h - hFlag
        prepararBarras()
        cortarTextos()
    }

    fun mostrar(e: EstadoDeck) {
        val mudouFaixa = e.faixa !== faixa
        val antes = estado
        estado = e
        if (mudouFaixa) {
            faixa = e.faixa
            prepararBarras()
        }
        if (mudouFaixa || antes.situacao != e.situacao || antes.faixaCarregando != e.faixaCarregando ||
            antes.progressoCarga != e.progressoCarga || antes.temGrid != e.temGrid ||
            antes.tamanhoLoop != e.tamanhoLoop
        ) montarTextos()
        invalidate()
    }

    private fun montarTextos() {
        val e = estado
        val f = faixa
        val dados = f?.dados
        if (e.situacao == Situacao.CARREGANDO) {
            val nova = e.faixaCarregando
            titulo = nova?.titulo?.ifEmpty { nova.caminho } ?: ""
            artista = "Carregando ${(e.progressoCarga * 100).toInt().coerceIn(0, 100)}%"
            vazio = false
        } else if (dados != null) {
            titulo = dados.titulo.ifEmpty { dados.caminho.substringAfterLast('/') }
            artista = dados.artista
            vazio = false
        } else {
            titulo = SEM_FAIXA
            artista = ""
            vazio = true
        }
        val mostrar = if (e.situacao == Situacao.CARREGANDO) e.faixaCarregando else dados
        tom = mostrar?.tomCamelot?.ifEmpty { "·" } ?: ""
        val bpmGrid = if (e.situacao == Situacao.CARREGANDO) null else f?.grid?.bpm
        bpmOriginal = when {
            mostrar == null -> ""
            bpmGrid != null -> ContasTabela.bpmBanco(bpmGrid)
            mostrar.bpmBanco != null -> ContasTabela.bpmBanco(mostrar.bpmBanco)
            else -> SEM_BPM
        }
        val seg = mostrar?.duracaoS ?: if (f != null && e.situacao != Situacao.CARREGANDO) f.quadros / 44100.0 else null
        duracao = seg?.let { Formatos.duracao(it) } ?: ""
        rotuloLoop = "LOOP ${e.tamanhoLoop.rotulo}"
        situacao = when (e.situacao) {
            Situacao.VAZIO -> "VAZIO"
            Situacao.CARREGANDO -> "CARREGANDO"
            Situacao.PAUSADO -> "PAUSADO"
            Situacao.TOCANDO -> "TOCANDO"
            Situacao.PREVIA_CUE -> "PRÉVIA"
        }
        cortarTextos()
    }

    private fun cortarTextos() {
        val w = width.toFloat()
        if (w <= 0f) return
        val larguraNumero = 1.7f * cqw
        val vao = 0.8f * cqw
        val meta = larguraMeta()
        val livre = w - larguraNumero - vao - meta - vao
        tituloCortado = Corte.cortar(titulo, livre, if (vazio) pTituloVazio else pTitulo)
        artistaCortado = Corte.cortar(artista, w - 2.5f * cqw, pArtista)
    }

    private fun larguraMeta(): Float {
        val vao = cqw
        var l = 0f
        if (tom.isNotEmpty()) l += pTom.measureText(tom) + vao
        if (bpmOriginal.isNotEmpty()) l += pMeta.measureText(bpmOriginal) + vao
        if (duracao.isNotEmpty()) l += pMetaDim.measureText(duracao)
        return l
    }

    private fun prepararBarras() {
        val largura = retVisao.width()
        if (largura <= 0f) { nBarras = 0; return }
        passo = 2f * q
        val n = (largura / passo).toInt().coerceAtLeast(1)
        if (barras.size < n) { barras = FloatArray(n); linhas = FloatArray(4 * n) }
        val vg = faixa?.visaoGeral
        if (vg == null || vg.isEmpty()) { nBarras = 0; return }
        ContasVisaoGeral.barras(vg, n, barras)
        val pico = ContasVisaoGeral.pico(vg).coerceAtLeast(1e-4f)
        val meio = retVisao.centerY()
        val meia = retVisao.height() / 2f * 0.95f
        for (i in 0 until n) {
            val a = (barras[i] / pico).coerceAtMost(1f) * meia
            val x = retVisao.left + i * passo + passo / 2f
            linhas[4 * i] = x; linhas[4 * i + 1] = meio - a; linhas[4 * i + 2] = x; linhas[4 * i + 3] = meio + a
        }
        nBarras = n
        pTocado.strokeWidth = 1.4f * q
        pFuturo.strokeWidth = 1.4f * q
        xDesenhado = Float.NaN
    }

    /** Posição que soa agora, em quadros. Chamado a cada quadro da tela; sem alocação. */
    fun posicionar(quadro: Double) {
        posicao = quadro
        val f = faixa ?: return
        val x = Formatos.fracaoAnel(quadro, f.quadros.toDouble()) * retVisao.width()
        if (xDesenhado.isNaN() || abs(x - xDesenhado) >= 0.5f) invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()

        // Linha 1: número, nome e dados.
        val lado = 1.7f * cqw
        val base1 = yLinha1 - 0.3f * cqw
        retFlag.set(0f, base1 - lado + 0.25f * cqw, lado, base1 + 0.25f * cqw)
        canvas.drawRoundRect(retFlag, 0.3f * cqw, 0.3f * cqw, pFundoNumero)
        canvas.drawText(if (deck == Deck.UM) "1" else "2", lado / 2f, retFlag.centerY() + 0.36f * cqw, pNumero)
        canvas.drawText(tituloCortado, lado + 0.8f * cqw, base1, if (vazio) pTituloVazio else pTitulo)
        var x = w
        if (duracao.isNotEmpty()) { x -= pMetaDim.measureText(duracao); canvas.drawText(duracao, x, base1, pMetaDim); x -= cqw }
        if (bpmOriginal.isNotEmpty()) { x -= pMeta.measureText(bpmOriginal); canvas.drawText(bpmOriginal, x, base1, pMeta); x -= cqw }
        if (tom.isNotEmpty()) { x -= pTom.measureText(tom); canvas.drawText(tom, x, base1, pTom) }

        // Artista, ou o progresso da carga.
        val baseArt = yArtista - 0.3f * cqw
        canvas.drawText(artistaCortado, 2.5f * cqw, baseArt, pArtista)
        if (estado.situacao == Situacao.CARREGANDO) {
            val y = yLinha1 + 0.1f * cqw
            val hb = 0.25f * cqw
            canvas.drawRect(2.5f * cqw, y, w, y + hb, pProgressoFundo)
            val p = estado.progressoCarga.coerceIn(0f, 1f)
            canvas.drawRect(2.5f * cqw, y, 2.5f * cqw + (w - 2.5f * cqw) * p, y + hb, pProgresso)
        }

        // Visão geral.
        val r = 0.3f * cqw
        canvas.drawRoundRect(retVisao, r, r, pFundoVisao)
        val f = faixa
        if (f != null && nBarras > 0) {
            val total = f.quadros.toDouble().coerceAtLeast(1.0)
            val fr = Formatos.fracaoAnel(posicao, total)
            val xp = retVisao.left + fr * retVisao.width()
            xDesenhado = fr * retVisao.width()
            val corte = ceil(((xp - retVisao.left) / passo) - 0.5f).toInt().coerceIn(0, nBarras)
            if (corte > 0) canvas.drawLines(linhas, 0, 4 * corte, pTocado)
            if (nBarras > corte) canvas.drawLines(linhas, 4 * corte, 4 * (nBarras - corte), pFuturo)
            canvas.drawRect(xp - q, retVisao.top, xp + q, retVisao.bottom, pBranco)
            val xc = retVisao.left + (estado.pontoCue / total).coerceIn(0.0, 1.0).toFloat() * retVisao.width()
            triangulo.reset()
            triangulo.moveTo(xc - 4 * q, retVisao.top)
            triangulo.lineTo(xc + 4 * q, retVisao.top)
            triangulo.lineTo(xc, retVisao.top + 6 * q)
            triangulo.close()
            canvas.drawPath(triangulo, pBranco)
        }

        // Indicadores.
        val baseF = yFlags + hFlag / 2f - (pFlag.descent() + pFlag.ascent()) / 2f
        x = 0f
        x = flag(canvas, x, SYNC, estado.sync, Visual.OK, baseF, retSync)
        x = flag(canvas, x + 0.6f * cqw, KEY, estado.keyLock, Visual.OK, baseF, null)
        x = flag(canvas, x + 0.6f * cqw, rotuloLoop, estado.loopLigado, Visual.MEDIO, baseF, null)
        if (f != null && !estado.temGrid && estado.situacao != Situacao.CARREGANDO) {
            flag(canvas, x + 0.6f * cqw, SEM_GRID, false, 0, baseF, null, Visual.MEDIO)
        }
        pSituacao.color = when (estado.situacao) {
            Situacao.TOCANDO, Situacao.PREVIA_CUE -> Visual.OK
            Situacao.CARREGANDO -> corDeck
            else -> Visual.DIM
        }
        canvas.drawText(situacao, w - pSituacao.measureText(situacao), baseF, pSituacao)
    }

    /** Desenha um indicador; devolve o x depois dele. [ret], se dado, guarda o retângulo para o toque. */
    private fun flag(
        canvas: Canvas, x: Float, texto: String, ligado: Boolean, corLigado: Int, base: Float,
        ret: RectF?, corTexto: Int = Visual.OFF,
    ): Float {
        val padH = 0.7f * cqw
        val l = pFlag.measureText(texto) + 2 * padH
        retFlag.set(x + 0.5f, yFlags + 0.5f, x + l - 0.5f, yFlags + hFlag - 0.5f)
        val r = 0.3f * cqw
        if (ligado) {
            pFlagFundo.color = corLigado
            canvas.drawRoundRect(retFlag, r, r, pFlagFundo)
            pFlag.color = Visual.PRETO
        } else {
            pFlagBorda.color = if (corTexto == Visual.OFF) Visual.LINHA else corTexto
            canvas.drawRoundRect(retFlag, r, r, pFlagBorda)
            pFlag.color = corTexto
        }
        canvas.drawText(texto, x + padH, base, pFlag)
        ret?.set(retFlag)
        return x + l
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked != MotionEvent.ACTION_DOWN) return true
        val agora = System.nanoTime()
        if (retVisao.contains(e.x, e.y)) {
            val fr = ContasVisaoGeral.fracaoDoToque(e.x - retVisao.left, retVisao.width())
            eventos.enviar(VisaoGeralTocada(deck, fr, Origem.TELA, agora))
            return true
        }
        if (retSync.contains(e.x, e.y)) {
            eventos.enviar(SyncDesligarTocado(deck, Origem.TELA, agora))
            return true
        }
        return true
    }

    private companion object {
        const val SYNC = "SYNC"
        const val KEY = "KEY"
        const val SEM_GRID = "SEM GRID"
        const val SEM_BPM = "sem BPM"
        const val SEM_FAIXA = "Sem faixa"
    }
}
