package dev.gattiboni.mobiledj.midi

import dev.gattiboni.mobiledj.controle.AutoLoopApertado
import dev.gattiboni.mobiledj.controle.BrowseGirou
import dev.gattiboni.mobiledj.controle.CanalMudou
import dev.gattiboni.mobiledj.controle.ControleCanal
import dev.gattiboni.mobiledj.controle.CrossfaderMudou
import dev.gattiboni.mobiledj.controle.CueApertado
import dev.gattiboni.mobiledj.controle.CueFoneApertado
import dev.gattiboni.mobiledj.controle.CueSolto
import dev.gattiboni.mobiledj.controle.Deck
import dev.gattiboni.mobiledj.controle.Evento
import dev.gattiboni.mobiledj.controle.JogGirou
import dev.gattiboni.mobiledj.controle.KeyLockApertado
import dev.gattiboni.mobiledj.controle.LoadApertado
import dev.gattiboni.mobiledj.controle.LoopDobroApertado
import dev.gattiboni.mobiledj.controle.LoopMetadeApertado
import dev.gattiboni.mobiledj.controle.MasterCueApertado
import dev.gattiboni.mobiledj.controle.Origem
import dev.gattiboni.mobiledj.controle.PitchMudou
import dev.gattiboni.mobiledj.controle.PlayApertado
import dev.gattiboni.mobiledj.controle.SyncApertado
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Cada linha da tabela da §4.5 com bytes de exemplo. Os bytes daqui foram escritos a partir do
 * CONTRATO.md, não do MapaSb3: é a conferência do mapa contra a fonte.
 */
class MapaSb3Test {

    private val o = Origem.SB3
    private val t = 1_000L

    private fun novo() = InterpretadorSb3(MapaSb3.MAPA, RelogioFalso(t))

    private fun confere(descricao: String, esperado: Evento, vararg bytes: Int) {
        val i = novo()
        val eventos = i.bytes(*bytes)
        assertEquals(descricao, esperado, eventos.last())
        assertEquals("$descricao: nada descartado", 0L, i.descartadas)
    }

    // ---- Botões do deck: 0x90 deck 1, 0x91 deck 2; 127 aperta.

    @Test
    fun botoesDoDeck1() {
        val d = Deck.UM
        confere("PLAY 1", PlayApertado(d, o, t), 0x90, 0x0B, 0x7F)
        confere("CUE 1", CueApertado(d, o, t), 0x90, 0x0C, 0x7F)
        confere("SYNC 1", SyncApertado(d, o, t), 0x90, 0x58, 0x7F)
        confere("KEY LOCK 1", KeyLockApertado(d, o, t), 0x90, 0x1A, 0x7F)
        confere("AUTO LOOP 1", AutoLoopApertado(d, o, t), 0x90, 0x14, 0x7F)
        confere("1/2X 1", LoopMetadeApertado(d, o, t), 0x90, 0x12, 0x7F)
        confere("2X 1", LoopDobroApertado(d, o, t), 0x90, 0x13, 0x7F)
        confere("CUE de fone 1", CueFoneApertado(d, o, t), 0x90, 0x54, 0x7F)
    }

    @Test
    fun botoesDoDeck2() {
        val d = Deck.DOIS
        confere("PLAY 2", PlayApertado(d, o, t), 0x91, 0x0B, 0x7F)
        confere("CUE 2", CueApertado(d, o, t), 0x91, 0x0C, 0x7F)
        confere("SYNC 2", SyncApertado(d, o, t), 0x91, 0x58, 0x7F)
        confere("KEY LOCK 2", KeyLockApertado(d, o, t), 0x91, 0x1A, 0x7F)
        confere("AUTO LOOP 2", AutoLoopApertado(d, o, t), 0x91, 0x14, 0x7F)
        confere("1/2X 2", LoopMetadeApertado(d, o, t), 0x91, 0x12, 0x7F)
        confere("2X 2", LoopDobroApertado(d, o, t), 0x91, 0x13, 0x7F)
        confere("CUE de fone 2", CueFoneApertado(d, o, t), 0x91, 0x54, 0x7F)
    }

    @Test
    fun cueSoltoNosDoisDecks() {
        confere("CUE 1 solto", CueSolto(Deck.UM, o, t), 0x90, 0x0C, 0x00)
        confere("CUE 2 solto", CueSolto(Deck.DOIS, o, t), 0x91, 0x0C, 0x00)
    }

    // ---- Botões do mixer: 0x96.

    @Test
    fun botoesDoMixer() {
        confere("LOAD 1", LoadApertado(Deck.UM, o, t), 0x96, 0x46, 0x7F)
        confere("LOAD 2", LoadApertado(Deck.DOIS, o, t), 0x96, 0x47, 0x7F)
        confere("MASTER CUE", MasterCueApertado(o, t), 0x96, 0x5B, 0x7F)
    }

    // ---- 14 bits: grosso e fino no máximo dão nível 1.

    @Test
    fun paresDoDeck() {
        for ((st, d) in listOf(0xB0 to Deck.UM, 0xB1 to Deck.DOIS)) {
            confere("TEMPO $d", PitchMudou(d, 1f, o, t), st, 0x00, 0x7F, st, 0x20, 0x7F)
            confere("TRIM $d", CanalMudou(d, ControleCanal.TRIM, 1f, o, t), st, 0x04, 0x7F, st, 0x24, 0x7F)
            confere("HI $d", CanalMudou(d, ControleCanal.HI, 1f, o, t), st, 0x07, 0x7F, st, 0x27, 0x7F)
            confere("MID $d", CanalMudou(d, ControleCanal.MID, 1f, o, t), st, 0x0B, 0x7F, st, 0x2B, 0x7F)
            confere("LOW $d", CanalMudou(d, ControleCanal.LOW, 1f, o, t), st, 0x0F, 0x7F, st, 0x2F, 0x7F)
            confere("Fader $d", CanalMudou(d, ControleCanal.FADER, 1f, o, t), st, 0x13, 0x7F, st, 0x33, 0x7F)
        }
    }

    @Test
    fun paresDoMixer() {
        confere("FILTER 1", CanalMudou(Deck.UM, ControleCanal.FILTRO, 1f, o, t), 0xB6, 0x17, 0x7F, 0xB6, 0x37, 0x7F)
        confere("FILTER 2", CanalMudou(Deck.DOIS, ControleCanal.FILTRO, 1f, o, t), 0xB6, 0x18, 0x7F, 0xB6, 0x38, 0x7F)
        confere("Crossfader", CrossfaderMudou(1f, o, t), 0xB6, 0x1F, 0x7F, 0xB6, 0x3F, 0x7F)
    }

    // ---- Relativos.

    @Test
    fun jogTopoEBordaNosDoisDecks() {
        for ((st, d) in listOf(0xB0 to Deck.UM, 0xB1 to Deck.DOIS)) {
            confere("Jog topo $d +1", JogGirou(d, 1, o, t), st, 0x23, 0x41)
            confere("Jog topo $d -1", JogGirou(d, -1, o, t), st, 0x23, 0x3F)
            confere("Jog borda $d +1", JogGirou(d, 1, o, t), st, 0x21, 0x41)
            confere("Jog borda $d -2", JogGirou(d, -2, o, t), st, 0x21, 0x3E)
        }
    }

    @Test
    fun browse() {
        confere("BROWSE 1", BrowseGirou(1, o, t), 0xB6, 0x40, 0x01)
        confere("BROWSE 127", BrowseGirou(-1, o, t), 0xB6, 0x40, 0x7F)
    }

    // ---- Ignorados: em silêncio, sem contar.

    @Test
    fun masterLevelEHeadphonesLevelSaoIgnoradosSemContar() {
        val i = novo()
        val e = i.bytes(
            0xB6, 0x08, 0x40, 0xB6, 0x28, 0x10, // MASTER LEVEL
            0xB6, 0x0D, 0x40, 0xB6, 0x2D, 0x10, // HEADPHONES LEVEL
        )
        assertTrue(e.isEmpty())
        assertEquals(0L, i.descartadas)
    }

    @Test
    fun mapaNaoTemEnderecoRepetido() {
        novo() // o init recusa endereço repetido
    }
}
