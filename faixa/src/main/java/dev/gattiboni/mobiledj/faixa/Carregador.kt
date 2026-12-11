package dev.gattiboni.mobiledj.faixa

import dev.gattiboni.mobiledj.biblioteca.FaixaBiblioteca
import dev.gattiboni.mobiledj.biblioteca.FonteBiblioteca
import dev.gattiboni.mobiledj.motor.AudioNativo

/*
 * API pública do `:faixa` (CONTRATO.md §4.2). Assinaturas congeladas na fase A: o `:app` embrulha
 * o resultado na faixa carregada do controle. O corpo é da trilha biblioteca.
 */

/** Grid do deck: primeira batida em quadros (44.100 Hz), já com a correção do formato (D30), e BPM. */
data class GridCorrigido(val primeiraBatidaQuadros: Double, val bpm: Double)

/** Faixa pronta para tocar e desenhar (§3.2). */
class FaixaPronta(
    val audio: AudioNativo,
    /** Nulo sem grid. */
    val grid: GridCorrigido?,
    /** Colunas por segundo da onda detalhada (735). */
    val colunasPorSegundo: Int,
    val grave: FloatArray,
    val medio: FloatArray,
    val agudo: FloatArray,
    /** Visão geral: número fixo de colunas, de 0 a 1. */
    val visaoGeral: FloatArray,
    val dados: FaixaBiblioteca,
)

/** Respostas da carga, chamadas na linha de carga. Depois de [Carga.cancelar], nenhuma é chamada. */
interface OuvinteCarga {
    fun progresso(fracao: Float)
    fun terminou(faixa: FaixaPronta)
    fun falhou(motivo: String)
}

/** Carga em curso. */
fun interface Carga {
    /** Nada fica na memória. Pode ser chamada de qualquer linha, mais de uma vez. */
    fun cancelar()
}

/**
 * Carrega faixas numa linha própria: decodificar (D21), converter para 44.100 Hz, copiar para memória
 * nativa, analisar a onda, ler o grid e aplicar a correção (§4.2, nesta ordem).
 */
class CarregadorFaixa(private val fonte: FonteBiblioteca) {
    /** Começa a carga e volta na hora. */
    fun carregar(caminhoAbsoluto: String, faixa: FaixaBiblioteca, ouvinte: OuvinteCarga): Carga {
        ouvinte.falhou("casca: trilha biblioteca")
        return Carga { }
    }
}
