package dev.gattiboni.mobiledj.midi

import dev.gattiboni.mobiledj.controle.ControleCanal
import dev.gattiboni.mobiledj.controle.Deck

/*
 * Mapa da Pioneer DDJ-SB3 (CONTRATO.md §4.5, D27). ÚNICO lugar com os números da controladora.
 * Origem: spikes/bancada/resultados/t4_mapa_2026-12-10.json e o relatório de luzes de 11/12.
 *
 * Canais (nibble baixo do status): deck 1 = 0 (0x90 e 0xB0), deck 2 = 1 (0x91 e 0xB1),
 * mixer = 6 (0x96 e 0xB6).
 *
 * [A afinar] o sentido de cada fader, knob e relativo: campo `sentido` de cada linha,
 * hoje COMO_CHEGA em todas. Conferir na etapa 5 e trocar só aqui.
 */
object MapaSb3 {
    private const val CANAL_DECK_1 = 0x0
    private const val CANAL_DECK_2 = 0x1
    private const val CANAL_MIXER = 0x6

    private fun canalDo(d: Deck) = if (d == Deck.UM) CANAL_DECK_1 else CANAL_DECK_2

    private fun botoesDoDeck(d: Deck): List<Botao> {
        val c = canalDo(d)
        return listOf(
            Botao(c, 0x0B, FuncaoBotao.PLAY, d, temLuz = true),
            Botao(c, 0x0C, FuncaoBotao.CUE, d, temLuz = true),
            Botao(c, 0x58, FuncaoBotao.SYNC, d, temLuz = true),
            Botao(c, 0x1A, FuncaoBotao.KEY_LOCK, d, temLuz = true),
            Botao(c, 0x14, FuncaoBotao.AUTO_LOOP, d, temLuz = true),
            Botao(c, 0x12, FuncaoBotao.METADE, d, temLuz = false), // 1/2X: sem luz (D27)
            Botao(c, 0x13, FuncaoBotao.DOBRO, d, temLuz = false), // 2X: sem luz (D27)
            Botao(c, 0x54, FuncaoBotao.CUE_FONE, d, temLuz = true),
        )
    }

    private fun paresDoDeck(d: Deck): List<Par14> {
        val c = canalDo(d)
        return listOf(
            Par14(c, 0x00, 0x20, AlvoContinuo.Pitch(d), Sentido.COMO_CHEGA), // TEMPO
            Par14(c, 0x04, 0x24, AlvoContinuo.Canal(d, ControleCanal.TRIM), Sentido.COMO_CHEGA),
            Par14(c, 0x07, 0x27, AlvoContinuo.Canal(d, ControleCanal.HI), Sentido.COMO_CHEGA),
            Par14(c, 0x0B, 0x2B, AlvoContinuo.Canal(d, ControleCanal.MID), Sentido.COMO_CHEGA),
            Par14(c, 0x0F, 0x2F, AlvoContinuo.Canal(d, ControleCanal.LOW), Sentido.COMO_CHEGA),
            Par14(c, 0x13, 0x33, AlvoContinuo.Canal(d, ControleCanal.FADER), Sentido.COMO_CHEGA),
        )
    }

    private fun jogDoDeck(d: Deck): List<Relativo> {
        val c = canalDo(d)
        // Topo e borda viram o mesmo evento no MVP (D27). Cerca de 800 passos por volta.
        return listOf(
            Relativo(c, 0x23, AlvoRelativo.Jog(d), centro = 0x40, sentido = Sentido.COMO_CHEGA), // topo
            Relativo(c, 0x21, AlvoRelativo.Jog(d), centro = 0x40, sentido = Sentido.COMO_CHEGA), // borda
        )
    }

    val MAPA: Mapa = Mapa(
        nomeDispositivo = "DDJ-SB3",
        botoes = botoesDoDeck(Deck.UM) + botoesDoDeck(Deck.DOIS) + listOf(
            Botao(CANAL_MIXER, 0x46, FuncaoBotao.LOAD, Deck.UM, temLuz = true),
            Botao(CANAL_MIXER, 0x47, FuncaoBotao.LOAD, Deck.DOIS, temLuz = true),
            Botao(CANAL_MIXER, 0x5B, FuncaoBotao.MASTER_CUE, null, temLuz = true),
        ),
        pares = paresDoDeck(Deck.UM) + paresDoDeck(Deck.DOIS) + listOf(
            Par14(CANAL_MIXER, 0x17, 0x37, AlvoContinuo.Canal(Deck.UM, ControleCanal.FILTRO), Sentido.COMO_CHEGA),
            Par14(CANAL_MIXER, 0x18, 0x38, AlvoContinuo.Canal(Deck.DOIS, ControleCanal.FILTRO), Sentido.COMO_CHEGA),
            Par14(CANAL_MIXER, 0x1F, 0x3F, AlvoContinuo.Crossfader, Sentido.COMO_CHEGA),
        ),
        relativos = jogDoDeck(Deck.UM) + jogDoDeck(Deck.DOIS) + listOf(
            // BROWSE: 1 para um lado, 127 para o outro. Centro 0: 1 dá +1 (descer), 127 dá -1.
            Relativo(CANAL_MIXER, 0x40, AlvoRelativo.Browse, centro = 0x00, sentido = Sentido.COMO_CHEGA),
        ),
        ignorados = listOf(
            // MASTER LEVEL e HEADPHONES LEVEL agem na placa (D27).
            Ignorado(CANAL_MIXER, 0x08), Ignorado(CANAL_MIXER, 0x28),
            Ignorado(CANAL_MIXER, 0x0D), Ignorado(CANAL_MIXER, 0x2D),
        ),
        escadas = listOf(
            Escada(CANAL_DECK_1, 0x02, Deck.UM),
            Escada(CANAL_DECK_2, 0x02, Deck.DOIS),
        ),
        valorSolto = 0,
        luzAcesa = 127,
        luzApagada = 0,
        escadaMax = 127,
    )
}
