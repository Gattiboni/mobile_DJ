package dev.gattiboni.mobiledj.controle

import dev.gattiboni.mobiledj.biblioteca.Coluna
import dev.gattiboni.mobiledj.biblioteca.Sentido
import dev.gattiboni.mobiledj.biblioteca.Volume
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** LB-01 a LB-07 e o pendrive retirado (§5.4). */
class BibliotecaTest {
    private val OUTRO = Volume("/storage/OUTRO", "OUTRO")
    private val VAZIO = Volume("/storage/FOTOS", "FOTOS")

    @Test
    fun lb01_comUmSoPendriveComBibliotecaLeSozinho() {
        val b = Bancada()
        b.acesso(true)
        b.volumes(VolumeEncontrado(b.PEN, true), VolumeEncontrado(VAZIO, false))
        assertEquals(listOf(b.PEN), b.leitor.lidos)
        assertEquals(b.PEN, b.r.app.lendoVolume)
        b.bibliotecaLida()
        assertEquals(b.PEN, b.r.app.volumeLido)
        assertNull(b.r.app.lendoVolume)
    }

    @Test
    fun lb01_comMaisDeUmOBotaoMostraALista() {
        val b = Bancada()
        b.acesso(true)
        b.volumes(VolumeEncontrado(b.PEN, true), VolumeEncontrado(OUTRO, true))
        assertTrue("não lê sozinho", b.leitor.lidos.isEmpty())
        b.e(BotaoPendriveTocado(Origem.TELA, b.agora))
        assertTrue(b.r.app.escolhendoVolume)
        b.e(PendriveEscolhido(OUTRO, Origem.TELA, b.agora))
        assertFalse(b.r.app.escolhendoVolume)
        assertEquals(listOf(OUTRO), b.leitor.lidos)
    }

    @Test
    fun lb01_pendriveSemBibliotecaApareceComoTal() {
        val b = Bancada()
        b.acesso(true)
        b.volumes(VolumeEncontrado(b.PEN, true), VolumeEncontrado(VAZIO, false))
        assertEquals(VolumeEncontrado(VAZIO, false), b.r.app.volumes[1])
        val antes = b.avisoId()
        b.e(PendriveEscolhido(VAZIO, Origem.TELA, b.agora))
        assertTrue("escolher o sem biblioteca é recusa", b.avisoId() > antes)
        assertEquals(listOf(b.PEN), b.leitor.lidos)
    }

    @Test
    fun lb01_semAcessoOBotaoLevaAConcessao() {
        val b = Bancada()
        b.volumes(VolumeEncontrado(b.PEN, true))
        assertTrue("sem acesso não lê", b.leitor.lidos.isEmpty())
        b.e(BotaoPendriveTocado(Origem.TELA, b.agora))
        assertEquals(1, b.sistema.telasAcesso)
        b.acesso(true)
        assertEquals("com o acesso concedido, lê sozinho", listOf(b.PEN), b.leitor.lidos)
    }

    @Test
    fun lb02_crateAbreNaOrdemDoSeratoETodasAsFaixasTemABibliotecaInteira() {
        val b = Bancada()
        b.pendriveLido()
        assertEquals(TODAS_AS_FAIXAS, b.r.app.crateAberto)
        assertEquals(b.faixas, b.r.app.linhas)
        assertEquals(b.crates, b.r.app.crates)
        b.e(CrateTocado(0, Origem.TELA, b.agora))
        assertEquals(0, b.r.app.crateAberto)
        assertEquals(listOf(b.faixas[2], b.faixas[0]), b.r.app.linhas)
        b.e(CrateTocado(TODAS_AS_FAIXAS, Origem.TELA, b.agora))
        assertEquals(b.faixas, b.r.app.linhas)
    }

    @Test
    fun lb03_bibliotecaLidaMostraAsFaixasEAContagemDePulados() {
        // §6: banco truncado lê o que der e mostra a contagem.
        val b = Bancada()
        b.acesso(true)
        b.volumes(VolumeEncontrado(b.PEN, true))
        b.bibliotecaLida(pulados = 3)
        assertEquals(3, b.r.app.registrosPulados)
        assertEquals(3, b.r.app.linhas.size)
    }

    @Test
    fun lb03_erroNaLeituraDaUmAviso() {
        val b = Bancada()
        b.acesso(true)
        b.volumes(VolumeEncontrado(b.PEN, true))
        b.e(BibliotecaTerminou(b.PEN, null, "banco ilegível", Origem.SISTEMA, b.agora))
        assertNull(b.r.app.volumeLido)
        assertTrue(b.r.app.aviso!!.texto.contains("banco ilegível"))
    }

    @Test
    fun lb04_tresToquesCrescenteDecrescenteOrdemDoCrate() {
        val b = Bancada()
        b.pendriveLido()
        val bpm = { b.r.app.linhas.map { it.bpmBanco } }
        b.e(CabecalhoTocado(Coluna.BPM, Origem.TELA, b.agora))
        assertEquals(Ordenacao(Coluna.BPM, Sentido.CRESCENTE), b.r.app.ordenacao)
        assertEquals(listOf(120.0, 124.0, null), bpm())
        b.e(CabecalhoTocado(Coluna.BPM, Origem.TELA, b.agora))
        assertEquals(Ordenacao(Coluna.BPM, Sentido.DECRESCENTE), b.r.app.ordenacao)
        assertEquals(listOf(124.0, 120.0, null), bpm())
        b.e(CabecalhoTocado(Coluna.BPM, Origem.TELA, b.agora))
        assertNull(b.r.app.ordenacao)
        assertEquals(b.faixas, b.r.app.linhas)
    }

    @Test
    fun lb04_outraColunaComecaDeNovoNoCrescente() {
        val b = Bancada()
        b.pendriveLido()
        b.e(CabecalhoTocado(Coluna.BPM, Origem.TELA, b.agora))
        b.e(CabecalhoTocado(Coluna.SONG, Origem.TELA, b.agora))
        assertEquals(Ordenacao(Coluna.SONG, Sentido.CRESCENTE), b.r.app.ordenacao)
    }

    @Test
    fun lb04_aSelecaoAcompanhaAFaixaAoOrdenar() {
        // LACUNA: o contrato não diz o que acontece com a seleção ao ordenar.
        val b = Bancada()
        b.pendriveLido()
        b.e(LinhaTocada(0, Origem.TELA, b.agora)) // Alfa, 120
        b.e(CabecalhoTocado(Coluna.BPM, Origem.TELA, b.agora))
        b.e(CabecalhoTocado(Coluna.BPM, Origem.TELA, b.agora)) // decrescente: Bravo, Alfa, Charlie
        assertEquals(1, b.r.app.selecionada)
        assertEquals("Alfa", b.r.app.linhas[b.r.app.selecionada].titulo)
    }

    @Test
    fun lb05_browseMoveUmaLinhaPorPassoParandoNasPontas() {
        val b = Bancada()
        b.pendriveLido()
        b.e(BrowseGirou(1, Origem.SB3, b.agora))
        assertEquals(0, b.r.app.selecionada)
        b.e(BrowseGirou(1, Origem.SB3, b.agora))
        assertEquals(1, b.r.app.selecionada)
        b.e(BrowseGirou(10, Origem.SB3, b.agora))
        assertEquals(2, b.r.app.selecionada)
        b.e(BrowseGirou(-1, Origem.SB3, b.agora))
        assertEquals(1, b.r.app.selecionada)
        b.e(BrowseGirou(-10, Origem.SB3, b.agora))
        assertEquals(0, b.r.app.selecionada)
    }

    @Test
    fun lb05_linhaTocadaSeleciona() {
        val b = Bancada()
        b.pendriveLido()
        b.e(LinhaTocada(2, Origem.TELA, b.agora))
        assertEquals(2, b.r.app.selecionada)
        b.e(LinhaTocada(9, Origem.TELA, b.agora))
        assertEquals("índice que não existe não muda nada", 2, b.r.app.selecionada)
    }

    @Test
    fun lb06_faixaSemGridTocaSemSync() {
        val b = Bancada()
        b.carregar(Deck.DOIS)
        b.carregar(Deck.UM, b.faixaCarregada(grid = null, dados = b.faixas[2]))
        b.play(Deck.UM)
        assertEquals(Situacao.TOCANDO, b.deck(Deck.UM).situacao)
        assertFalse(b.deck(Deck.UM).temGrid)
        b.assertRecusa { b.sync(Deck.UM) }
    }

    @Test
    fun lb07_liberarPendriveCancelaCargaMostraPodeTirarEAbreATelaDeDesmontar() {
        val b = Bancada()
        b.carregar(Deck.UM)
        b.play(Deck.UM)
        b.load(Deck.DOIS)
        assertEquals(Situacao.CARREGANDO, b.deck(Deck.DOIS).situacao)
        b.e(LiberarPendriveTocado(Origem.TELA, b.agora))
        assertEquals(listOf(Deck.DOIS), b.carga.cancelados)
        assertEquals(Situacao.VAZIO, b.deck(Deck.DOIS).situacao)
        assertTrue(b.r.app.podeTirar)
        assertEquals(1, b.sistema.telasDesmontar)
        assertEquals("faixas já carregadas continuam tocando", Situacao.TOCANDO, b.deck(Deck.UM).situacao)
        assertTrue(b.motor.tocando[0])
    }

    @Test
    fun lb07_depoisDeLiberarABibliotecaSomeENaoReleSozinho() {
        // LACUNA: o contrato não diz se a biblioteca fica na tela depois de liberar.
        val b = Bancada()
        b.pendriveLido()
        b.e(LiberarPendriveTocado(Origem.TELA, b.agora))
        assertNull(b.r.app.volumeLido)
        assertTrue(b.r.app.linhas.isEmpty())
        b.volumes(VolumeEncontrado(b.PEN, true)) // aviso repetido do sistema
        assertEquals(1, b.leitor.lidos.size)
        b.volumes() // tirou
        assertFalse(b.r.app.podeTirar)
        b.volumes(VolumeEncontrado(b.PEN, true)) // pôs de novo
        assertEquals(2, b.leitor.lidos.size)
    }

    @Test
    fun pendriveRetiradoOsDecksSeguemABibliotecaSomeECargaNovaRecusada() {
        val b = Bancada()
        b.carregar(Deck.UM)
        b.play(Deck.UM)
        b.volumes() // pendrive saiu
        assertEquals(Situacao.TOCANDO, b.deck(Deck.UM).situacao)
        assertNull(b.r.app.volumeLido)
        assertTrue(b.r.app.linhas.isEmpty())
        assertTrue(b.r.app.crates.isEmpty())
        b.assertRecusa { b.load(Deck.DOIS) }
        assertEquals(1, b.carga.pedidos.size)
    }

    @Test
    fun leituraDeVolumeQueSaiuNoMeioEDescartada() {
        val b = Bancada()
        b.acesso(true)
        b.volumes(VolumeEncontrado(b.PEN, true))
        b.volumes()
        b.bibliotecaLida()
        assertNull(b.r.app.volumeLido)
    }
}
