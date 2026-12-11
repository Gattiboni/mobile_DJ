package dev.gattiboni.bancada

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiManager
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import dev.gattiboni.bancada.t2.T2Activity
import dev.gattiboni.bancada.t3.T3Activity
import dev.gattiboni.bancada.t4.T4Activity
import dev.gattiboni.bancada.t5.T5Activity

/**
 * Menu da bancada: estado da SB3 (áudio USB e MIDI) e do acesso a todos os arquivos, e um botão por teste.
 * Cada teste abre na própria Activity; se um falhar ao abrir, os outros seguem usáveis.
 *
 * Acesso a todos os arquivos: o Android só deixa um processo ler o pendrive se o acesso já existia quando
 * o processo nasceu. Se o acesso foi concedido com o processo vivo, a Bancada se reinicia sozinha ao voltar
 * da tela do Android (ver [reiniciarProcesso]); se isso não acontecer, o botão "Reiniciar a Bancada" faz o
 * mesmo com um toque.
 */
class MainActivity : Activity() {

    private val ui = Handler(Looper.getMainLooper())
    private lateinit var estadoAudio: TextView
    private lateinit var estadoMidi: TextView
    private lateinit var estadoArquivos: TextView
    private lateinit var botaoArquivos: Button
    private lateinit var am: AudioManager
    private var midi: MidiManager? = null

    private val audioCb = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) = atualizar()
        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) = atualizar()
    }
    private val midiCb = object : MidiManager.DeviceCallback() {
        override fun onDeviceAdded(device: MidiDeviceInfo) = atualizar()
        override fun onDeviceRemoved(device: MidiDeviceInfo) = atualizar()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Lê o estado do nascimento do processo (o objeto é criado uma vez por processo).
        Nascimento.acessoArquivos
        am = getSystemService(AudioManager::class.java)
        midi = getSystemService(MidiManager::class.java)

        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            setPadding(48, 32, 48, 32)
        }
        raiz.addView(TextView(this).apply {
            text = "Bancada mobile_DJ · etapa 3B"
            textSize = 24f
            setTextColor(Color.WHITE)
        })
        estadoAudio = linhaEstado(raiz)
        estadoMidi = linhaEstado(raiz)
        val linhaArq = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        estadoArquivos = TextView(this).apply { textSize = 18f }
        linhaArq.addView(estadoArquivos)
        botaoArquivos = Button(this).apply {
            text = "Conceder acesso"
            isAllCaps = false
            setOnClickListener { if (precisaReiniciar()) reiniciarProcesso() else pedirAcessoArquivos() }
        }
        linhaArq.addView(botaoArquivos)
        raiz.addView(linhaArq)

        val testes = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 32, 0, 0)
        }
        testes.addView(botaoTeste("T2 · Biblioteca", T2Activity::class.java))
        testes.addView(botaoTeste("T3 · Onda", T3Activity::class.java))
        testes.addView(botaoTeste("T4 · MIDI", T4Activity::class.java))
        testes.addView(botaoTeste("T5 · Key lock", T5Activity::class.java))
        raiz.addView(testes)
        setContentView(raiz)
    }

    override fun onResume() {
        super.onResume()
        if (precisaReiniciar() && !Nascimento.reinicioTentado) {
            // Voltou da tela do Android com o acesso concedido, mas este processo nasceu sem ele.
            Nascimento.reinicioTentado = true
            Toast.makeText(this, "Acesso concedido: reiniciando a Bancada para ler o pendrive", Toast.LENGTH_SHORT).show()
            ui.postDelayed({ reiniciarProcesso() }, 600)
        }
        am.registerAudioDeviceCallback(audioCb, ui)
        midi?.registerDeviceCallback(MidiManager.TRANSPORT_MIDI_BYTE_STREAM, { ui.post(it) }, midiCb)
        atualizar()
    }

    override fun onPause() {
        am.unregisterAudioDeviceCallback(audioCb)
        midi?.unregisterDeviceCallback(midiCb)
        super.onPause()
    }

    private fun linhaEstado(raiz: LinearLayout) = TextView(this).apply {
        textSize = 18f
        setPadding(0, 16, 0, 0)
        raiz.addView(this)
    }

    private fun botaoTeste(rotulo: String, alvo: Class<out Activity>) = Button(this).apply {
        text = rotulo
        textSize = 20f
        isAllCaps = false
        layoutParams = LinearLayout.LayoutParams(0, 200, 1f).apply { setMargins(8, 0, 8, 0) }
        setOnClickListener {
            try {
                startActivity(Intent(this@MainActivity, alvo))
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, "Falha ao abrir: $e", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun atualizar() {
        val usb = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        marcar(estadoAudio, usb != null,
            if (usb != null) "SB3 como saída de áudio USB: sim (${usb.productName}, ${usb.channelCounts.maxOrNull() ?: "?"} canais)"
            else "SB3 como saída de áudio USB: não")

        val midiUsb = midi?.getDevicesForTransport(MidiManager.TRANSPORT_MIDI_BYTE_STREAM)
            ?.firstOrNull { it.type == MidiDeviceInfo.TYPE_USB }
        val nomeMidi = midiUsb?.properties?.getString(MidiDeviceInfo.PROPERTY_NAME)
        marcar(estadoMidi, midiUsb != null,
            if (midiUsb != null) "SB3 como MIDI: sim (${nomeMidi ?: "USB"})" else "SB3 como MIDI: não")

        val acesso = Environment.isExternalStorageManager()
        val reiniciar = precisaReiniciar()
        marcar(estadoArquivos, acesso && !reiniciar, when {
            reiniciar -> "Acesso a todos os arquivos: concedido, falta reiniciar a Bancada para valer"
            acesso -> "Acesso a todos os arquivos: concedido"
            else -> "Acesso a todos os arquivos: não concedido"
        })
        botaoArquivos.text = if (reiniciar) "Reiniciar a Bancada" else "Conceder acesso"
        botaoArquivos.isEnabled = !acesso || reiniciar
    }

    /** Acesso concedido agora, mas o processo nasceu sem ele: só um processo novo lê o pendrive. */
    private fun precisaReiniciar() = Environment.isExternalStorageManager() && !Nascimento.acessoArquivos

    /**
     * Reinicia o app num processo novo, de volta na tela inicial: põe a tela inicial numa tarefa nova
     * (o pedido fica com o Android) e encerra este processo. Como a tela pedida é a de cima e está
     * visível, o Android cria um processo novo para ela, que nasce já com o acesso.
     */
    private fun reiniciarProcesso() {
        val tela = Intent.makeRestartActivityTask(ComponentName(this, MainActivity::class.java))
        startActivity(tela)
        finishAffinity()
        Runtime.getRuntime().exit(0)
    }

    private fun marcar(t: TextView, ok: Boolean, texto: String) {
        t.text = texto
        t.setTextColor(if (ok) Color.rgb(120, 220, 120) else Color.rgb(255, 120, 100))
    }

    private fun pedirAcessoArquivos() {
        try {
            startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
        }
    }
}

/** Estado do processo no nascimento. Inicializado na primeira tela criada no processo (a inicial). */
private object Nascimento {
    val acessoArquivos: Boolean = Environment.isExternalStorageManager()
    /** Evita tentar reiniciar sozinho mais de uma vez no mesmo processo; depois disso fica o botão. */
    var reinicioTentado = false
}
