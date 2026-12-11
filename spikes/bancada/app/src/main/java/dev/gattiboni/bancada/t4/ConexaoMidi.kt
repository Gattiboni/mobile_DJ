package dev.gattiboni.bancada.t4

import android.content.Context
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiInputPort
import android.media.midi.MidiManager
import android.media.midi.MidiOutputPort
import android.media.midi.MidiReceiver
import android.os.Handler

/**
 * Leitura e escrita MIDI da SB3 para o T4.
 *
 * PONTO DE EXTENSÃO (regra 5 da instrução): a leitura em código nativo (AMidi, dentro da linha de áudio)
 * é da etapa do app. Ela entra como outra implementação desta interface, `FonteMidiNativa`.
 * NÃO implementada aqui de propósito.
 */
interface FonteMidi {
    val conectada: Boolean
    val nome: String?
    fun iniciar()
    fun enviar(bytes: List<Int>): Boolean
    fun encerrar()
}

/**
 * Implementação por android.media.midi, como no spike sb3-latencia. Os eventos chegam na linha do [ui].
 * Se a SB3 sai, fecha as portas e avisa; quando ela volta, reabre sozinha.
 *
 * @param aoReceber pacote bruto (hex), mensagens já separadas e a diferença carimbo-chegada em ms (null sem carimbo).
 * @param aoMudar texto de estado e se está conectada.
 */
class ConexaoMidi(
    context: Context,
    private val ui: Handler,
    private val aoReceber: (bruto: String, eventos: List<Evento>, chegadaMs: Double?) -> Unit,
    private val aoMudar: (texto: String, conectada: Boolean) -> Unit,
) : FonteMidi {

    private val midi: MidiManager? = context.getSystemService(MidiManager::class.java)
    private var info: MidiDeviceInfo? = null
    private var device: MidiDevice? = null
    private var saidaDaSb3: MidiOutputPort? = null
    private var entradaDaSb3: MidiInputPort? = null
    private var abrindo = false

    @Volatile override var conectada = false
        private set
    override var nome: String? = null
        private set

    private val cb = object : MidiManager.DeviceCallback() {
        override fun onDeviceAdded(d: MidiDeviceInfo) {
            if (!conectada && !abrindo) abrir()
        }

        override fun onDeviceRemoved(d: MidiDeviceInfo) {
            if (d.id == info?.id) {
                fecharPortas()
                aoMudar("SB3 desligada. Religue: o que já foi capturado fica guardado.", false)
            }
        }
    }

    override fun iniciar() {
        val m = midi ?: run { aoMudar("MIDI indisponível neste aparelho", false); return }
        m.registerDeviceCallback(MidiManager.TRANSPORT_MIDI_BYTE_STREAM, { ui.post(it) }, cb)
        abrir()
    }

    private fun abrir() {
        val m = midi ?: return
        val pick = m.getDevicesForTransport(MidiManager.TRANSPORT_MIDI_BYTE_STREAM)
            .firstOrNull { it.type == MidiDeviceInfo.TYPE_USB && it.outputPortCount > 0 }
        if (pick == null) { aoMudar("SB3 não encontrada como MIDI. Ligue o cabo.", false); return }
        abrindo = true
        m.openDevice(pick, { dev ->
            abrindo = false
            if (dev == null) { aoMudar("Falha ao abrir o MIDI da SB3", false); return@openDevice }
            val porta = dev.openOutputPort(0)
            if (porta == null) { dev.close(); aoMudar("Porta MIDI da SB3 ocupada", false); return@openDevice }
            info = pick
            device = dev
            saidaDaSb3 = porta
            entradaDaSb3 = if (pick.inputPortCount > 0) dev.openInputPort(0) else null
            porta.connect(Receptor())
            nome = pick.properties.getString(MidiDeviceInfo.PROPERTY_NAME) ?: "USB"
            conectada = true
            aoMudar("SB3 conectada como MIDI ($nome)" + if (entradaDaSb3 == null) ", sem porta para as luzes" else "", true)
        }, ui)
    }

    private inner class Receptor : MidiReceiver() {
        private val interpretador = InterpretadorMidi()

        override fun onSend(msg: ByteArray, offset: Int, count: Int, timestamp: Long) {
            val agora = System.nanoTime()
            val bruto = StringBuilder()
            for (i in offset until offset + count) {
                if (bruto.isNotEmpty()) bruto.append(' ')
                bruto.append("%02X".format(msg[i].toInt() and 0xFF))
            }
            val tempo = if (timestamp > 0) timestamp else agora
            val eventos = interpretador.alimentar(msg, offset, count).map { Evento(it, tempo) }
            val chegada = if (timestamp > 0) (agora - timestamp) / 1e6 else null
            val texto = bruto.toString()
            ui.post { aoReceber(texto, eventos, chegada) }
        }
    }

    override fun enviar(bytes: List<Int>): Boolean {
        if (!SaidaPermitida.permitida(bytes)) return false
        val porta = entradaDaSb3 ?: return false
        return try {
            porta.send(ByteArray(bytes.size) { bytes[it].toByte() }, 0, bytes.size)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun fecharPortas() {
        conectada = false
        try { saidaDaSb3?.close() } catch (_: Exception) {}
        try { entradaDaSb3?.close() } catch (_: Exception) {}
        try { device?.close() } catch (_: Exception) {}
        saidaDaSb3 = null
        entradaDaSb3 = null
        device = null
        info = null
    }

    override fun encerrar() {
        midi?.unregisterDeviceCallback(cb)
        fecharPortas()
    }
}
