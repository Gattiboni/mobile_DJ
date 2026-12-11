package dev.gattiboni.mobiledj.tela

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import dev.gattiboni.mobiledj.controle.Deck
import dev.gattiboni.mobiledj.controle.EstadoDeck
import dev.gattiboni.mobiledj.controle.QUADROS_POR_SEGUNDO
import kotlin.math.floor
import kotlin.math.min

/**
 * Relógio do deck (TL-05, `.clock` do mock): anel com o avanço da faixa e, dentro, BPM atual,
 * pitch em porcentagem com a faixa de ±8, tempo decorrido e tempo restante.
 * Os tempos são escritos em CharArray reaproveitado: nenhuma alocação por quadro.
 */
class RelogioView(context: Context, deck: Deck) : VistaTela(context) {

    private val pFundo = Visual.pincel(Visual.FUNDO_VISAO)
    private val pAro = Visual.pincel(Visual.LINHA).apply { style = Paint.Style.STROKE }
    private val pAnel = Visual.pincel(Visual.corDeck(deck.indice)).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
    }
    private val pBpm = Visual.pincel(Visual.TXT, negrito = true, tabular = true).apply { textAlign = Paint.Align.CENTER }
    private val pPitch = Visual.pincel(Visual.DIM, tabular = true).apply { textAlign = Paint.Align.CENTER }
    private val pTempo = Visual.pincel(Visual.TXT, tabular = true).apply { textAlign = Paint.Align.CENTER }
    private val pResto = Visual.pincel(Visual.DIM, tabular = true).apply { textAlign = Paint.Align.CENTER }

    private val arco = RectF()
    private val bBpm = CharArray(16)
    private val bPitch = CharArray(24)
    private val bTempo = CharArray(24)
    private val bResto = CharArray(24)
    private var nBpm = 0
    private var nPitch = 0

    private var total = 0.0
    private var posicao = 0.0
    private var decimoDesenhado = Long.MIN_VALUE

    init {
        nBpm = Formatos.bpm(null, bBpm)
        nPitch = Formatos.pitch(0.0, bPitch)
    }

    override fun aoMudarEscala() {
        pBpm.textSize = 2f * cqw
        pPitch.textSize = 0.82f * cqw
        pTempo.textSize = 0.95f * cqw
        pResto.textSize = 0.95f * cqw
    }

    fun mostrar(e: EstadoDeck) {
        nBpm = Formatos.bpm(e.bpmAtual, bBpm)
        nPitch = Formatos.pitch(e.pitch, bPitch)
        total = e.faixa?.quadros?.toDouble() ?: 0.0
        decimoDesenhado = Long.MIN_VALUE
        invalidate()
    }

    /** Posição que soa agora, em quadros. Chamado a cada quadro; redesenha a cada décimo de segundo. */
    fun posicionar(quadro: Double) {
        posicao = quadro
        val decimo = floor(quadro / (QUADROS_POR_SEGUNDO / 10.0)).toLong()
        if (decimo != decimoDesenhado) invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        // viewBox 100 × 100 do mock: raio 44, traço 5.
        val lado = min(w, h)
        val raio = lado * 0.44f
        val traco = lado * 0.05f
        val cx = w / 2f
        val cy = h / 2f
        pAro.strokeWidth = traco
        pAnel.strokeWidth = traco
        canvas.drawCircle(cx, cy, raio, pFundo)
        canvas.drawCircle(cx, cy, raio, pAro)
        val fr = Formatos.fracaoAnel(posicao, total)
        if (fr > 0f) {
            arco.set(cx - raio, cy - raio, cx + raio, cy + raio)
            canvas.drawArc(arco, -90f, 360f * fr, false, pAnel)
        }
        decimoDesenhado = floor(posicao / (QUADROS_POR_SEGUNDO / 10.0)).toLong()

        val nTempo = Formatos.tempo(Formatos.decorridoS(posicao), bTempo)
        bResto[0] = '-'
        val nResto = Formatos.tempo(Formatos.restanteS(posicao, total), bResto, 1)

        // Quatro linhas centradas, altura de linha 1,15 (como o mock).
        val l1 = 2f * cqw * 1.15f
        val l2 = 0.82f * cqw * 1.15f
        val l3 = 0.95f * cqw * 1.15f
        var y = cy - (l1 + l2 + 2 * l3) / 2f
        canvas.drawText(bBpm, 0, nBpm, cx, y + l1 * 0.82f, pBpm); y += l1
        canvas.drawText(bPitch, 0, nPitch, cx, y + l2 * 0.82f, pPitch); y += l2
        canvas.drawText(bTempo, 0, nTempo, cx, y + l3 * 0.82f, pTempo); y += l3
        canvas.drawText(bResto, 0, nResto, cx, y + l3 * 0.82f, pResto)
    }
}
