package dev.gattiboni.mobiledj.faixa

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Análise da onda, portada da bancada (T3, rodou a 118 quadros por segundo no tablet). Kotlin puro.
 * Mudança em relação à bancada: a análise é alimentada em blocos ([AnalisadorOnda]), porque o áudio mora
 * em memória nativa (D32) e não cabe copiá-lo inteiro para um ShortArray. O resultado é o mesmo da
 * análise de uma vez só (teste `blocosDaoOMesmoQueDeUmaVez`). Ganhou a visão geral.
 */

/** Onda pronta: três bandas na resolução fixa e a visão geral. Amplitudes de 0 a 1 do fundo de escala. */
class OndaAnalisada(
    val colunasPorSegundo: Int,
    val grave: FloatArray,
    val medio: FloatArray,
    val agudo: FloatArray,
    val visaoGeral: FloatArray,
)

/**
 * Escolhas, documentadas (as da bancada):
 *  - **Cortes:** 200 Hz e 2.000 Hz, crossover Linkwitz-Riley de 4ª ordem (duas Butterworth de 2ª ordem em
 *    série). Grave = passa-baixa 200; médio = passa-alta 200 e passa-baixa 2.000; agudo = passa-alta 2.000.
 *  - **Resolução:** 735 colunas por segundo (60 quadros a 44.100 Hz).
 *  - **Amplitude da coluna:** pico do sinal filtrado na coluna, depois o máximo numa janela centrada, por banda:
 *    grave ±9 colunas, médio ±2, agudo só a coluna. Janela centrada não desloca o ataque no tempo.
 *  - Estéreo vira mono pela média dos canais antes dos filtros.
 *  - **Visão geral:** pico do sinal mono (sem filtro) em cada coluna detalhada, reduzido pelo máximo para
 *    [AjustesFaixa.COLUNAS_VISAO_GERAL] colunas.
 */
object AnaliseOnda {
    const val COLUNAS_POR_SEGUNDO = 735
    const val CORTE_GRAVE_HZ = 200.0
    const val CORTE_AGUDO_HZ = 2000.0
    const val JANELA_GRAVE = 9
    const val JANELA_MEDIO = 2
    const val JANELA_AGUDO = 0

    /** Análise de uma vez só, de um PCM em memória (testes e faixas curtas). */
    fun analisar(pcm: ShortArray, canais: Int, taxa: Int, colunasVisaoGeral: Int = AjustesFaixa.COLUNAS_VISAO_GERAL): OndaAnalisada {
        val a = AnalisadorOnda((pcm.size / canais).toLong(), canais, taxa, colunasVisaoGeral)
        a.alimentar(pcm, pcm.size / canais)
        return a.terminar()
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

    /** Reduz [pico] a [colunas] colunas pelo máximo de cada trecho. Faixa mais curta que [colunas]: repete. */
    internal fun reduzir(pico: FloatArray, colunas: Int): FloatArray {
        require(colunas > 0) { "colunas invalido: $colunas" }
        val r = FloatArray(colunas)
        val n = pico.size
        if (n == 0) return r
        for (j in 0 until colunas) {
            val a = (j.toLong() * n / colunas).toInt()
            val b = max(a + 1, ((j + 1).toLong() * n / colunas).toInt()).coerceAtMost(n)
            var m = 0f
            for (i in a until b) if (pico[i] > m) m = pico[i]
            r[j] = m
        }
        return r
    }
}

/**
 * Análise alimentada em blocos, na ordem, até [quadrosTotais] quadros. Uma instância por faixa, numa linha só.
 */
class AnalisadorOnda(
    private val quadrosTotais: Long,
    private val canais: Int,
    private val taxa: Int,
    private val colunasVisaoGeral: Int = AjustesFaixa.COLUNAS_VISAO_GERAL,
) {
    private val cps = AnaliseOnda.COLUNAS_POR_SEGUNDO
    val colunas: Int

    private val pg: FloatArray
    private val pm: FloatArray
    private val pa: FloatArray
    private val pv: FloatArray

    private val lp1: Biquad; private val lp2: Biquad
    private val mh1: Biquad; private val mh2: Biquad
    private val ml1: Biquad; private val ml2: Biquad
    private val hh1: Biquad; private val hh2: Biquad
    private val escala: Double

    private var q = 0L          // quadros já analisados
    private var c = 0           // coluna em curso
    private var fimColuna = 0L  // primeiro quadro da coluna seguinte
    private var mg = 0.0; private var mm = 0.0; private var ma = 0.0; private var mv = 0.0

    init {
        require(canais >= 1) { "canais invalido: $canais" }
        require(taxa > 0) { "taxa invalida: $taxa" }
        require(quadrosTotais >= 0) { "quadros invalido: $quadrosTotais" }
        val col = (quadrosTotais * cps + taxa - 1) / taxa
        require(col <= Int.MAX_VALUE) { "faixa longa demais" }
        colunas = col.toInt()
        pg = FloatArray(colunas); pm = FloatArray(colunas); pa = FloatArray(colunas); pv = FloatArray(colunas)
        lp1 = Biquad.passaBaixa(AnaliseOnda.CORTE_GRAVE_HZ, taxa); lp2 = Biquad.passaBaixa(AnaliseOnda.CORTE_GRAVE_HZ, taxa)
        mh1 = Biquad.passaAlta(AnaliseOnda.CORTE_GRAVE_HZ, taxa); mh2 = Biquad.passaAlta(AnaliseOnda.CORTE_GRAVE_HZ, taxa)
        ml1 = Biquad.passaBaixa(AnaliseOnda.CORTE_AGUDO_HZ, taxa); ml2 = Biquad.passaBaixa(AnaliseOnda.CORTE_AGUDO_HZ, taxa)
        hh1 = Biquad.passaAlta(AnaliseOnda.CORTE_AGUDO_HZ, taxa); hh2 = Biquad.passaAlta(AnaliseOnda.CORTE_AGUDO_HZ, taxa)
        escala = 1.0 / (32768.0 * canais)
        fimColuna = fimDa(0)
    }

    /** Fração já analisada, de 0 a 1. */
    val fracao: Float get() = if (quadrosTotais == 0L) 1f else (q.toDouble() / quadrosTotais).toFloat()

    private fun fimDa(coluna: Int): Long = min(quadrosTotais, (coluna + 1).toLong() * taxa / cps)

    /** Analisa os primeiros [quadros] quadros de [pcm] (16 bits, intercalado). Quadros além do total são ignorados. */
    fun alimentar(pcm: ShortArray, quadros: Int) {
        val n = min(quadros.toLong(), quadrosTotais - q).toInt()
        for (i in 0 until n) {
            var soma = 0
            val base = i * canais
            for (k in 0 until canais) soma += pcm[base + k]
            val x = soma * escala
            val g = lp2.processar(lp1.processar(x))
            val m = ml2.processar(ml1.processar(mh2.processar(mh1.processar(x))))
            val a = hh2.processar(hh1.processar(x))
            val ag = abs(g); if (ag > mg) mg = ag
            val am = abs(m); if (am > mm) mm = am
            val aa = abs(a); if (aa > ma) ma = aa
            val av = abs(x); if (av > mv) mv = av
            q++
            if (q >= fimColuna) fecharColuna()
        }
    }

    private fun fecharColuna() {
        if (c < colunas) {
            pg[c] = mg.toFloat(); pm[c] = mm.toFloat(); pa[c] = ma.toFloat(); pv[c] = mv.toFloat()
        }
        mg = 0.0; mm = 0.0; ma = 0.0; mv = 0.0
        c++
        fimColuna = fimDa(c)
    }

    /** Fecha a análise. Chamar uma vez, depois de alimentar todos os quadros. */
    fun terminar(): OndaAnalisada {
        if (c < colunas && q > 0 && q < fimColuna) fecharColuna() // faixa entregue incompleta: fecha a coluna em curso
        return OndaAnalisada(
            colunasPorSegundo = cps,
            grave = AnaliseOnda.maximoJanela(pg, AnaliseOnda.JANELA_GRAVE),
            medio = AnaliseOnda.maximoJanela(pm, AnaliseOnda.JANELA_MEDIO),
            agudo = AnaliseOnda.maximoJanela(pa, AnaliseOnda.JANELA_AGUDO),
            visaoGeral = AnaliseOnda.reduzir(pv, colunasVisaoGeral),
        )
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
