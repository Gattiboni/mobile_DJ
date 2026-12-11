package dev.gattiboni.mobiledj.tela

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import dev.gattiboni.mobiledj.controle.Deck
import dev.gattiboni.mobiledj.controle.EntradaControle
import dev.gattiboni.mobiledj.controle.EstadoApp
import dev.gattiboni.mobiledj.controle.LiberarPendriveTocado
import dev.gattiboni.mobiledj.controle.LoadApertado
import dev.gattiboni.mobiledj.controle.Origem

/**
 * Barra de cima da tabela (`.bar` do mock): "Carregar A", "Carregar B" (DK-07), o nome da faixa
 * selecionada e, à direita, "Liberar pendrive" (LB-07, que o mock não tem).
 */
class BarraBibliotecaView(context: Context, private val eventos: EntradaControle) : VistaTela(context) {

    private val pBotaoA = Visual.pincel(Visual.DECK_A)
    private val pBotaoB = Visual.pincel(Visual.DECK_B)
    private val pTextoBotao = Visual.pincel(Visual.PRETO, negrito = true).apply { textAlign = Paint.Align.CENTER }
    private val pLiberar = Visual.pincel(Visual.TXT, negrito = true).apply { textAlign = Paint.Align.CENTER }
    private val pBordaLiberar = Visual.pincel(Visual.LINHA).apply { style = Paint.Style.STROKE; strokeWidth = 1f }
    private val pApertado = Visual.pincel(0x40ffffff)
    private val pSel = Visual.pincel(Visual.DIM)
    private val pBorda = Visual.pincel(Visual.LINHA)

    private val retA = RectF()
    private val retB = RectF()
    private val retLiberar = RectF()
    private var apertado: RectF? = null

    private var selecionada = ""
    private var selCortada: String? = null

    init { setBackgroundColor(Visual.PANEL) }

    override fun aoMudarEscala() {
        val t = Visual.TEXTO * cqw
        pTextoBotao.textSize = t; pLiberar.textSize = t; pSel.textSize = t
        geometria()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = geometria()

    private fun geometria() {
        val h = height.toFloat()
        val padH = 1.4f * cqw
        val alt = Visual.TEXTO * cqw * 1.45f + 1.1f * cqw
        val topo = (h - alt) / 2f
        var x = 0.9f * cqw
        val lA = pTextoBotao.measureText(CARREGAR_A) + 2 * padH
        retA.set(x, topo, x + lA, topo + alt); x += lA + 0.8f * cqw
        val lB = pTextoBotao.measureText(CARREGAR_B) + 2 * padH
        retB.set(x, topo, x + lB, topo + alt)
        val lL = pLiberar.measureText(LIBERAR) + 2 * padH
        val d = width - 0.9f * cqw
        retLiberar.set(d - lL, topo, d, topo + alt)
        selCortada = null
    }

    fun mostrar(app: EstadoApp) {
        val f = app.linhas.getOrNull(app.selecionada)
        val novo = if (f == null) "" else "Selecionada: " + f.titulo.ifEmpty { f.caminho.substringAfterLast('/') }
        if (novo != selecionada) {
            selecionada = novo
            selCortada = null
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val h = height.toFloat()
        canvas.drawRect(0f, h - 1f, width.toFloat(), h, pBorda)
        val r = 0.4f * cqw
        botao(canvas, retA, pBotaoA, CARREGAR_A, pTextoBotao, r)
        botao(canvas, retB, pBotaoB, CARREGAR_B, pTextoBotao, r)
        canvas.drawRoundRect(retLiberar, r, r, pBordaLiberar)
        texto(canvas, retLiberar, LIBERAR, pLiberar)
        if (apertado === retLiberar) canvas.drawRoundRect(retLiberar, r, r, pApertado)
        val x = retB.right + 0.8f * cqw
        val livre = retLiberar.left - 0.8f * cqw - x
        val s = selCortada ?: Corte.cortar(selecionada, livre, pSel).also { selCortada = it }
        canvas.drawText(s, x, h / 2f - (pSel.descent() + pSel.ascent()) / 2f, pSel)
    }

    private fun botao(canvas: Canvas, ret: RectF, fundo: Paint, rotulo: String, p: Paint, r: Float) {
        canvas.drawRoundRect(ret, r, r, fundo)
        texto(canvas, ret, rotulo, p)
        if (apertado === ret) canvas.drawRoundRect(ret, r, r, pApertado)
    }

    private fun texto(canvas: Canvas, ret: RectF, rotulo: String, p: Paint) {
        canvas.drawText(rotulo, ret.centerX(), ret.centerY() - (p.descent() + p.ascent()) / 2f, p)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                apertado = when {
                    retA.contains(e.x, e.y) -> retA
                    retB.contains(e.x, e.y) -> retB
                    retLiberar.contains(e.x, e.y) -> retLiberar
                    else -> null
                }
                invalidate()
                return apertado != null
            }
            MotionEvent.ACTION_UP -> {
                val a = apertado
                apertado = null
                invalidate()
                if (a != null && a.contains(e.x, e.y)) {
                    val agora = System.nanoTime()
                    when (a) {
                        retA -> eventos.enviar(LoadApertado(Deck.UM, Origem.TELA, agora))
                        retB -> eventos.enviar(LoadApertado(Deck.DOIS, Origem.TELA, agora))
                        else -> eventos.enviar(LiberarPendriveTocado(Origem.TELA, agora))
                    }
                }
            }
            MotionEvent.ACTION_CANCEL -> { apertado = null; invalidate() }
        }
        return true
    }

    private companion object {
        const val CARREGAR_A = "Carregar A"
        const val CARREGAR_B = "Carregar B"
        const val LIBERAR = "Liberar pendrive"
    }
}
