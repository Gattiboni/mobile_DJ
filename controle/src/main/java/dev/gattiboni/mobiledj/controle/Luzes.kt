package dev.gattiboni.mobiledj.controle

/*
 * Luzes desejadas (CONTRATO.md §3.5). Congelado no fim da fase A.
 * O controle publica junto do retrato; o `:midi` manda só o que mudou e reenvia tudo quando a SB3 entra.
 * 1/2X e 2X não têm luz (D27).
 */

/** Luzes de um deck e do canal do mesmo número. */
data class LuzesDeck(
    val play: Boolean = false,
    val cue: Boolean = false,
    val sync: Boolean = false,
    val keyLock: Boolean = false,
    val autoLoop: Boolean = false,
    val load: Boolean = false,
    /** CUE de fone do canal. */
    val cueFone: Boolean = false,
    /** Escada de nível do canal, de 0 a 1 (depois da equalização, antes do fader). */
    val nivel: Float = 0f,
)

data class Luzes(
    val decks: List<LuzesDeck> = listOf(LuzesDeck(), LuzesDeck()),
    val masterCue: Boolean = false,
) {
    fun deck(d: Deck): LuzesDeck = decks[d.indice]
}
