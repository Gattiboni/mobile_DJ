package dev.gattiboni.bancada.t2

/*
 * Modelo da biblioteca, em Kotlin puro (sem classe do Android), para rodar em teste de JVM
 * e ser levado para o app depois.
 */

/** Uma faixa da biblioteca. Campo ausente no banco vira texto vazio (ou nulo, no BPM). */
data class Faixa(
    /** Caminho relativo à raiz do volume, com barra normal. */
    val caminho: String,
    val titulo: String = "",
    val artista: String = "",
    val album: String = "",
    val genero: String = "",
    /** Tom como veio do banco (notação musical). */
    val tomOriginal: String = "",
    /** Tom em Camelot (1A..12B); se o original estiver fora da tabela, é o original como veio. */
    val tomCamelot: String = "",
    /** BPM do banco; nulo se ausente ou ilegível. */
    val bpm: Double? = null,
    /** Duração como texto do banco (ex. 03:02.00). */
    val duracao: String = "",
    val comentario: String = "",
    /** Tipo do banco (ex. mp3, quicktime). */
    val tipo: String = "",
    /** Taxa de amostragem como texto do banco (ex. 44.1k). */
    val taxa: String = "",
) {
    /** Formato pela extensão do caminho: "mp3", "m4a" ou a extensão que vier. */
    val formato: String get() = caminho.substringAfterLast('.', "").lowercase()
}

/** Um crate: nome e caminhos das faixas, na ordem do arquivo. */
data class Crate(val nome: String, val caminhos: List<String>)

/**
 * Marcador do grid. Todos têm a posição em segundos. O último traz o BPM; os outros, o número de
 * batidas até o marcador seguinte.
 */
data class Marcador(val posicaoS: Float, val batidasAteProximo: Int? = null, val bpm: Float? = null)

data class Grid(val marcadores: List<Marcador>)

/** Resultado da leitura do grid de uma faixa. */
sealed class ResultadoGrid {
    data class Ok(val grid: Grid) : ResultadoGrid()
    data class SemGrid(val motivo: String) : ResultadoGrid()
    data class Erro(val motivo: String) : ResultadoGrid()
}

/** Resultado do leitor do banco. */
data class ResultadoBanco(
    /** Faixas já com os duplicados juntados, na ordem da primeira aparição do caminho. */
    val faixas: List<Faixa>,
    /** Registros `otrk` lidos. */
    val registros: Int,
    /** Registros descartados ao juntar duplicados. */
    val descartados: Int,
    /** Registros sem `pfil` (pulados). */
    val semCaminho: Int,
    /** Blocos cortados (tamanho além do fim) que foram pulados. */
    val truncados: Int,
    /** Campos não usados pelo leitor, por nome, com o número de ocorrências. */
    val camposIgnorados: Map<String, Int>,
)

/** Resultado do leitor de um crate. */
data class ResultadoCrate(val crate: Crate, val truncados: Int, val semCaminho: Int)

/** Biblioteca inteira lida de uma fonte. */
data class Biblioteca(
    val faixas: List<Faixa>,
    val crates: List<Crate>,
    val banco: ResultadoBanco,
    /** Blocos truncados somados de todos os crates. */
    val cratesTruncados: Int,
    /** Crates que não puderam ser lidos (nome e motivo). */
    val cratesComErro: List<Pair<String, String>>,
) {
    private val porCaminho: Map<String, Faixa> by lazy { faixas.associateBy { it.caminho } }
    fun faixa(caminho: String): Faixa? = porCaminho[caminho]

    /** Faixas com tom não vazio fora da tabela de Camelot. */
    val tonsForaDaTabela: List<Faixa> get() = faixas.filter { it.tomOriginal.isNotBlank() && Camelot.converter(it.tomOriginal) == null }
    val semTom: Int get() = faixas.count { it.tomOriginal.isBlank() }
}

/**
 * Ponto de extensão (D06): fonte de biblioteca. O Serato é a única implementação agora.
 * Outra fonte (pastas, rekordbox, OneLibrary) entraria como outra classe atrás desta interface.
 */
interface FonteBiblioteca {
    /** Nome curto da fonte, para tela e relatório. */
    val nome: String
    fun lerBiblioteca(): Biblioteca
    fun lerGrid(faixa: Faixa): ResultadoGrid
}
