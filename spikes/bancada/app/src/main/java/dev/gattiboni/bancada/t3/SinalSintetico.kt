package dev.gattiboni.bancada.t3

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.math.sin

/**
 * Sinal sintético para o teste rodar sem pendrive: bumbo em cada batida e chimbal no contratempo,
 * mono, 16 bits. A primeira batida cai no quadro 0 (primeira batida = 0 s), então o grid de partida
 * da tela (128 BPM, 0 s) bate com ele. O ataque do bumbo é seco: é o que o Alan alinha com a agulha.
 * Kotlin puro.
 */
object SinalSintetico {

    const val BPM_PADRAO = 128.0
    const val COMPASSOS_PADRAO = 96  // 384 batidas, 3 minutos a 128 BPM

    fun gerar(taxa: Int = 44100, bpm: Double = BPM_PADRAO, compassos: Int = COMPASSOS_PADRAO): ShortArray {
        val batidas = compassos * Grade.BATIDAS_POR_COMPASSO
        val spb = 60.0 / bpm
        val quadros = (batidas * spb * taxa).roundToLong().toInt()
        val pcm = ShortArray(quadros)

        // Bumbo: seno com queda de 150 Hz para 50 Hz, envelope exponencial, 250 ms.
        val durBumbo = (0.25 * taxa).toInt()
        val bumbo = FloatArray(durBumbo)
        var fase = 0.0
        for (i in 0 until durBumbo) {
            val t = i.toDouble() / taxa
            val f = 50.0 + 100.0 * exp(-t / 0.03)
            fase += 2 * PI * f / taxa
            bumbo[i] = (0.8 * exp(-t / 0.12) * sin(fase)).toFloat()
        }
        // Chimbal: ruído derivado (tira o grave), envelope curto, 60 ms. Ruído determinístico.
        val durChimbal = (0.06 * taxa).toInt()
        val chimbal = FloatArray(durChimbal)
        var semente = 12345L
        var anterior = 0.0
        for (i in 0 until durChimbal) {
            semente = (semente * 6364136223846793005L + 1442695040888963407L)
            val r = ((semente ushr 33).toDouble() / (1L shl 31)) * 2.0 - 1.0
            val t = i.toDouble() / taxa
            chimbal[i] = (0.25 * exp(-t / 0.015) * (r - anterior) * 0.5).toFloat()
            anterior = r
        }

        for (b in 0 until batidas) {
            somar(pcm, bumbo, (b * spb * taxa).roundToLong().toInt())
            somar(pcm, chimbal, ((b + 0.5) * spb * taxa).roundToLong().toInt())
        }
        return pcm
    }

    private fun somar(pcm: ShortArray, som: FloatArray, inicio: Int) {
        val fim = min(pcm.size, inicio + som.size)
        for (i in inicio until fim) {
            val v = pcm[i] + som[i - inicio] * 32767f
            pcm[i] = v.coerceIn(-32768f, 32767f).toInt().toShort()
        }
    }
}
