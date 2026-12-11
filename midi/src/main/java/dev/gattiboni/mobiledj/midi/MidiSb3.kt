package dev.gattiboni.mobiledj.midi

import android.content.Context
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiInputPort
import android.media.midi.MidiManager
import android.media.midi.MidiOutputPort
import android.media.midi.MidiReceiver
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import dev.gattiboni.mobiledj.controle.EntradaControle
import dev.gattiboni.mobiledj.controle.Luzes
import dev.gattiboni.mobiledj.controle.Origem
import dev.gattiboni.mobiledj.controle.Sb3MidiMudou
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/*
 * API pública do `:midi` (CONTRATO.md §4.5). Assinaturas congeladas na fase A: o `:app` usa.
 * O corpo é da trilha MIDI. Conexão por android.media.midi, no padrão provado na bancada
 * (spikes/bancada/.../t4/ConexaoMidi.kt). O que é testável na JVM está em InterpretadorSb3 e SaidaLuzes.
 *
 * Linhas: uma HandlerThread própria ("midi-sb3") recebe os avisos do MidiManager, abre e fecha
 * as portas e manda as mensagens, em ordem. Os bytes da SB3 chegam na linha do próprio Android MIDI
 * e viram eventos ali mesmo (a EntradaControle aceita qualquer linha).
 *
 * [Extensão] leitura em código nativo e pedido de posição: ver Extensoes.kt.
 */

/**
 * Fala com a SB3: acompanha a entrada e a saída dela como MIDI (manda [dev.gattiboni.mobiledj.controle.Sb3MidiMudou]),
 * transforma bytes em eventos e luzes desejadas em mensagens.
 */
class MidiSb3(private val context: Context, private val eventos: EntradaControle) {

    private val mapa = MapaSb3.MAPA
    private val interpretador = InterpretadorSb3(mapa)

    /** Guarda [luzes], [conectada], [handler], [linha] e [flushAgendado]. */
    private val trava = Any()
    private val luzes = SaidaLuzes(mapa)
    private var conectada = false
    private var linha: HandlerThread? = null
    private var handler: Handler? = null
    private var flushAgendado = false

    // Só na linha "midi-sb3".
    private val midi: MidiManager? by lazy { context.getSystemService(MidiManager::class.java) }
    private var info: MidiDeviceInfo? = null
    private var device: MidiDevice? = null
    private var saidaDaSb3: MidiOutputPort? = null
    private var entradaDaSb3: MidiInputPort? = null
    private var abrindo = false

    /** Mensagens fora do mapa, descartadas desde a criação (diagnóstico; acréscimo fora da casca congelada). */
    val mensagensDescartadas: Long get() = interpretador.descartadas

    private val cb = object : MidiManager.DeviceCallback() {
        override fun onDeviceAdded(d: MidiDeviceInfo) {
            if (!conectadaAgora() && !abrindo) abrir()
        }

        override fun onDeviceRemoved(d: MidiDeviceInfo) {
            if (d.id == info?.id) perdeu()
        }
    }

    /** Começa a acompanhar a SB3 e conecta quando ela estiver presente. Reconecta sozinho. */
    fun ligar() {
        val h: Handler
        synchronized(trava) {
            if (handler != null) return
            val t = HandlerThread("midi-sb3").apply { start() }
            h = Handler(t.looper)
            linha = t
            handler = h
            flushAgendado = false // um agendamento da linha anterior morreu com ela
        }
        h.post {
            val m = midi ?: run { Log.w(TAG, "MIDI indisponível neste aparelho"); return@post }
            m.registerDeviceCallback(MidiManager.TRANSPORT_MIDI_BYTE_STREAM, { h.post(it) }, cb)
            abrir()
        }
    }

    /** Apaga todas as luzes e desconecta. */
    fun desligar() {
        val h: Handler
        val t: HandlerThread
        synchronized(trava) {
            h = handler ?: return
            t = linha ?: return
            handler = null
            linha = null
        }
        val feito = CountDownLatch(1)
        h.post {
            try {
                val apagar = synchronized(trava) { if (conectada) luzes.apagarTudo() else emptyList() }
                mandar(apagar)
                midi?.unregisterDeviceCallback(cb)
                perdeu()
            } finally {
                feito.countDown()
            }
        }
        // As luzes precisam sair antes do processo morrer; espera curta para não travar quem chama.
        feito.await(ESPERA_DESLIGAR_MS, TimeUnit.MILLISECONDS)
        t.quitSafely()
    }

    /** Luzes desejadas; manda só o que mudou. Pode ser chamada de qualquer linha. */
    fun acender(luzes: Luzes) {
        synchronized(trava) {
            val msgs = this.luzes.desejar(luzes)
            val h = handler
            if (conectada && h != null && msgs.isNotEmpty()) h.post { mandar(msgs) }
            agendarPendentes()
        }
    }

    // ------------------------------------------------------------------ conexão (linha midi-sb3)

    private fun conectadaAgora() = synchronized(trava) { conectada }

    private fun escolher(m: MidiManager): MidiDeviceInfo? {
        val usb = m.getDevicesForTransport(MidiManager.TRANSPORT_MIDI_BYTE_STREAM)
            .filter { it.type == MidiDeviceInfo.TYPE_USB && it.outputPortCount > 0 }
        return usb.firstOrNull { nomeDe(it).contains(mapa.nomeDispositivo, ignoreCase = true) }
            ?: usb.singleOrNull() // nome diferente do esperado, mas é o único USB: tenta
    }

    private fun nomeDe(i: MidiDeviceInfo): String {
        val p = i.properties
        return listOfNotNull(
            p.getString(MidiDeviceInfo.PROPERTY_NAME),
            p.getString(MidiDeviceInfo.PROPERTY_PRODUCT),
        ).joinToString(" ")
    }

    private fun abrir() {
        val m = midi ?: return
        val h = synchronized(trava) { handler } ?: return
        val pick = escolher(m) ?: return // sem SB3: espera o onDeviceAdded
        abrindo = true
        m.openDevice(pick, { dev ->
            abrindo = false
            if (dev == null) { Log.w(TAG, "Falha ao abrir o MIDI da SB3"); return@openDevice }
            if (synchronized(trava) { handler } == null) { dev.close(); return@openDevice } // desligado no meio
            val porta = dev.openOutputPort(0)
            if (porta == null) { dev.close(); Log.w(TAG, "Porta MIDI da SB3 ocupada"); return@openDevice }
            info = pick
            device = dev
            saidaDaSb3 = porta
            entradaDaSb3 = if (pick.inputPortCount > 0) dev.openInputPort(0) else null
            if (entradaDaSb3 == null) Log.w(TAG, "SB3 sem porta de entrada: sem luzes")
            interpretador.reiniciar()
            porta.connect(Receptor())
            val tudo = synchronized(trava) {
                conectada = true
                luzes.reenviarTudo()
            }
            eventos.enviar(Sb3MidiMudou(true, Origem.SB3, System.nanoTime()))
            mandar(tudo)
            synchronized(trava) { agendarPendentes() }
            Log.i(TAG, "SB3 conectada como MIDI (${nomeDe(pick)})")
        }, h)
    }

    /** A SB3 saiu (ou o app desligou): fecha as portas e, se estava conectada, avisa o controle. */
    private fun perdeu() {
        fecharPortas()
        val estava = synchronized(trava) {
            val e = conectada
            conectada = false
            luzes.esquecer()
            e
        }
        if (estava) eventos.enviar(Sb3MidiMudou(false, Origem.SB3, System.nanoTime()))
    }

    private fun fecharPortas() {
        try { saidaDaSb3?.close() } catch (_: Exception) {}
        try { entradaDaSb3?.close() } catch (_: Exception) {}
        try { device?.close() } catch (_: Exception) {}
        saidaDaSb3 = null
        entradaDaSb3 = null
        device = null
        info = null
    }

    private inner class Receptor : MidiReceiver() {
        override fun onSend(msg: ByteArray, offset: Int, count: Int, timestamp: Long) {
            interpretador.receber(msg, offset, count) { eventos.enviar(it) }
        }
    }

    // ------------------------------------------------------------------ saída

    /** Na linha midi-sb3. Só notas e controles saem (nenhum SysEx). */
    private fun mandar(msgs: List<MensagemMidi>) {
        val porta = entradaDaSb3 ?: return
        for (m in msgs) {
            if (!SaidaPermitida.permitida(m)) { Log.e(TAG, "Saída recusada: $m"); continue }
            val b = m.bytes()
            try {
                porta.send(b, 0, b.size)
            } catch (e: Exception) {
                Log.w(TAG, "Falha ao mandar $m", e)
                return
            }
        }
    }

    /** Com a [trava]: agenda a saída do que o limite da escada segurou. */
    private fun agendarPendentes() {
        if (flushAgendado || !conectada) return
        val h = handler ?: return
        val quando = luzes.proximoEnvioNs() ?: return
        val faltaMs = ((quando - System.nanoTime()).coerceAtLeast(0) + NS_POR_MS - 1) / NS_POR_MS
        flushAgendado = true
        h.postAtTime({
            val msgs = synchronized(trava) {
                flushAgendado = false
                if (conectada) luzes.pendentes() else emptyList()
            }
            mandar(msgs)
            synchronized(trava) { agendarPendentes() }
        }, SystemClock.uptimeMillis() + faltaMs.coerceAtLeast(1))
    }

    private companion object {
        const val TAG = "MidiSb3"
        const val ESPERA_DESLIGAR_MS = 500L
        const val NS_POR_MS = 1_000_000L
    }
}
