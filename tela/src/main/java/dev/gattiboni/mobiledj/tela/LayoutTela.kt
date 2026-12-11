package dev.gattiboni.mobiledj.tela

import android.content.Context
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import dev.gattiboni.mobiledj.controle.Deck
import dev.gattiboni.mobiledj.controle.EntradaControle
import dev.gattiboni.mobiledj.controle.Retrato

/**
 * Disposição da tela única (TL-01), com as proporções do mock (`.tablet`):
 * faixa de estado (3,6% da altura), linha dos decks (20,4%: deck 1, relógio 1, relógio 2, deck 2),
 * as duas ondas empilhadas (30%: deck 1 em cima, deck 2 embaixo) e a biblioteca (46%: crates à
 * esquerda, barra e tabela à direita). Medidas horizontais em cqw (1% da largura).
 */
internal class LayoutTela(context: Context, eventos: EntradaControle) : ViewGroup(context) {

    private val estado = FaixaEstadoView(context)
    private val cabecalhos = arrayOf(CabecalhoDeckView(context, Deck.UM, eventos), CabecalhoDeckView(context, Deck.DOIS, eventos))
    private val relogios = arrayOf(RelogioView(context, Deck.UM), RelogioView(context, Deck.DOIS))
    private val ondas: Array<DesenhistaOnda> = arrayOf(OndaCanvasView(context, Deck.UM), OndaCanvasView(context, Deck.DOIS))
    private val crates = CratesView(context, eventos)
    private val barra = BarraBibliotecaView(context, eventos)
    private val tabela = TabelaView(context, eventos)
    private val vistas: Array<VistaTela> = arrayOf(estado, cabecalhos[0], cabecalhos[1], relogios[0], relogios[1], crates, barra, tabela)

    private val pPainel = Visual.pincel(Visual.PANEL)
    private val pLinha = Visual.pincel(Visual.LINHA)
    private var yDecks = 0
    private var yOndas = 0
    private var yLib = 0

    init {
        setWillNotDraw(false)
        setBackgroundColor(Visual.PRETO)
        addView(estado)
        for (v in cabecalhos) addView(v)
        for (v in relogios) addView(v)
        for (o in ondas) addView(o.vista)
        addView(crates)
        addView(barra)
        addView(tabela)
    }

    fun mostrar(r: Retrato) {
        estado.mostrar(r.app)
        for (i in 0..1) {
            val d = r.decks[i]
            cabecalhos[i].mostrar(d)
            relogios[i].mostrar(d)
            ondas[i].mostrar(d)
        }
        crates.mostrar(r.app)
        barra.mostrar(r.app)
        tabela.mostrar(r.app)
    }

    /** A cada quadro: posição que soa agora no deck [indice], em quadros. */
    fun posicionar(indice: Int, quadro: Double) {
        cabecalhos[indice].posicionar(quadro)
        relogios[indice].posicionar(quadro)
        ondas[indice].posicionar(quadro)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(w, h)
        // Os filhos são medidos no onLayout, com o tamanho exato de cada área.
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val w = r - l
        val h = b - t
        if (w <= 0 || h <= 0) return
        val cqw = w / 100f
        for (v in vistas) v.ajustar(cqw)
        for (o in ondas) o.ajustarEscala(cqw)

        yDecks = (h * Visual.ALTURA_ESTADO).toInt()
        yOndas = yDecks + (h * Visual.ALTURA_DECKS).toInt()
        yLib = yOndas + (h * Visual.ALTURA_ONDAS).toInt()
        colocar(estado, 0, 0, w, yDecks)

        // Linha dos decks: 1fr 11cqw 11cqw 1fr.
        val mh = Visual.MARGEM_DECKS_H * cqw
        val mv = Visual.MARGEM_DECKS_V * cqw
        val vao = Visual.VAO_DECKS * cqw
        val lr = Visual.LARGURA_RELOGIO * cqw
        val ld = (w - 2 * mh - 2 * lr - 3 * vao) / 2f
        val topo = (yDecks + mv).toInt()
        val base = (yOndas - 1 - mv).toInt()
        var x = mh
        colocar(cabecalhos[0], x.toInt(), topo, (x + ld).toInt(), base); x += ld + vao
        colocar(relogios[0], x.toInt(), topo, (x + lr).toInt(), base); x += lr + vao
        colocar(relogios[1], x.toInt(), topo, (x + lr).toInt(), base); x += lr + vao
        colocar(cabecalhos[1], x.toInt(), topo, (x + ld).toInt(), base)

        // Ondas: duas metades com 1 pixel de linha entre elas.
        val meio = yOndas + (yLib - yOndas - 1) / 2
        colocar(ondas[0].vista, 0, yOndas, w, meio)
        colocar(ondas[1].vista, 0, meio + 1, w, yLib)

        // Biblioteca: crates de 19cqw; barra e tabela.
        val topoLib = yLib + 1
        val lc = (Visual.LARGURA_CRATES * cqw).toInt()
        colocar(crates, 0, topoLib, lc, h)
        val alturaBarra = (Visual.TEXTO * cqw * 1.45f + 1.1f * cqw + 1.2f * cqw).toInt()
        colocar(barra, lc, topoLib, w, topoLib + alturaBarra)
        colocar(tabela, lc, topoLib + alturaBarra, w, h)
    }

    private fun colocar(v: View, l: Int, t: Int, r: Int, b: Int) {
        v.measure(MeasureSpec.makeMeasureSpec(r - l, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(b - t, MeasureSpec.EXACTLY))
        v.layout(l, t, r, b)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        // Fundo da linha dos decks, linha entre as ondas e borda de cima da biblioteca.
        canvas.drawRect(0f, yDecks.toFloat(), w, yOndas.toFloat(), pPainel)
        canvas.drawRect(0f, yOndas - 1f, w, yOndas.toFloat(), pLinha)
        canvas.drawRect(0f, yOndas.toFloat(), w, yLib.toFloat(), pLinha)
        canvas.drawRect(0f, yLib.toFloat(), w, yLib + 1f, pLinha)
    }
}
