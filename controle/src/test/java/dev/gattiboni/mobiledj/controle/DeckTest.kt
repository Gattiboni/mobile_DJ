package dev.gattiboni.mobiledj.controle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Recusa: nada acontece e a tela dá um aviso curto (§5, abertura). */
fun Bancada.avisoId(): Long = r.app.aviso?.id ?: 0L

fun Bancada.assertRecusa(acao: () -> Unit) {
    val antes = avisoId()
    val comandos = motor.comandos.size
    val decks = r.decks
    acao()
    assertTrue("a recusa dá um aviso novo", avisoId() > antes)
    assertEquals("a recusa não manda comando ao motor", comandos, motor.comandos.size)
    assertEquals("a recusa não muda os decks", decks, r.decks)
}

/** DK-01, tocar e pausar (§5.1). */
class Dk01PlayTest {
    @Test
    fun pausadoToca() {
        val b = Bancada()
        b.carregar()
        b.play()
        assertEquals(Situacao.TOCANDO, b.deck(Deck.UM).situacao)
        assertTrue(b.motor.tocando[0])
    }

    @Test
    fun tocandoPausa() {
        val b = Bancada()
        b.carregar()
        b.play()
        b.play()
        assertEquals(Situacao.PAUSADO, b.deck(Deck.UM).situacao)
        assertFalse(b.motor.tocando[0])
    }

    @Test
    fun emPreviaDeCuePassaATocarESoltarOCueNaoParaMais() {
        val b = Bancada()
        b.carregar()
        b.cue() // pausada no ponto de cue: prévia
        assertEquals(Situacao.PREVIA_CUE, b.deck(Deck.UM).situacao)
        b.play()
        assertEquals(Situacao.TOCANDO, b.deck(Deck.UM).situacao)
        b.cueSolto()
        assertEquals(Situacao.TOCANDO, b.deck(Deck.UM).situacao)
        assertTrue(b.motor.tocando[0])
    }

    @Test
    fun deckVazioRecusa() {
        val b = Bancada()
        b.sb3()
        b.assertRecusa { b.play() }
    }

    @Test
    fun deckCarregandoRecusa() {
        val b = Bancada()
        b.sb3()
        b.pendriveLido()
        b.e(LinhaTocada(0, Origem.TELA, b.agora))
        b.load()
        assertEquals(Situacao.CARREGANDO, b.deck(Deck.UM).situacao)
        b.assertRecusa { b.play() }
    }

    @Test
    fun fimDaFaixaPausaNoUltimoQuadro() {
        val b = Bancada()
        val f = b.carregar()
        b.play()
        b.andou(Deck.UM, (f.quadros - 1).toDouble())
        b.motor.fim[0] = true
        b.tique()
        assertEquals(Situacao.PAUSADO, b.deck(Deck.UM).situacao)
        assertFalse(b.motor.tocando[0])
        assertEquals("fica no último quadro", (f.quadros - 1).toDouble(), b.motor.posicao[0], 0.0)
    }

    @Test
    fun semSb3ComoAudioOPlayRecusa() {
        // Coordenador e §4.6: "Sem a SB3, o app abre, mostra a biblioteca e não toca."
        val b = Bancada()
        b.carregar()
        b.sb3(null)
        b.assertRecusa { b.play() }
    }
}

/** DK-02, a tabela de cinco situações do cue (ESCOPO.md), sem mudança. */
class Dk02CueTest {
    @Test
    fun aoCarregarOPontoDeCueFicaNoComeco() {
        val b = Bancada()
        b.carregar()
        assertEquals(0L, b.deck(Deck.UM).pontoCue)
    }

    @Test
    fun situacao1_faixaTocandoVoltaAoPontoDeCueEPausa() {
        val b = Bancada()
        b.carregar()
        b.play()
        b.andou(Deck.UM, 500_000.0)
        b.cue()
        assertEquals(Situacao.PAUSADO, b.deck(Deck.UM).situacao)
        assertEquals(0.0, b.motor.posicao[0], 0.0)
        assertFalse(b.motor.tocando[0])
    }

    @Test
    fun situacao2_pausadaNoPontoDeCueTocaEnquantoSeguroEVoltaAoSoltar() {
        val b = Bancada()
        b.carregar()
        b.cue()
        assertEquals(Situacao.PREVIA_CUE, b.deck(Deck.UM).situacao)
        assertTrue(b.motor.tocando[0])
        b.andou(Deck.UM, 30_000.0)
        b.cueSolto()
        assertEquals(Situacao.PAUSADO, b.deck(Deck.UM).situacao)
        assertFalse(b.motor.tocando[0])
        assertEquals(0.0, b.motor.posicao[0], 0.0)
    }

    @Test
    fun situacao3_cueSeguroEPlayApertadoSegueTocandoDepoisDosDoisSoltos() {
        val b = Bancada()
        b.carregar()
        b.cue()
        b.play()
        b.cueSolto()
        assertEquals(Situacao.TOCANDO, b.deck(Deck.UM).situacao)
        assertTrue(b.motor.tocando[0])
    }

    @Test
    fun situacao4_pausadaForaDoPontoDeCueOPontoPassaASerAPosicaoAtual() {
        val b = Bancada()
        b.carregar()
        b.play()
        b.andou(Deck.UM, 123_456.0)
        b.play() // pausa fora do cue
        b.cue()
        assertEquals(123_456L, b.deck(Deck.UM).pontoCue)
        assertEquals(Situacao.PAUSADO, b.deck(Deck.UM).situacao)
        assertFalse("não toca", b.motor.tocando[0])
        // Agora está no ponto de cue: o próximo CUE é prévia.
        b.cue()
        assertEquals(Situacao.PREVIA_CUE, b.deck(Deck.UM).situacao)
    }

    @Test
    fun situacao5_autoLoopLigadoOPontoDeCuePassaASerOComecoDoLoopEDesligadoVoltaOAnterior() {
        val b = Bancada()
        b.carregar()
        b.play()
        b.andou(Deck.UM, 200_000.0)
        b.autoLoop()
        assertEquals(200_000L, b.deck(Deck.UM).pontoCue)
        b.andou(Deck.UM, 230_000.0)
        b.cue() // tocando: volta ao ponto de cue, que é o começo do loop
        assertEquals(200_000.0, b.motor.posicao[0], 0.0)
        assertEquals(Situacao.PAUSADO, b.deck(Deck.UM).situacao)
        b.autoLoop() // desliga
        assertEquals(0L, b.deck(Deck.UM).pontoCue)
        b.play()
        b.andou(Deck.UM, 250_000.0)
        b.cue()
        assertEquals("com o loop desligado volta ao começo, o ponto anterior", 0.0, b.motor.posicao[0], 0.0)
    }

    @Test
    fun loopLigadoEPausadoForaDoComecoVaiAoComecoDoLoop() {
        // LACUNA: o contrato não cruza "pausada fora do ponto de cue" com "auto loop ligado".
        val b = Bancada()
        b.carregar()
        b.play()
        b.andou(Deck.UM, 200_000.0)
        b.autoLoop()
        b.andou(Deck.UM, 210_000.0)
        b.play()
        b.cue()
        assertEquals(200_000.0, b.motor.posicao[0], 0.0)
        assertEquals(200_000L, b.deck(Deck.UM).pontoCue)
        assertTrue(b.deck(Deck.UM).loopLigado)
    }

    @Test
    fun deckVazioOuCarregandoRecusa() {
        val b = Bancada()
        b.sb3()
        b.assertRecusa { b.cue() }
        b.pendriveLido()
        b.e(LinhaTocada(0, Origem.TELA, b.agora))
        b.load()
        b.assertRecusa { b.cue() }
    }
}

/** DK-05, key lock. */
class Dk05KeyLockTest {
    @Test
    fun alternaEMandaAoMotor() {
        val b = Bancada()
        b.carregar()
        b.keyLock()
        assertFalse(b.deck(Deck.UM).keyLock)
        assertFalse(b.motor.keyLock[0])
        b.keyLock()
        assertTrue(b.deck(Deck.UM).keyLock)
        assertTrue(b.motor.keyLock[0])
    }

    @Test
    fun todaFaixaCarregadaComecaComEleLigado() {
        val b = Bancada()
        b.carregar()
        b.keyLock()
        assertFalse(b.deck(Deck.UM).keyLock)
        b.carregar()
        assertTrue(b.deck(Deck.UM).keyLock)
        assertTrue(b.motor.keyLock[0])
    }
}

/** DK-06, auto loop, 1/2X e 2X. */
class Dk06AutoLoopTest {
    @Test
    fun tamanhoDePartidaQuatroBatidas() {
        assertEquals(TamanhoLoop.QUATRO, Bancada().deck(Deck.UM).tamanhoLoop)
    }

    @Test
    fun autoLoopLigaAPartirDaPosicaoAtualComOTamanhoEscolhidoPeloGrid() {
        val b = Bancada()
        b.carregar() // grid de 120 BPM
        b.play()
        b.andou(Deck.UM, 100_000.0)
        b.autoLoop()
        val d = b.deck(Deck.UM)
        assertTrue(d.loopLigado)
        assertEquals(100_000L, d.loopInicio)
        assertEquals(100_000L + (4 * QPB_A).toLong(), d.loopFim)
        assertEquals(Triple(true, 100_000L, 100_000L + (4 * QPB_A).toLong()), b.motor.loop[0])
    }

    @Test
    fun autoLoopDesligaDeixandoAFaixaSeguir() {
        val b = Bancada()
        b.carregar()
        b.play()
        b.autoLoop()
        b.autoLoop()
        assertFalse(b.deck(Deck.UM).loopLigado)
        assertEquals(false, b.motor.loop[0]!!.first)
        assertEquals(Situacao.TOCANDO, b.deck(Deck.UM).situacao)
    }

    @Test
    fun metadeEDobroMudamOTamanhoComOLoopLigado() {
        val b = Bancada()
        b.carregar()
        b.play()
        b.autoLoop()
        b.metade()
        assertEquals(TamanhoLoop.DOIS, b.deck(Deck.UM).tamanhoLoop)
        assertEquals((2 * QPB_A).toLong(), b.deck(Deck.UM).loopFim)
        assertEquals((2 * QPB_A).toLong(), b.motor.loop[0]!!.third)
        b.dobro()
        b.dobro()
        assertEquals(TamanhoLoop.OITO, b.deck(Deck.UM).tamanhoLoop)
        assertEquals((8 * QPB_A).toLong(), b.motor.loop[0]!!.third)
    }

    @Test
    fun metadeEDobroMudamOTamanhoComOLoopDesligado() {
        val b = Bancada()
        b.carregar()
        b.dobro()
        assertEquals(TamanhoLoop.OITO, b.deck(Deck.UM).tamanhoLoop)
        assertFalse(b.deck(Deck.UM).loopLigado)
    }

    @Test
    fun tamanhoFicaEntreUmOitavoETrintaEDois() {
        val b = Bancada()
        b.carregar()
        repeat(10) { b.metade() }
        assertEquals(TamanhoLoop.OITAVO, b.deck(Deck.UM).tamanhoLoop)
        repeat(10) { b.dobro() }
        assertEquals(TamanhoLoop.TRINTA_E_DOIS, b.deck(Deck.UM).tamanhoLoop)
    }

    @Test
    fun semGridOTamanhoVemDoBpmDoBanco() {
        val b = Bancada()
        // Faixa sem grid, com 124 BPM no banco.
        b.carregar(faixa = b.faixaCarregada(grid = null, dados = b.faixas[1]))
        b.autoLoop()
        val esperado = Math.round(4 * 44_100 * 60.0 / 124.0)
        assertEquals(esperado, b.deck(Deck.UM).loopFim - b.deck(Deck.UM).loopInicio)
    }

    @Test
    fun semGridESemBpmDoBancoRecusa() {
        val b = Bancada()
        b.carregar(faixa = b.faixaCarregada(grid = null, dados = b.faixas[2]))
        b.assertRecusa { b.autoLoop() }
        assertFalse(b.deck(Deck.UM).loopLigado)
    }

    @Test
    fun oDeckLembraOUltimoTamanhoAoTrocarDeFaixa() {
        val b = Bancada()
        b.carregar()
        b.metade()
        b.carregar()
        assertEquals(TamanhoLoop.DOIS, b.deck(Deck.UM).tamanhoLoop)
        assertFalse("faixa nova entra com o loop desligado", b.deck(Deck.UM).loopLigado)
    }

    @Test
    fun metadeComAAgulhaDepoisDoNovoFimVoltaParaDentroDoLoop() {
        // LACUNA: o contrato não diz o que acontece com a agulha fora do loop encurtado.
        val b = Bancada()
        b.carregar()
        b.play()
        b.autoLoop() // 0 a 4 batidas
        b.andou(Deck.UM, 3 * QPB_A)
        b.metade() // 0 a 2 batidas
        assertEquals(QPB_A, b.motor.posicao[0], 1.0)
    }
}

/** DK-07, carregar faixa, e §6 (arquivo que não decodifica, faixa que não cabe). */
class Dk07CargaTest {
    private fun preparado(): Bancada = Bancada().apply {
        sb3()
        pendriveLido()
        e(LinhaTocada(1, Origem.TELA, agora))
    }

    @Test
    fun carregaAFaixaSelecionadaPeloCaminhoAbsoluto() {
        val b = preparado()
        b.load(Deck.DOIS)
        val p = b.carga.pedidos.single()
        assertEquals(Deck.DOIS, p.deck)
        assertEquals("/storage/PEN/musica/b.m4a", p.caminho)
        assertEquals(b.faixas[1], p.faixa)
        assertEquals(Situacao.CARREGANDO, b.deck(Deck.DOIS).situacao)
        assertEquals(b.faixas[1], b.deck(Deck.DOIS).faixaCarregando)
        assertTrue(b.luz(Deck.DOIS).load)
    }

    @Test
    fun carregarATocadoNaTelaValeComoLoad() {
        val b = preparado()
        b.e(LoadApertado(Deck.UM, Origem.TELA, b.agora))
        assertEquals(1, b.carga.pedidos.size)
    }

    @Test
    fun progressoDaCargaAparece() {
        val b = preparado()
        b.load()
        b.e(CargaProgrediu(Deck.UM, b.carga.pedidos[0].pedido, 0.4f, Origem.SISTEMA, b.agora))
        assertEquals(0.4f, b.deck(Deck.UM).progressoCarga, 0f)
    }

    @Test
    fun deckTocandoOuEmPreviaRecusa() {
        val b = Bancada()
        b.carregar()
        b.play()
        b.assertRecusa { b.load() }
        b.play()
        b.cue()
        assertEquals(Situacao.PREVIA_CUE, b.deck(Deck.UM).situacao)
        b.assertRecusa { b.load() }
        assertEquals(1, b.carga.pedidos.size)
    }

    @Test
    fun deckCarregandoCancelaACargaAnteriorEComecaANova() {
        val b = preparado()
        b.load()
        val velho = b.carga.pedidos[0].pedido
        b.e(LinhaTocada(0, Origem.TELA, b.agora))
        b.load()
        assertEquals(listOf(Deck.UM), b.carga.cancelados)
        val novo = b.carga.pedidos[1]
        assertNotEquals(velho, novo.pedido)
        assertEquals(b.faixas[0], b.deck(Deck.UM).faixaCarregando)
        // Resposta do pedido velho é descartada, e o áudio dela liberado.
        val atrasada = b.faixaCarregada()
        b.e(CargaTerminou(Deck.UM, velho, atrasada, null, Origem.SISTEMA, b.agora))
        assertEquals(1, (atrasada.audio as AudioFalso).liberacoes)
        assertEquals(Situacao.CARREGANDO, b.deck(Deck.UM).situacao)
        assertNull(b.motor.instalada[0])
    }

    @Test
    fun semLinhaSelecionadaRecusa() {
        val b = Bancada()
        b.sb3()
        b.pendriveLido()
        b.assertRecusa { b.load() }
        assertTrue(b.carga.pedidos.isEmpty())
    }

    @Test
    fun aFaixaEntraPausadaNoComecoComCueNoComecoLoopESyncDesligados() {
        val b = Bancada()
        b.carregar(Deck.DOIS) // o outro deck, para o sync
        val f = b.carregar(Deck.UM)
        b.play()
        b.andou(Deck.UM, 300_000.0)
        b.autoLoop()
        b.sync(Deck.UM)
        b.cue()
        b.cue() // prévia
        b.cueSolto()
        b.play()
        b.play() // pausado de novo, fora do cue
        b.e(LinhaTocada(2, Origem.TELA, b.agora))
        val nova = b.carregar(Deck.UM, b.faixaCarregada(dados = b.faixas[2]))
        val d = b.deck(Deck.UM)
        assertEquals(Situacao.PAUSADO, d.situacao)
        assertEquals(nova, d.faixa)
        assertEquals(0L, d.pontoCue)
        assertFalse(d.loopLigado)
        assertFalse(d.sync)
        assertEquals(nova, b.motor.instalada[0])
        assertEquals(0.0, b.motor.posicao[0], 0.0)
        assertEquals(false, b.motor.loop[0]!!.first)
        assertNotEquals(f, nova)
    }

    @Test
    fun arquivoQueNaoDecodificaODeckFicaComoEstavaEATelaDizQualFaixaEPorQue() {
        val b = Bancada()
        val f = b.carregar()
        b.e(LinhaTocada(1, Origem.TELA, b.agora))
        b.load()
        b.e(CargaTerminou(Deck.UM, b.carga.pedidos.last().pedido, null, "formato inválido", Origem.SISTEMA, b.agora))
        val d = b.deck(Deck.UM)
        assertEquals(Situacao.PAUSADO, d.situacao)
        assertEquals(f, d.faixa)
        assertFalse(b.luz(Deck.UM).load)
        val texto = b.r.app.aviso!!.texto
        assertTrue(texto, texto.contains("Bravo") && texto.contains("formato inválido"))
    }

    @Test
    fun erroNaPrimeiraCargaDeixaODeckVazio() {
        val b = preparado()
        b.load()
        b.e(CargaTerminou(Deck.UM, b.carga.pedidos.last().pedido, null, "não cabe na memória", Origem.SISTEMA, b.agora))
        assertEquals(Situacao.VAZIO, b.deck(Deck.UM).situacao)
        assertNull(b.motor.instalada[0])
    }

    @Test
    fun aFaixaAnteriorSegueNoDeckDuranteACarga() {
        val b = Bancada()
        val f = b.carregar()
        b.load()
        assertEquals(Situacao.CARREGANDO, b.deck(Deck.UM).situacao)
        assertEquals(f, b.deck(Deck.UM).faixa)
    }
}
