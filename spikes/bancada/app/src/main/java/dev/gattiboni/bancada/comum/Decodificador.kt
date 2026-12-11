package dev.gattiboni.bancada.comum

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.SystemClock
import java.nio.ByteOrder

/** Faixa decodificada inteira. PCM de 16 bits intercalado, na taxa do arquivo (sem conversão). */
class Decodificado(
    val pcm: ShortArray,
    val taxa: Int,
    val canais: Int,
    /** Tempo gasto na decodificação, em ms (extração + decodificação, sem a abertura do arquivo). */
    val tempoMs: Long,
    /** Nome do decodificador usado (ex.: c2.android.inproc.aac.decoder ou o padrão do sistema). */
    val decodificador: String,
    /** true se foi o decodificador dentro do processo, pedido pelo nome. */
    val dentroDoProcesso: Boolean,
    /** `encoder-delay` em quadros, quando o formato informa. */
    val atrasoCodificador: Int?,
    /** `encoder-padding` em quadros, quando o formato informa. */
    val preenchimentoCodificador: Int?,
    val mime: String,
) {
    val quadros: Int get() = if (canais == 0) 0 else pcm.size / canais
    val duracaoS: Double get() = if (taxa == 0) 0.0 else quadros.toDouble() / taxa
}

/**
 * Decodificador comum: mp3 ou m4a para PCM de 16 bits, faixa inteira, por MediaExtractor e MediaCodec.
 * Tenta primeiro o decodificador dentro do processo, pelo nome; se o nome não existir, cai para o padrão.
 * Bloqueante: chame fora da linha de interface.
 */
object Decodificador {

    private const val INPROC_AAC = "c2.android.inproc.aac.decoder"
    private const val INPROC_MP3 = "c2.android.inproc.mp3.decoder"
    private const val ESPERA_US = 10_000L

    /** @param progresso recebe de 0 a 1, chamado na linha que decodifica. */
    fun decodificar(caminho: String, progresso: ((Float) -> Unit)? = null): Decodificado {
        val extrator = MediaExtractor()
        try {
            extrator.setDataSource(caminho)
            val trilha = (0 until extrator.trackCount).firstOrNull {
                extrator.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: throw IllegalArgumentException("sem trilha de audio: $caminho")
            extrator.selectTrack(trilha)
            val formato = extrator.getTrackFormat(trilha)
            val mime = formato.getString(MediaFormat.KEY_MIME)!!
            val duracaoUs = if (formato.containsKey(MediaFormat.KEY_DURATION)) formato.getLong(MediaFormat.KEY_DURATION) else 0L
            var taxa = formato.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var canais = formato.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var atraso = inteiroOuNulo(formato, MediaFormat.KEY_ENCODER_DELAY)
            var preench = inteiroOuNulo(formato, MediaFormat.KEY_ENCODER_PADDING)

            val (codec, inproc) = criarCodec(mime)
            val inicio = SystemClock.elapsedRealtime()
            try {
                codec.configure(formato, null, null, 0)
                codec.start()
                var saida = ShortArray(estimarAmostras(duracaoUs, taxa, canais))
                var n = 0
                var pcmFloat = false
                val info = MediaCodec.BufferInfo()
                var fimEntrada = false
                var fimSaida = false
                var ultimoProgresso = -1
                while (!fimSaida) {
                    if (!fimEntrada) {
                        val iEnt = codec.dequeueInputBuffer(ESPERA_US)
                        if (iEnt >= 0) {
                            val buf = codec.getInputBuffer(iEnt)!!
                            val lidos = extrator.readSampleData(buf, 0)
                            if (lidos < 0) {
                                codec.queueInputBuffer(iEnt, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                fimEntrada = true
                            } else {
                                val t = extrator.sampleTime
                                codec.queueInputBuffer(iEnt, 0, lidos, t, 0)
                                extrator.advance()
                                if (progresso != null && duracaoUs > 0) {
                                    val p = (t * 100 / duracaoUs).toInt()
                                    if (p != ultimoProgresso) { ultimoProgresso = p; progresso(p / 100f) }
                                }
                            }
                        }
                    }
                    val iSai = codec.dequeueOutputBuffer(info, ESPERA_US)
                    when {
                        iSai == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val f = codec.outputFormat
                            taxa = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            canais = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            pcmFloat = f.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                                f.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                            atraso = atraso ?: inteiroOuNulo(f, MediaFormat.KEY_ENCODER_DELAY)
                            preench = preench ?: inteiroOuNulo(f, MediaFormat.KEY_ENCODER_PADDING)
                        }
                        iSai >= 0 -> {
                            val buf = codec.getOutputBuffer(iSai)!!
                            buf.position(info.offset)
                            buf.limit(info.offset + info.size)
                            buf.order(ByteOrder.nativeOrder())
                            val novas = if (pcmFloat) info.size / 4 else info.size / 2
                            if (n + novas > saida.size) saida = saida.copyOf(maxOf(saida.size * 3 / 2, n + novas))
                            if (pcmFloat) {
                                val fb = buf.asFloatBuffer()
                                for (k in 0 until novas) saida[n + k] = floatParaShort(fb.get(k))
                            } else {
                                buf.asShortBuffer().get(saida, n, novas)
                            }
                            n += novas
                            codec.releaseOutputBuffer(iSai, false)
                            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) fimSaida = true
                        }
                    }
                }
                progresso?.invoke(1f)
                val tempo = SystemClock.elapsedRealtime() - inicio
                return Decodificado(
                    pcm = if (n == saida.size) saida else saida.copyOf(n),
                    taxa = taxa,
                    canais = canais,
                    tempoMs = tempo,
                    decodificador = codec.name,
                    dentroDoProcesso = inproc,
                    atrasoCodificador = atraso,
                    preenchimentoCodificador = preench,
                    mime = mime,
                )
            } finally {
                try { codec.stop() } catch (_: Exception) { }
                codec.release()
            }
        } finally {
            extrator.release()
        }
    }

    private fun criarCodec(mime: String): Pair<MediaCodec, Boolean> {
        val nome = when (mime) {
            MediaFormat.MIMETYPE_AUDIO_AAC -> INPROC_AAC
            MediaFormat.MIMETYPE_AUDIO_MPEG -> INPROC_MP3
            else -> null
        }
        if (nome != null) {
            try {
                return MediaCodec.createByCodecName(nome) to true
            } catch (_: Exception) {
                // nome não existe neste aparelho: segue para o padrão
            }
        }
        return MediaCodec.createDecoderByType(mime) to false
    }

    private fun inteiroOuNulo(f: MediaFormat, chave: String): Int? =
        if (f.containsKey(chave)) f.getInteger(chave) else null

    /** Pré-dimensiona pela duração, com folga; cresce se faltar. */
    internal fun estimarAmostras(duracaoUs: Long, taxa: Int, canais: Int): Int {
        if (duracaoUs <= 0 || taxa <= 0 || canais <= 0) return 1 shl 20
        val est = duracaoUs * taxa / 1_000_000L * canais + taxa.toLong() * canais
        return est.coerceAtMost(Int.MAX_VALUE.toLong() - 8).toInt()
    }

    /** Float de -1 a 1 para 16 bits, com saturação. */
    internal fun floatParaShort(v: Float): Short {
        val s = (v * 32767f).toInt()
        return s.coerceIn(-32768, 32767).toShort()
    }
}
