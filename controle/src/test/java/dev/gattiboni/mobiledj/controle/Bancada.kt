package dev.gattiboni.mobiledj.controle

import dev.gattiboni.mobiledj.biblioteca.BibliotecaLida
import dev.gattiboni.mobiledj.biblioteca.ContagensLeitura
import dev.gattiboni.mobiledj.biblioteca.Crate
import dev.gattiboni.mobiledj.biblioteca.FaixaBiblioteca
import dev.gattiboni.mobiledj.biblioteca.Volume

/*
 * Portas falsas e atalhos para os testes. Nada de sleep: o relógio é a variável [Bancada.agora].
 */

class AudioFalso(override val quadros: Long) : AudioDaFaixa {
    var liberacoes = 0
    override fun liberar() {
        liberacoes++
    }
}

class MotorFalso : PortaMotor {
    val comandos = mutableListOf<String>()
    val posicao = DoubleArray(2)
    val tocando = BooleanArray(2)
    val andamento = DoubleArray(2) { 1.0 }
    val keyLock = BooleanArray(2)
    val loop = arrayOfNulls<Triple<Boolean, Long, Long>>(2)
    val instalada = arrayOfNulls<FaixaCarregada>(2)
    val mixer = arrayOfNulls<EstadoCanal>(2)
    var crossfader: Float? = null
    var fone: Triple<Boolean, Boolean, Boolean>? = null
    var saidaAberta = false
    var dispositivoAberto: Int? = null
    var abrirDevolve = true
    val niveis = FloatArray(2)
    var leiturasNivel = 0
    var falhasAcumuladas = 0L
    val fim = BooleanArray(2)

    /** Instante devolvido na medição; 0 = sem extrapolação. */
    var instanteMedida = 0L

    override fun lerPosicao(deck: Deck, destino: PosicaoMedida) {
        destino.quadro = posicao[deck.indice]
        destino.instanteNs = instanteMedida
        destino.andamento = andamento[deck.indice]
        destino.tocando = tocando[deck.indice]
    }

    override fun latenciaSaidaNs(): Long = 0
    override fun abrirSaida(dispositivo: Int): Boolean {
        comandos += "abrirSaida($dispositivo)"
        saidaAberta = abrirDevolve
        if (abrirDevolve) dispositivoAberto = dispositivo
        return abrirDevolve
    }

    override fun fecharSaida() {
        comandos += "fecharSaida"
        saidaAberta = false
        dispositivoAberto = null
    }

    override fun instalar(deck: Deck, faixa: FaixaCarregada) {
        comandos += "instalar(${deck.name})"
        instalada[deck.indice] = faixa
        posicao[deck.indice] = 0.0
        tocando[deck.indice] = false
        fim[deck.indice] = false
    }

    override fun tirar(deck: Deck) {
        comandos += "tirar(${deck.name})"
        instalada[deck.indice] = null
    }

    override fun tocar(deck: Deck, tocando: Boolean) {
        comandos += "tocar(${deck.name},$tocando)"
        this.tocando[deck.indice] = tocando
    }

    override fun irPara(deck: Deck, quadro: Long) {
        comandos += "irPara(${deck.name},$quadro)"
        posicao[deck.indice] = quadro.toDouble()
        fim[deck.indice] = false
    }

    override fun andamento(deck: Deck, fator: Double) {
        comandos += "andamento(${deck.name})"
        andamento[deck.indice] = fator
    }

    override fun keyLock(deck: Deck, ligado: Boolean) {
        comandos += "keyLock(${deck.name},$ligado)"
        keyLock[deck.indice] = ligado
    }

    override fun loop(deck: Deck, ligado: Boolean, inicio: Long, fim: Long) {
        comandos += "loop(${deck.name},$ligado,$inicio,$fim)"
        loop[deck.indice] = Triple(ligado, inicio, fim)
    }

    override fun mixerCanal(canal: Deck, estado: EstadoCanal) {
        comandos += "mixerCanal(${canal.name})"
        mixer[canal.indice] = estado
    }

    override fun crossfader(nivel: Float) {
        comandos += "crossfader"
        crossfader = nivel
    }

    override fun fone(preEscuta1: Boolean, preEscuta2: Boolean, master: Boolean) {
        comandos += "fone"
        fone = Triple(preEscuta1, preEscuta2, master)
    }

    override fun nivel(canal: Deck): Float {
        leiturasNivel++
        return niveis[canal.indice]
    }

    override fun falhas(): Long = falhasAcumuladas
    override fun fimDeFaixa(deck: Deck): Boolean = fim[deck.indice]
}

data class PedidoCarga(val deck: Deck, val pedido: Long, val caminho: String, val faixa: FaixaBiblioteca)

class CargaFalsa : PortaCarga {
    val pedidos = mutableListOf<PedidoCarga>()
    val cancelados = mutableListOf<Deck>()
    override fun carregar(deck: Deck, pedido: Long, caminhoAbsoluto: String, faixa: FaixaBiblioteca) {
        pedidos += PedidoCarga(deck, pedido, caminhoAbsoluto, faixa)
    }

    override fun cancelar(deck: Deck) {
        cancelados += deck
    }
}

class LeitorFalso : PortaBiblioteca {
    val lidos = mutableListOf<Volume>()
    override fun ler(volume: Volume) {
        lidos += volume
    }
}

class SistemaFalso : PortaSistema {
    var telasAcesso = 0
    var telasDesmontar = 0
    override fun abrirTelaAcesso() {
        telasAcesso++
    }

    override fun abrirTelaDesmontar() {
        telasDesmontar++
    }
}

/** 120 BPM: 22.050 quadros por batida. */
const val BPM_A = 120.0
const val QPB_A = 22_050.0

/** Bancada de teste: um controle com portas falsas e atalhos para os eventos. */
class Bancada {
    var agora = 1_000_000_000L
    val motor = MotorFalso()
    val carga = CargaFalsa()
    val leitor = LeitorFalso()
    val sistema = SistemaFalso()
    val publicados = mutableListOf<Retrato>()
    val controle = Controle(motor, carga, leitor, sistema) { agora }.also { c ->
        c.assinar { publicados += it }
    }

    val r: Retrato get() = controle.retrato
    fun deck(d: Deck) = r.deck(d)
    fun luz(d: Deck) = r.luzes.deck(d)

    val PEN = Volume("/storage/PEN", "PEN")
    val faixas = listOf(
        FaixaBiblioteca("musica/a.mp3", titulo = "Alfa", artista = "X", tomCamelot = "8A", bpmBanco = 120.0, duracaoS = 300.0),
        FaixaBiblioteca("musica/b.m4a", titulo = "Bravo", artista = "Y", tomCamelot = "1B", bpmBanco = 124.0, duracaoS = 200.0),
        FaixaBiblioteca("musica/c.mp3", titulo = "Charlie", artista = "Z", tomCamelot = "", bpmBanco = null, duracaoS = 100.0),
    )
    val crates = listOf(Crate("Abertura", listOf("musica/c.mp3", "musica/a.mp3")), Crate("Pico", listOf("musica/b.m4a")))

    fun e(ev: Evento) = controle.tratar(ev)
    fun tique() = e(Tique(Origem.SISTEMA, agora))

    // ---- deck
    fun play(d: Deck = Deck.UM) = e(PlayApertado(d, Origem.SB3, agora))
    fun cue(d: Deck = Deck.UM) = e(CueApertado(d, Origem.SB3, agora))
    fun cueSolto(d: Deck = Deck.UM) = e(CueSolto(d, Origem.SB3, agora))
    fun sync(d: Deck) = e(SyncApertado(d, Origem.SB3, agora))
    fun desligarSync(d: Deck) = e(SyncDesligarTocado(d, Origem.TELA, agora))
    fun keyLock(d: Deck = Deck.UM) = e(KeyLockApertado(d, Origem.SB3, agora))
    fun autoLoop(d: Deck = Deck.UM) = e(AutoLoopApertado(d, Origem.SB3, agora))
    fun metade(d: Deck = Deck.UM) = e(LoopMetadeApertado(d, Origem.SB3, agora))
    fun dobro(d: Deck = Deck.UM) = e(LoopDobroApertado(d, Origem.SB3, agora))
    fun load(d: Deck = Deck.UM) = e(LoadApertado(d, Origem.SB3, agora))
    fun pitch(d: Deck, nivel: Float) = e(PitchMudou(d, nivel, Origem.SB3, agora))
    fun jog(d: Deck, passos: Int) = e(JogGirou(d, passos, Origem.SB3, agora))

    // ---- sistema
    fun sb3(disp: Int? = 7) = e(Sb3AudioMudou(disp, Origem.SISTEMA, agora))
    fun volumes(vararg v: VolumeEncontrado) = e(VolumesMudaram(v.toList(), Origem.SISTEMA, agora))
    fun acesso(c: Boolean) = e(AcessoArquivosMudou(c, Origem.SISTEMA, agora))
    fun bibliotecaLida(v: Volume = PEN, faixas: List<FaixaBiblioteca> = this.faixas, pulados: Int = 0) =
        e(BibliotecaTerminou(v, BibliotecaLida(v, faixas, crates, ContagensLeitura(faixas.size, crates.size, pulados)), null, Origem.SISTEMA, agora))

    /** Pendrive com biblioteca lido, sem seleção. */
    fun pendriveLido() {
        acesso(true)
        volumes(VolumeEncontrado(PEN, true))
        bibliotecaLida()
    }

    fun faixaCarregada(
        quadros: Long = 44_100L * 300,
        grid: GridDeck? = GridDeck(0.0, BPM_A),
        dados: FaixaBiblioteca = faixas[0],
    ) = FaixaCarregada(AudioFalso(quadros), grid, OndaDetalhada(735, FloatArray(4), FloatArray(4), FloatArray(4)), FloatArray(4), dados)

    /**
     * Prepara tudo e carrega uma faixa no deck: SB3 de áudio aberta, pendrive lido, linha 0
     * selecionada, LOAD e carga terminada. Devolve a faixa carregada.
     */
    fun carregar(d: Deck = Deck.UM, faixa: FaixaCarregada = faixaCarregada()): FaixaCarregada {
        if (!motor.saidaAberta) sb3()
        if (r.app.volumeLido == null) pendriveLido()
        if (r.app.selecionada < 0) e(LinhaTocada(0, Origem.TELA, agora))
        load(d)
        val p = carga.pedidos.last()
        e(CargaTerminou(d, p.pedido, faixa, null, Origem.SISTEMA, agora))
        return faixa
    }

    /** Simula o motor ter andado até [quadro] (deck tocando). */
    fun andou(d: Deck, quadro: Double) {
        motor.posicao[d.indice] = quadro
    }
}
