package dev.gattiboni.bancada.t4

/**
 * HIPÓTESES, NÃO FATOS. Vêm da tabela da Pioneer lida com defeito (instrução, seção 1).
 *
 * Únicos usos permitidos (critério anti-contaminação, seção 5 da instrução):
 *  1. rótulo de ajuda na tela da captura ([rotulo]);
 *  2. luz que a captura não tem (item 2.2): [luzBotao] e [luzNivel], e o resultado vai marcado
 *     com fonte "hipotese" no mapa.
 * Mapa.kt e Classificador.kt NÃO podem referenciar este arquivo.
 */
object Hipoteses {

    private const val CANAL_MIXER = 7

    private fun canalDeck(id: String): Int? = when {
        id.startsWith("d1.") || id.startsWith("m1.") -> 1
        id.startsWith("d2.") || id.startsWith("m2.") -> 2
        else -> null
    }

    private val notas = mapOf("play" to 0x0B, "cue" to 0x0C, "sync" to 0x58)

    /** Texto de ajuda para a tela. Vazio quando a hipótese não diz nada do controle. */
    fun rotulo(id: String): String {
        val canal = canalDeck(id)
        val sufixo = id.substringAfter('.')
        notas[sufixo]?.let { return "hipótese da lista: nota ${hex(it)} no canal $canal" }
        return when {
            sufixo == "tempo" -> "hipótese da lista: controles 0x00 e 0x20 no canal $canal, 14 bits"
            sufixo == "jog.topo" || sufixo == "jog.borda" -> "hipótese da lista: controle 0x21, relativo em torno de 0x40, canal $canal"
            sufixo == "jog.toque" -> "hipótese da lista: nota 0x36 no canal $canal"
            sufixo == "filter" -> "hipótese da lista: controles 0x17 e 0x18, 14 bits"
            id.startsWith("m") && canal != null -> "hipótese da lista: mixer no canal $CANAL_MIXER"
            id == "m.browse" -> "hipótese da lista: canal $CANAL_MIXER (visto em 07/12: B6 40 7F e B6 40 01)"
            id == "m.crossfader" || id == "m.mastercue" -> "hipótese da lista: mixer no canal $CANAL_MIXER"
            else -> ""
        }
    }

    /** Luz de botão pela hipótese: mesma nota do botão, 0x7F acende, 0x00 apaga. Null se a hipótese não cobre. */
    fun luzBotao(id: String): Pair<List<Int>, List<Int>>? {
        val canal = canalDeck(id) ?: return null
        if (!id.startsWith("d")) return null
        val nota = notas[id.substringAfter('.')] ?: return null
        val status = 0x90 or (canal - 1)
        return listOf(status, nota, 0x7F) to listOf(status, nota, 0x00)
    }

    /** Número de controle da luz de nível pela hipótese. */
    const val NUMERO_LUZ_NIVEL = 0x02

    /** Canal da luz de nível pela hipótese (o do deck). */
    fun canalLuzNivel(deck: Int): Int = deck
}
