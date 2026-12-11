package dev.gattiboni.mobiledj.tela

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import dev.gattiboni.mobiledj.controle.Deck
import dev.gattiboni.mobiledj.controle.EstadoDeck
import dev.gattiboni.mobiledj.controle.FaixaCarregada
import dev.gattiboni.mobiledj.controle.QUADROS_POR_SEGUNDO
import kotlin.math.max
import kotlin.math.min

/**
 * Onda detalhada de um deck por Canvas (TL-02, D29). Origem: `OndaCanvasView` da bancada
 * (spikes/bancada/.../t3/), que rodou a 118 quadros por segundo; aqui uma onda por view, em quadros.
 *
 * Segue a `drawWave` do mock: fundo #050608, três bandas sobrepostas e espelhadas no eixo (grave a
 * 0,92 da meia altura, médio a 0,5, agudo a 0,26), passado apagado (alfa 0,45), 16 batidas na
 * largura, agulha branca no centro, marca de batida (branco 16%), marca de compasso (branco 55%) com
 * o número (branco 75%), trecho do loop em amarelo translúcido e o ponto de cue em triângulo branco.
 * Faixa sem grid: onda sem marcas (LB-06, D30). A onda corre da direita para a esquerda.
 *
 * Sem alocação por quadro: vetores de linhas criados em [onSizeChanged]; uma coluna de 1 pixel por
 * linha, `drawLines` uma vez por banda e por trecho (passado, futuro).
 */
class OndaCanvasView(context: Context, private val deck: Deck) : VistaTela(context), DesenhistaOnda {

    override val vista: View get() = this

    private var faixa: FaixaCarregada? = null
    private var estado = EstadoDeck()
    private var escG = 0f
    private var escM = 0f
    private var escA = 0f
    private var quadrosPorBatidaZoom = GradeOnda.quadrosPorBatidaZoom(null, null)
    private var posicao = 0.0
    private var desenhada = Double.NaN

    private var linG = FloatArray(0)
    private var linM = FloatArray(0)
    private var linA = FloatArray(0)
    private val marcasX = FloatArray(GradeOnda.MAX_MARCAS)
    private val marcasN = LongArray(GradeOnda.MAX_MARCAS)
    private val digitos = CharArray(20)
    private val triangulo = Path()

    private val pG = linha(Visual.GRAVE, 1f)
    private val pM = linha(Visual.MEDIO, 1f)
    private val pA = linha(Visual.AGUDO, 1f)
    private val pGp = linha(Visual.GRAVE, Visual.ALFA_PASSADO)
    private val pMp = linha(Visual.MEDIO, Visual.ALFA_PASSADO)
    private val pAp = linha(Visual.AGUDO, Visual.ALFA_PASSADO)
    private val pBatida = Visual.pincel(0xffffffff.toInt()).apply { alpha = (0.16f * 255).toInt() }
    private val pCompasso = Visual.pincel(0xffffffff.toInt()).apply { alpha = (0.55f * 255).toInt() }
    private val pNumero = Visual.pincel(0xffffffff.toInt()).apply { alpha = (0.75f * 255).toInt() }
    private val pAgulha = Visual.pincel(0xffffffff.toInt())
    private val pLoop = Visual.pincel(Visual.LOOP_ONDA)
    private val pRotulo = Visual.pincel(Visual.corDeck(deck.indice), negrito = true).apply { alpha = (0.9f * 255).toInt() }
    private val rotulo = if (deck == Deck.UM) "1" else "2"

    init { setBackgroundColor(Visual.FUNDO_ONDA) }

    override fun ajustarEscala(cqw: Float) = ajustar(cqw)

    override fun aoMudarEscala() {
        pRotulo.textSize = cqw
        pNumero.textSize = 11f * q
    }

    override fun mostrar(estado: EstadoDeck) {
        this.estado = estado
        val f = estado.faixa
        if (f !== faixa) {
            faixa = f
            if (f != null) {
                val o = f.onda
                val pg = ContasVisaoGeral.pico(o.grave)
                val pm = ContasVisaoGeral.pico(o.medio)
                val pa = ContasVisaoGeral.pico(o.agudo)
                val maior = max(pg, max(pm, pa))
                escG = ContasVisaoGeral.escalaBanda(pg, maior, Visual.ALTURA_GRAVE)
                escM = ContasVisaoGeral.escalaBanda(pm, maior, Visual.ALTURA_MEDIO)
                escA = ContasVisaoGeral.escalaBanda(pa, maior, Visual.ALTURA_AGUDO)
                quadrosPorBatidaZoom = GradeOnda.quadrosPorBatidaZoom(f.grid?.bpm, f.dados.bpmBanco)
            }
        }
        desenhada = Double.NaN
        invalidate()
    }

    override fun posicionar(quadro: Double) {
        posicao = quadro
        if (quadro != desenhada) invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val n = 4 * max(w, 1)
        linG = FloatArray(n); linM = FloatArray(n); linA = FloatArray(n)
        desenhada = Double.NaN
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        desenhada = posicao
        val f = faixa
        if (f != null && w > 0f) desenharFaixa(canvas, f, w, h)
        canvas.drawText(rotulo, 0.6f * cqw, 0.4f * cqw - pRotulo.ascent(), pRotulo)
        val cx = w / 2f
        canvas.drawRect(cx - q, 0f, cx + q, h, pAgulha)
    }

    private fun desenharFaixa(canvas: Canvas, f: FaixaCarregada, w: Float, h: Float) {
        val o = f.onda
        val pos = posicao
        val total = f.quadros.toDouble()
        val qpp = GradeOnda.quadrosPorPonto(quadrosPorBatidaZoom, w)
        val e = estado

        // Trecho do loop, por baixo da onda.
        if (e.loopLigado && e.loopFim > e.loopInicio) {
            val x0 = GradeOnda.xDoQuadro(e.loopInicio.toDouble(), pos, qpp, w).coerceIn(0f, w)
            val x1 = GradeOnda.xDoQuadro(e.loopFim.toDouble(), pos, qpp, w).coerceIn(0f, w)
            if (x1 > x0) canvas.drawRect(x0, 0f, x1, h, pLoop)
        }

        val meio = h / 2f
        val meia = h / 2f
        val cx = w / 2f
        val xc = cx.toInt()
        val cpq = o.colunasPorSegundo.toDouble() / QUADROS_POR_SEGUNDO
        val cols = o.colunas
        val g = o.grave; val m = o.medio; val a = o.agudo
        val largura = min(linG.size / 4, w.toInt())
        var nG = 0; var nM = 0; var nA = 0
        var cG = -1; var cM = -1; var cA = -1
        for (x in 0 until largura) {
            if (x == xc) { cG = nG; cM = nM; cA = nA }
            val faixaCols = GradeOnda.colunasDoPonto(x, pos, qpp, w, cpq, cols)
            val c0 = GradeOnda.inicio(faixaCols)
            val c1 = GradeOnda.fim(faixaCols)
            if (c1 <= c0) continue
            var vg = 0f; var vm = 0f; var va = 0f
            for (c in c0 until c1) {
                if (g[c] > vg) vg = g[c]
                if (m[c] > vm) vm = m[c]
                if (a[c] > va) va = a[c]
            }
            val px = x + 0.5f
            val ag = min(vg * escG, 1f) * meia
            val am = min(vm * escM, 1f) * meia
            val aa = min(va * escA, 1f) * meia
            if (ag >= 0.5f) { linG[nG] = px; linG[nG + 1] = meio - ag; linG[nG + 2] = px; linG[nG + 3] = meio + ag; nG += 4 }
            if (am >= 0.5f) { linM[nM] = px; linM[nM + 1] = meio - am; linM[nM + 2] = px; linM[nM + 3] = meio + am; nM += 4 }
            if (aa >= 0.5f) { linA[nA] = px; linA[nA + 1] = meio - aa; linA[nA + 2] = px; linA[nA + 3] = meio + aa; nA += 4 }
        }
        if (cG < 0) { cG = nG; cM = nM; cA = nA }
        linhas(canvas, linG, cG, nG, pGp, pG)
        linhas(canvas, linM, cM, nM, pMp, pM)
        linhas(canvas, linA, cA, nA, pAp, pA)

        // Marcas de batida e compasso: só com grid.
        val grid = f.grid
        if (grid != null) {
            val k = GradeOnda.marcas(pos, grid.primeiraBatida, grid.quadrosPorBatida, total, w, marcasX, marcasN)
            for (i in 0 until k) {
                val x = marcasX[i]
                val n = marcasN[i]
                if (GradeOnda.ehCompasso(n)) {
                    canvas.drawRect(x, 0f, x + 1.5f * q, h, pCompasso)
                    val numero = GradeOnda.numeroCompasso(n)
                    if (numero > 0) {
                        val fim = Formatos.inteiro(numero, digitos, 0)
                        canvas.drawText(digitos, 0, fim, x + 4f * q, h - 6f * q, pNumero)
                    }
                } else {
                    canvas.drawRect(x, 0f, x + q, h, pBatida)
                }
            }
        }

        // Ponto de cue.
        val xq = GradeOnda.xDoQuadro(e.pontoCue.toDouble(), pos, qpp, w)
        if (xq > 0f && xq < w) {
            triangulo.reset()
            triangulo.moveTo(xq - 6 * q, 0f)
            triangulo.lineTo(xq + 6 * q, 0f)
            triangulo.lineTo(xq, 9 * q)
            triangulo.close()
            canvas.drawPath(triangulo, pAgulha)
        }
    }

    private fun linhas(canvas: Canvas, v: FloatArray, corte: Int, n: Int, passado: Paint, futuro: Paint) {
        if (corte > 0) canvas.drawLines(v, 0, corte, passado)
        if (n > corte) canvas.drawLines(v, corte, n - corte, futuro)
    }

    private fun linha(cor: Int, alfa: Float) = Paint().apply {
        color = cor
        if (alfa < 1f) alpha = (alfa * 255).toInt()
        style = Paint.Style.STROKE
        strokeWidth = 1f
        strokeCap = Paint.Cap.BUTT
    }
}
