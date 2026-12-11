package dev.gattiboni.bancada.t3

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Dados de desenho de uma faixa: para cada coluna de tempo, a amplitude de cada banda.
 *
 * Amplitudes em fração do fundo de escala (0 = silêncio, 1 = pico de 16 bits), sem normalização:
 * quem desenha decide a escala (ver [picoGrave] etc.).
 */
class Onda(
    /** Colunas por segundo, fixo ([AnaliseOnda.COLUNAS_POR_SEGUNDO]). */
    val colunasPorSegundo: Int,
    val grave: FloatArray,
    val medio: FloatArray,
    val agudo: FloatArray,
    val duracaoS: Double,
    /** Tempo gasto na análise, em ms (medido aqui, sem a decodificação). */
    val tempoMs: Double,
) {
    val colunas: Int get() = grave.size
    val picoGrave: Float = grave.maxOrNull() ?: 0f
    val picoMedio: Float = medio.maxOrNull() ?: 0f
    val picoAgudo: Float = agudo.maxOrNull() ?: 0f
}

/**
 * Análise da faixa para a onda. Kotlin puro, sem classe do Android (testável em JVM).
 *
 * Escolhas, documentadas:
 *  - **Cortes:** 200 Hz e 2.000 Hz, crossover Linkwitz-Riley de 4ª ordem (duas Butterworth de 2ª
 *    ordem em série). Grave = passa-baixa 200; médio = passa-alta 200 seguida de passa-baixa 2.000;
 *    agudo = passa-alta 2.000. 24 dB por oitava: um seno a uma oitava e meia do corte cai abaixo de 1%.
 *  - **Resolução:** 735 colunas por segundo (60 amostras a 44.100 Hz). A tela de 2.960 pontos mostra
 *    16 batidas; a 128 BPM isso pede 395 colunas/s, e 735 cobre até 238 BPM sem repetir coluna.
 *  - **Amplitude da coluna:** pico do sinal filtrado (valor absoluto) dentro da coluna, depois o máximo
 *    numa janela centrada, por banda: grave ±9 colunas (cerca de 26 ms, cobre meio período de 40 Hz e tira
 *    a ondulação do seno), médio ±2 colunas (cerca de 7 ms, meio período de 200 Hz), agudo só a coluna.
 *    Janela centrada não desloca o ataque do bumbo no tempo; ela o alarga em até 12 ms para cada lado.
 *  - Estéreo vira mono pela média dos canais antes dos filtros.
 */
object AnaliseOnda {

    const val COLUNAS_POR_SEGUNDO = 735
    const val CORTE_GRAVE_HZ = 200.0
    const val CORTE_AGUDO_HZ = 2000.0
    const val JANELA_GRAVE = 9
    const val JANELA_MEDIO = 2
    const val JANELA_AGUDO = 0

    /**
     * @param pcm 16 bits intercalado.
     * @param progresso de 0 a 1, chamado na linha que analisa (poucas vezes, não a cada amostra).
     */
    fun analisar(pcm: ShortArray, canais: Int, taxa: Int, progresso: ((Float) -> Unit)? = null): Onda {
        require(canais >= 1) { "canais invalido: $canais" }
        require(taxa > 0) { "taxa invalida: $taxa" }
        val inicio = System.nanoTime()
        val quadros = pcm.size / canais
        val cps = COLUNAS_POR_SEGUNDO
        val colunas = ((quadros.toLong() * cps + taxa - 1) / taxa).toInt()

        val pg = FloatArray(colunas)
        val pm = FloatArray(colunas)
        val pa = FloatArray(colunas)

        val lp1 = Biquad.passaBaixa(CORTE_GRAVE_HZ, taxa); val lp2 = Biquad.passaBaixa(CORTE_GRAVE_HZ, taxa)
        val mh1 = Biquad.passaAlta(CORTE_GRAVE_HZ, taxa); val mh2 = Biquad.passaAlta(CORTE_GRAVE_HZ, taxa)
        val ml1 = Biquad.passaBaixa(CORTE_AGUDO_HZ, taxa); val ml2 = Biquad.passaBaixa(CORTE_AGUDO_HZ, taxa)
        val hh1 = Biquad.passaAlta(CORTE_AGUDO_HZ, taxa); val hh2 = Biquad.passaAlta(CORTE_AGUDO_HZ, taxa)

        val escala = 1.0 / (32768.0 * canais)
        val passoProgresso = max(1, colunas / 100)
        var q = 0
        for (c in 0 until colunas) {
            val fim = min(quadros.toLong(), (c + 1).toLong() * taxa / cps).toInt()
            var mg = 0.0; var mm = 0.0; var ma = 0.0
            while (q < fim) {
                var soma = 0
                val base = q * canais
                for (k in 0 until canais) soma += pcm[base + k]
                val x = soma * escala
                val g = lp2.processar(lp1.processar(x))
                val m = ml2.processar(ml1.processar(mh2.processar(mh1.processar(x))))
                val a = hh2.processar(hh1.processar(x))
                val ag = abs(g); if (ag > mg) mg = ag
                val am = abs(m); if (am > mm) mm = am
                val aa = abs(a); if (aa > ma) ma = aa
                q++
            }
            pg[c] = mg.toFloat(); pm[c] = mm.toFloat(); pa[c] = ma.toFloat()
            if (progresso != null && c % passoProgresso == 0) progresso(c.toFloat() / colunas)
        }
        progresso?.invoke(1f)

        val grave = maximoJanela(pg, JANELA_GRAVE)
        val medio = maximoJanela(pm, JANELA_MEDIO)
        val agudo = maximoJanela(pa, JANELA_AGUDO)
        val tempoMs = (System.nanoTime() - inicio) / 1e6
        return Onda(cps, grave, medio, agudo, quadros.toDouble() / taxa, tempoMs)
    }

    /** Máximo numa janela centrada de ±[raio] posições (raio 0 devolve uma cópia). */
    internal fun maximoJanela(v: FloatArray, raio: Int): FloatArray {
        if (raio <= 0) return v.copyOf()
        val n = v.size
        val r = FloatArray(n)
        for (i in 0 until n) {
            var m = 0f
            val a = max(0, i - raio)
            val b = min(n - 1, i + raio)
            for (j in a..b) if (v[j] > m) m = v[j]
            r[i] = m
        }
        return r
    }
}

/** Biquad em forma direta II transposta, coeficientes do cookbook do RBJ, Butterworth (Q = 1/√2). */
internal class Biquad private constructor(
    private val b0: Double, private val b1: Double, private val b2: Double,
    private val a1: Double, private val a2: Double,
) {
    private var z1 = 0.0
    private var z2 = 0.0

    fun processar(x: Double): Double {
        val y = b0 * x + z1
        z1 = b1 * x - a1 * y + z2
        z2 = b2 * x - a2 * y
        return y
    }

    companion object {
        private val Q = 1.0 / sqrt(2.0)

        fun passaBaixa(fc: Double, taxa: Int): Biquad {
            val w = 2 * PI * fc / taxa
            val al = sin(w) / (2 * Q)
            val cw = cos(w)
            val a0 = 1 + al
            return Biquad((1 - cw) / 2 / a0, (1 - cw) / a0, (1 - cw) / 2 / a0, -2 * cw / a0, (1 - al) / a0)
        }

        fun passaAlta(fc: Double, taxa: Int): Biquad {
            val w = 2 * PI * fc / taxa
            val al = sin(w) / (2 * Q)
            val cw = cos(w)
            val a0 = 1 + al
            return Biquad((1 + cw) / 2 / a0, -(1 + cw) / a0, (1 + cw) / 2 / a0, -2 * cw / a0, (1 - al) / a0)
        }
    }
}
