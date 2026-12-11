package dev.gattiboni.mobiledj.faixa

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** A carga parou porque foi cancelada. Não é erro: ninguém é avisado. */
internal class CargaCancelada : Exception() {
    override fun fillInStackTrace(): Throwable = this
}

/** A carga não pôde terminar; [motivo] vai para o ouvinte. */
internal class FalhaCarga(val motivo: String) : Exception(motivo)

internal const val MOTIVO_SEM_MEMORIA = "não cabe na memória"

/**
 * PCM decodificado inteiro, na taxa e nos canais do arquivo, 16 bits intercalado, em memória nativa
 * (vinda de [Nativo.alocar]). Quem recebe é dono de [buffer] e o libera com [Nativo.liberar].
 */
internal class Decodificado(val buffer: ByteBuffer, val quadros: Long, val taxa: Int, val canais: Int)

/**
 * Decodificador pelo Android (D21): mp3 ou m4a para PCM de 16 bits, faixa inteira, por MediaExtractor e
 * MediaCodec. Portado da bancada: tenta primeiro o decodificador dentro do processo, pelo nome, e cai para o
 * padrão. Diferença: escreve direto em memória nativa, em vez de um ShortArray no heap (D32).
 * Bloqueante; roda na linha de carga.
 */
internal object Decodificador {

    private const val INPROC_AAC = "c2.android.inproc.aac.decoder"
    private const val INPROC_MP3 = "c2.android.inproc.mp3.decoder"
    private const val ESPERA_US = 10_000L

    /**
     * @param cancelado consultado a cada volta; true para tudo com [CargaCancelada].
     * @param progresso de 0 a 1, pela posição lida no arquivo.
     * @throws FalhaCarga sem trilha de áudio, ou sem memória.
     */
    fun decodificar(caminho: String, cancelado: () -> Boolean, progresso: (Float) -> Unit): Decodificado {
        val extrator = MediaExtractor()
        var saida: ByteBuffer? = null
        try {
            extrator.setDataSource(caminho)
            val trilha = (0 until extrator.trackCount).firstOrNull {
                extrator.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: throw FalhaCarga("sem trilha de áudio")
            extrator.selectTrack(trilha)
            val formato = extrator.getTrackFormat(trilha)
            val mime = formato.getString(MediaFormat.KEY_MIME)!!
            val duracaoUs = if (formato.containsKey(MediaFormat.KEY_DURATION)) formato.getLong(MediaFormat.KEY_DURATION) else 0L
            var taxa = formato.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var canais = formato.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

            saida = Nativo.alocar(estimarBytes(duracaoUs, taxa, canais)) ?: throw FalhaCarga(MOTIVO_SEM_MEMORIA)
            saida.order(ByteOrder.nativeOrder())
            var bytes = 0L // bytes escritos em [saida]

            val codec = criarCodec(mime)
            try {
                codec.configure(formato, null, null, 0)
                codec.start()
                var pcmFloat = false
                val info = MediaCodec.BufferInfo()
                var fimEntrada = false
                var fimSaida = false
                while (!fimSaida) {
                    if (cancelado()) throw CargaCancelada()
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
                                if (duracaoUs > 0) progresso((t.toDouble() / duracaoUs).toFloat())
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
                        }
                        iSai >= 0 -> {
                            val buf = codec.getOutputBuffer(iSai)!!
                            buf.position(info.offset)
                            buf.limit(info.offset + info.size)
                            buf.order(ByteOrder.nativeOrder())
                            val novos = if (pcmFloat) info.size / 2L else info.size.toLong() // bytes em 16 bits
                            val destino = garantir(saida!!, bytes + novos)
                            saida = destino
                            if (pcmFloat) {
                                val fb = buf.asFloatBuffer()
                                var p = bytes.toInt()
                                for (k in 0 until info.size / 4) { destino.putShort(p, floatParaShort(fb.get(k))); p += 2 }
                            } else {
                                destino.position(bytes.toInt())
                                destino.put(buf)
                            }
                            bytes += novos
                            codec.releaseOutputBuffer(iSai, false)
                            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) fimSaida = true
                        }
                    }
                }
            } finally {
                try { codec.stop() } catch (_: Exception) { }
                codec.release()
            }
            progresso(1f)
            if (canais < 1 || taxa <= 0) throw FalhaCarga("formato de áudio inválido ($taxa Hz, $canais canais)")
            val pronto = Decodificado(saida!!, bytes / (2L * canais), taxa, canais)
            saida = null // passou a ser de quem recebeu
            return pronto
        } finally {
            saida?.let { Nativo.liberar(it) }
            extrator.release()
        }
    }

    /** [atual] com pelo menos [bytes] de capacidade: o mesmo, ou um maior (o antigo deixa de valer). */
    private fun garantir(atual: ByteBuffer, bytes: Long): ByteBuffer {
        if (bytes <= atual.capacity()) return atual
        if (bytes > Int.MAX_VALUE) throw FalhaCarga(MOTIVO_SEM_MEMORIA)
        val novo = minOf(Int.MAX_VALUE.toLong(), maxOf(atual.capacity().toLong() * 3 / 2, bytes))
        val b = Nativo.realocar(atual, novo) ?: throw FalhaCarga(MOTIVO_SEM_MEMORIA)
        return b.order(ByteOrder.nativeOrder())
    }

    private fun criarCodec(mime: String): MediaCodec {
        val nome = when (mime) {
            MediaFormat.MIMETYPE_AUDIO_AAC -> INPROC_AAC
            MediaFormat.MIMETYPE_AUDIO_MPEG -> INPROC_MP3
            else -> null
        }
        if (nome != null) {
            try {
                return MediaCodec.createByCodecName(nome)
            } catch (_: Exception) {
                // nome não existe neste aparelho: segue para o padrão
            }
        }
        return MediaCodec.createDecoderByType(mime)
    }

    /** Pré-dimensiona pela duração, com um segundo de folga; cresce se faltar. */
    internal fun estimarBytes(duracaoUs: Long, taxa: Int, canais: Int): Long {
        if (duracaoUs <= 0 || taxa <= 0 || canais <= 0) return 1L shl 22
        val amostras = duracaoUs * taxa / 1_000_000L * canais + taxa.toLong() * canais
        return (amostras * 2).coerceAtMost(Int.MAX_VALUE.toLong())
    }

    /** Float de -1 a 1 para 16 bits, com saturação. */
    internal fun floatParaShort(v: Float): Short = (v * 32767f).toInt().coerceIn(-32768, 32767).toShort()
}
