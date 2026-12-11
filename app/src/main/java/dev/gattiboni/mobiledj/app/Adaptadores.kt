package dev.gattiboni.mobiledj.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import dev.gattiboni.mobiledj.biblioteca.FaixaBiblioteca
import dev.gattiboni.mobiledj.biblioteca.FonteBiblioteca
import dev.gattiboni.mobiledj.biblioteca.Volume
import dev.gattiboni.mobiledj.controle.AudioDaFaixa
import dev.gattiboni.mobiledj.controle.BibliotecaTerminou
import dev.gattiboni.mobiledj.controle.CargaProgrediu
import dev.gattiboni.mobiledj.controle.CargaTerminou
import dev.gattiboni.mobiledj.controle.Deck
import dev.gattiboni.mobiledj.controle.EntradaControle
import dev.gattiboni.mobiledj.controle.EstadoCanal
import dev.gattiboni.mobiledj.controle.FaixaCarregada
import dev.gattiboni.mobiledj.controle.GridDeck
import dev.gattiboni.mobiledj.controle.OndaDetalhada
import dev.gattiboni.mobiledj.controle.Origem
import dev.gattiboni.mobiledj.controle.PortaBiblioteca
import dev.gattiboni.mobiledj.controle.PortaCarga
import dev.gattiboni.mobiledj.controle.PortaMotor
import dev.gattiboni.mobiledj.controle.PortaSistema
import dev.gattiboni.mobiledj.controle.PosicaoMedida
import dev.gattiboni.mobiledj.faixa.Carga
import dev.gattiboni.mobiledj.faixa.CarregadorFaixa
import dev.gattiboni.mobiledj.faixa.FaixaPronta
import dev.gattiboni.mobiledj.faixa.OuvinteCarga
import dev.gattiboni.mobiledj.motor.AudioNativo
import dev.gattiboni.mobiledj.motor.Motor
import dev.gattiboni.mobiledj.motor.PosicaoDeck
import java.util.concurrent.ExecutorService

/*
 * As portas do controle, cumpridas pelos outros módulos (§4.6: o `:app` liga as portas).
 * Nenhuma regra de DJ aqui: só tradução de tipos e de linhas.
 */

/** O áudio nativo do motor, visto pelo controle como opaco. */
class AudioDaFaixaNativa(val nativo: AudioNativo) : AudioDaFaixa {
    override val quadros: Long get() = nativo.quadros
    override fun liberar() = nativo.liberar()
}

/** A faixa pronta do `:faixa` vira a faixa carregada do controle. Sem cópia: os vetores são os mesmos. */
fun FaixaPronta.paraControle(): FaixaCarregada = FaixaCarregada(
    audio = AudioDaFaixaNativa(audio),
    grid = grid?.let { GridDeck(it.primeiraBatidaQuadros, it.bpm) },
    onda = OndaDetalhada(colunasPorSegundo, grave, medio, agudo),
    visaoGeral = visaoGeral,
    dados = dados,
)

/** Porta do motor e leitor de posição da tela, cumpridos pelo [Motor]. */
class PortaMotorAndroid(private val motor: Motor) : PortaMotor {

    /** Rascunho por linha (controle e tela leem ao mesmo tempo): nenhuma alocação depois da primeira leitura. */
    private val rascunho = ThreadLocal.withInitial { PosicaoDeck() }

    override fun lerPosicao(deck: Deck, destino: PosicaoMedida) {
        val p = rascunho.get()!!
        motor.lerPosicao(deck.indice, p)
        destino.quadro = p.quadro
        destino.instanteNs = p.instanteNs
        destino.andamento = p.andamento
        destino.tocando = p.tocando
    }

    override fun latenciaSaidaNs(): Long = motor.latenciaSaidaNs()
    override fun abrirSaida(dispositivo: Int): Boolean = motor.abrirSaida(dispositivo)
    override fun fecharSaida() = motor.fecharSaida()

    override fun instalar(deck: Deck, faixa: FaixaCarregada) {
        val audio = faixa.audio as AudioDaFaixaNativa
        motor.instalar(deck.indice, audio.nativo)
    }

    override fun tirar(deck: Deck) = motor.tirar(deck.indice)
    override fun tocar(deck: Deck, tocando: Boolean) = motor.tocar(deck.indice, tocando)
    override fun irPara(deck: Deck, quadro: Long) = motor.irPara(deck.indice, quadro)
    override fun andamento(deck: Deck, fator: Double) = motor.andamento(deck.indice, fator)
    override fun keyLock(deck: Deck, ligado: Boolean) = motor.keyLock(deck.indice, ligado)
    override fun loop(deck: Deck, ligado: Boolean, inicio: Long, fim: Long) = motor.loop(deck.indice, ligado, inicio, fim)

    override fun mixerCanal(canal: Deck, estado: EstadoCanal) =
        motor.mixerCanal(canal.indice, estado.trim, estado.hi, estado.mid, estado.low, estado.filtro, estado.fader)

    override fun crossfader(nivel: Float) = motor.crossfader(nivel)
    override fun fone(preEscuta1: Boolean, preEscuta2: Boolean, master: Boolean) = motor.fone(preEscuta1, preEscuta2, master)
    override fun nivel(canal: Deck): Float = motor.nivel(canal.indice)
    override fun falhas(): Long = motor.falhas()
    override fun fimDeFaixa(deck: Deck): Boolean = motor.fimDeFaixa(deck.indice)
}

/** Porta de carga, cumprida pelo [CarregadorFaixa]. As respostas voltam como eventos na fila do controle. */
class PortaCargaAndroid(
    private val carregador: CarregadorFaixa,
    private val controle: EntradaControle,
) : PortaCarga {

    private val emCurso = arrayOfNulls<Carga>(2)
    private val pedidos = LongArray(2) { -1 }

    @Synchronized
    override fun carregar(deck: Deck, pedido: Long, caminhoAbsoluto: String, faixa: FaixaBiblioteca) {
        emCurso[deck.indice]?.cancelar()
        pedidos[deck.indice] = pedido
        emCurso[deck.indice] = carregador.carregar(caminhoAbsoluto, faixa, object : OuvinteCarga {
            override fun progresso(fracao: Float) =
                controle.enviar(CargaProgrediu(deck, pedido, fracao, Origem.SISTEMA, System.nanoTime()))

            override fun terminou(faixa: FaixaPronta) {
                terminar(deck, pedido)
                controle.enviar(CargaTerminou(deck, pedido, faixa.paraControle(), null, Origem.SISTEMA, System.nanoTime()))
            }

            override fun falhou(motivo: String) {
                terminar(deck, pedido)
                controle.enviar(CargaTerminou(deck, pedido, null, motivo, Origem.SISTEMA, System.nanoTime()))
            }
        })
    }

    @Synchronized
    override fun cancelar(deck: Deck) {
        emCurso[deck.indice]?.cancelar()
        emCurso[deck.indice] = null
    }

    @Synchronized
    private fun terminar(deck: Deck, pedido: Long) {
        if (pedidos[deck.indice] == pedido) emCurso[deck.indice] = null
    }
}

/** Leitura da biblioteca numa linha de carga própria. */
class PortaBibliotecaAndroid(
    private val fonte: FonteBiblioteca,
    private val linha: ExecutorService,
    private val controle: EntradaControle,
) : PortaBiblioteca {
    override fun ler(volume: Volume) {
        linha.execute {
            val evento = try {
                BibliotecaTerminou(volume, fonte.lerBiblioteca(volume), null, Origem.SISTEMA, System.nanoTime())
            } catch (e: Exception) {
                BibliotecaTerminou(volume, null, "${e.javaClass.simpleName}: ${e.message}", Origem.SISTEMA, System.nanoTime())
            }
            controle.enviar(evento)
        }
    }
}

/** O que só o Android faz: abrir telas do sistema. */
class PortaSistemaAndroid(private val context: Context, private val precisaReiniciar: () -> Boolean) : PortaSistema {
    override fun abrirTelaAcesso() {
        if (precisaReiniciar()) {
            // Reserva do reinício automático (D28): o acesso já existe, falta um processo novo.
            context.startActivity(
                Intent.makeRestartActivityTask(android.content.ComponentName(context, MainActivity::class.java)),
            )
            Runtime.getRuntime().exit(0)
            return
        }
        val pacote = Uri.parse("package:${context.packageName}")
        abrir(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, pacote))
            || abrir(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
    }

    override fun abrirTelaDesmontar() {
        // O app não desmonta sozinho (LB-07): abre a tela de armazenamento, onde o pendrive é ejetado.
        abrir(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)) || abrir(Intent(Settings.ACTION_SETTINGS))
    }

    private fun abrir(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: Exception) {
        false
    }
}
