package dev.gattiboni.bancada.t5

import org.junit.Assert.assertEquals
import org.junit.Test

class EstatisticaTest {

    private val larg = 10_000L  // 10 µs

    @Test fun percentilPelaBordaSuperior() {
        val h = LongArray(100)
        h[0] = 98; h[5] = 1; h[50] = 1  // 100 amostras
        assertEquals(10_000L, Estatistica.percentilNs(h, larg, 0.5))
        assertEquals(60_000L, Estatistica.percentilNs(h, larg, 0.99))
        assertEquals(510_000L, Estatistica.percentilNs(h, larg, 1.0))
        assertEquals(0L, Estatistica.percentilNs(LongArray(10), larg, 0.99))
    }

    @Test fun maximoEAcimaDoLimite() {
        val h = LongArray(100)
        h[3] = 10; h[40] = 2; h[41] = 1
        assertEquals(420_000L, Estatistica.maximoNs(h, larg))
        assertEquals(3L, Estatistica.acimaDe(h, larg, 400_000L))
        assertEquals(0L, Estatistica.acimaDe(h, larg, 420_000L))
    }

    @Test fun janelaEntreDoisRetratos() {
        val hA = IntArray(5001)
        val hB = IntArray(5001)
        hB[100] = 49  // 1,00 a 1,01 ms
        hB[2100] = 1  // 21 ms: acima de um pedaço de 20 ms
        val antes = Retrato(longArrayOf(10, 5_000_000, 8820, 882, 0), hA, larg, longArrayOf(0, 0))
        val depois = Retrato(
            longArrayOf(60, 5_000_000 + 50L * 1_500_000, 8820 + 50L * 882, 882, 21_000_000),
            hB, larg, longArrayOf(25_000_000, 50_000_000),
        )
        val j = Estatistica.janela(antes, depois, 44100)
        assertEquals(50L, j.chamadas)
        assertEquals(1.5, j.mediaMs, 1e-9)
        assertEquals(882.0, j.quadrosPorPedaco, 1e-9)
        assertEquals(20.0, j.pedacoMs, 1e-9)
        assertEquals(7.5, j.pct(j.mediaMs), 1e-9)
        assertEquals(21.01, j.p99Ms, 1e-9)  // 50 amostras: o p99 cai na última
        assertEquals(21.01, j.maxMs, 1e-9)
        assertEquals(1L, j.acimaDoPedaco)
        assertEquals(0.5, Estatistica.mediaDeckMs(antes, depois, 0), 1e-9)
        assertEquals(1.0, Estatistica.mediaDeckMs(antes, depois, 1), 1e-9)

        val exato = Estatistica.janela(antes, depois, 44100, maxExatoNs = 21_003_000)
        assertEquals(21.003, exato.maxMs, 1e-9)
    }

    @Test fun janelaVazia() {
        val h = IntArray(10)
        val r = Retrato(longArrayOf(5, 100, 4410, 882, 0), h, larg, longArrayOf(0, 0))
        val j = Estatistica.janela(r, r, 44100)
        assertEquals(0L, j.chamadas)
        assertEquals(0.0, j.mediaMs, 0.0)
        assertEquals(0.0, j.pct(5.0), 0.0)
    }
}
