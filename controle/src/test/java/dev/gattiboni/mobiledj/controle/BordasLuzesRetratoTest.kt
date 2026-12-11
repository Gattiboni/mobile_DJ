package dev.gattiboni.mobiledj.controle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** §6, erros e situações de borda (as de carga estão em Dk07CargaTest), e o ciclo de vida (§4.6). */
class BordasTest {
    @Test
    fun sb3DesligadaComFaixaTocandoPausaOsDecksOndeEstavamEFechaASaida() {
        val b = Bancada()
        val f = b.carregar(Deck.UM)
        b.carregar(Deck.DOIS)
        b.play(Deck.UM)
        b.andou(Deck.UM, 400_000.0)
        b.cue(Deck.DOIS) // deck 2 em prévia
        b.sb3(null)
        assertEquals(Situacao.PAUSADO, b.deck(Deck.UM).situacao)
        assertEquals(Situacao.PAUSADO, b.deck(Deck.DOIS).situacao)
        assertFalse(b.motor.tocando[0])
        assertFalse(b.motor.tocando[1])
        assertEquals("pausado onde estava", 400_000.0, b.motor.posicao[0], 0.0)
        assertEquals(f, b.deck(Deck.UM).faixa)
        assertFalse(b.motor.saidaAberta)
        assertFalse(b.r.app.sb3Audio)
    }

    @Test
    fun quandoASb3VoltaASaidaReabreEODjDaPlay() {
        val b = Bancada()
        b.carregar(Deck.UM)
        b.e(CanalMudou(Deck.UM, ControleCanal.FADER, 0.9f, Origem.SB3, b.agora))
        b.pitch(Deck.UM, 0.75f)
        b.play(Deck.UM)
        b.sb3(null)
        b.motor.mixer[0] = null
        b.motor.andamento[0] = 1.0
        b.sb3(9)
        assertTrue(b.motor.saidaAberta)
        assertEquals(9, b.motor.dispositivoAberto)
        assertTrue(b.r.app.sb3Audio)
        assertEquals("o motor recebe de novo o mixer", 0.9f, b.motor.mixer[0]!!.fader, 0f)
        assertEquals("e o estado dos decks", 1.04, b.motor.andamento[0], 1e-9)
        assertEquals("não toca sozinho", Situacao.PAUSADO, b.deck(Deck.UM).situacao)
        b.play(Deck.UM)
        assertEquals(Situacao.TOCANDO, b.deck(Deck.UM).situacao)
    }

    @Test
    fun saidaQueNaoAbreDaAvisoEOPlayRecusa() {
        val b = Bancada()
        b.motor.abrirDevolve = false
        b.carregar(Deck.UM)
        assertTrue(b.r.app.aviso != null)
        b.assertRecusa { b.play(Deck.UM) }
    }

    @Test
    fun semSb3OAppMostraABiblioteca() {
        val b = Bancada()
        b.pendriveLido()
        assertFalse(b.r.app.sb3Audio)
        assertEquals(3, b.r.app.linhas.size)
    }

    @Test
    fun falhaDeAudioEContadaEMostrada() {
        val b = Bancada()
        b.carregar()
        b.play()
        b.motor.falhasAcumuladas = 4
        b.tique()
        assertEquals(4L, b.r.app.falhasAudio)
        assertEquals("o som segue", Situacao.TOCANDO, b.deck(Deck.UM).situacao)
    }

    @Test
    fun saindoDaFrentePausaOsDecksEFechaASaidaEVoltandoReabre() {
        val b = Bancada()
        b.carregar()
        b.play()
        b.e(PrimeiroPlanoMudou(false, Origem.SISTEMA, b.agora))
        assertEquals(Situacao.PAUSADO, b.deck(Deck.UM).situacao)
        assertFalse(b.motor.saidaAberta)
        b.e(PrimeiroPlanoMudou(true, Origem.SISTEMA, b.agora))
        assertTrue(b.motor.saidaAberta)
        assertEquals(Situacao.PAUSADO, b.deck(Deck.UM).situacao)
    }

    @Test
    fun voltandoParaAFrenteSemSb3NaoAbreSaida() {
        val b = Bancada()
        b.e(PrimeiroPlanoMudou(false, Origem.SISTEMA, b.agora))
        b.e(PrimeiroPlanoMudou(true, Origem.SISTEMA, b.agora))
        assertTrue(b.motor.comandos.none { it.startsWith("abrirSaida") })
    }

    @Test
    fun sb3MidiApareceNoEstado() {
        val b = Bancada()
        b.e(Sb3MidiMudou(true, Origem.SISTEMA, b.agora))
        assertTrue(b.r.app.sb3Midi)
        b.e(Sb3MidiMudou(false, Origem.SISTEMA, b.agora))
        assertFalse(b.r.app.sb3Midi)
    }

    @Test
    fun doisEventosAoMesmoTempoEntramNaFilaNaOrdemDeChegada() {
        val b = Bancada()
        b.carregar() // pela linha do teste, antes de ligar a fila
        val fim = CountDownLatch(1)
        val vistos = mutableListOf<Boolean>()
        b.controle.assinar {
            vistos += it.mixer.masterNoFone
            if (it.app.selecionada == 2) fim.countDown()
        }
        b.controle.iniciar()
        // SB3 e tela ao mesmo tempo: MASTER CUE (SB3) e linha (tela), alternados.
        b.controle.enviar(MasterCueApertado(Origem.SB3, b.agora))
        b.controle.enviar(LinhaTocada(1, Origem.TELA, b.agora))
        b.controle.enviar(MasterCueApertado(Origem.SB3, b.agora))
        b.controle.enviar(LinhaTocada(2, Origem.TELA, b.agora))
        assertTrue(fim.await(5, TimeUnit.SECONDS))
        b.controle.encerrar()
        assertEquals(listOf(true, true, false, false), vistos)
    }


    @Test
    fun depoisDeEncerrarEventosSaoIgnorados() {
        val b = Bancada()
        b.controle.encerrar()
        val v = b.r.versao
        b.e(MasterCueApertado(Origem.SB3, b.agora))
        assertEquals(v, b.r.versao)
        assertFalse(b.r.mixer.masterNoFone)
    }
}

/** §3.5, luzes desejadas. */
class LuzesTest {
    @Test
    fun playAcesoTocandoEPiscandoComFaixaCarregadaEPausada() {
        val b = Bancada()
        b.agora = 0
        b.carregar()
        assertTrue(b.luz(Deck.UM).play)
        b.agora = Afinar.PLAY_PISCA_MEIO_PERIODO_NS
        b.tique()
        assertFalse(b.luz(Deck.UM).play)
        b.agora = 2 * Afinar.PLAY_PISCA_MEIO_PERIODO_NS
        b.tique()
        assertTrue(b.luz(Deck.UM).play)
        b.play()
        b.agora = 3 * Afinar.PLAY_PISCA_MEIO_PERIODO_NS
        b.tique()
        assertTrue("tocando fica acesa", b.luz(Deck.UM).play)
    }

    @Test
    fun playApagadoComDeckVazio() {
        val b = Bancada()
        b.agora = 0
        b.tique()
        assertFalse(b.luz(Deck.UM).play)
    }

    @Test
    fun cueAcesoParadoNoPontoDeCueOuEmPrevia() {
        val b = Bancada()
        b.carregar()
        assertTrue(b.luz(Deck.UM).cue)
        b.cue()
        assertTrue("em prévia", b.luz(Deck.UM).cue)
        b.play()
        b.cueSolto()
        assertFalse("tocando", b.luz(Deck.UM).cue)
        b.andou(Deck.UM, 50_000.0)
        b.play()
        assertFalse("pausado fora do cue", b.luz(Deck.UM).cue)
        b.cue()
        assertTrue("o ponto passou a ser aqui", b.luz(Deck.UM).cue)
    }

    @Test
    fun syncKeyLockAutoLoopELoad() {
        val b = Bancada()
        b.carregar(Deck.DOIS)
        b.carregar(Deck.UM)
        assertTrue(b.luz(Deck.UM).keyLock)
        b.keyLock()
        assertFalse(b.luz(Deck.UM).keyLock)
        b.sync(Deck.UM)
        assertTrue(b.luz(Deck.UM).sync)
        b.autoLoop()
        assertTrue(b.luz(Deck.UM).autoLoop)
        b.autoLoop()
        assertFalse(b.luz(Deck.UM).autoLoop)
        b.load()
        assertTrue(b.luz(Deck.UM).load)
        b.e(CargaTerminou(Deck.UM, b.carga.pedidos.last().pedido, b.faixaCarregada(), null, Origem.SISTEMA, b.agora))
        assertFalse(b.luz(Deck.UM).load)
    }

    @Test
    fun metadeEDobroNaoTemLuz() {
        // D27: LuzesDeck não tem campo para 1/2X e 2X; mudar o tamanho não acende nada.
        val b = Bancada()
        b.carregar()
        val antes = b.r.luzes
        b.metade()
        assertEquals(antes, b.r.luzes)
    }
}

/** §3.3: retrato imutável, publicado a cada mudança, com versão crescente. */
class RetratoTest {
    @Test
    fun cadaMudancaPublicaUmRetratoComVersaoMaior() {
        val b = Bancada()
        b.e(MasterCueApertado(Origem.SB3, b.agora))
        b.e(MasterCueApertado(Origem.SB3, b.agora))
        assertEquals(listOf(1L, 2L), b.publicados.map { it.versao })
        assertEquals(b.publicados.last(), b.r)
    }

    @Test
    fun tiqueSemMudancaNaoPublica() {
        val b = Bancada()
        b.agora = 0
        b.tique()
        val n = b.publicados.size
        repeat(5) {
            b.agora += 33_000_000L
            b.tique()
        }
        assertEquals(n, b.publicados.size)
    }

    @Test
    fun tiqueComNivelNovoPublica() {
        val b = Bancada()
        b.tique()
        val n = b.publicados.size
        b.agora += 40_000_000L
        b.motor.niveis[1] = 0.5f
        b.tique()
        assertEquals(n + 1, b.publicados.size)
    }

    @Test
    fun eventoSemEfeitoNaoPublica() {
        val b = Bancada()
        b.e(BrowseGirou(1, Origem.SB3, b.agora)) // sem biblioteca
        b.e(CueSolto(Deck.UM, Origem.SB3, b.agora))
        assertTrue(b.publicados.isEmpty())
        assertEquals(0L, b.r.versao)
    }

    @Test
    fun avisoNovoTemIdMaior() {
        val b = Bancada()
        b.play()
        val a = b.r.app.aviso!!.id
        b.play()
        assertTrue(b.r.app.aviso!!.id > a)
        assertEquals(2, b.publicados.size)
    }

    @Test
    fun retratoInicialNaoTemAviso() {
        assertNull(Bancada().r.app.aviso)
    }
}
