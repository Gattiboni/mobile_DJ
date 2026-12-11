package dev.gattiboni.bancada.t3

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Implementação por Canvas do [DesenhistaOnda]: duas ondas empilhadas, largura inteira.
 *
 * Segue a `drawWave` do mock (docs/mobile_DJ_mock_v0.1.html): fundo #050608, linha #2a2e38 entre as
 * ondas, três bandas sobrepostas e espelhadas no eixo (grave #ff5d3b a 0,92 da meia altura, médio
 * #ffc145 a 0,5, agudo #49c6f2 a 0,26), passado apagado (alfa 0,45), 16 batidas na largura, marca de
 * batida (branco 16%), marca de compasso mais forte (branco 55%, 1,5 ponto) com o número (branco 75%,
 * 11 pontos), agulha branca de 2 pontos no centro. A onda corre da direita para a esquerda.
 *
 * Escala: cada banda é normalizada pelo seu pico na faixa (como o mock, que desenha bandas de 0 a 1);
 * o divisor tem piso em 5% do maior pico das três, para uma banda quase vazia não virar ruído gigante.
 *
 * Desenho de cada quadro sem alocação: vetores de linhas e de marcas criados em [onSizeChanged];
 * uma coluna de 1 pixel por linha, `drawLines` uma vez por banda e por trecho (passado, futuro).
 * Cada pixel pega o máximo das colunas da análise que caem nele, sem repetir coluna.
 */
class OndaCanvasView(context: Context) : View(context), DesenhistaOnda {

    private val d = resources.displayMetrics.density

    private var onda: Onda? = null
    private var deslocamentoB = 0.0
    private var bpm = 0.0
    private var primeira = 0.0
    private var posicao = 0.0
    private var desenhada = Double.NaN
    private var escG = 0f
    private var escM = 0f
    private var escA = 0f

    private var linG = FloatArray(0)
    private var linM = FloatArray(0)
    private var linA = FloatArray(0)
    private val marcasX = FloatArray(Grade.MAX_MARCAS)
    private val marcasN = LongArray(Grade.MAX_MARCAS)
    private val digitos = CharArray(20)

    private val pFundo = cor(0xff050608.toInt())
    private val pLinha = cor(0xff2a2e38.toInt())
    private val pG = cor(0xffff5d3b.toInt())
    private val pM = cor(0xffffc145.toInt())
    private val pA = cor(0xff49c6f2.toInt())
    private val pGp = cor(0xffff5d3b.toInt(), PASSADO)
    private val pMp = cor(0xffffc145.toInt(), PASSADO)
    private val pAp = cor(0xff49c6f2.toInt(), PASSADO)
    private val pBatida = cor(Color.WHITE, 0.16f)
    private val pCompasso = cor(Color.WHITE, 0.55f)
    private val pNumero = cor(Color.WHITE, 0.75f).apply { textSize = 11f * d; isAntiAlias = true }
    private val pAgulha = cor(Color.WHITE)
    private val pRotulo = cor(Color.WHITE, 0.9f).apply {
        textSize = 13f * d; isAntiAlias = true; isFakeBoldText = true
    }
    private val pAviso = cor(0xff8b91a1.toInt()).apply { textSize = 16f * d; isAntiAlias = true }

    init {
        setBackgroundColor(0xff050608.toInt())
        for (p in arrayOf(pG, pM, pA, pGp, pMp, pAp)) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = 1f
            p.strokeCap = Paint.Cap.BUTT
        }
    }

    override fun carregar(onda: Onda?, deslocamentoSegundaS: Double) {
        this.onda = onda
        deslocamentoB = deslocamentoSegundaS
        if (onda != null) {
            val geral = max(onda.picoGrave, max(onda.picoMedio, onda.picoAgudo))
            val piso = max(geral * 0.05f, 1e-4f)
            escG = ALTURA_G / max(onda.picoGrave, piso)
            escM = ALTURA_M / max(onda.picoMedio, piso)
            escA = ALTURA_A / max(onda.picoAgudo, piso)
        }
        desenhada = Double.NaN
        invalidate()
    }

    override fun grade(bpm: Double, primeiraBatidaS: Double) {
        this.bpm = bpm
        primeira = primeiraBatidaS
        desenhada = Double.NaN
        invalidate()
    }

    override fun posicionar(posicaoS: Double) {
        posicao = posicaoS
        if (posicaoS != desenhada) invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val n = 4 * max(w, 1)
        linG = FloatArray(n); linM = FloatArray(n); linA = FloatArray(n)
        desenhada = Double.NaN
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val o = onda
        desenhada = posicao
        val hOnda = (h - 1f) / 2f
        if (o == null) {
            canvas.drawRect(0f, hOnda, w, hOnda + 1f, pLinha)
            canvas.drawText(AVISO, 24f * d, hOnda / 2f, pAviso)
            return
        }
        desenharOnda(canvas, o, posicao, 0f, hOnda, w, ROTULO_A)
        canvas.drawRect(0f, hOnda, w, hOnda + 1f, pLinha)
        desenharOnda(canvas, o, posicao + deslocamentoB, hOnda + 1f, hOnda, w, ROTULO_B)
    }

    private fun desenharOnda(canvas: Canvas, o: Onda, pos: Double, topo: Float, h: Float, w: Float, rotulo: String) {
        canvas.drawRect(0f, topo, w, topo + h, pFundo)
        val meio = topo + h / 2f
        val meia = h / 2f
        val largura = linG.size / 4
        val cx = w / 2f
        // Pixels por segundo: 16 batidas na largura. Sem BPM válido, 120 como no mock.
        val bpmZoom = if (bpm > 0.0) bpm else 120.0
        val sPorPx = 60.0 / bpmZoom * Grade.BATIDAS_NA_LARGURA / w
        val cps = o.colunasPorSegundo
        val cols = o.colunas
        val g = o.grave; val m = o.medio; val a = o.agudo

        var nG = 0; var nM = 0; var nA = 0
        var pG0 = -1; var pM0 = -1; var pA0 = -1
        val xc = cx.toInt()
        for (x in 0 until min(largura, w.toInt())) {
            if (x == xc) { pG0 = nG; pM0 = nM; pA0 = nA }
            val t0 = pos + (x - cx) * sPorPx
            var c0 = floor(t0 * cps).toInt()
            var c1 = floor((t0 + sPorPx) * cps).toInt()
            if (c1 <= c0) c1 = c0 + 1
            if (c1 <= 0 || c0 >= cols) continue
            if (c0 < 0) c0 = 0
            if (c1 > cols) c1 = cols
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
        if (pG0 < 0) { pG0 = nG; pM0 = nM; pA0 = nA }
        linhas(canvas, linG, pG0, nG, pGp, pG)
        linhas(canvas, linM, pM0, nM, pMp, pM)
        linhas(canvas, linA, pA0, nA, pAp, pA)

        // Marcas de batida e compasso.
        if (bpm > 0.0) {
            val k = Grade.marcas(pos, bpm, primeira, o.duracaoS, w, marcasX, marcasN)
            for (i in 0 until k) {
                val x = marcasX[i]
                val n = marcasN[i]
                if (Grade.ehCompasso(n)) {
                    canvas.drawRect(x, topo, x + 1.5f * d, topo + h, pCompasso)
                    val numero = Grade.numeroCompasso(n)
                    if (numero > 0) {
                        val len = escreverNumero(numero)
                        canvas.drawText(digitos, digitos.size - len, len, x + 4f * d, topo + h - 6f * d, pNumero)
                    }
                } else {
                    canvas.drawRect(x, topo, x + d, topo + h, pBatida)
                }
            }
        }
        canvas.drawText(rotulo, 8f * d, topo + 16f * d, pRotulo)
        canvas.drawRect(cx - d, topo, cx + d, topo + h, pAgulha)
    }

    private fun linhas(canvas: Canvas, v: FloatArray, corte: Int, n: Int, passado: Paint, futuro: Paint) {
        if (corte > 0) canvas.drawLines(v, 0, corte, passado)
        if (n > corte) canvas.drawLines(v, corte, n - corte, futuro)
    }

    /** Escreve o número no fim de [digitos]; devolve quantos caracteres. Sem alocação. */
    private fun escreverNumero(numero: Long): Int {
        var v = numero
        var i = digitos.size
        do {
            digitos[--i] = ('0'.code + (v % 10).toInt()).toChar()
            v /= 10
        } while (v > 0 && i > 0)
        return digitos.size - i
    }

    private fun cor(argb: Int, alfa: Float = 1f) = Paint().apply {
        color = argb
        if (alfa < 1f) alpha = (alfa * 255).toInt()
    }

    private companion object {
        const val PASSADO = 0.45f
        const val ALTURA_G = 0.92f
        const val ALTURA_M = 0.5f
        const val ALTURA_A = 0.26f
        const val ROTULO_A = "A"
        const val ROTULO_B = "B"
        const val AVISO = "Escolha uma faixa ou o sinal sintético"
    }
}
