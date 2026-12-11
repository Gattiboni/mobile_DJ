package dev.gattiboni.mobiledj.app

import android.os.Handler
import android.os.Looper
import dev.gattiboni.mobiledj.biblioteca.FonteBiblioteca
import dev.gattiboni.mobiledj.biblioteca.serato.FonteSerato
import dev.gattiboni.mobiledj.controle.AcessoArquivosMudou
import dev.gattiboni.mobiledj.controle.Controle
import dev.gattiboni.mobiledj.controle.Origem
import dev.gattiboni.mobiledj.controle.PrimeiroPlanoMudou
import dev.gattiboni.mobiledj.controle.Retrato
import dev.gattiboni.mobiledj.controle.Tique
import dev.gattiboni.mobiledj.faixa.CarregadorFaixa
import dev.gattiboni.mobiledj.midi.MidiSb3
import dev.gattiboni.mobiledj.motor.Motor
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Junta os módulos (§4.6): cria o motor, o carregador, a fonte da biblioteca e o controle, e liga as
 * portas. Vive o processo inteiro (dono: [AppMobileDj]).
 *
 * Linhas: a do controle (dentro do [Controle]), uma de carga para a biblioteca e os pendrives, a do
 * tique, e a da tela (principal).
 */
class Juncao(private val app: AppMobileDj) {

    private val ui = Handler(Looper.getMainLooper())

    /** Linha de carga da biblioteca e da varredura de pendrives (a carga de faixa tem a linha do `:faixa`). */
    private val linhaCarga = Executors.newSingleThreadExecutor { Thread(it, "carga-biblioteca") }
    private val linhaTique: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor { Thread(it, "tique") }
    private var tique: ScheduledFuture<*>? = null

    val fonte: FonteBiblioteca = criarFonteBiblioteca()
    val motor = Motor()
    val portaMotor = PortaMotorAndroid(motor)

    val controle: Controle
    val midi: MidiSb3
    private val sb3Audio: VigiaSb3Audio
    private val volumes: VigiaVolumes

    /** Último retrato para a tela; a tela só desenha o mais novo (os intermediários são descartados). */
    private val paraTela = AtomicReference<Retrato?>(null)
    private val telaPendente = AtomicBoolean(false)
    @Volatile
    private var ouvinteTela: ((Retrato) -> Unit)? = null

    init {
        // O controle precisa das portas e as portas de carga precisam do controle (para responder).
        // Quebra-se o ciclo com uma entrada que repassa ao controle já criado.
        lateinit var c: Controle
        val entrada = dev.gattiboni.mobiledj.controle.EntradaControle { c.enviar(it) }
        c = Controle(
            motor = portaMotor,
            carga = PortaCargaAndroid(CarregadorFaixa(fonte), entrada),
            biblioteca = PortaBibliotecaAndroid(fonte, linhaCarga, entrada),
            sistema = PortaSistemaAndroid(app, app::precisaReiniciar),
        )
        controle = c
        midi = MidiSb3(app, controle)
        sb3Audio = VigiaSb3Audio(app, ui, controle)
        volumes = VigiaVolumes(app, linhaCarga, fonte, app::acessoValendo, controle)

        controle.assinar { r ->
            midi.acender(r.luzes)
            paraTela.set(r)
            if (telaPendente.compareAndSet(false, true)) {
                ui.post {
                    telaPendente.set(false)
                    val ultimo = paraTela.get()
                    if (ultimo != null) ouvinteTela?.invoke(ultimo)
                }
            }
        }
        // As luzes do estado inicial: o controle só avisa quando algo muda, e a SB3 que entrar antes
        // disso receberia as luzes de fábrica do `:midi` (KEY LOCK apagado, por exemplo). Antes de
        // iniciar, a linha de controle ainda não publica: sem corrida com o ouvinte acima.
        midi.acender(controle.retrato.luzes)
        controle.iniciar()
    }

    /** A tela passa a receber retratos (na linha principal); já recebe o atual. */
    fun ligarTela(ouvinte: (Retrato) -> Unit) {
        ouvinteTela = ouvinte
        ouvinte(controle.retrato)
    }

    fun desligarTela() {
        ouvinteTela = null
    }

    /** App veio para a frente: liga os dispositivos e o tique, e avisa o controle. */
    fun naFrente() {
        controle.enviar(PrimeiroPlanoMudou(true, Origem.SISTEMA, System.nanoTime()))
        controle.enviar(AcessoArquivosMudou(app.acessoValendo(), Origem.SISTEMA, System.nanoTime()))
        midi.ligar()
        sb3Audio.ligar()
        volumes.ligar()
        if (tique == null) {
            tique = linhaTique.scheduleAtFixedRate(
                { controle.enviar(Tique(Origem.SISTEMA, System.nanoTime())) },
                0, PERIODO_TIQUE_MS, TimeUnit.MILLISECONDS,
            )
        }
    }

    /** App saiu da frente: o controle para os decks e fecha a saída (§4.6); luzes apagadas. */
    fun foraDaFrente() {
        controle.enviar(PrimeiroPlanoMudou(false, Origem.SISTEMA, System.nanoTime()))
        tique?.cancel(false)
        tique = null
        volumes.desligar()
        sb3Audio.desligar()
        midi.desligar()
    }

    companion object {
        /** Tique do controle: cerca de 30 por segundo (nível das escadas, fim de faixa, falhas). */
        const val PERIODO_TIQUE_MS = 33L
    }
}

/** A fonte de biblioteca do app: o Serato (D06). Um lugar só para trocar. */
internal fun criarFonteBiblioteca(): FonteBiblioteca = FonteSerato()
