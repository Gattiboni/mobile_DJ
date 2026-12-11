package dev.gattiboni.mobiledj.faixa

import dev.gattiboni.mobiledj.biblioteca.Formato
import dev.gattiboni.mobiledj.biblioteca.Grid
import dev.gattiboni.mobiledj.biblioteca.Marcador
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContasTest {

    @Test
    fun mp3AndaTrintaMsParaTras() {
        // O caso do D30: grid do Serato em 0,2131 s; o bumbo no áudio do Android em 0,18 s.
        val g = CorrecaoGrid.corrigir(Grid(listOf(Marcador(0.2131, 124.0))), Formato.MP3)!!
        assertEquals((0.2131 - 0.030) * 44100, g.primeiraBatidaQuadros, 1e-6)
        assertEquals(0.18 * 44100, g.primeiraBatidaQuadros, 0.01 * 44100) // dentro do passo de 10 ms da medição
        assertEquals(124.0, g.bpm, 0.0)
        assertEquals(30.0, AjustesFaixa.CORRECAO_GRID_MP3_MS, 0.0)
    }

    @Test
    fun m4aSemCorrecao() {
        val g = CorrecaoGrid.corrigir(Grid(listOf(Marcador(1.0529, 127.0))), Formato.M4A)!!
        assertEquals(1.0529 * 44100, g.primeiraBatidaQuadros, 1e-6)
        assertEquals(127.0, g.bpm, 0.0)
        assertEquals(0.0, CorrecaoGrid.corrigir(Grid(listOf(Marcador(0.0, 120.0))), Formato.OUTRO)!!.primeiraBatidaQuadros, 0.0)
    }

    @Test
    fun correcaoVemDoParametro() {
        val g = CorrecaoGrid.corrigir(Grid(listOf(Marcador(1.0, 120.0))), Formato.MP3, correcaoMp3Ms = 26.0)!!
        assertEquals(0.974 * 44100, g.primeiraBatidaQuadros, 1e-6)
    }

    @Test
    fun variosMarcadoresPrimeiraPosicaoEUltimoBpm() {
        val g = CorrecaoGrid.corrigir(Grid(listOf(Marcador(0.5), Marcador(15.5), Marcador(30.0, 124.0))), Formato.M4A)!!
        assertEquals(0.5 * 44100, g.primeiraBatidaQuadros, 1e-9)
        assertEquals(124.0, g.bpm, 0.0)
    }

    @Test
    fun semGridOuBpmRuimViraNulo() {
        assertNull(CorrecaoGrid.corrigir(Grid.VAZIO, Formato.MP3))
        assertNull(CorrecaoGrid.corrigir(Grid(listOf(Marcador(0.1))), Formato.MP3))
        assertNull(CorrecaoGrid.corrigir(Grid(listOf(Marcador(0.1, 0.0))), Formato.MP3))
        assertNull(CorrecaoGrid.corrigir(Grid(listOf(Marcador(0.1, Double.NaN))), Formato.MP3))
        assertNull(CorrecaoGrid.corrigir(Grid(listOf(Marcador(Double.NaN, 120.0))), Formato.M4A))
        // Grid bem no começo de um mp3: batida antes do primeiro quadro, ainda válida.
        assertTrue(CorrecaoGrid.corrigir(Grid(listOf(Marcador(0.01, 120.0))), Formato.MP3)!!.primeiraBatidaQuadros < 0)
    }

    @Test
    fun quadrosDaConversao() {
        assertEquals(44100L, Conversao.quadrosSaida(48000, 48000))
        assertEquals(12345L, Conversao.quadrosSaida(12345, 44100))
        assertEquals(44100L * 360, Conversao.quadrosSaida(48000L * 360, 48000)) // 6 minutos
        assertEquals(88200L, Conversao.quadrosSaida(44100, 22050))
        assertEquals(Math.round(1001 * 44100.0 / 48000), Conversao.quadrosSaida(1001, 48000))
    }

    @Test
    fun etapasCobremDeZeroAUm() {
        assertEquals(0f, Etapa.DECODIFICAR.total(0f), 0f)
        assertEquals(1f, Etapa.GRID.total(1f), 0f)
        val etapas = Etapa.entries
        for (i in 1 until etapas.size) assertEquals(etapas[i - 1].fim, etapas[i].inicio, 0f)
        assertEquals(Etapa.CONVERTER.fim, Etapa.CONVERTER.total(5f), 0f) // limitada
        assertEquals(Etapa.ONDA.inicio, Etapa.ONDA.total(-1f), 0f)
    }

    @Test
    fun avisadorNaoVoltaNemRepeteESempreDaOUm() {
        val vistos = ArrayList<Float>()
        val a = Avisador(0.1f) { vistos += it }
        for (p in listOf(0f, 0.05f, 0.1f, 0.12f, 0.08f, 0.5f, 0.95f, 1f, 1f)) a.avisar(p)
        assertEquals(listOf(0f, 0.1f, 0.5f, 0.95f, 1f), vistos)
    }

    @Test
    fun estimativaDoDecodificador() {
        assertTrue(Decodificador.estimarBytes(180_000_000L, 44100, 2) >= 180L * 44100 * 2 * 2)
        assertTrue(Decodificador.estimarBytes(0, 44100, 2) > 0)
        assertEquals(32767.toShort(), Decodificador.floatParaShort(1.5f))
        assertEquals((-32768).toShort(), Decodificador.floatParaShort(-2f))
        assertEquals(0.toShort(), Decodificador.floatParaShort(0f))
    }
}
