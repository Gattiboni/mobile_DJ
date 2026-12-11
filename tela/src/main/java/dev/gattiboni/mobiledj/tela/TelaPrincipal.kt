package dev.gattiboni.mobiledj.tela

import android.content.Context
import android.view.Choreographer
import android.view.WindowInsets
import android.widget.FrameLayout
import dev.gattiboni.mobiledj.controle.Deck
import dev.gattiboni.mobiledj.controle.EntradaControle
import dev.gattiboni.mobiledj.controle.FaixaCarregada
import dev.gattiboni.mobiledj.controle.LeitorPosicao
import dev.gattiboni.mobiledj.controle.PosicaoMedida
import dev.gattiboni.mobiledj.controle.Retrato

/*
 * API pública da `:tela` (CONTRATO.md §4.4). Assinaturas congeladas na fase A: o `:app` usa.
 * O corpo é da trilha tela.
 */

/**
 * A tela única do mock (TL-01), em Views e Canvas. Lê o retrato e a posição; manda eventos de toque.
 *
 * A cada quadro da tela (Choreographer), lê a posição dos dois decks pela [LeitorPosicao], desconta
 * a latência da saída ([PosicaoNaTela]) e entrega às ondas, aos relógios e às visões gerais.
 * Nenhuma alocação nesse caminho. Só paisagem: quem fixa a orientação é a Activity.
 */
class TelaPrincipal(
    context: Context,
    private val posicao: LeitorPosicao,
    private val eventos: EntradaControle,
) : FrameLayout(context) {

    private val layout = LayoutTela(context, eventos)
    private val decks = arrayOf(Deck.UM, Deck.DOIS)
    private val medidas = arrayOf(PosicaoMedida(), PosicaoMedida())
    private val naTela = arrayOf(PosicaoNaTela(), PosicaoNaTela())
    private val faixas = arrayOfNulls<FaixaCarregada>(2)

    private var retrato = Retrato()
    private var ligado = false

    private val aCadaQuadro = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!ligado) return
            quadro()
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    init {
        setBackgroundColor(Visual.PRETO)
        addView(layout, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        // Se o app deixar as barras do sistema à mostra, a tela fica dentro delas.
        setOnApplyWindowInsetsListener { v, insets ->
            val i = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            v.setPadding(i.left, i.top, i.right, i.bottom)
            insets
        }
    }

    /** Retrato novo. Chamar na linha da tela. */
    fun mostrar(retrato: Retrato) {
        this.retrato = retrato
        layout.mostrar(retrato)
    }

    private fun quadro() {
        val r = retrato
        val agora = System.nanoTime()
        val latencia = posicao.latenciaSaidaNs()
        for (i in 0..1) {
            val f = r.decks[i].faixa
            if (f !== faixas[i]) {
                faixas[i] = f
                naTela[i].reiniciar()
            }
            if (f == null) {
                layout.posicionar(i, 0.0)
                continue
            }
            val m = medidas[i]
            posicao.lerPosicao(decks[i], m)
            val p = naTela[i].calcular(m.quadro, m.instanteNs, m.andamento, m.tocando, latencia, agora, f.quadros.toDouble())
            layout.posicionar(i, p)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        requestApplyInsets()
        ligar(windowVisibility == VISIBLE)
    }

    override fun onDetachedFromWindow() {
        ligar(false)
        super.onDetachedFromWindow()
    }

    /** Fora da vista, o laço de quadros para. */
    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        ligar(visibility == VISIBLE && isAttachedToWindow)
    }

    private fun ligar(sim: Boolean) {
        if (sim == ligado) return
        ligado = sim
        val c = Choreographer.getInstance()
        if (sim) c.postFrameCallback(aCadaQuadro) else c.removeFrameCallback(aCadaQuadro)
    }
}
