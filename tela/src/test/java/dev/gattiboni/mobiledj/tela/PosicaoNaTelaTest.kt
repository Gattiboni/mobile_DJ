package dev.gattiboni.mobiledj.tela

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PosicaoNaTelaTest {

    private val ms = 1_000_000L
    private val lat = 150 * ms
    private val total = 44_100.0 * 300

    @Test
    fun tocandoSomaODecorridoEDescontaALatencia() {
        val p = PosicaoNaTela()
        // Medido no quadro 441.000 há 10 ms, andamento 1: 441.000 + 441 - 6.615.
        val r = p.calcular(441_000.0, 1_000 * ms, 1.0, true, lat, 1_010 * ms, total)
        assertEquals(441_000.0 + 441 - 6_615, r, 1e-6)
    }

    @Test
    fun andamentoEntraNasDuasContas() {
        val p = PosicaoNaTela()
        val r = p.calcular(441_000.0, 1_000 * ms, 1.08, true, lat, 1_020 * ms, total)
        assertEquals(441_000.0 + (20 - 150) * 1.08 * 44.1, r, 1e-6)
    }

    @Test
    fun pausadoMostraOQuadroSemDesconto() {
        val p = PosicaoNaTela()
        assertEquals(88_200.0, p.calcular(88_200.0, 5 * ms, 1.0, false, lat, 900 * ms, total), 1e-9)
    }

    @Test
    fun aoDarPlayAAgulhaEsperaOSomNovo() {
        val p = PosicaoNaTela()
        p.calcular(100_000.0, 1 * ms, 1.0, false, lat, 10 * ms, total)
        // Play: medição logo depois; a conta daria 100.000 - 6.615, a agulha fica em 100.000.
        assertEquals(100_000.0, p.calcular(100_000.0, 20 * ms, 1.0, true, lat, 20 * ms, total), 1e-9)
        // 100 ms depois, a conta ainda dá menos que o ponto de partida.
        assertEquals(100_000.0, p.calcular(104_410.0, 120 * ms, 1.0, true, lat, 120 * ms, total), 1e-9)
        // 200 ms depois do play, o som novo já chegou: vale a conta.
        val r = p.calcular(108_820.0, 220 * ms, 1.0, true, lat, 220 * ms, total)
        assertEquals(108_820.0 - 6_615, r, 1e-6)
        assertTrue(r > 100_000.0)
    }

    @Test
    fun aoPausarAAgulhaAndaAteOPontoDeParada() {
        val p = PosicaoNaTela()
        val antes = p.calcular(200_000.0, 1_000 * ms, 1.0, true, lat, 1_000 * ms, total)
        assertEquals(200_000.0 - 6_615, antes, 1e-6)
        // Pausou no 200.000: 50 ms depois a agulha andou 2.205 quadros, sem saltar.
        val meio = p.calcular(200_000.0, 1_000 * ms, 1.0, false, lat, 1_050 * ms, total)
        assertEquals(antes + 2_205, meio, 1e-6)
        // Passada a latência, para no ponto de parada.
        assertEquals(200_000.0, p.calcular(200_000.0, 1_000 * ms, 1.0, false, lat, 1_300 * ms, total), 1e-9)
        assertEquals(200_000.0, p.calcular(200_000.0, 1_000 * ms, 1.0, false, lat, 1_400 * ms, total), 1e-9)
    }

    @Test
    fun cueDepoisDePausarValeNaHora() {
        val p = PosicaoNaTela()
        p.calcular(500_000.0, 1_000 * ms, 1.0, true, lat, 1_000 * ms, total)
        // CUE tocando: volta ao ponto de cue e pausa. Salto para trás vale na hora.
        assertEquals(44_100.0, p.calcular(44_100.0, 1_010 * ms, 1.0, false, lat, 1_016 * ms, total), 1e-9)
    }

    @Test
    fun saltoTocandoValeNaHora() {
        val p = PosicaoNaTela()
        p.calcular(500_000.0, 1_000 * ms, 1.0, true, lat, 1_000 * ms, total)
        // Toque na visão geral: o motor salta para 2.000.000.
        val r = p.calcular(2_000_000.0, 1_008 * ms, 1.0, true, lat, 1_016 * ms, total)
        assertEquals(2_000_000.0 + 8 * 44.1 - 6_615, r, 1e-6)
        val atras = p.calcular(10_000.0, 1_024 * ms, 1.0, true, lat, 1_032 * ms, total)
        assertEquals(10_000.0 + 8 * 44.1 - 6_615, atras, 1e-6)
    }

    @Test
    fun tocandoNaoVoltaPorTremida() {
        val p = PosicaoNaTela()
        // Medição no quadro 441.000 em 1.000 ms; na tela, em 1.021 ms: 441.000 + 926,1 - 6.615.
        val a = p.calcular(441_000.0, 1_000 * ms, 1.0, true, lat, 1_021 * ms, total)
        assertEquals(441_000.0 + 21 * 44.1 - 6_615, a, 1e-6)
        // Pedaço seguinte (882 quadros) carimbado 2 ms atrasado: a conta daria 44 quadros atrás.
        val b = p.calcular(441_882.0, 1_022 * ms, 1.0, true, lat, 1_022 * ms, total)
        assertTrue(441_882.0 - 6_615 < a)
        assertEquals(a, b, 1e-9)
    }

    @Test
    fun ficaDentroDaFaixa() {
        val p = PosicaoNaTela()
        assertEquals(0.0, p.calcular(1_000.0, 1_000 * ms, 1.0, true, lat, 1_000 * ms, total), 1e-9)
        val q = PosicaoNaTela()
        assertEquals(total, q.calcular(total, 1_000 * ms, 1.0, true, 0, 2_000 * ms, total), 1e-9)
    }

    @Test
    fun semMedicaoAindaNaoExtrapola() {
        val p = PosicaoNaTela()
        assertEquals(0.0, p.calcular(0.0, 0, 1.0, true, 0, 5_000 * ms, total), 1e-9)
    }
}
