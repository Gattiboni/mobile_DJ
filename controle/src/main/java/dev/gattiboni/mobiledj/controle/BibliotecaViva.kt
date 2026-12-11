package dev.gattiboni.mobiledj.controle

import dev.gattiboni.mobiledj.biblioteca.BibliotecaLida
import dev.gattiboni.mobiledj.biblioteca.Coluna
import dev.gattiboni.mobiledj.biblioteca.Crate
import dev.gattiboni.mobiledj.biblioteca.FaixaBiblioteca
import dev.gattiboni.mobiledj.biblioteca.Sentido
import dev.gattiboni.mobiledj.biblioteca.Ordenacao as Ordenador

/**
 * A biblioteca que a tela mostra (LB-02 a LB-05): crate aberto, ordenação de três toques, linhas
 * calculadas e seleção. Só a linha de controle mexe aqui.
 */
internal class BibliotecaViva {
    var lida: BibliotecaLida? = null
        private set
    private var porCaminho: Map<String, FaixaBiblioteca> = emptyMap()

    var crateAberto: Int = TODAS_AS_FAIXAS
        private set
    var ordenacao: Ordenacao? = null
        private set
    var linhas: List<FaixaBiblioteca> = emptyList()
        private set
    var selecionada: Int = -1
        private set

    val crates: List<Crate> get() = lida?.crates ?: emptyList()

    /** LB-03: biblioteca nova. Abre "Todas as faixas", na ordem do banco, sem seleção. */
    fun mostrar(b: BibliotecaLida) {
        lida = b
        porCaminho = b.faixas.associateBy { it.caminho }
        crateAberto = TODAS_AS_FAIXAS
        ordenacao = null
        selecionada = -1
        recalcular()
    }

    /** Pendrive retirado ou liberado: a biblioteca some da tela. */
    fun limpar() {
        lida = null
        porCaminho = emptyMap()
        crateAberto = TODAS_AS_FAIXAS
        ordenacao = null
        linhas = emptyList()
        selecionada = -1
    }

    /** LB-02. Devolve false se o índice não existe. */
    fun abrirCrate(indice: Int): Boolean {
        if (lida == null) return false
        if (indice != TODAS_AS_FAIXAS && indice !in crates.indices) return false
        crateAberto = indice
        selecionada = -1 // LACUNA: o contrato não diz o que acontece com a seleção ao trocar de crate.
        recalcular()
        return true
    }

    /** LB-04: crescente, decrescente, ordem do crate. A seleção acompanha a faixa. */
    fun tocarCabecalho(coluna: Coluna) {
        if (lida == null) return
        val atual = ordenacao
        ordenacao = when {
            atual == null || atual.coluna != coluna -> Ordenacao(coluna, Sentido.CRESCENTE)
            atual.sentido == Sentido.CRESCENTE -> Ordenacao(coluna, Sentido.DECRESCENTE)
            else -> null
        }
        val escolhida = faixaSelecionada()
        recalcular()
        selecionada = if (escolhida == null) -1 else linhas.indexOf(escolhida)
    }

    /** LB-05: uma linha por passo, parando nas pontas. */
    fun girar(passos: Int) {
        if (linhas.isEmpty() || passos == 0) return
        val partida = if (selecionada < 0) (if (passos > 0) -1 else 0) else selecionada
        selecionada = (partida + passos).coerceIn(0, linhas.size - 1)
    }

    /** LB-05: toque na linha. Devolve false se o índice não existe. */
    fun tocarLinha(indice: Int): Boolean {
        if (indice !in linhas.indices) return false
        selecionada = indice
        return true
    }

    fun faixaSelecionada(): FaixaBiblioteca? = linhas.getOrNull(selecionada)

    private fun recalcular() {
        val b = lida
        if (b == null) {
            linhas = emptyList()
            return
        }
        val base = if (crateAberto == TODAS_AS_FAIXAS) {
            b.faixas
        } else {
            // LACUNA: caminho do crate que não está no banco é pulado.
            b.crates[crateAberto].caminhos.mapNotNull { porCaminho[it] }
        }
        val o = ordenacao
        linhas = if (o == null) base else Ordenador.ordenar(base, o.coluna, o.sentido)
    }
}
