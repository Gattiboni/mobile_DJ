package dev.gattiboni.mobiledj.controle

import dev.gattiboni.mobiledj.biblioteca.Coluna
import dev.gattiboni.mobiledj.biblioteca.Crate
import dev.gattiboni.mobiledj.biblioteca.FaixaBiblioteca
import dev.gattiboni.mobiledj.biblioteca.Sentido
import dev.gattiboni.mobiledj.biblioteca.Volume

/*
 * Estado publicado pelo controle (CONTRATO.md §3.2 e §3.3). Congelado no fim da fase A.
 * Tudo aqui é imutável: a tela e o MIDI só leem.
 */

/** Quadros por segundo dentro do app (§1). */
const val QUADROS_POR_SEGUNDO = 44_100

/** Deck 1 (em cima, lado esquerdo da SB3) e deck 2. O canal do mixer tem o número do deck. */
enum class Deck(val indice: Int) {
    UM(0), DOIS(1);

    val outro: Deck get() = if (this == UM) DOIS else UM
}

/** Situação de um deck (§3.3). */
enum class Situacao { VAZIO, CARREGANDO, PAUSADO, TOCANDO, PREVIA_CUE }

/** Tamanho do auto loop: potências de 2, de 1/8 a 32 batidas (DK-06). */
enum class TamanhoLoop(val batidas: Double, val rotulo: String) {
    OITAVO(0.125, "1/8"), QUARTO(0.25, "1/4"), MEIO(0.5, "1/2"), UM(1.0, "1"), DOIS(2.0, "2"),
    QUATRO(4.0, "4"), OITO(8.0, "8"), DEZESSEIS(16.0, "16"), TRINTA_E_DOIS(32.0, "32");

    /** Metade; no mínimo devolve ele mesmo. */
    fun metade(): TamanhoLoop = entries[maxOf(0, ordinal - 1)]

    /** Dobro; no máximo devolve ele mesmo. */
    fun dobro(): TamanhoLoop = entries[minOf(entries.size - 1, ordinal + 1)]

    companion object {
        /** Tamanho de partida (decisão 3 do Alan). */
        val PARTIDA = QUATRO
    }
}

/**
 * Áudio da faixa em memória nativa (D32), visto pelo controle como opaco.
 * Quem cumpre é o `:app`, embrulhando o áudio do `:motor`.
 *
 * Posse: depois de [PortaMotor.instalar], o motor é o dono e libera ao tirar ou trocar a faixa,
 * só depois que o áudio largou dela (§2). Faixa que nunca foi instalada (carga descartada) é
 * liberada pelo controle com [liberar].
 */
interface AudioDaFaixa {
    /** Quadros estéreo a 44.100 Hz. */
    val quadros: Long

    /** Só para áudio que nunca foi instalado num deck. Chamar duas vezes não faz nada. */
    fun liberar()
}

/** Grid do deck (§3.2): primeira batida em quadros, já com a correção do formato (D30), e o BPM. */
data class GridDeck(val primeiraBatida: Double, val bpm: Double) {
    val quadrosPorBatida: Double get() = QUADROS_POR_SEGUNDO * 60.0 / bpm
}

/**
 * Onda detalhada (§3.2): três séries de amplitude, [colunasPorSegundo] colunas por segundo
 * (735 no contrato), cortes em 200 e 2.000 Hz. Amplitude em fração do fundo de escala (0 a 1).
 */
class OndaDetalhada(
    val colunasPorSegundo: Int,
    val grave: FloatArray,
    val medio: FloatArray,
    val agudo: FloatArray,
) {
    val colunas: Int get() = grave.size
}

/** Faixa carregada (§3.2): o que um deck precisa para tocar e a tela para desenhar. */
class FaixaCarregada(
    val audio: AudioDaFaixa,
    /** Nulo se a faixa não tem grid (LB-06). */
    val grid: GridDeck?,
    val onda: OndaDetalhada,
    /** Visão geral: uma série de amplitude (0 a 1), número fixo de colunas para a faixa inteira. */
    val visaoGeral: FloatArray,
    val dados: FaixaBiblioteca,
) {
    val quadros: Long get() = audio.quadros
}

/** Estado de um deck (§3.3). A posição de reprodução não faz parte: a tela lê do motor (§4.4). */
data class EstadoDeck(
    val situacao: Situacao = Situacao.VAZIO,
    /** De 0 a 1, só com [Situacao.CARREGANDO]. */
    val progressoCarga: Float = 0f,
    /** Faixa que está carregando, para o cabeçalho mostrar o nome durante a carga. */
    val faixaCarregando: FaixaBiblioteca? = null,
    /** Faixa carregada, ou nulo. Durante uma carga nova, segue a anterior até a nova entrar. */
    val faixa: FaixaCarregada? = null,
    val temGrid: Boolean = false,
    val pontoCue: Long = 0,
    val loopLigado: Boolean = false,
    /** Início e fim do loop em quadros; valem com o loop ligado. */
    val loopInicio: Long = 0,
    val loopFim: Long = 0,
    /** Tamanho escolhido; vale mesmo com o loop desligado. É também o tamanho do loop ligado. */
    val tamanhoLoop: TamanhoLoop = TamanhoLoop.PARTIDA,
    /** Porcentagem, de -8 a +8. */
    val pitch: Double = 0.0,
    /** Fator realmente aplicado: pitch ou sync, mais o empurrão do jog. */
    val andamentoEfetivo: Double = 1.0,
    val keyLock: Boolean = true,
    val sync: Boolean = false,
    /**
     * BPM original vezes o andamento base: o do pitch ou o do sync, sem o empurrão do jog (o visor
     * não mexe quando o jog gira). Nulo sem grid. O empurrão está só no [andamentoEfetivo].
     */
    val bpmAtual: Double? = null,
)

/** Os seis controles de um canal do mixer. */
enum class ControleCanal { TRIM, HI, MID, LOW, FILTRO, FADER }

/** Estado de um canal do mixer. Níveis de 0 a 1, como chegam; o motor converte em ganho. */
data class EstadoCanal(
    val trim: Float = 0.5f,
    val hi: Float = 0.5f,
    val mid: Float = 0.5f,
    val low: Float = 0.5f,
    val filtro: Float = 0.5f,
    /** Valor seguro de partida: fechado (§5.3). */
    val fader: Float = 0f,
    val preEscuta: Boolean = false,
)

/** Estado do mixer (§3.3). */
data class EstadoMixer(
    val canais: List<EstadoCanal> = listOf(EstadoCanal(), EstadoCanal()),
    val crossfader: Float = 0.5f,
    val masterNoFone: Boolean = false,
) {
    fun canal(d: Deck): EstadoCanal = canais[d.indice]
}

/** Volume montado e se ele tem biblioteca do Serato. */
data class VolumeEncontrado(val volume: Volume, val temBiblioteca: Boolean)

/** Aviso curto da tela ("recusa", erro de carga). [id] cresce a cada aviso novo. */
data class Aviso(val id: Long, val texto: String)

/** Ordenação da tabela (LB-04). Nula na [EstadoApp.ordenacao] quando vale a ordem do crate. */
data class Ordenacao(val coluna: Coluna, val sentido: Sentido)

/** Índice de crate que quer dizer "Todas as faixas" (LB-02). */
const val TODAS_AS_FAIXAS = -1

/** Estado do app (§3.3), com o que a biblioteca da tela precisa. */
data class EstadoApp(
    val sb3Audio: Boolean = false,
    val sb3Midi: Boolean = false,
    val acessoArquivos: Boolean = false,
    /** Volumes montados agora. */
    val volumes: List<VolumeEncontrado> = emptyList(),
    /** A tela mostra a lista de volumes para escolher (LB-01 com mais de um). */
    val escolhendoVolume: Boolean = false,
    /** Volume cuja biblioteca está sendo lida, ou nulo. */
    val lendoVolume: Volume? = null,
    /** Volume lido (nome na faixa de estado), ou nulo. */
    val volumeLido: Volume? = null,
    /** Contagens da última leitura, para mostrar registros pulados. */
    val registrosPulados: Int = 0,
    /** Crates na ordem do Serato. "Todas as faixas" não está aqui: a tela põe no alto. */
    val crates: List<Crate> = emptyList(),
    /** Índice em [crates], ou [TODAS_AS_FAIXAS]. */
    val crateAberto: Int = TODAS_AS_FAIXAS,
    val ordenacao: Ordenacao? = null,
    /** Linhas da tabela, já na ordem mostrada (crate aberto e ordenação aplicados). */
    val linhas: List<FaixaBiblioteca> = emptyList(),
    /** Índice em [linhas] da linha selecionada, ou -1. */
    val selecionada: Int = -1,
    /** LB-07: o app largou o pendrive e mostra "pode tirar". */
    val podeTirar: Boolean = false,
    val falhasAudio: Long = 0,
    val aviso: Aviso? = null,
)

/** Retrato imutável publicado a cada mudança (§3.3 e §3.5). [versao] cresce a cada retrato. */
data class Retrato(
    val versao: Long = 0,
    val decks: List<EstadoDeck> = listOf(EstadoDeck(), EstadoDeck()),
    val mixer: EstadoMixer = EstadoMixer(),
    val app: EstadoApp = EstadoApp(),
    val luzes: Luzes = Luzes(),
) {
    fun deck(d: Deck): EstadoDeck = decks[d.indice]
}
