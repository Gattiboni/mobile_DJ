package dev.gattiboni.bancada.t3

import kotlin.math.abs

/**
 * Interpola pelo relógio a posição de reprodução que a saída informa em saltos.
 *
 * A posição lida é `SaidaUsb.pcmPosicao()`: o cursor no PCM, que anda um pedaço (882 quadros, 20 ms)
 * de cada vez, quando o AAudio pede áudio. Aqui a posição corre lisa a [taxa] quadros por segundo do
 * relógio monotônico (System.nanoTime), e é puxada devagar para a posição lida (malha de 1ª ordem,
 * ganho [ganho] por atualização). Salto grande (início, parada, reposicionamento, fim da faixa)
 * reancora na hora. Enquanto toca, a posição nunca volta para trás.
 *
 * Por que o cursor entregue e não o carimbo do AAudio: a compensação do controle deslizante
 * (0 a 300 ms, partida 150) é o atraso inteiro entre entregar o áudio e ouvi-lo, o mesmo que o AAudio
 * informa em `latenciaMs()` (D24). Com o carimbo, a maior parte desse atraso já estaria descontada e o
 * controle mediria só um resto, desencontrado da partida de 150 ms.
 * Kotlin puro, sem alocação.
 */
class RelogioPosicao(
    private val taxa: Int,
    private val limiteSaltoQuadros: Double = 4410.0,  // 100 ms
    private val ganho: Double = 0.03,
) {
    private var ancoraQuadro = 0.0
    private var ancoraNs = 0L
    private var iniciado = false
    private var ultimo = 0.0

    fun reiniciar() { iniciado = false }

    /** Devolve a posição estimada, em quadros. */
    fun atualizar(quadroLido: Long, tocando: Boolean, agoraNs: Long): Double {
        val lido = quadroLido.toDouble()
        if (!iniciado || !tocando) {
            ancorar(lido, agoraNs)
            iniciado = true
            return lido
        }
        val previsto = ancoraQuadro + (agoraNs - ancoraNs) * taxa / 1e9
        val erro = lido - previsto
        if (abs(erro) > limiteSaltoQuadros) {
            ancorar(lido, agoraNs)
            return lido
        }
        // Reancora no instante atual já com a correção: o relógio corre a partir daqui.
        ancoraQuadro = previsto + erro * ganho
        ancoraNs = agoraNs
        if (ancoraQuadro < ultimo) ancoraQuadro = ultimo
        ultimo = ancoraQuadro
        return ancoraQuadro
    }

    private fun ancorar(q: Double, ns: Long) {
        ancoraQuadro = q
        ancoraNs = ns
        ultimo = q
    }
}
