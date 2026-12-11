package dev.gattiboni.mobiledj.tela

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import dev.gattiboni.mobiledj.biblioteca.Coluna
import dev.gattiboni.mobiledj.biblioteca.FaixaBiblioteca
import dev.gattiboni.mobiledj.biblioteca.Sentido
import dev.gattiboni.mobiledj.controle.CabecalhoTocado
import dev.gattiboni.mobiledj.controle.EntradaControle
import dev.gattiboni.mobiledj.controle.EstadoApp
import dev.gattiboni.mobiledj.controle.LinhaTocada
import dev.gattiboni.mobiledj.controle.Origem

/**
 * Tabela de faixas (LB-03 a LB-05, `table.t` do mock), em Canvas: cabeçalho fixo com as sete
 * colunas, linhas desenhadas só as visíveis, rolagem por arrasto com arremesso. As linhas vêm
 * prontas do controle ([EstadoApp.linhas], já filtradas e ordenadas); a tela não ordena.
 *
 * Linha selecionada sempre visível: quando a seleção muda, a tabela rola o mínimo para mostrá-la.
 * Os textos cortados com reticências ficam guardados por linha e coluna, para a rolagem não alocar.
 *
 * Toques: cabeçalho → [CabecalhoTocado]; linha → [LinhaTocada].
 */
class TabelaView(context: Context, private val eventos: EntradaControle) : VistaTela(context) {

    private val pCabecalho = Visual.pincel(Visual.DIM, negrito = true)
    private val pCabecalhoOrdem = Visual.pincel(Visual.TXT, negrito = true)
    private val pTexto = Visual.pincel(Visual.TXT)
    private val pTom = Visual.pincel(Visual.OK, negrito = true)
    private val pNumero = Visual.pincel(Visual.TXT, tabular = true)
    private val pComentario = Visual.pincel(Visual.COMENTARIO)
    private val pVazio = Visual.pincel(Visual.DIM).apply { textAlign = Paint.Align.CENTER }
    private val pSel = Visual.pincel(Visual.SELECAO)
    private val pLinhaCab = Visual.pincel(Visual.LINHA)
    private val pLinhaTab = Visual.pincel(Visual.LINHA_TABELA)
    private val pFundoCabecalho = Visual.pincel(Visual.PANEL)

    private val rolador = Rolador(context, this)
    private val bordas = FloatArray(Coluna.entries.size + 1)
    private var alturaCabecalho = 1f
    private var alturaLinha = 1f
    private var padCelula = 0f

    private var linhas: List<FaixaBiblioteca> = emptyList()
    private var selecionada = -1
    private var app = EstadoApp()
    private var cache: Array<String?> = emptyArray()
    private val titulos = arrayOfNulls<String>(Coluna.entries.size)

    init { setBackgroundColor(Visual.PANEL) }

    override fun aoMudarEscala() {
        val t = Visual.TEXTO * cqw
        for (p in arrayOf(pCabecalho, pCabecalhoOrdem, pTexto, pTom, pNumero, pComentario, pVazio)) p.textSize = t
        alturaCabecalho = t * 1.45f + 0.9f * cqw
        alturaLinha = t * 1.45f + 1.0f * cqw + 1f
        padCelula = 0.7f * cqw
        geometria()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = geometria()

    private fun geometria() {
        ContasTabela.bordas(width.toFloat(), bordas)
        cache.fill(null)
        titulos.fill(null)
        atualizarMaximo()
        mostrarSelecao()
    }

    private fun janela() = (height - alturaCabecalho).coerceAtLeast(0f)

    private fun atualizarMaximo() {
        rolador.maximo = ContasTabela.alturaTotal(linhas.size, alturaLinha) - janela()
    }

    fun mostrar(novo: EstadoApp) {
        val antes = app
        app = novo
        var mudou = false
        if (novo.linhas !== linhas) {
            linhas = novo.linhas
            cache = arrayOfNulls(linhas.size * Coluna.entries.size)
            atualizarMaximo()
            if (antes.crateAberto != novo.crateAberto || antes.volumeLido != novo.volumeLido) rolador.irPara(0f)
            mudou = true
        }
        if (antes.ordenacao != novo.ordenacao) { titulos.fill(null); mudou = true }
        if (novo.selecionada != selecionada || mudou) {
            selecionada = novo.selecionada
            mostrarSelecao()
            mudou = true
        }
        if (mudou || antes.volumeLido != novo.volumeLido || antes.lendoVolume != novo.lendoVolume) invalidate()
    }

    /** LB-05: a seleção fica visível. */
    private fun mostrarSelecao() {
        if (selecionada < 0) return
        rolador.irPara(ContasTabela.rolagemParaMostrar(selecionada, rolador.rolagem, janela(), alturaLinha, linhas.size))
    }

    override fun computeScroll() {
        if (rolador.computar()) postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val colunas = Coluna.entries

        // Linhas.
        canvas.save()
        canvas.clipRect(0f, alturaCabecalho, w, h)
        val rol = rolador.rolagem
        val de = ContasTabela.primeiraVisivel(rol, alturaLinha)
        val ate = ContasTabela.ultimaVisivel(rol, janela(), alturaLinha, linhas.size)
        for (i in de..ate) {
            val y = alturaCabecalho + i * alturaLinha - rol
            if (i == selecionada) canvas.drawRect(0f, y, w, y + alturaLinha - 1f, pSel)
            canvas.drawRect(0f, y + alturaLinha - 1f, w, y + alturaLinha, pLinhaTab)
            val f = linhas[i]
            for (c in colunas.indices) {
                val p = pincel(colunas[c])
                val k = i * colunas.size + c
                val t = cache[k] ?: Corte.cortar(ContasTabela.texto(f, colunas[c]), larguraCelula(c), p).also { cache[k] = it }
                if (t.isNotEmpty()) canvas.drawText(t, bordas[c] + padCelula, y + (alturaLinha - 1f) / 2f - (p.descent() + p.ascent()) / 2f, p)
            }
        }
        canvas.restore()
        if (linhas.isEmpty()) {
            val msg = when {
                app.lendoVolume != null -> LENDO
                app.volumeLido == null -> SEM_BIBLIOTECA
                else -> VAZIO
            }
            canvas.drawText(msg, w / 2f, alturaCabecalho + janela() / 2f, pVazio)
        }

        // Cabeçalho fixo.
        canvas.drawRect(0f, 0f, w, alturaCabecalho, pFundoCabecalho)
        canvas.drawRect(0f, alturaCabecalho - 1f, w, alturaCabecalho, pLinhaCab)
        val ord = app.ordenacao
        for (c in colunas.indices) {
            val ordenada = ord != null && ord.coluna == colunas[c]
            val p = if (ordenada) pCabecalhoOrdem else pCabecalho
            val t = titulos[c] ?: run {
                val base = ContasTabela.TITULOS[c] + if (ordenada) (if (ord!!.sentido == Sentido.CRESCENTE) " ▲" else " ▼") else ""
                Corte.cortar(base, larguraCelula(c), p)
            }.also { titulos[c] = it }
            canvas.drawText(t, bordas[c] + padCelula, alturaCabecalho / 2f - (p.descent() + p.ascent()) / 2f, p)
        }
    }

    private fun larguraCelula(c: Int) = bordas[c + 1] - bordas[c] - 2 * padCelula

    private fun pincel(c: Coluna): Paint = when (c) {
        Coluna.KEY -> pTom
        Coluna.BPM, Coluna.LENGTH -> pNumero
        Coluna.COMMENT -> pComentario
        else -> pTexto
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN && e.y < alturaCabecalho) {
            val c = ContasTabela.colunaNoX(e.x, width.toFloat())
            if (c != null) eventos.enviar(CabecalhoTocado(c, Origem.TELA, System.nanoTime()))
            return false
        }
        if (rolador.evento(e)) {
            val i = ContasTabela.linhaNoY(rolador.yToque - alturaCabecalho, rolador.rolagem, alturaLinha, linhas.size)
            if (i >= 0 && rolador.yToque >= alturaCabecalho) eventos.enviar(LinhaTocada(i, Origem.TELA, System.nanoTime()))
        }
        return true
    }

    private companion object {
        const val LENDO = "Lendo a biblioteca do pendrive…"
        const val SEM_BIBLIOTECA = "Nenhuma biblioteca lida"
        const val VAZIO = "Nenhuma faixa neste crate"
    }
}
