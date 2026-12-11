package dev.gattiboni.mobiledj.faixa

import dev.gattiboni.mobiledj.biblioteca.Formato
import dev.gattiboni.mobiledj.biblioteca.Grid
import kotlin.math.roundToLong

/*
 * Contas puras da carga (testadas na JVM, sem tablet).
 */

/** Taxa única do app (D05, D21). */
internal const val TAXA_APP = 44100

/** Grid do Serato para o grid do deck, com a correção do formato (D30). */
object CorrecaoGrid {

    /**
     * Primeira batida = posição do primeiro marcador; BPM = o do último marcador (o único que o traz).
     * mp3: subtrai [correcaoMp3Ms] (o áudio do Android vem antes do grid do Serato; ver [AjustesFaixa]).
     * m4a e outros: sem correção. Os segundos viram quadros a 44.100 Hz, a taxa do áudio depois da
     * conversão (a conversão preserva o tempo em segundos, então a mesma conta vale para arquivo de 48 kHz).
     *
     * Nulo se não há grid, se o BPM falta ou não é positivo, ou se a posição não é um número.
     * A primeira batida pode sair negativa (grid muito no começo de um mp3): é posição válida de batida
     * antes do primeiro quadro, e quem desenha ou sincroniza conta as batidas a partir dela.
     */
    fun corrigir(grid: Grid, formato: Formato, correcaoMp3Ms: Double = AjustesFaixa.CORRECAO_GRID_MP3_MS): GridCorrigido? {
        if (grid.vazio) return null
        val bpm = grid.marcadores.last().bpm ?: return null
        if (!bpm.isFinite() || bpm <= 0.0) return null
        val primeiraS = grid.marcadores.first().posicaoS
        if (!primeiraS.isFinite()) return null
        val correcaoS = if (formato == Formato.MP3) correcaoMp3Ms / 1000.0 else 0.0
        return GridCorrigido(primeiraBatidaQuadros = (primeiraS - correcaoS) * TAXA_APP, bpm = bpm)
    }
}

/** Contas da conversão de taxa. */
internal object Conversao {
    /** Quadros a 44.100 Hz que correspondem a [quadrosEntrada] quadros a [taxaEntrada] Hz (mesma duração). */
    fun quadrosSaida(quadrosEntrada: Long, taxaEntrada: Int): Long {
        require(taxaEntrada > 0) { "taxa invalida: $taxaEntrada" }
        if (taxaEntrada == TAXA_APP) return quadrosEntrada
        return (quadrosEntrada.toDouble() * TAXA_APP / taxaEntrada).roundToLong()
    }
}

/**
 * Divisão do progresso de 0 a 1 entre os passos da §4.2, pelo peso de cada um no tempo de carga
 * (D32: decodificar é o grosso; a onda leva cerca de 2 s). Ler o grid é instantâneo e fecha em 1.
 */
internal enum class Etapa(val inicio: Float, val fim: Float) {
    DECODIFICAR(0.00f, 0.60f),
    CONVERTER(0.60f, 0.80f), // inclui a cópia para a memória nativa quando não há conversão
    ONDA(0.80f, 0.98f),
    GRID(0.98f, 1.00f);

    /** Progresso total quando esta etapa está em [fracao] (0 a 1, limitada). */
    fun total(fracao: Float): Float = inicio + (fim - inicio) * fracao.coerceIn(0f, 1f)
}

/** Repassa o progresso só quando ele anda pelo menos [passo], e nunca para trás. Sempre repassa o 1. */
internal class Avisador(private val passo: Float = 0.01f, private val repassar: (Float) -> Unit) {
    private var ultimo = -1f

    fun avisar(p: Float) {
        val v = p.coerceIn(0f, 1f)
        if (v < ultimo) return
        if (v - ultimo >= passo || (v == 1f && ultimo < 1f)) {
            ultimo = v
            repassar(v)
        }
    }
}
