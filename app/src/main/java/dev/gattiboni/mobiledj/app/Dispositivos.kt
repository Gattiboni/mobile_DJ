package dev.gattiboni.mobiledj.app

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Environment
import android.os.Handler
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import dev.gattiboni.mobiledj.biblioteca.FonteBiblioteca
import dev.gattiboni.mobiledj.biblioteca.Volume
import dev.gattiboni.mobiledj.controle.EntradaControle
import dev.gattiboni.mobiledj.controle.Origem
import dev.gattiboni.mobiledj.controle.Sb3AudioMudou
import dev.gattiboni.mobiledj.controle.VolumeEncontrado
import dev.gattiboni.mobiledj.controle.VolumesMudaram
import java.io.File
import java.util.concurrent.ExecutorService

/*
 * Dispositivos que entram e saem (§4.6): a SB3 como saída de áudio e os pendrives.
 * A SB3 como MIDI é acompanhada pelo `:midi`.
 */

/** Um dispositivo de saída de áudio, reduzido ao que a escolha precisa (testável na JVM). */
data class SaidaCandidata(val id: Int, val usb: Boolean, val nome: String)

/**
 * Escolhe a SB3 entre as saídas: a primeira saída USB cujo nome cita a SB3 ou a DDJ; sem nenhuma,
 * a primeira saída USB (no palco a SB3 é a única placa USB ligada ao hub). Nulo sem saída USB.
 */
fun escolherSb3(saidas: List<SaidaCandidata>): Int? {
    val usb = saidas.filter { it.usb }
    return (usb.firstOrNull { it.nome.contains("SB3", true) || it.nome.contains("DDJ", true) } ?: usb.firstOrNull())?.id
}

/** Acompanha a SB3 como saída de áudio e avisa o controle só quando muda. */
class VigiaSb3Audio(
    context: Context,
    private val ui: Handler,
    private val controle: EntradaControle,
) {
    private val am = context.getSystemService(AudioManager::class.java)
    private var atual: Int? = null
    private var avisado = false

    private val cb = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) = conferir()
        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) = conferir()
    }

    fun ligar() {
        am.registerAudioDeviceCallback(cb, ui)
        conferir()
    }

    fun desligar() {
        am.unregisterAudioDeviceCallback(cb)
    }

    private fun conferir() {
        val saidas = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map {
            SaidaCandidata(
                it.id,
                it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET,
                it.productName?.toString() ?: "",
            )
        }
        val sb3 = escolherSb3(saidas)
        if (avisado && sb3 == atual) return
        atual = sb3
        avisado = true
        controle.enviar(Sb3AudioMudou(sb3, Origem.SISTEMA, System.nanoTime()))
    }
}

/**
 * Acompanha os pendrives montados e, para cada um, se tem biblioteca (na linha de carga, porque lê o disco).
 * Manda a lista completa ao controle a cada mudança.
 */
class VigiaVolumes(
    private val context: Context,
    private val linha: ExecutorService,
    private val fonte: FonteBiblioteca,
    private val acessoValendo: () -> Boolean,
    private val controle: EntradaControle,
) {
    private val sm = context.getSystemService(StorageManager::class.java)

    private val cb = object : StorageManager.StorageVolumeCallback() {
        override fun onStateChanged(volume: StorageVolume) = conferir()
    }

    fun ligar() {
        sm.registerStorageVolumeCallback(linha, cb)
        conferir()
    }

    fun desligar() {
        sm.unregisterStorageVolumeCallback(cb)
    }

    fun conferir() {
        linha.execute {
            val montados = sm.storageVolumes.filter {
                it.isRemovable && it.state == Environment.MEDIA_MOUNTED && it.directory != null
            }
            val volumes = montados.map { Volume(it.directory!!.absolutePath, it.getDescription(context) ?: it.directory!!.name) }
            val tem: Map<File, Boolean> = if (acessoValendo()) {
                try {
                    fonte.acharBibliotecas(volumes.map { File(it.raiz) })
                } catch (_: Exception) {
                    emptyMap()
                }
            } else {
                emptyMap()
            }
            val lista = volumes.map { VolumeEncontrado(it, tem[File(it.raiz)] == true) }
            controle.enviar(VolumesMudaram(lista, Origem.SISTEMA, System.nanoTime()))
        }
    }
}
