package dev.gattiboni.mobiledj.tela

import android.content.Context
import android.widget.FrameLayout
import dev.gattiboni.mobiledj.controle.EntradaControle
import dev.gattiboni.mobiledj.controle.LeitorPosicao
import dev.gattiboni.mobiledj.controle.Retrato

/*
 * API pública da `:tela` (CONTRATO.md §4.4). Assinaturas congeladas na fase A: o `:app` usa.
 * O corpo é da trilha tela.
 */

/**
 * A tela única do mock (TL-01), em Views e Canvas. Lê o retrato e a posição; manda eventos de toque.
 */
class TelaPrincipal(
    context: Context,
    private val posicao: LeitorPosicao,
    private val eventos: EntradaControle,
) : FrameLayout(context) {
    /** Retrato novo. Chamar na linha da tela. */
    fun mostrar(retrato: Retrato) {}
}
