package dev.gattiboni.mobiledj.midi

import dev.gattiboni.mobiledj.controle.ControleCanal
import dev.gattiboni.mobiledj.controle.Deck

/*
 * Forma do mapa de uma controladora (D27: o mapa é um dado, separado de quem o interpreta).
 * Kotlin puro. Os números ficam só na instância, em MapaSb3.kt.
 * Canal aqui é o nibble baixo do status, de 0 a 15 (o "canal 1" dos manuais é 0).
 */

/**
 * Sentido de um controle: qual ponta é o zero. **[A afinar]** na etapa 5, por controle.
 * Partida: [COMO_CHEGA] em todos.
 */
enum class Sentido { COMO_CHEGA, INVERTIDO }

enum class FuncaoBotao { PLAY, CUE, SYNC, KEY_LOCK, AUTO_LOOP, METADE, DOBRO, LOAD, CUE_FONE, MASTER_CUE }

/** Botão: nota no [canal]. [deck] nulo só no MASTER CUE. Com [temLuz], a mesma nota acende a luz. */
data class Botao(
    val canal: Int,
    val nota: Int,
    val funcao: FuncaoBotao,
    val deck: Deck?,
    val temLuz: Boolean,
)

/** Para onde vai o nível de um par de 14 bits. */
sealed interface AlvoContinuo {
    data class Pitch(val deck: Deck) : AlvoContinuo
    data class Canal(val canal: Deck, val controle: ControleCanal) : AlvoContinuo
    data object Crossfader : AlvoContinuo
}

/** Par de controles de 14 bits: [grosso] é o byte alto, [fino] o baixo. */
data class Par14(
    val canal: Int,
    val grosso: Int,
    val fino: Int,
    val alvo: AlvoContinuo,
    val sentido: Sentido = Sentido.COMO_CHEGA,
)

sealed interface AlvoRelativo {
    data class Jog(val deck: Deck) : AlvoRelativo
    data object Browse : AlvoRelativo
}

/**
 * Controle relativo: o passo é o desvio do valor em relação ao [centro], com volta em 128.
 * Com [Sentido.COMO_CHEGA], valor acima do centro dá passo positivo.
 */
data class Relativo(
    val canal: Int,
    val numero: Int,
    val alvo: AlvoRelativo,
    val centro: Int,
    val sentido: Sentido = Sentido.COMO_CHEGA,
)

/** Controle que age na própria controladora: o app descarta em silêncio. */
data class Ignorado(val canal: Int, val numero: Int)

/** Escada de luz de nível de um canal: controle [numero] no [canal], de 0 a [Mapa.escadaMax]. */
data class Escada(val canal: Int, val numero: Int, val deck: Deck)

data class Mapa(
    /** Trecho do nome do dispositivo MIDI, para escolher a controladora entre os USB. */
    val nomeDispositivo: String,
    val botoes: List<Botao>,
    val pares: List<Par14>,
    val relativos: List<Relativo>,
    val ignorados: List<Ignorado>,
    val escadas: List<Escada>,
    /** Valor da nota que quer dizer "solto". Qualquer outro aperta. */
    val valorSolto: Int,
    val luzAcesa: Int,
    val luzApagada: Int,
    val escadaMax: Int,
)
