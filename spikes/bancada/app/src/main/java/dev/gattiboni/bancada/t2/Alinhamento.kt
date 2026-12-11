package dev.gattiboni.bancada.t2

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Medida do alinhamento entre as batidas do grid e os ataques de bumbo do áudio decodificado.
 * Kotlin puro. O teste mede, não corrige (instrução, restrição 4).
 *
 * Método (instrução 2.2, ação 3):
 *  1. mono, filtro passa-baixa em 150 Hz (Butterworth de 2ª ordem em cascata dupla, aplicado ida e volta:
 *     fase zero, para o filtro não atrasar o ataque);
 *  2. energia (quadrado) suavizada por passa-baixa de 40 Hz, também ida e volta, amostrada a cada 0,5 ms;
 *  3. força de subida = derivada central dessa energia;
 *  4. para cada batida do grid nos primeiros [ATE_S] segundos, o ponto de subida mais forte na janela de
 *     ±[JANELA_MS] em volta da posição prevista (com refinamento parabólico entre amostras);
 *  5. diferença da faixa = mediana das batidas.
 * Sinal: diferença = ataque no áudio − batida do grid. Positivo: o áudio vem depois do grid.
 */
object Alinhamento {

    const val ATE_S = 120.0
    const val JANELA_MS = 60.0
    const val CORTE_GRAVE_HZ = 150.0
    const val CORTE_ENERGIA_HZ = 40.0
    const val PASSO_S = 0.0005

    /** Fração do percentil 90 da força abaixo da qual a batida não conta na mediana "com bumbo forte" (extra). */
    const val FRACAO_FORTE = 0.25

    /** Posições das batidas do grid, em segundos, do primeiro marcador até [ateS]. */
    fun batidas(grid: Grid, ateS: Double = ATE_S): DoubleArray {
        val out = ArrayList<Double>()
        val ms = grid.marcadores
        for (i in ms.indices) {
            val m = ms[i]
            val pos = m.posicaoS.toDouble()
            if (i < ms.size - 1) {
                val n = m.batidasAteProximo ?: continue
                if (n <= 0) continue
                val passo = (ms[i + 1].posicaoS - m.posicaoS).toDouble() / n
                for (j in 0 until n) {
                    val t = pos + j * passo
                    if (t > ateS) break
                    out += t
                }
            } else {
                val bpm = m.bpm?.toDouble()
                if (bpm == null || bpm <= 0.0 || bpm.isNaN()) { if (pos <= ateS) out += pos; continue }
                val passo = 60.0 / bpm
                var j = 0
                while (true) {
                    val t = pos + j * passo
                    if (t > ateS) break
                    out += t
                    j++
                }
            }
        }
        return out.filter { it >= 0.0 }.toDoubleArray()
    }

    /** Força de subida da energia grave, amostrada a cada [PASSO_S]. */
    fun forcaDeSubida(pcm: ShortArray, canais: Int, taxa: Int, ateS: Double = ATE_S + 1.0): FloatArray {
        val quadros = if (canais <= 0) 0 else pcm.size / canais
        val n = minOf(quadros.toLong(), (ateS * taxa).toLong()).toInt()
        if (n <= 0) return FloatArray(0)
        val x = FloatArray(n)
        for (i in 0 until n) {
            var s = 0
            for (c in 0 until canais) s += pcm[i * canais + c]
            x[i] = s.toFloat() / (canais * 32768f)
        }
        val grave = Biquad.passaBaixa(CORTE_GRAVE_HZ, taxa.toDouble())
        idaEVolta(x, grave)
        idaEVolta(x, grave)
        for (i in 0 until n) x[i] = x[i] * x[i]
        idaEVolta(x, Biquad.passaBaixa(CORTE_ENERGIA_HZ, taxa.toDouble()))
        val passo = PASSO_S * taxa
        val k = (n / passo).toInt()
        val env = FloatArray(k) { x[minOf(n - 1, (it * passo).toInt())] }
        val forca = FloatArray(k)
        for (i in 1 until k - 1) forca[i] = env[i + 1] - env[i - 1]
        return forca
    }

    data class MedidaFaixa(
        /** Mediana das diferenças das batidas, em ms; nulo se nenhuma batida pôde ser medida. */
        val diferencaMs: Double?,
        val batidasNoGrid: Int,
        val batidasMedidas: Int,
        /** Intervalo interquartil das diferenças das batidas, em ms (quão constante é dentro da faixa). */
        val iqrMs: Double?,
        /** Batidas cujo ataque mais forte caiu na borda da janela (bumbo talvez fora da janela). */
        val naBorda: Int,
        /** Extra: mediana só com as batidas de bumbo forte (força >= FRACAO_FORTE do percentil 90). */
        val diferencaFortesMs: Double?,
        val fortes: Int,
    )

    fun medir(pcm: ShortArray, canais: Int, taxa: Int, grid: Grid, ateS: Double = ATE_S, janelaMs: Double = JANELA_MS): MedidaFaixa {
        val bs = batidas(grid, ateS)
        val forca = forcaDeSubida(pcm, canais, taxa, ateS + 1.0)
        val w = (janelaMs / 1000.0 / PASSO_S).toInt()
        val difs = ArrayList<Double>()
        val forcas = ArrayList<Double>()
        var borda = 0
        for (t in bs) {
            val kc = Math.round(t / PASSO_S).toInt()
            val a = kc - w
            val b = kc + w
            if (a < 1 || b > forca.size - 2) continue
            var km = a
            for (k in a..b) if (forca[k] > forca[km]) km = k
            if (forca[km] <= 0f) continue // sem subida nenhuma na janela
            var delta = 0.0
            val y0 = forca[km - 1].toDouble(); val y1 = forca[km].toDouble(); val y2 = forca[km + 1].toDouble()
            val den = y0 - 2 * y1 + y2
            if (den < 0.0) delta = (0.5 * (y0 - y2) / den).coerceIn(-0.5, 0.5)
            if (km == a || km == b) borda++
            difs += ((km + delta) * PASSO_S - t) * 1000.0
            forcas += y1
        }
        val limiar = if (forcas.isEmpty()) 0.0 else FRACAO_FORTE * percentil(forcas, 0.9)
        val fortes = difs.indices.filter { forcas[it] >= limiar }.map { difs[it] }
        return MedidaFaixa(
            diferencaMs = if (difs.isEmpty()) null else mediana(difs),
            batidasNoGrid = bs.size,
            batidasMedidas = difs.size,
            iqrMs = if (difs.isEmpty()) null else percentil(difs, 0.75) - percentil(difs, 0.25),
            naBorda = borda,
            diferencaFortesMs = if (fortes.isEmpty()) null else mediana(fortes),
            fortes = fortes.size,
        )
    }

    // ---------------------------------------------------------------- estatística

    fun mediana(v: List<Double>): Double = percentil(v, 0.5)

    /** Percentil com interpolação linear (0 a 1). */
    fun percentil(v: List<Double>, q: Double): Double {
        require(v.isNotEmpty())
        val s = v.sorted()
        val pos = q * (s.size - 1)
        val i = pos.toInt()
        val f = pos - i
        return if (i + 1 < s.size) s[i] + f * (s[i + 1] - s[i]) else s[i]
    }

    fun desvioPadrao(v: List<Double>): Double {
        if (v.size < 2) return 0.0
        val m = v.average()
        return sqrt(v.sumOf { (it - m) * (it - m) } / (v.size - 1))
    }

    // ---------------------------------------------------------------- lote

    /**
     * Escolhe [n] itens espalhados pela lista, de forma determinística: o i-ésimo parte da posição
     * i·tamanho/n e avança (dando a volta) até achar um item ainda não escolhido que [serve].
     */
    fun <T> escolherLote(lista: List<T>, n: Int, serve: (T) -> Boolean): List<Int> {
        if (lista.isEmpty() || n <= 0) return emptyList()
        val cache = HashMap<Int, Boolean>()
        val escolhidos = LinkedHashSet<Int>()
        for (i in 0 until n) {
            val inicio = (i.toLong() * lista.size / n).toInt()
            for (off in lista.indices) {
                val idx = (inicio + off) % lista.size
                if (idx in escolhidos) continue
                if (cache.getOrPut(idx) { serve(lista[idx]) }) { escolhidos += idx; break }
            }
        }
        return escolhidos.toList()
    }

    // ---------------------------------------------------------------- filtros

    private fun idaEVolta(x: FloatArray, f: Biquad) {
        f.zerar(); for (i in x.indices) x[i] = f.passo(x[i].toDouble()).toFloat()
        f.zerar(); for (i in x.indices.reversed()) x[i] = f.passo(x[i].toDouble()).toFloat()
    }

    /** Biquad (forma direta II transposta), coeficientes de passa-baixa Butterworth (Q = 1/√2). */
    class Biquad(private val b0: Double, private val b1: Double, private val b2: Double, private val a1: Double, private val a2: Double) {
        private var z1 = 0.0
        private var z2 = 0.0
        fun zerar() { z1 = 0.0; z2 = 0.0 }
        fun passo(x: Double): Double {
            val y = b0 * x + z1
            z1 = b1 * x - a1 * y + z2
            z2 = b2 * x - a2 * y
            return y
        }

        companion object {
            fun passaBaixa(fc: Double, fs: Double): Biquad {
                val w0 = 2 * PI * fc / fs
                val alfa = sin(w0) / (2 * (1 / sqrt(2.0)))
                val c = cos(w0)
                val a0 = 1 + alfa
                return Biquad(
                    b0 = (1 - c) / 2 / a0, b1 = (1 - c) / a0, b2 = (1 - c) / 2 / a0,
                    a1 = -2 * c / a0, a2 = (1 - alfa) / a0,
                )
            }
        }
    }
}
