package dev.gattiboni.mobiledj.midi

import dev.gattiboni.mobiledj.controle.CanalMudou
import dev.gattiboni.mobiledj.controle.ControleCanal
import dev.gattiboni.mobiledj.controle.CrossfaderMudou
import dev.gattiboni.mobiledj.controle.Deck
import dev.gattiboni.mobiledj.controle.JogGirou
import dev.gattiboni.mobiledj.controle.Origem
import dev.gattiboni.mobiledj.controle.PitchMudou
import dev.gattiboni.mobiledj.controle.PlayApertado
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InterpretadorSb3Test {

    private val relogio = RelogioFalso()
    private val i = InterpretadorSb3(MapaSb3.MAPA, relogio)

    private fun nivelDe(e: Any): Float = when (e) {
        is PitchMudou -> e.nivel
        is CanalMudou -> e.nivel
        is CrossfaderMudou -> e.nivel
        else -> error("não é nível: $e")
    }

    // ---------------------------------------------------------------- 14 bits

    @Test
    fun parJuntaGrossoEFino() {
        val e = i.bytes(0xB0, 0x00, 0x40, 0xB0, 0x20, 0x05) // (0x40 << 7) | 5 = 8197
        assertEquals(2, e.size)
        assertEquals(8192f / 16383f, nivelDe(e.first()), 0f) // só o grosso, fino ainda desconhecido
        assertEquals(8197f / 16383f, nivelDe(e.last()), 0f)
    }

    @Test
    fun soOGrossoAtualizaComOFinoQueTiver() {
        i.bytes(0xB1, 0x13, 0x10, 0xB1, 0x33, 0x05)
        val e = i.bytes(0xB1, 0x13, 0x11).single() // fino segue 5
        assertEquals(CanalMudou(Deck.DOIS, ControleCanal.FADER, ((0x11 shl 7) or 5) / 16383f, Origem.SB3, relogio.agora), e)
    }

    @Test
    fun soOFinoAtualizaComOGrossoQueTiver() {
        i.bytes(0xB6, 0x1F, 0x20, 0xB6, 0x3F, 0x00)
        val e = i.bytes(0xB6, 0x3F, 0x7F).single()
        assertEquals(((0x20 shl 7) or 0x7F) / 16383f, nivelDe(e), 0f)
    }

    @Test
    fun primeiraMensagemSoComOFinoUsaGrossoZero() {
        val e = i.bytes(0xB0, 0x24, 0x7F).single()
        assertEquals(127f / 16383f, nivelDe(e), 0f)
    }

    @Test
    fun parNasPontasDaZeroEUm() {
        assertEquals(0f, nivelDe(i.bytes(0xB0, 0x00, 0x00, 0xB0, 0x20, 0x00).last()), 0f)
        assertEquals(1f, nivelDe(i.bytes(0xB0, 0x00, 0x7F, 0xB0, 0x20, 0x7F).last()), 0f)
    }

    @Test
    fun valorRepetidoNaoGeraEventoNovo() {
        i.bytes(0xB0, 0x07, 0x40, 0xB0, 0x27, 0x00)
        assertTrue(i.bytes(0xB0, 0x27, 0x00).isEmpty())
    }

    @Test
    fun paresDeDecksDiferentesNaoSeMisturam() {
        i.bytes(0xB0, 0x04, 0x7F, 0xB0, 0x24, 0x7F)
        val e = i.bytes(0xB1, 0x04, 0x00).single()
        assertEquals(CanalMudou(Deck.DOIS, ControleCanal.TRIM, 0f, Origem.SB3, relogio.agora), e)
    }

    @Test
    fun reiniciarEsqueceAsMetades() {
        i.bytes(0xB0, 0x00, 0x7F, 0xB0, 0x20, 0x7F)
        i.reiniciar()
        assertEquals(127f / 16383f, nivelDe(i.bytes(0xB0, 0x20, 0x7F).single()), 0f)
    }

    // ---------------------------------------------------------------- relativos

    @Test
    fun jogTopoEBordaViramOMesmoEvento() {
        val topo = i.bytes(0xB0, 0x23, 0x43).single()
        val borda = i.bytes(0xB0, 0x21, 0x43).single()
        assertEquals(JogGirou(Deck.UM, 3, Origem.SB3, relogio.agora), topo)
        assertEquals(topo, borda)
    }

    @Test
    fun jogNoCentroNaoGeraEvento() {
        assertTrue(i.bytes(0xB0, 0x23, 0x40).isEmpty())
    }

    @Test
    fun jogSomaPassosDeVariasMensagens() {
        val e = i.bytes(0xB1, 0x21, 0x41, 0xB1, 0x21, 0x42, 0xB1, 0x21, 0x3F)
        assertEquals(listOf(1, 2, -1), e.map { (it as JogGirou).passos })
    }

    // ---------------------------------------------------------------- botões e protocolo

    @Test
    fun botaoSoltoQueNaoECueNaoGeraEvento() {
        assertTrue(i.bytes(0x90, 0x0B, 0x00).isEmpty())
        assertTrue(i.bytes(0x80, 0x0B, 0x40).isEmpty()) // nota desliga também solta
        assertEquals(0L, i.descartadas)
    }

    @Test
    fun cueSoltoPorNotaDesliga() {
        assertEquals(1, i.bytes(0x81, 0x0C, 0x00).size)
    }

    @Test
    fun statusCorrenteEPacoteQuebrado() {
        assertTrue(i.bytes(0x90, 0x0B).isEmpty())
        val e = i.bytes(0x7F, 0x0B, 0x7F) // fecha a primeira; segunda por status corrente
        assertEquals(listOf(PlayApertado(Deck.UM, Origem.SB3, relogio.agora), PlayApertado(Deck.UM, Origem.SB3, relogio.agora)), e)
    }

    @Test
    fun instanteVemDoRelogio() {
        relogio.agora = 42_000L
        assertEquals(42_000L, i.bytes(0x90, 0x0B, 0x7F).single().instanteNs)
    }

    // ---------------------------------------------------------------- descarte contado

    @Test
    fun mensagemForaDoMapaEDescartadaEContada() {
        assertTrue(i.bytes(0x90, 0x01, 0x7F).isEmpty()) // nota que não existe
        assertTrue(i.bytes(0xB0, 0x50, 0x10).isEmpty()) // controle que não existe
        assertTrue(i.bytes(0x92, 0x0B, 0x7F).isEmpty()) // canal que não existe
        assertTrue(i.bytes(0x96, 0x0B, 0x7F).isEmpty()) // PLAY no canal do mixer
        assertEquals(4L, i.descartadas)
    }

    @Test
    fun outrosTiposDeMensagemSaoContados() {
        assertTrue(i.bytes(0xE0, 0x00, 0x40, 0xC0, 0x05).isEmpty()) // pitch bend e programa
        assertEquals(2L, i.descartadas)
    }

    @Test
    fun sysexETempoRealNaoContamNemAtrapalham() {
        val e = i.bytes(0xF0, 0x00, 0x40, 0x05, 0xF7, 0xF8, 0x90, 0x0B, 0x7F)
        assertEquals(1, e.size)
        assertEquals(0L, i.descartadas)
    }
}
