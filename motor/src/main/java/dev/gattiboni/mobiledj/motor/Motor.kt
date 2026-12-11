package dev.gattiboni.mobiledj.motor

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger

/*
 * API pública do `:motor` (CONTRATO.md §4.3). Assinaturas congeladas na fase A: o `:faixa` usa
 * [AudioNativo] e o `:app` liga [Motor] à porta do controle. O corpo é da trilha motor.
 *
 * O motor não conhece Serato, MIDI nem tela (§2, regra 2). Decks e canais são 0 e 1.
 */

/**
 * Áudio de uma faixa em memória nativa (D32): estéreo, 16 bits, 44.100 Hz, intercalado.
 * Alocado pelo `:faixa` durante a carga e entregue ao motor por [Motor.instalar], que vira o dono.
 */
class AudioNativo private constructor(
    /** Endereço nativo (uso interno do motor). */
    internal val ponteiro: Long,
    val quadros: Long,
) {
    // LIVRE: de quem alocou. INSTALADO: do motor (que libera). LIBERADO: memória devolvida.
    private val estado = AtomicInteger(LIVRE)

    /**
     * Memória direta para escrever o PCM (quadros * 2 canais * 2 bytes, ordem nativa).
     * Válida até [liberar] ou até o motor liberar a faixa instalada.
     */
    fun buffer(): ByteBuffer {
        conferirLivre()
        return Nativo.buffer(ponteiro, Validacao.bytes(quadros)).order(ByteOrder.nativeOrder())
    }

    /** Escreve [quadrosNoBloco] quadros estéreo de [pcm] (intercalado) a partir de [quadroInicial]. */
    fun escrever(quadroInicial: Long, pcm: ShortArray, quadrosNoBloco: Int) {
        conferirLivre()
        Validacao.conferirEscrita(quadros, quadroInicial, pcm.size, quadrosNoBloco)
        if (quadrosNoBloco == 0) return
        Nativo.escrever(ponteiro, quadroInicial, pcm, quadrosNoBloco)
    }

    /** Libera a memória. Só para áudio nunca instalado num deck. Chamar duas vezes não faz nada. */
    fun liberar() {
        if (estado.compareAndSet(LIVRE, LIBERADO)) Nativo.liberar(ponteiro)
    }

    /** Passa a posse ao motor. false se já foi instalado ou liberado. */
    internal fun entregarAoMotor(): Boolean = estado.compareAndSet(LIVRE, INSTALADO)

    private fun conferirLivre() {
        check(estado.get() == LIVRE) { "áudio já instalado num deck ou liberado" }
    }

    companion object {
        private const val LIVRE = 0
        private const val INSTALADO = 1
        private const val LIBERADO = 2

        /**
         * Aloca espaço para [quadros] quadros estéreo. Nulo se não couber na memória (§6).
         * Também nulo para [quadros] menor que 1 ou maior que um ByteBuffer direto comporta
         * (cerca de 3 h 22 min). A memória nasce zerada (silêncio).
         */
        fun alocar(quadros: Long): AudioNativo? {
            if (!Validacao.alocavel(quadros)) return null
            val p = Nativo.alocar(quadros)
            return if (p == 0L) null else AudioNativo(p, quadros)
        }
    }
}

/** Leitura da posição de um deck. Objeto mutável, reaproveitado: nenhuma alocação por leitura. */
class PosicaoDeck {
    /** Posição em quadros no instante em que o pedaço foi entregue à saída. */
    @JvmField var quadro: Double = 0.0

    /** Instante da medição, CLOCK_MONOTONIC em ns (o mesmo de System.nanoTime). 0 sem medição. */
    @JvmField var instanteNs: Long = 0

    @JvmField var andamento: Double = 1.0
    @JvmField var tocando: Boolean = false
}

/**
 * Os comandos e as leituras da §4.3, exatamente. Cada comando vale a partir do pedaço seguinte.
 * Comandos vêm da linha de controle (uma só). Leituras podem vir de qualquer linha, sem travar o áudio.
 * Níveis do mixer de 0 a 1, como chegam da SB3; o motor converte em ganho e frequência.
 */
class Motor {
    init {
        // Aplica os valores [A afinar] e prepara os esticadores dos dois decks (aloca; fora do áudio).
        check(Nativo.iniciar(Afinar.configNativa())) { "motor nativo não iniciou" }
    }

    fun abrirSaida(dispositivo: Int): Boolean = Nativo.abrirSaida(dispositivo)

    /** Fecha a saída. Os decks ficam pausados onde estavam (§6): o DJ dá play quando a saída reabrir. */
    fun fecharSaida() {
        Nativo.fecharSaida()
    }

    /** O motor vira dono de [audio]. O áudio anterior do deck é liberado depois que o áudio largou dele. */
    fun instalar(deck: Int, audio: AudioNativo) {
        val d = Validacao.deck(deck)
        check(audio.entregarAoMotor()) { "áudio já instalado num deck ou liberado" }
        Nativo.instalar(d, audio.ponteiro, audio.quadros)
    }

    fun tirar(deck: Int) {
        Nativo.tirar(Validacao.deck(deck))
    }

    fun tocar(deck: Int, tocando: Boolean) {
        Nativo.tocar(Validacao.deck(deck), tocando)
    }

    fun irPara(deck: Int, quadro: Long) {
        Nativo.irPara(Validacao.deck(deck), Validacao.quadro(quadro))
    }

    fun andamento(deck: Int, fator: Double) {
        Nativo.andamento(Validacao.deck(deck), Validacao.andamento(fator))
    }

    fun keyLock(deck: Int, ligado: Boolean) {
        Nativo.keyLock(Validacao.deck(deck), ligado)
    }

    /** Loop inválido (início negativo, fim não depois do início) vale como loop desligado. */
    fun loop(deck: Int, ligado: Boolean, inicio: Long, fim: Long) {
        val d = Validacao.deck(deck)
        if (ligado && Validacao.loopValido(inicio, fim)) Nativo.loop(d, true, inicio, fim)
        else Nativo.loop(d, false, 0, 0)
    }

    fun mixerCanal(canal: Int, trim: Float, hi: Float, mid: Float, low: Float, filtro: Float, fader: Float) {
        Nativo.mixerCanal(
            Validacao.deck(canal),
            Conversoes.trimGanho(trim),
            Conversoes.eqGanho(hi),
            Conversoes.eqGanho(mid),
            Conversoes.eqGanho(low),
            Conversoes.filtroTipo(filtro),
            Conversoes.filtroFrequenciaHz(filtro),
            Conversoes.faderGanho(fader),
        )
    }

    fun crossfader(nivel: Float) {
        Nativo.crossfader(Conversoes.crossfaderGanho1(nivel), Conversoes.crossfaderGanho2(nivel))
    }

    fun fone(preEscuta1: Boolean, preEscuta2: Boolean, master: Boolean) {
        Nativo.fone(preEscuta1, preEscuta2, master)
    }

    /**
     * Posição no fim do último pedaço, com o instante em que esse pedaço foi entregue à saída.
     * O quadro que soa no instante T é quadro + (T - instanteNs - latenciaSaidaNs()) * andamento * 44.100 / 1e9.
     * Com um ir para ainda não aplicado, devolve o destino, com o instante de agora.
     */
    fun lerPosicao(deck: Int, destino: PosicaoDeck) {
        Nativo.lerPosicao(Validacao.deck(deck), destino)
    }

    /** Latência informada pelo AAudio, contada da entrega do pedaço até ele soar. 0 sem saída aberta. */
    fun latenciaSaidaNs(): Long = Nativo.latenciaSaidaNs()

    /** Depois da equalização e do filtro, antes do fader, de 0 a 1 em escala de dB (Afinar.NIVEL_PISO_DB). */
    fun nivel(canal: Int): Float = Conversoes.nivelDoPico(Nativo.pico(Validacao.deck(canal)))

    fun falhas(): Long = Nativo.falhas()
    fun fimDeFaixa(deck: Int): Boolean = Nativo.fimDeFaixa(Validacao.deck(deck))

    companion object {
        init {
            Nativo.carregar()
        }

        @JvmStatic
        external fun versaoNativa(): Int
    }
}
