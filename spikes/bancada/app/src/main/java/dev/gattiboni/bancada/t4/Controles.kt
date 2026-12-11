package dev.gattiboni.bancada.t4

// Kotlin puro. A lista de controles do T4 fica TODA aqui: um item por controle físico da SB3 citado
// por uma função de docs/ESCOPO.md (versão 1.4), para os dois decks e o mixer. Nenhum número MIDI aqui.

/** Em que passo da tela o controle é tratado. */
enum class Passo(val chave: String) {
    /** Captura guiada (2.1). */
    CAPTURA("captura"),
    /** MASTER LEVEL e HEADPHONES LEVEL, com o tom ligado (2.3). */
    VOLUME("volume"),
    /** LEDs de nível: só saída, testados no passo das luzes (2.2). */
    LUZ_NIVEL("luz_nivel"),
}

/**
 * @param id chave estável no mapa e no relatório.
 * @param funcao código da função no escopo (DK-01, MX-03...).
 * @param nome como está impresso na controladora.
 * @param deck 1 ou 2 (deck ou canal do mixer); null para o que é do mixer como um todo.
 * @param testarLuz botão que entra no teste das luzes (2.2).
 */
data class ItemControle(
    val id: String,
    val funcao: String,
    val nome: String,
    val deck: Int?,
    val passo: Passo,
    val instrucao: String,
    val testarLuz: Boolean = false,
) {
    val onde: String get() = when {
        deck == null -> "mixer"
        id.startsWith("m") -> "canal $deck"
        else -> "deck $deck"
    }
}

object Controles {

    val LISTA: List<ItemControle> = buildList {
        for (d in 1..2) {
            val p = "d$d"
            add(ItemControle("$p.play", "DK-01", "PLAY/PAUSE", d, Passo.CAPTURA, "Aperte e solte PLAY/PAUSE do deck $d", testarLuz = true))
            add(ItemControle("$p.cue", "DK-02", "CUE", d, Passo.CAPTURA, "Aperte e solte CUE do deck $d", testarLuz = true))
            add(ItemControle("$p.sync", "DK-03", "SYNC", d, Passo.CAPTURA, "Aperte e solte SYNC do deck $d", testarLuz = true))
            add(ItemControle("$p.tempo", "DK-04", "TEMPO", d, Passo.CAPTURA, "Leve o fader TEMPO do deck $d de ponta a ponta, devagar"))
            add(ItemControle("$p.keylock", "DK-05", "KEY LOCK", d, Passo.CAPTURA, "Aperte e solte KEY LOCK do deck $d", testarLuz = true))
            add(ItemControle("$p.autoloop", "DK-06", "AUTO LOOP", d, Passo.CAPTURA, "Aperte e solte AUTO LOOP do deck $d", testarLuz = true))
            add(ItemControle("$p.metade", "DK-06", "1/2X", d, Passo.CAPTURA, "Aperte e solte 1/2X do deck $d", testarLuz = true))
            add(ItemControle("$p.dobro", "DK-06", "2X", d, Passo.CAPTURA, "Aperte e solte 2X do deck $d", testarLuz = true))
            add(ItemControle("$p.load", "DK-07", "LOAD", d, Passo.CAPTURA, "Aperte e solte LOAD do deck $d", testarLuz = true))
            add(ItemControle("$p.jog.toque", "JG-01/JG-02", "Jog (toque no topo)", d, Passo.CAPTURA, "Toque o topo do jog do deck $d e solte, sem girar"))
            add(ItemControle("$p.jog.topo", "JG-01/JG-02", "Jog (giro pelo topo)", d, Passo.CAPTURA, "Com a mão no topo do jog do deck $d, gire um pouco para um lado e depois para o outro"))
            add(ItemControle("$p.jog.borda", "JG-01/JG-02", "Jog (giro pela borda)", d, Passo.CAPTURA, "Gire o jog do deck $d pela borda, sem tocar o topo, um pouco para cada lado"))
        }
        for (c in 1..2) {
            val p = "m$c"
            add(ItemControle("$p.trim", "MX-01", "TRIM", c, Passo.CAPTURA, "Gire o TRIM do canal $c de ponta a ponta"))
            add(ItemControle("$p.hi", "MX-02", "EQ HI", c, Passo.CAPTURA, "Gire o EQ HI do canal $c de ponta a ponta"))
            add(ItemControle("$p.mid", "MX-02", "EQ MID", c, Passo.CAPTURA, "Gire o EQ MID do canal $c de ponta a ponta"))
            add(ItemControle("$p.low", "MX-02", "EQ LOW", c, Passo.CAPTURA, "Gire o EQ LOW do canal $c de ponta a ponta"))
            add(ItemControle("$p.filter", "MX-03", "FILTER", c, Passo.CAPTURA, "Gire o FILTER do canal $c de ponta a ponta"))
            add(ItemControle("$p.fader", "MX-04", "Fader de canal", c, Passo.CAPTURA, "Leve o fader do canal $c de ponta a ponta"))
            add(ItemControle("$p.cuefone", "MX-09", "CUE (fone)", c, Passo.CAPTURA, "Aperte e solte o CUE de fone do canal $c", testarLuz = true))
        }
        add(ItemControle("m.crossfader", "MX-05", "Crossfader", null, Passo.CAPTURA, "Leve o crossfader de ponta a ponta"))
        add(ItemControle("m.mastercue", "MX-08", "MASTER CUE", null, Passo.CAPTURA, "Aperte e solte MASTER CUE", testarLuz = true))
        add(ItemControle("m.browse", "LB-05", "BROWSE", null, Passo.CAPTURA, "Gire o BROWSE alguns cliques para cada lado, sem apertar"))
        add(ItemControle("m.masterlevel", "MX-06", "MASTER LEVEL", null, Passo.VOLUME, "Gire MASTER LEVEL de ponta a ponta. Ouça o tom grave do master"))
        add(ItemControle("m.fonelevel", "MX-07", "HEADPHONES LEVEL", null, Passo.VOLUME, "Gire HEADPHONES LEVEL de ponta a ponta. Ouça o tom agudo no fone"))
        add(ItemControle("m1.nivel", "MX-10", "LEDs CHANNEL LEVEL", 1, Passo.LUZ_NIVEL, "Olhe os LEDs de nível do canal 1"))
        add(ItemControle("m2.nivel", "MX-10", "LEDs CHANNEL LEVEL", 2, Passo.LUZ_NIVEL, "Olhe os LEDs de nível do canal 2"))
    }

    fun doPasso(p: Passo) = LISTA.filter { it.passo == p }

    fun porId(id: String) = LISTA.first { it.id == id }
}
