package dev.gattiboni.mobiledj.tela

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.view.View

/**
 * Cores, proporções e tempos da tela, num lugar só. Cores e proporções vêm do mock aprovado (D17,
 * `docs/mobile_DJ_mock_v0.1.html`, bloco `:root` e classes `.tablet`, `.decks`, `.lib`).
 * Medidas em "cqw": 1% da largura da tela, como o mock usa.
 */
object Visual {
    // Cores do mock (:root).
    const val BG = 0xff0b0c0f.toInt()
    const val PRETO = 0xff000000.toInt()
    const val PANEL = 0xff14161b.toInt()
    const val PANEL2 = 0xff1b1e25.toInt()
    const val LINHA = 0xff2a2e38.toInt()
    const val TXT = 0xffe8eaf0.toInt()
    const val DIM = 0xff8b91a1.toInt()
    const val GRAVE = 0xffff5d3b.toInt()
    const val MEDIO = 0xffffc145.toInt()
    const val AGUDO = 0xff49c6f2.toInt()
    const val DECK_A = 0xff49c6f2.toInt()
    const val DECK_B = 0xffff8a3d.toInt()
    const val OK = 0xff3ddc84.toInt()
    const val OFF = 0xff4a4f5c.toInt()
    const val FUNDO_ESTADO = 0xff08090b.toInt()
    const val FUNDO_ONDA = 0xff050608.toInt()
    const val FUNDO_VISAO = 0xff0a0b0e.toInt()
    const val TOCADO_VISAO = 0xff4a5060.toInt()
    const val SELECAO = 0xff23324a.toInt()
    const val LINHA_TABELA = 0xff1a1c22.toInt()
    const val COMENTARIO = 0xffc9cede.toInt()
    const val LOOP_ONDA = 0x29ffc145  // rgba(255,193,69,.16)

    fun corDeck(indice: Int) = if (indice == 0) DECK_A else DECK_B

    // Alturas das faixas da tela (grid-template-rows do .tablet), em fração da altura.
    const val ALTURA_ESTADO = 0.036f
    const val ALTURA_DECKS = 0.204f
    const val ALTURA_ONDAS = 0.30f

    // Linha dos decks (.decks): 1fr 11cqw 11cqw 1fr, vão de .8cqw, margem .7cqw × 1cqw.
    const val LARGURA_RELOGIO = 11f
    const val VAO_DECKS = 0.8f
    const val MARGEM_DECKS_V = 0.7f
    const val MARGEM_DECKS_H = 1f

    // Biblioteca (.lib): coluna de crates de 19cqw.
    const val LARGURA_CRATES = 19f

    /** Tamanho base do texto (font-size do .tablet: 1,02cqw). */
    const val TEXTO = 1.02f

    // Onda (drawWave do mock): passado apagado e alturas das três bandas, em fração da meia altura.
    const val ALFA_PASSADO = 0.45f
    const val ALTURA_GRAVE = 0.92f
    const val ALTURA_MEDIO = 0.5f
    const val ALTURA_AGUDO = 0.26f

    /** [A afinar] Quanto tempo o aviso curto ("recusa", erro de carga) fica na tela. Mock: 3,5 s. */
    const val DURACAO_AVISO_MS = 3500L

    fun pincel(cor: Int, tamanho: Float = 0f, negrito: Boolean = false, tabular: Boolean = false) = Paint().apply {
        color = cor
        isAntiAlias = true
        if (tamanho > 0f) textSize = tamanho
        if (negrito) typeface = Typeface.create(Typeface.DEFAULT, 600, false)
        if (tabular) fontFeatureSettings = "tnum"
    }
}

/** View da tela com medidas em cqw. O layout avisa a escala antes de posicionar. */
abstract class VistaTela(context: Context) : View(context) {
    protected var cqw = 10f
        private set
    protected val q = resources.displayMetrics.density

    fun ajustar(cqw: Float) {
        if (cqw != this.cqw) {
            this.cqw = cqw
            aoMudarEscala()
            invalidate()
        }
    }

    /** Recalcular tamanhos de texto e medidas. */
    protected abstract fun aoMudarEscala()
}

/** Corte de texto com reticências, para caber na largura. Aloca: guardar o resultado. */
object Corte {
    private const val RETICENCIAS = "…"

    fun cortar(texto: String, largura: Float, pincel: Paint): String {
        if (texto.isEmpty() || largura <= 0f) return ""
        if (pincel.measureText(texto) <= largura) return texto
        val resto = largura - pincel.measureText(RETICENCIAS)
        if (resto <= 0f) return ""
        val n = pincel.breakText(texto, true, resto, null)
        return texto.substring(0, n).trimEnd() + RETICENCIAS
    }
}
