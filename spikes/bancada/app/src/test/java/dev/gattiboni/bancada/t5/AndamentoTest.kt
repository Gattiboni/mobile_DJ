package dev.gattiboni.bancada.t5

import org.junit.Assert.assertEquals
import org.junit.Test

class AndamentoTest {

    @Test fun progressoVaiDeMenos8AMais8EmPassosDe01() {
        assertEquals(-8.0, Andamento.pctDoProgresso(0), 1e-12)
        assertEquals(0.0, Andamento.pctDoProgresso(Andamento.CENTRO), 1e-12)
        assertEquals(8.0, Andamento.pctDoProgresso(Andamento.PASSOS), 1e-12)
        assertEquals(0.1, Andamento.pctDoProgresso(81), 1e-12)
        assertEquals(-0.1, Andamento.pctDoProgresso(79), 1e-12)
        assertEquals(161, Andamento.PASSOS + 1)  // 161 posições: -8,0 ... +8,0
    }

    @Test fun progressoForaDaFaixaELimitado() {
        assertEquals(-8.0, Andamento.pctDoProgresso(-5), 1e-12)
        assertEquals(8.0, Andamento.pctDoProgresso(999), 1e-12)
        assertEquals(0, Andamento.progressoDaPct(-12.0))
        assertEquals(160, Andamento.progressoDaPct(12.0))
    }

    @Test fun idaEVoltaEntreProgressoEPorcentagem() {
        for (p in 0..Andamento.PASSOS) assertEquals(p, Andamento.progressoDaPct(Andamento.pctDoProgresso(p)))
        assertEquals(95, Andamento.progressoDaPct(1.5))
        assertEquals(95, Andamento.progressoDaPct(1.54))  // arredonda ao passo de 0,1%
    }

    @Test fun porcentagemParaFator() {
        assertEquals(1.08, Andamento.fator(8.0), 1e-12)
        assertEquals(0.92, Andamento.fator(-8.0), 1e-12)
        assertEquals(1.0, Andamento.fator(0.0), 1e-12)
        assertEquals(1.001, Andamento.fator(0.1), 1e-12)
    }

    @Test fun empurraoSomaOuTira4Pontos() {
        assertEquals(1.04, Andamento.efetivo(0.0, 1), 1e-12)
        assertEquals(0.96, Andamento.efetivo(0.0, -1), 1e-12)
        assertEquals(1.12, Andamento.efetivo(8.0, 1), 1e-12)
        assertEquals(0.88, Andamento.efetivo(-8.0, -1), 1e-12)
        assertEquals(1.025, Andamento.efetivo(2.5, 0), 1e-12)
        assertEquals(1.04, Andamento.efetivo(0.0, 7), 1e-12)  // só o sentido conta
    }

    @Test fun varreduraTriangularEntreOsExtremos() {
        val per = 8000L
        assertEquals(-8.0, Andamento.varreduraPct(0, per), 1e-9)
        assertEquals(0.0, Andamento.varreduraPct(2000, per), 1e-9)
        assertEquals(8.0, Andamento.varreduraPct(4000, per), 1e-9)
        assertEquals(0.0, Andamento.varreduraPct(6000, per), 1e-9)
        assertEquals(-8.0, Andamento.varreduraPct(8000, per), 1e-9)
        // fase 0,5: o outro extremo ao mesmo tempo
        assertEquals(8.0, Andamento.varreduraPct(0, per, 0.5), 1e-9)
        for (t in 0L..20000L step 37) {
            val v = Andamento.varreduraPct(t, per)
            assert(v >= -8.0 - 1e-9 && v <= 8.0 + 1e-9)
        }
    }

    @Test fun textoDaPorcentagem() {
        assertEquals("+1,5%", Andamento.texto(1.5))
        assertEquals("-8,0%", Andamento.texto(-8.0))
        assertEquals("0,0%", Andamento.texto(0.0))
        assertEquals("0,0%", Andamento.texto(-0.01))
    }
}
