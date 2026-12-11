package dev.gattiboni.mobiledj.tela

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import dev.gattiboni.mobiledj.controle.BotaoPendriveTocado
import dev.gattiboni.mobiledj.controle.CrateTocado
import dev.gattiboni.mobiledj.controle.EntradaControle
import dev.gattiboni.mobiledj.controle.EstadoApp
import dev.gattiboni.mobiledj.controle.Origem
import dev.gattiboni.mobiledj.controle.PendriveEscolhido
import dev.gattiboni.mobiledj.controle.TODAS_AS_FAIXAS

/**
 * Coluna da esquerda da biblioteca (`.crates` do mock): botão do pendrive no alto (LB-01) e a lista
 * de crates com "Todas as faixas" na primeira linha (LB-02). Com [EstadoApp.escolhendoVolume], a
 * lista mostra os pendrives montados para escolher.
 *
 * Toques: botão → [BotaoPendriveTocado]; linha → [CrateTocado] ou [PendriveEscolhido].
 */
class CratesView(context: Context, private val eventos: EntradaControle) : VistaTela(context) {

    private val pBorda = Visual.pincel(Visual.LINHA)
    private val pCaixa = Visual.pincel(Visual.PANEL2)
    private val pCaixaBorda = Visual.pincel(Visual.LINHA).apply { style = Paint.Style.STROKE; strokeWidth = 1f }
    private val pNome = Visual.pincel(Visual.TXT, negrito = true)
    private val pPequeno = Visual.pincel(Visual.DIM)
    private val pLinha = Visual.pincel(Visual.DIM)
    private val pLinhaSel = Visual.pincel(Visual.TXT)
    private val pSel = Visual.pincel(Visual.SELECAO)

    private val rolador = Rolador(context, this)
    private val caixa = RectF()
    private var topoLista = 0f
    private var alturaLinha = 1f

    private var app = EstadoApp()
    private var nome = ""
    private var detalhe = ""
    private var nomeCortado: String? = null
    private var detalheCortado: String? = null
    private var rotulos: Array<String> = emptyArray()
    private var cortados: Array<String?> = emptyArray()
    private var larguraCorte = -1f

    init { setBackgroundColor(Visual.PANEL) }

    override fun aoMudarEscala() {
        pNome.textSize = Visual.TEXTO * cqw
        pPequeno.textSize = 0.8f * cqw
        pLinha.textSize = Visual.TEXTO * cqw
        pLinhaSel.textSize = Visual.TEXTO * cqw
        alturaLinha = Visual.TEXTO * cqw * 1.45f + 0.84f * cqw
        larguraCorte = -1f
        geometria()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = geometria()

    private fun geometria() {
        val m = 0.7f * cqw
        val alturaCaixa = 1.2f * cqw + Visual.TEXTO * cqw * 1.45f + 0.8f * cqw * 1.45f
        caixa.set(m, m, width - 1f - m, m + alturaCaixa)
        topoLista = caixa.bottom + m
        nomeCortado = null; detalheCortado = null
        atualizarMaximo()
    }

    private fun atualizarMaximo() {
        val janela = height - topoLista
        rolador.maximo = ContasTabela.alturaTotal(rotulos.size, alturaLinha) - janela
    }

    fun mostrar(novo: EstadoApp) {
        val antes = app
        app = novo
        val mudouLista = rotulos.isEmpty() || antes.crates !== novo.crates ||
            antes.escolhendoVolume != novo.escolhendoVolume || antes.volumes != novo.volumes
        if (mudouLista) {
            rotulos = if (novo.escolhendoVolume) {
                Array(novo.volumes.size) { i ->
                    val v = novo.volumes[i]
                    if (v.temBiblioteca) "⏏ ${v.volume.nome}" else "⏏ ${v.volume.nome} · sem biblioteca do Serato"
                }
            } else {
                Array(novo.crates.size + 1) { i -> if (i == 0) TODAS else "▸ ${novo.crates[i - 1].nome}" }
            }
            cortados = arrayOfNulls(rotulos.size)
            rolador.irPara(0f)
            atualizarMaximo()
        }
        montarCaixa()
        invalidate()
    }

    private fun montarCaixa() {
        val a = app
        val lido = a.volumeLido
        val lendo = a.lendoVolume
        when {
            a.escolhendoVolume -> { nome = "Escolha o pendrive"; detalhe = "toque num da lista" }
            !a.acessoArquivos -> { nome = "Sem acesso aos arquivos"; detalhe = "toque para conceder" }
            a.podeTirar -> { nome = "Pode tirar o pendrive"; detalhe = "toque para ler de novo" }
            lendo != null -> { nome = lendo.nome; detalhe = "lendo a biblioteca…" }
            lido != null -> { nome = lido.nome; detalhe = "${a.crates.size} crates · toque para trocar de pendrive" }
            a.volumes.isEmpty() -> { nome = "Nenhum pendrive"; detalhe = "conecte um pendrive" }
            else -> { nome = "Pendrive"; detalhe = "toque para ler" }
        }
        nomeCortado = null; detalheCortado = null
    }

    /** Índice da linha marcada: o crate aberto (linha 0 = Todas as faixas); escolhendo pendrive, nenhuma. */
    private fun linhaMarcada(): Int =
        if (app.escolhendoVolume) -1 else if (app.crateAberto == TODAS_AS_FAIXAS) 0 else app.crateAberto + 1

    override fun computeScroll() {
        if (rolador.computar()) postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawRect(w - 1f, 0f, w, h, pBorda)

        // Botão do pendrive.
        val r = 0.4f * cqw
        canvas.drawRoundRect(caixa, r, r, pCaixa)
        canvas.drawRoundRect(caixa, r, r, pCaixaBorda)
        val x0 = caixa.left + 0.8f * cqw
        val icone = ICONE
        val yNome = caixa.top + 0.6f * cqw - pNome.ascent() + 0.1f * cqw
        canvas.drawText(icone, x0, caixa.centerY() - (pNome.descent() + pNome.ascent()) / 2f, pNome)
        val xt = x0 + pNome.measureText(icone) + 0.6f * cqw
        val livre = caixa.right - 0.8f * cqw - xt
        val n = nomeCortado ?: Corte.cortar(nome, livre, pNome).also { nomeCortado = it }
        val d = detalheCortado ?: Corte.cortar(detalhe, livre, pPequeno).also { detalheCortado = it }
        canvas.drawText(n, xt, yNome, pNome)
        canvas.drawText(d, xt, yNome + Visual.TEXTO * cqw * 1.1f + 0.2f * cqw, pPequeno)

        // Lista.
        canvas.save()
        canvas.clipRect(0f, topoLista, w - 1f, h)
        val janela = h - topoLista
        val rol = rolador.rolagem
        val de = ContasTabela.primeiraVisivel(rol, alturaLinha)
        val ate = ContasTabela.ultimaVisivel(rol, janela, alturaLinha, rotulos.size)
        val marcada = linhaMarcada()
        val larguraTexto = w - 1f - 2f * cqw
        if (larguraTexto != larguraCorte) { larguraCorte = larguraTexto; cortados.fill(null) }
        for (i in de..ate) {
            val y = topoLista + i * alturaLinha - rol
            val sel = i == marcada
            if (sel) canvas.drawRect(0f, y, w - 1f, y + alturaLinha, pSel)
            val p = if (sel) pLinhaSel else pLinha
            val t = cortados[i] ?: Corte.cortar(rotulos[i], larguraTexto, p).also { cortados[i] = it }
            canvas.drawText(t, cqw, y + alturaLinha / 2f - (p.descent() + p.ascent()) / 2f, p)
        }
        canvas.restore()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN && caixa.contains(e.x, e.y)) {
            eventos.enviar(BotaoPendriveTocado(Origem.TELA, System.nanoTime()))
            return false
        }
        if (rolador.evento(e)) {
            if (rolador.yToque < topoLista) return true
            val i = ContasTabela.linhaNoY(rolador.yToque - topoLista, rolador.rolagem, alturaLinha, rotulos.size)
            if (i < 0) return true
            val agora = System.nanoTime()
            if (app.escolhendoVolume) {
                val v = app.volumes.getOrNull(i) ?: return true
                eventos.enviar(PendriveEscolhido(v.volume, Origem.TELA, agora))
            } else {
                eventos.enviar(CrateTocado(if (i == 0) TODAS_AS_FAIXAS else i - 1, Origem.TELA, agora))
            }
        }
        return true
    }

    private companion object {
        const val TODAS = "Todas as faixas"
        const val ICONE = "⏏"
    }
}
