package dev.gattiboni.mobiledj.motor

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow

/*
 * Conversão dos níveis do mixer (0 a 1, como chegam da SB3) em ganho linear e frequência, e do
 * pico medido em nível da escada de luz. Kotlin puro: testado na JVM. Valores em Afinar.kt.
 *
 * Toda entrada é saturada antes (Validacao.nivel): NaN vira o valor neutro do controle
 * (meio nos knobs, fechado no fader de canal).
 */
internal object Conversoes {
    /** Tipos do filtro, como o nativo espera (mixer.h). */
    const val FILTRO_DESLIGADO = 0
    const val FILTRO_PASSA_BAIXA = 1
    const val FILTRO_PASSA_ALTA = 2

    fun dbParaGanho(db: Double): Double = 10.0.pow(db / 20.0)

    /** dB de um ganho linear; -infinito para 0. */
    fun ganhoParaDb(ganho: Double): Double = 20.0 * log10(ganho)

    /** Knob com meio neutro: acima do meio, dB linear até [maxDb]; abaixo, (2n)^expoente até 0. */
    private fun knob(n: Float, maxDb: Double, expoente: Double): Float {
        val v = Validacao.nivel(n, 0.5f).toDouble()
        val g = if (v >= 0.5) dbParaGanho(maxDb * (v - 0.5) / 0.5) else (2.0 * v).pow(expoente)
        return g.toFloat()
    }

    /** TRIM: meio sem ganho, máximo +12 dB, mínimo silêncio. */
    fun trimGanho(n: Float): Float = knob(n, Afinar.TRIM_MAX_DB, Afinar.TRIM_EXPOENTE_ABAIXO)

    /** HI, MID, LOW: meio sem alteração, máximo +6 dB, mínimo corte total da banda. */
    fun eqGanho(n: Float): Float = knob(n, Afinar.EQ_MAX_DB, Afinar.EQ_EXPOENTE_ABAIXO)

    /** Fader de canal: de silêncio a volume cheio. NaN fecha. */
    fun faderGanho(n: Float): Float =
        Validacao.nivel(n, 0f).toDouble().pow(Afinar.FADER_EXPOENTE).toFloat()

    /** Ganho de um canal do crossfader, medido da ponta dele (0 = todo do lado dele). */
    private fun ladoCrossfader(distancia: Double): Float {
        val plato = Afinar.CROSSFADER_PLATO
        if (distancia <= plato) return 1f
        val t = (distancia - plato) / (1.0 - plato)
        return cos(t * PI / 2.0).toFloat().coerceIn(0f, 1f)
    }

    /** Crossfader: ganho do canal 1 (cheio com o crossfader à esquerda). NaN vale o meio. */
    fun crossfaderGanho1(n: Float): Float = ladoCrossfader(Validacao.nivel(n, 0.5f).toDouble())

    /** Crossfader: ganho do canal 2 (cheio com o crossfader à direita). */
    fun crossfaderGanho2(n: Float): Float = ladoCrossfader(1.0 - Validacao.nivel(n, 0.5f).toDouble())

    /** FILTER: desligado na zona do meio; passa-baixa à esquerda; passa-alta à direita. */
    fun filtroTipo(n: Float): Int {
        val v = Validacao.nivel(n, 0.5f).toDouble()
        return when {
            v < 0.5 - Afinar.FILTRO_ZONA_MORTA -> FILTRO_PASSA_BAIXA
            v > 0.5 + Afinar.FILTRO_ZONA_MORTA -> FILTRO_PASSA_ALTA
            else -> FILTRO_DESLIGADO
        }
    }

    /** Interpola em escala logarítmica (oitavas iguais para passos iguais do knob). */
    private fun logInterp(de: Double, ate: Double, t: Double): Double =
        exp(ln(de) + (ln(ate) - ln(de)) * t.coerceIn(0.0, 1.0))

    /**
     * Frequência de corte do FILTER, em Hz. Desligado, devolve 0 (o nativo mantém a frequência
     * anterior, sem varrer).
     */
    fun filtroFrequenciaHz(n: Float): Float {
        val v = Validacao.nivel(n, 0.5f).toDouble()
        val borda = 0.5 - Afinar.FILTRO_ZONA_MORTA
        return when (filtroTipo(n)) {
            // 0 → mínimo; borda da zona morta → máximo (passa quase tudo).
            FILTRO_PASSA_BAIXA -> logInterp(Afinar.FILTRO_PB_MIN_HZ, Afinar.FILTRO_PB_MAX_HZ, v / borda)
            // borda da zona morta → mínimo (passa quase tudo); 1 → máximo.
            FILTRO_PASSA_ALTA -> logInterp(
                Afinar.FILTRO_PA_MIN_HZ, Afinar.FILTRO_PA_MAX_HZ, (v - (1.0 - borda)) / borda
            )
            else -> 0.0
        }.toFloat()
    }

    /**
     * Pico medido (amplitude, 1 = fundo de escala) em nível de 0 a 1 para a escada de luz, em dB:
     * [Afinar.NIVEL_PISO_DB] ou menos vira 0, fundo de escala ou mais vira 1.
     */
    fun nivelDoPico(pico: Float): Float {
        if (pico.isNaN() || pico <= 0f) return 0f
        val db = ganhoParaDb(pico.toDouble())
        return ((db - Afinar.NIVEL_PISO_DB) / -Afinar.NIVEL_PISO_DB).coerceIn(0.0, 1.0).toFloat()
    }
}
