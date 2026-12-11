package dev.gattiboni.mobiledj.tela

import dev.gattiboni.mobiledj.controle.QUADROS_POR_SEGUNDO
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToLong

/**
 * Contas do relógio do deck (TL-05) e textos com números, escritos num CharArray reaproveitado para
 * não alocar a cada quadro. Kotlin puro.
 *
 * Números com ponto, como no mock aprovado (D17) e no Serato: "128.0", "+1.2%", "01:03.4".
 */
object Formatos {

    /** Fração da faixa já tocada, de 0 a 1, para o anel. Sem faixa: 0. */
    fun fracaoAnel(posicao: Double, totalQuadros: Double): Float {
        if (!(totalQuadros > 0.0)) return 0f
        return (posicao / totalQuadros).coerceIn(0.0, 1.0).toFloat()
    }

    /** Segundos decorridos na faixa (tempo da faixa, não do relógio de parede). */
    fun decorridoS(posicao: Double): Double = (posicao / QUADROS_POR_SEGUNDO).coerceAtLeast(0.0)

    /** Segundos que faltam na faixa. */
    fun restanteS(posicao: Double, totalQuadros: Double): Double =
        ((totalQuadros - posicao) / QUADROS_POR_SEGUNDO).coerceAtLeast(0.0)

    /**
     * "mm:ss.d" (décimo truncado), como o `fmt` do mock; minutos com dois dígitos ou mais.
     * Escreve a partir de [inicio]; devolve o índice depois do último caractere.
     */
    fun tempo(segundos: Double, destino: CharArray, inicio: Int = 0): Int {
        val decimos = floor(segundos.coerceAtLeast(0.0) * 10.0 + 1e-6).toLong()
        val min = decimos / 600
        val seg = (decimos / 10) % 60
        val dec = decimos % 10
        var i = inteiro(min, destino, inicio, 2)
        destino[i++] = ':'
        i = inteiro(seg, destino, i, 2)
        destino[i++] = '.'
        destino[i++] = ('0'.code + dec.toInt()).toChar()
        return i
    }

    /** "mm:ss", arredondado ao segundo, para durações (cabeçalho do deck e tabela). */
    fun duracao(segundos: Double, destino: CharArray, inicio: Int = 0): Int {
        val s = segundos.coerceAtLeast(0.0).roundToLong()
        var i = inteiro(s / 60, destino, inicio, 2)
        destino[i++] = ':'
        return inteiro(s % 60, destino, i, 2)
    }

    /** Duração "mm:ss" como String, para o que é guardado (não é chamado a cada quadro). */
    fun duracao(segundos: Double): String {
        val b = CharArray(24)
        return String(b, 0, duracao(segundos, b))
    }

    /** Número com [casas] decimais (arredondado). Com [sinal], põe "+" nos positivos e no zero. */
    fun decimal(valor: Double, casas: Int, destino: CharArray, inicio: Int = 0, sinal: Boolean = false): Int {
        var escala = 1L
        repeat(casas) { escala *= 10 }
        val r = (abs(valor) * escala).roundToLong()
        var i = inicio
        if (valor < 0 && r != 0L) destino[i++] = '-' else if (sinal) destino[i++] = '+'
        i = inteiro(r / escala, destino, i, 1)
        if (casas > 0) {
            destino[i++] = '.'
            i = inteiro(r % escala, destino, i, casas)
        }
        return i
    }

    /** Pitch do relógio: "+1.2% · ±8", como no mock. [pitch] já em porcentagem. */
    fun pitch(pitch: Double, destino: CharArray, inicio: Int = 0): Int {
        var i = decimal(pitch, 1, destino, inicio, sinal = true)
        for (c in SUFIXO_PITCH) destino[i++] = c
        return i
    }

    /** BPM com uma casa; sem BPM, "···" como no mock. */
    fun bpm(bpm: Double?, destino: CharArray, inicio: Int = 0): Int {
        if (bpm == null || !(bpm > 0.0)) {
            var i = inicio
            for (c in SEM_BPM) destino[i++] = c
            return i
        }
        return decimal(bpm, 1, destino, inicio)
    }

    /** Inteiro não negativo com pelo menos [minimo] dígitos (zeros à esquerda). */
    fun inteiro(valor: Long, destino: CharArray, inicio: Int, minimo: Int = 1): Int {
        var v = if (valor < 0) 0 else valor
        var n = 0
        var t = v
        do { n++; t /= 10 } while (t > 0)
        if (n < minimo) n = minimo
        var i = inicio + n - 1
        repeat(n) {
            destino[i--] = ('0'.code + (v % 10).toInt()).toChar()
            v /= 10
        }
        return inicio + n
    }

    private const val SUFIXO_PITCH = "% · ±8"
    private const val SEM_BPM = "···"
}
