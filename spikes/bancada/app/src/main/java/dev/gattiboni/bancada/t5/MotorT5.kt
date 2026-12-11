package dev.gattiboni.bancada.t5

import dev.gattiboni.bancada.comum.SaidaUsb

/**
 * Lado Kotlin do motor nativo do T5 (app/src/main/cpp/t5, libt5.so).
 * Dois decks: A (índice 0) no master, B (índice 1) no fone. Modos: [DESLIGADO], [BUNGEE], [SIGNALSMITH].
 * Os números da medição vêm da função de áudio nativa, por variáveis atômicas.
 */
object MotorT5 {

    const val DESLIGADO = 0
    const val BUNGEE = 1
    const val SIGNALSMITH = 2
    val NOMES_MODO = arrayOf("Desligado", "Bungee", "Signalsmith")

    init {
        // A libcomum (a saída USB) vem antes: a libt5 depende dela. Chamar um método (e não uma
        // constante, que o compilador copia) garante que o objeto SaidaUsb carregou a libcomum.
        SaidaUsb.aberta()
        System.loadLibrary("t5")
    }

    /** Cria e prepara as bibliotecas dos dois decks (demora: chame fora da linha de interface). */
    fun iniciar(): String = nIniciar()

    /** Abre a saída comum com o preenchimento do T5. Texto começa com "ERRO" se falhou. */
    fun abrir(dispositivo: Int): String = nAbrir(dispositivo)
    fun fechar() = nFechar()

    /** Copia a faixa (16 bits, 44.100 Hz, 1 ou 2 canais) para o deck. Devolve os bytes ocupados, ou < 0. */
    fun carregar(deck: Int, pcm: ShortArray, canais: Int): Long = nCarregar(deck, pcm, canais)
    fun descarregarTudo() = nDescarregarTudo()

    fun tocar(deck: Int, tocar: Boolean) = nTocar(deck, tocar)
    fun inicio(deck: Int) = nInicio(deck)
    fun modo(deck: Int, modo: Int): Boolean = nModo(deck, modo)
    fun andamento(deck: Int, andamento: Double) = nAndamento(deck, andamento)
    fun somar(somar: Boolean) = nSomar(somar)

    /** Bytes ocupados pelas duas faixas na memória nativa. */
    fun memoria(): Long = nMemoria()

    /** [0] posição em quadros, [1] tocando (0/1), [2] tempo acumulado no deck em ns. */
    fun deck(deck: Int): LongArray = LongArray(3).also { nDeck(deck, it) }

    /** Latência declarada pela biblioteca em uso no deck, em quadros; < 0 no desligado ou sem dado. */
    fun latenciaQuadros(deck: Int): Double = nLatencia(deck)

    /** [0] chamadas, [1] soma ns, [2] soma quadros, [3] último pedaço, [4] máximo exato ns. */
    fun contadores(): LongArray = LongArray(5).also { nContadores(it) }

    /** Zera o máximo exato e devolve o anterior, em ns. */
    fun zerarMaximo(): Long = nZerarMaximo()

    val caixas: Int by lazy { nCaixas() }

    /** Copia o histograma acumulado do tempo por pedaço; devolve a largura da caixa em ns. */
    fun histograma(saida: IntArray): Long = nHistograma(saida)

    @JvmStatic private external fun nIniciar(): String
    @JvmStatic private external fun nAbrir(dispositivo: Int): String
    @JvmStatic private external fun nFechar()
    @JvmStatic private external fun nCarregar(deck: Int, pcm: ShortArray, canais: Int): Long
    @JvmStatic private external fun nDescarregarTudo()
    @JvmStatic private external fun nTocar(deck: Int, tocar: Boolean)
    @JvmStatic private external fun nInicio(deck: Int)
    @JvmStatic private external fun nModo(deck: Int, modo: Int): Boolean
    @JvmStatic private external fun nAndamento(deck: Int, andamento: Double)
    @JvmStatic private external fun nSomar(somar: Boolean)
    @JvmStatic private external fun nMemoria(): Long
    @JvmStatic private external fun nDeck(deck: Int, saida: LongArray)
    @JvmStatic private external fun nLatencia(deck: Int): Double
    @JvmStatic private external fun nContadores(saida: LongArray)
    @JvmStatic private external fun nZerarMaximo(): Long
    @JvmStatic private external fun nHistograma(saida: IntArray): Long
    @JvmStatic private external fun nCaixas(): Int
}
