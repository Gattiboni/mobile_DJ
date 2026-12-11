package dev.gattiboni.mobiledj.motor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidacaoTest {
    @Test
    fun deckAceitaZeroEUm() {
        assertEquals(0, Validacao.deck(0))
        assertEquals(1, Validacao.deck(1))
    }

    @Test(expected = IllegalArgumentException::class)
    fun deckDoisNaoExiste() {
        Validacao.deck(2)
    }

    @Test(expected = IllegalArgumentException::class)
    fun deckNegativoNaoExiste() {
        Validacao.deck(-1)
    }

    @Test
    fun nivelSaturaEmZeroEUm() {
        assertEquals(0f, Validacao.nivel(-0.1f, 0.5f), 0f)
        assertEquals(1f, Validacao.nivel(1.7f, 0.5f), 0f)
        assertEquals(0.3f, Validacao.nivel(0.3f, 0.5f), 0f)
        assertEquals(0.5f, Validacao.nivel(Float.NaN, 0.5f), 0f)
        assertEquals(1f, Validacao.nivel(Float.POSITIVE_INFINITY, 0.5f), 0f)
    }

    @Test
    fun andamentoSaturaNaFaixaDoMotor() {
        assertEquals(1.08, Validacao.andamento(1.08), 0.0)
        assertEquals(0.92, Validacao.andamento(0.92), 0.0)
        assertEquals(Validacao.ANDAMENTO_MAX, Validacao.andamento(3.0), 0.0)
        assertEquals(Validacao.ANDAMENTO_MIN, Validacao.andamento(0.0), 0.0)
        assertEquals(Validacao.ANDAMENTO_MIN, Validacao.andamento(-1.0), 0.0)
        assertEquals(1.0, Validacao.andamento(Double.NaN), 0.0)
    }

    @Test
    fun faixaDeAndamentoCobrePitchEJog() {
        // Pitch de ±8% (§1) com folga para o empurrão do jog.
        assertTrue(Validacao.ANDAMENTO_MIN < 0.92)
        assertTrue(Validacao.ANDAMENTO_MAX > 1.08)
    }

    @Test
    fun quadroNegativoViraZero() {
        assertEquals(0L, Validacao.quadro(-5))
        assertEquals(44_100L, Validacao.quadro(44_100))
    }

    @Test
    fun loopPrecisaDeFimDepoisDoInicio() {
        assertTrue(Validacao.loopValido(0, 1))
        assertTrue(Validacao.loopValido(44_100, 88_200))
        assertFalse(Validacao.loopValido(100, 100))
        assertFalse(Validacao.loopValido(100, 50))
        assertFalse(Validacao.loopValido(-1, 50))
    }

    @Test
    fun alocacaoDentroDeUmByteBuffer() {
        assertTrue(Validacao.alocavel(1))
        assertTrue(Validacao.alocavel(44_100L * 60 * 12))  // faixa de 12 minutos
        assertTrue(Validacao.alocavel(Validacao.MAX_QUADROS))
        assertFalse(Validacao.alocavel(Validacao.MAX_QUADROS + 1))
        assertFalse(Validacao.alocavel(0))
        assertFalse(Validacao.alocavel(-10))
        assertTrue(Validacao.bytes(Validacao.MAX_QUADROS) <= Int.MAX_VALUE)
    }

    @Test
    fun bytesSaoQuatroPorQuadro() {
        assertEquals(4L * 44_100, Validacao.bytes(44_100))
    }

    @Test
    fun escritaDentroDaFaixaPassa() {
        Validacao.conferirEscrita(quadrosFaixa = 100, quadroInicial = 0, tamanhoPcm = 200, quadrosNoBloco = 100)
        Validacao.conferirEscrita(quadrosFaixa = 100, quadroInicial = 90, tamanhoPcm = 50, quadrosNoBloco = 10)
        Validacao.conferirEscrita(quadrosFaixa = 100, quadroInicial = 100, tamanhoPcm = 0, quadrosNoBloco = 0)
    }

    @Test(expected = IndexOutOfBoundsException::class)
    fun escritaQuePassaDoFimFalha() {
        Validacao.conferirEscrita(quadrosFaixa = 100, quadroInicial = 95, tamanhoPcm = 20, quadrosNoBloco = 10)
    }

    @Test(expected = IndexOutOfBoundsException::class)
    fun escritaAntesDoComecoFalha() {
        Validacao.conferirEscrita(quadrosFaixa = 100, quadroInicial = -1, tamanhoPcm = 20, quadrosNoBloco = 10)
    }

    @Test(expected = IndexOutOfBoundsException::class)
    fun pcmCurtoDemaisFalha() {
        Validacao.conferirEscrita(quadrosFaixa = 100, quadroInicial = 0, tamanhoPcm = 19, quadrosNoBloco = 10)
    }

    @Test(expected = IllegalArgumentException::class)
    fun blocoNegativoFalha() {
        Validacao.conferirEscrita(quadrosFaixa = 100, quadroInicial = 0, tamanhoPcm = 20, quadrosNoBloco = -1)
    }
}
