package dev.gattiboni.mobiledj.controle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 125 BPM: 21.168 quadros por batida. */
private const val BPM_B = 125.0
private const val QPB_B = 21_168.0

/** Deck 1 com 120 BPM, deck 2 com 125 BPM, os dois tocando. */
private fun doisDecksTocando(): Bancada = Bancada().apply {
    carregar(Deck.UM, faixaCarregada(grid = GridDeck(0.0, BPM_A)))
    carregar(Deck.DOIS, faixaCarregada(grid = GridDeck(0.0, BPM_B), dados = faixas[1]))
    play(Deck.UM)
    play(Deck.DOIS)
}

private fun fase(posicao: Double, qpb: Double): Double = (posicao / qpb) - Math.floor(posicao / qpb)

/** DK-03, sync: cada linha da tabela do Simple Sync. */
class Dk03SyncTest {
    @Test
    fun syncComOsDoisDecksComGridIgualaOBpmEAlinhaABatidaMaisProxima() {
        val b = doisDecksTocando()
        b.andou(Deck.DOIS, 10.30 * QPB_B) // fase 0,30 no deck que manda
        b.andou(Deck.UM, 20.10 * QPB_A) // fase 0,10 no deck que vai seguir
        b.sync(Deck.UM)
        val d = b.deck(Deck.UM)
        assertTrue(d.sync)
        assertTrue(b.luz(Deck.UM).sync)
        assertEquals(BPM_B, d.bpmAtual!!, 1e-9)
        assertEquals(BPM_B / BPM_A, b.motor.andamento[0], 1e-9)
        // Batida mais próxima: anda 0,20 de batida para a frente.
        assertEquals(20.30 * QPB_A, b.motor.posicao[0], 1.0)
        assertEquals(0.30, fase(b.motor.posicao[0], QPB_A), 1e-4)
    }

    @Test
    fun alinhamentoEscolheABatidaMaisProximaParaTras() {
        val b = doisDecksTocando()
        b.andou(Deck.DOIS, 10.05 * QPB_B)
        b.andou(Deck.UM, 20.90 * QPB_A)
        b.sync(Deck.UM)
        assertEquals(21.05 * QPB_A, b.motor.posicao[0], 1.0)
    }

    @Test
    fun syncApertadoDeNovoRefazOAlinhamento() {
        val b = doisDecksTocando()
        b.sync(Deck.UM)
        b.andou(Deck.DOIS, 40.50 * QPB_B)
        b.andou(Deck.UM, 30.40 * QPB_A) // escorregou
        b.sync(Deck.UM)
        assertTrue(b.deck(Deck.UM).sync)
        assertEquals(30.50 * QPB_A, b.motor.posicao[0], 1.0)
    }

    @Test
    fun pitchMexidoNumDeckComSyncMudaOAndamentoPeloQuantoOFaderAndou() {
        val b = doisDecksTocando()
        b.pitch(Deck.UM, 0.5f) // fader no zero
        b.sync(Deck.UM)
        val antes = b.motor.andamento[0]
        b.pitch(Deck.UM, 0.5f + 1f / 16f) // andou +1%
        assertEquals(antes + 0.01, b.motor.andamento[0], 1e-6)
        assertTrue(b.deck(Deck.UM).sync)
    }

    @Test
    fun pitchComSyncValeODeslocamentoNaoAPosicaoAbsoluta() {
        // DK-04: com sync, o fader vale pelo deslocamento a partir de onde ele estava.
        val b = doisDecksTocando()
        b.pitch(Deck.UM, 1.0f) // +8% antes do sync
        b.sync(Deck.UM)
        assertEquals(BPM_B / BPM_A, b.motor.andamento[0], 1e-9)
        b.pitch(Deck.UM, 1.0f - 1f / 16f) // desceu 1%
        assertEquals(BPM_B / BPM_A - 0.01, b.motor.andamento[0], 1e-6)
    }

    @Test
    fun jogGiradoNumDeckComSyncEmpurraEOSyncContinuaComOBpmIgualado() {
        val b = doisDecksTocando()
        b.sync(Deck.UM)
        b.jog(Deck.UM, 20)
        assertTrue(b.motor.andamento[0] > BPM_B / BPM_A)
        assertTrue(b.deck(Deck.UM).sync)
        b.agora += Afinar.JOG_JANELA_NS
        b.tique()
        assertEquals(BPM_B / BPM_A, b.motor.andamento[0], 1e-9)
        assertEquals(BPM_B, b.deck(Deck.UM).bpmAtual!!, 1e-9)
        assertTrue(b.deck(Deck.UM).sync)
    }

    @Test
    fun faixaSemGridNesteDeckRecusa() {
        val b = Bancada()
        b.carregar(Deck.UM, b.faixaCarregada(grid = null))
        b.carregar(Deck.DOIS)
        b.assertRecusa { b.sync(Deck.UM) }
        assertFalse(b.deck(Deck.UM).sync)
    }

    @Test
    fun faixaSemGridNoOutroDeckRecusa() {
        val b = Bancada()
        b.carregar(Deck.UM)
        b.carregar(Deck.DOIS, b.faixaCarregada(grid = null))
        b.assertRecusa { b.sync(Deck.UM) }
    }

    @Test
    fun outroDeckVazioRecusa() {
        val b = Bancada()
        b.carregar(Deck.UM)
        b.assertRecusa { b.sync(Deck.UM) }
    }

    @Test
    fun carregarFaixaSemGridNumDeckComSyncDesligaOSyncDele() {
        val b = doisDecksTocando()
        b.sync(Deck.UM)
        b.play(Deck.UM) // pausa para poder carregar
        b.carregar(Deck.UM, b.faixaCarregada(grid = null))
        assertFalse(b.deck(Deck.UM).sync)
        assertFalse(b.luz(Deck.UM).sync)
    }

    @Test
    fun igualarExigiriaMaisDeOitoPorCentoRecusa() {
        val b = Bancada()
        b.carregar(Deck.UM, b.faixaCarregada(grid = GridDeck(0.0, 120.0)))
        b.carregar(Deck.DOIS, b.faixaCarregada(grid = GridDeck(0.0, 130.0))) // +8,33%
        b.assertRecusa { b.sync(Deck.UM) }
    }

    @Test
    fun igualarComExatamenteOitoPorCentoAceita() {
        val b = Bancada()
        b.carregar(Deck.UM, b.faixaCarregada(grid = GridDeck(0.0, 125.0)))
        b.carregar(Deck.DOIS, b.faixaCarregada(grid = GridDeck(0.0, 135.0))) // +8,0%
        b.sync(Deck.UM)
        assertTrue(b.deck(Deck.UM).sync)
    }

    @Test
    fun desligarPeloToqueNoIndicadorDaTela() {
        val b = doisDecksTocando()
        b.sync(Deck.UM)
        b.desligarSync(Deck.UM)
        assertFalse(b.deck(Deck.UM).sync)
        assertFalse(b.luz(Deck.UM).sync)
    }

    @Test
    fun carregarOutraFaixaTambemDesliga() {
        val b = doisDecksTocando()
        b.sync(Deck.UM)
        b.play(Deck.UM)
        b.carregar(Deck.UM)
        assertFalse(b.deck(Deck.UM).sync)
    }

    @Test
    fun cargaQueFalhaNaoDesligaOSync() {
        // §6: arquivo que não decodifica deixa o deck como estava.
        val b = doisDecksTocando()
        b.sync(Deck.UM)
        b.play(Deck.UM)
        b.load(Deck.UM)
        b.e(CargaTerminou(Deck.UM, b.carga.pedidos.last().pedido, null, "erro", Origem.SISTEMA, b.agora))
        assertTrue(b.deck(Deck.UM).sync)
    }

    @Test
    fun deckEmSyncAcompanhaOPitchDoOutroDeck() {
        // LACUNA: ponto que o contrato manda conferir contra o Serato do Alan (§5.1).
        // Escolha: acompanha, pelo quanto o andamento do outro mudou (§3.3: "segue o BPM do outro deck").
        val b = doisDecksTocando()
        b.sync(Deck.UM)
        b.pitch(Deck.DOIS, 0.5f + 2f / 16f) // outro deck +2%
        assertEquals(BPM_B * 1.02, b.deck(Deck.UM).bpmAtual!!, 1e-6)
        assertEquals(b.deck(Deck.DOIS).bpmAtual!!, b.deck(Deck.UM).bpmAtual!!, 1e-6)
    }

    @Test
    fun desligarOSyncMantemOAndamentoEOFaderSegueRelativo() {
        // LACUNA: ponto que o contrato manda conferir contra o Serato (§5.1). Escolha: sem salto.
        val b = doisDecksTocando()
        b.sync(Deck.UM)
        val comSync = b.motor.andamento[0]
        b.desligarSync(Deck.UM)
        assertEquals(comSync, b.motor.andamento[0], 1e-9)
        b.pitch(Deck.UM, 0.5f + 1f / 16f)
        assertEquals(comSync + 0.01, b.motor.andamento[0], 1e-6)
    }

    @Test
    fun deckPausadoGanhaOBpmMasNaoEAlinhado() {
        // LACUNA: o contrato não diz se o alinhamento vale com um dos decks parado.
        val b = doisDecksTocando()
        b.play(Deck.UM) // pausa
        b.andou(Deck.UM, 20.10 * QPB_A)
        b.andou(Deck.DOIS, 10.30 * QPB_B)
        val comandos = b.motor.comandos.size
        b.sync(Deck.UM)
        assertEquals(BPM_B / BPM_A, b.motor.andamento[0], 1e-9)
        assertTrue(b.motor.comandos.drop(comandos).none { it.startsWith("irPara") })
    }
}

/** DK-04, pitch; e as regras de pitch do DK-07. */
class Dk04PitchTest {
    @Test
    fun semSyncConverteONivelEmPorcentagemDeOitoAbaixoAOitoAcima() {
        val b = Bancada()
        b.carregar()
        b.pitch(Deck.UM, 1f)
        assertEquals(8.0, b.deck(Deck.UM).pitch, 1e-9)
        assertEquals(1.08, b.motor.andamento[0], 1e-9)
        b.pitch(Deck.UM, 0f)
        assertEquals(-8.0, b.deck(Deck.UM).pitch, 1e-9)
        assertEquals(0.92, b.motor.andamento[0], 1e-9)
        b.pitch(Deck.UM, 0.5f)
        assertEquals(0.0, b.deck(Deck.UM).pitch, 1e-9)
        assertEquals(1.0, b.motor.andamento[0], 1e-9)
    }

    @Test
    fun bpmAtualEOBpmOriginalVezesOAndamento() {
        val b = Bancada()
        b.carregar()
        b.pitch(Deck.UM, 0.75f) // +4%
        assertEquals(BPM_A * 1.04, b.deck(Deck.UM).bpmAtual!!, 1e-9)
        assertEquals("BPM original segue no grid da faixa", BPM_A, b.deck(Deck.UM).faixa!!.grid!!.bpm, 0.0)
    }

    @Test
    fun dk07_faixaNovaEntraNaPosicaoFisicaDoFader() {
        val b = Bancada()
        b.sb3()
        b.pitch(Deck.UM, 0.25f) // -4% com o deck vazio
        b.carregar()
        assertEquals(-4.0, b.deck(Deck.UM).pitch, 1e-9)
        assertEquals(0.96, b.motor.andamento[0], 1e-9)
    }

    @Test
    fun dk07_faderNuncaMexidoContaComoZero() {
        val b = Bancada()
        b.carregar()
        assertEquals(0.0, b.deck(Deck.UM).pitch, 0.0)
        assertEquals(1.0, b.motor.andamento[0], 0.0)
        assertEquals(BPM_A, b.deck(Deck.UM).bpmAtual!!, 0.0)
    }

    @Test
    fun dk07_cadaDeckGuardaOSeuFader() {
        val b = Bancada()
        b.pitch(Deck.DOIS, 1f)
        b.carregar(Deck.UM)
        b.carregar(Deck.DOIS)
        assertEquals(0.0, b.deck(Deck.UM).pitch, 0.0)
        assertEquals(8.0, b.deck(Deck.DOIS).pitch, 1e-9)
    }

    @Test
    fun lb06_faixaSemGridNaoTemBpmAtual() {
        val b = Bancada()
        b.carregar(faixa = b.faixaCarregada(grid = null))
        assertFalse(b.deck(Deck.UM).temGrid)
        assertNull(b.deck(Deck.UM).bpmAtual)
    }
}

/** JG-01 e JG-02. */
class JogTest {
    @Test
    fun jg01_deckTocandoSomaEmpurraoProporcionalAVelocidade() {
        val b = Bancada()
        b.carregar()
        b.play()
        b.jog(Deck.UM, 3)
        val devagar = b.motor.andamento[0] - 1.0
        assertTrue(devagar > 0)
        val c = Bancada()
        c.carregar()
        c.play()
        c.jog(Deck.UM, 6)
        assertEquals("o dobro de passos na mesma janela, o dobro do empurrão", 2 * devagar, c.motor.andamento[0] - 1.0, 1e-9)
        b.jog(Deck.UM, -20)
        assertTrue("para trás segura a faixa", b.motor.andamento[0] < 1.0)
    }

    @Test
    fun jg01_empurraoTemTeto() {
        val b = Bancada()
        b.carregar()
        b.play()
        b.jog(Deck.UM, 100_000)
        assertEquals(1.0 + Afinar.JOG_TETO, b.motor.andamento[0], 1e-9)
        b.jog(Deck.UM, -300_000)
        assertEquals(1.0 - Afinar.JOG_TETO, b.motor.andamento[0], 1e-9)
    }

    @Test
    fun jg01_parouDeGirarOEmpurraoVoltaAZero() {
        val b = Bancada()
        b.carregar()
        b.play()
        b.jog(Deck.UM, 10)
        assertTrue(b.deck(Deck.UM).andamentoEfetivo > 1.0)
        b.agora += Afinar.JOG_JANELA_NS
        b.tique()
        assertEquals(1.0, b.motor.andamento[0], 0.0)
        assertEquals(1.0, b.deck(Deck.UM).andamentoEfetivo, 0.0)
    }

    @Test
    fun jg01_empurraoSomaAoPitch() {
        val b = Bancada()
        b.carregar()
        b.pitch(Deck.UM, 0.75f)
        b.play()
        b.jog(Deck.UM, 10)
        val empurrao = 10 / (Afinar.JOG_JANELA_NS / 1e9) * Afinar.JOG_SENSIBILIDADE
        assertEquals(1.04 + empurrao, b.deck(Deck.UM).andamentoEfetivo, 1e-9)
        assertEquals(4.0, b.deck(Deck.UM).pitch, 1e-9)
    }

    @Test
    fun jg02_deckPausadoAndaUmTantoFixoPorPassoSemMudarOCue() {
        val b = Bancada()
        b.carregar()
        b.jog(Deck.UM, 10)
        assertEquals(10.0 * Afinar.BUSCA_QUADROS_POR_PASSO, b.motor.posicao[0], 0.0)
        b.jog(Deck.UM, -4)
        assertEquals(6.0 * Afinar.BUSCA_QUADROS_POR_PASSO, b.motor.posicao[0], 0.0)
        assertEquals(0L, b.deck(Deck.UM).pontoCue)
        assertEquals(1.0, b.motor.andamento[0], 0.0)
        assertEquals(Situacao.PAUSADO, b.deck(Deck.UM).situacao)
    }

    @Test
    fun jg02_buscaParaNasPontasDaFaixa() {
        val b = Bancada()
        val f = b.carregar(faixa = Bancada().faixaCarregada(quadros = 10_000))
        b.jog(Deck.UM, -50)
        assertEquals(0.0, b.motor.posicao[0], 0.0)
        b.jog(Deck.UM, 1_000)
        assertEquals((f.quadros - 1).toDouble(), b.motor.posicao[0], 0.0)
    }

    // ---- Correções 1, item 1 (contrato 1.1, §3.3): o visor de BPM não mexe com o jog.

    /** Gira o jog do [deck] em várias velocidades e para; devolve os retratos publicados nesse tempo. */
    private fun girarEParar(b: Bancada, deck: Deck): List<Retrato> {
        val desde = b.publicados.size
        b.jog(deck, 1) // um passo avulso
        b.agora += Afinar.JOG_JANELA_NS / 4
        b.tique()
        b.jog(deck, 15)
        b.agora += Afinar.JOG_JANELA_NS / 4
        b.jog(deck, -40)
        b.tique()
        b.agora += Afinar.JOG_JANELA_NS
        b.tique()
        return b.publicados.drop(desde)
    }

    @Test
    fun jg01_visorDeBpmFicaParadoComOJogGirandoSemSync() {
        val b = Bancada()
        b.carregar()
        b.pitch(Deck.UM, 0.75f) // +4%
        b.play()
        val visor = b.deck(Deck.UM).bpmAtual!!
        val base = b.deck(Deck.UM).andamentoEfetivo
        assertEquals(BPM_A * 1.04, visor, 1e-9)
        val durante = girarEParar(b, Deck.UM)
        assertTrue("o empurrão mexeu no andamento", durante.any { it.deck(Deck.UM).andamentoEfetivo != base })
        assertTrue("o motor recebeu o empurrão", b.motor.comandos.count { it == "andamento(UM)" } > 2)
        for (r in durante) assertEquals("visor em todo retrato", visor, r.deck(Deck.UM).bpmAtual!!, 0.0)
        assertEquals(visor, b.deck(Deck.UM).bpmAtual!!, 0.0)
    }

    @Test
    fun jg01_visorDeBpmFicaParadoComOJogGirandoComSync() {
        val b = doisDecksTocando()
        b.sync(Deck.UM)
        val visor1 = b.deck(Deck.UM).bpmAtual!!
        val visor2 = b.deck(Deck.DOIS).bpmAtual!!
        val base1 = b.deck(Deck.UM).andamentoEfetivo
        val base2 = b.deck(Deck.DOIS).andamentoEfetivo
        assertEquals(BPM_B, visor1, 1e-9)
        val durante = girarEParar(b, Deck.UM) + girarEParar(b, Deck.DOIS)
        assertTrue(durante.any { it.deck(Deck.UM).andamentoEfetivo != base1 })
        assertTrue(durante.any { it.deck(Deck.DOIS).andamentoEfetivo != base2 })
        for (r in durante) {
            assertEquals(visor1, r.deck(Deck.UM).bpmAtual!!, 0.0)
            assertEquals(visor2, r.deck(Deck.DOIS).bpmAtual!!, 0.0)
        }
        assertTrue(b.deck(Deck.UM).sync)
    }
}

/**
 * Correções 1, item 2 (contrato 1.1, §5.1): faixa instalada num deck desliga o sync dos dois. O outro
 * deck desliga como no "Desligar" da DK-03: andamento onde estava, sem salto, fader relativo dali.
 */
class Dk07CargaDesligaOSyncDosDoisTest {

    /** Fader físico do deck 1 em -4%; deck 2 (125) em sync com o deck 1; os dois tocaram; deck 1 pausado. */
    private fun mixouParaODois(): Bancada = Bancada().apply {
        pitch(Deck.UM, 0.25f) // -4%
        pitch(Deck.DOIS, 0.5f + 2f / 16f) // +2%
        carregar(Deck.UM, faixaCarregada(grid = GridDeck(0.0, BPM_A)))
        carregar(Deck.DOIS, faixaCarregada(grid = GridDeck(0.0, BPM_B), dados = faixas[1]))
        play(Deck.UM)
        play(Deck.DOIS)
        sync(Deck.DOIS)
        play(Deck.UM) // mixou para o 2: deck 1 pausado, pronto para a próxima faixa
    }

    private fun Bancada.comandosDoDois(desde: Int) = motor.comandos.drop(desde).filter { "DOIS" in it }

    @Test
    fun cargaNoDeck1DesligaOSyncDosDoisEApagaAsDuasLuzes() {
        val b = mixouParaODois()
        assertTrue(b.deck(Deck.DOIS).sync)
        b.carregar(Deck.UM)
        assertFalse(b.deck(Deck.UM).sync)
        assertFalse(b.deck(Deck.DOIS).sync)
        assertFalse(b.luz(Deck.UM).sync)
        assertFalse(b.luz(Deck.DOIS).sync)
    }

    @Test
    fun outroDeckSegueNoMesmoAndamentoSemNenhumaChamadaAoMotor() {
        val b = mixouParaODois()
        val andamento = b.motor.andamento[1]
        val efetivo = b.deck(Deck.DOIS).andamentoEfetivo
        val visor = b.deck(Deck.DOIS).bpmAtual!!
        assertEquals("o deck 2 seguia o deck 1", BPM_A * 0.96, visor, 1e-9)
        val desde = b.motor.comandos.size
        b.carregar(Deck.UM)
        assertEquals(emptyList<String>(), b.comandosDoDois(desde))
        assertEquals(andamento, b.motor.andamento[1], 0.0)
        assertEquals(efetivo, b.deck(Deck.DOIS).andamentoEfetivo, 1e-12)
        assertEquals(visor, b.deck(Deck.DOIS).bpmAtual!!, 1e-9)
        assertEquals(Situacao.TOCANDO, b.deck(Deck.DOIS).situacao)
    }

    @Test
    fun deckNovoEntraNaPosicaoFisicaDoFader() {
        val b = mixouParaODois()
        b.carregar(Deck.UM)
        assertEquals(-4.0, b.deck(Deck.UM).pitch, 1e-9)
        assertEquals(0.96, b.motor.andamento[0], 1e-9)
    }

    @Test
    fun pitchMexidoNoDeckNovoNaoMudaOOutro() {
        val b = mixouParaODois()
        b.carregar(Deck.UM)
        val andamento = b.motor.andamento[1]
        val desde = b.motor.comandos.size
        b.pitch(Deck.UM, 0.5f)
        b.pitch(Deck.UM, 1f)
        assertEquals(1.08, b.motor.andamento[0], 1e-9)
        assertEquals(emptyList<String>(), b.comandosDoDois(desde))
        assertEquals(andamento, b.motor.andamento[1], 0.0)
    }

    @Test
    fun faderDoOutroDeckSegueRelativoDepoisDaCarga() {
        val b = mixouParaODois()
        b.carregar(Deck.UM)
        val andamento = b.motor.andamento[1]
        b.pitch(Deck.DOIS, 0.5f + 3f / 16f) // andou +1 ponto a partir de +2%
        assertEquals(andamento + 0.01, b.motor.andamento[1], 1e-9)
    }

    @Test
    fun syncNoDeckNovoEmparelhaNaHora() {
        val b = mixouParaODois()
        b.carregar(Deck.UM, b.faixaCarregada(grid = GridDeck(0.0, 122.0)))
        b.sync(Deck.UM)
        assertTrue(b.deck(Deck.UM).sync)
        assertEquals(b.deck(Deck.DOIS).bpmAtual!!, b.deck(Deck.UM).bpmAtual!!, 1e-9)
    }

    @Test
    fun cargaQueFalhaNaoMudaOSyncDeNinguem() {
        val b = mixouParaODois()
        val desde = b.motor.comandos.size
        b.load(Deck.UM)
        b.e(CargaTerminou(Deck.UM, b.carga.pedidos.last().pedido, null, "erro", Origem.SISTEMA, b.agora))
        assertTrue(b.deck(Deck.DOIS).sync)
        assertTrue(b.luz(Deck.DOIS).sync)
        assertEquals(emptyList<String>(), b.comandosDoDois(desde))
    }

    @Test
    fun cargaCanceladaNaoMudaOSyncDeNinguem() {
        val b = mixouParaODois()
        b.load(Deck.UM)
        val pedido = b.carga.pedidos.last().pedido
        b.e(LiberarPendriveTocado(Origem.TELA, b.agora)) // cancela a carga em curso
        b.e(CargaTerminou(Deck.UM, pedido, b.faixaCarregada(), null, Origem.SISTEMA, b.agora)) // chega tarde
        assertTrue(b.deck(Deck.DOIS).sync)
        assertTrue(b.luz(Deck.DOIS).sync)
    }

    @Test
    fun outroDeckVazioNadaAFazer() {
        val b = Bancada()
        b.sb3() // abrir a saída manda o mixer dos dois canais: conta só a partir da carga
        b.pendriveLido()
        val desde = b.motor.comandos.size
        b.carregar(Deck.UM)
        assertEquals(emptyList<String>(), b.comandosDoDois(desde))
        assertFalse(b.deck(Deck.DOIS).sync)
    }

    @Test
    fun outroDeckSemSyncNadaAFazer() {
        val b = doisDecksTocando()
        b.play(Deck.UM)
        val andamento = b.motor.andamento[1]
        val desde = b.motor.comandos.size
        b.carregar(Deck.UM)
        assertEquals(emptyList<String>(), b.comandosDoDois(desde))
        assertEquals(andamento, b.motor.andamento[1], 0.0)
        assertFalse(b.deck(Deck.DOIS).sync)
    }
}
