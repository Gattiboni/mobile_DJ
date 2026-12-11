package dev.gattiboni.bancada.t4

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Sequências inventadas, de propósito longe dos números da SB3. */
class ClassificadorTest {

    private val ms = 1_000_000L

    /** Monta eventos a partir de mensagens de 3 bytes, 10 ms entre uma e outra (ou o passo pedido). */
    private fun ev(vararg msgs: List<Int>, passoNs: Long = 10 * ms): List<Evento> =
        msgs.mapIndexed { i, b -> Evento(MensagemMidi(b), i * passoNs) }

    @Test
    fun nadaChegou() {
        assertEquals(TipoControle.NADA, Classificador.classificar(emptyList()).tipo)
    }

    @Test
    fun botaoLigaEDesliga() {
        val c = Classificador.classificar(ev(listOf(0x94, 0x2A, 0x7F), listOf(0x94, 0x2A, 0x00)))
        assertEquals(TipoControle.BOTAO, c.tipo)
        assertEquals(Fonte(TipoFonte.NOTA, 5, 0x2A), c.principal)
        assertEquals(listOf(0x94, 0x2A, 0x7F), c.liga)
        assertEquals(listOf(0x94, 0x2A, 0x00), c.desliga)
        assertEquals(0, c.faixaMin)
        assertEquals(127, c.faixaMax)
    }

    @Test
    fun botaoComIntrusa() {
        val c = Classificador.classificar(ev(
            listOf(0x94, 0x2A, 0x7F), listOf(0xB9, 0x05, 0x10), listOf(0x84, 0x2A, 0x40),
        ))
        assertEquals(TipoControle.BOTAO, c.tipo)
        assertEquals(1, c.intrusas.size)
        assertEquals(Fonte(TipoFonte.CONTROLE, 10, 0x05), c.intrusas[0].msg.fonte)
        assertEquals(listOf(0x84, 0x2A, 0x40), c.desliga)
    }

    @Test
    fun botaoSoLiga() {
        assertEquals(TipoControle.BOTAO_SO_LIGA, Classificador.classificar(ev(listOf(0x90, 0x01, 0x64))).tipo)
    }

    @Test
    fun continuoDeSeteBits() {
        val vals = (0..127 step 3) + (127 downTo 0 step 5)
        val c = Classificador.classificar(vals.mapIndexed { i, v -> Evento(MensagemMidi(listOf(0xB3, 0x15, v)), i * ms) })
        assertEquals(TipoControle.CONTINUO_7, c.tipo)
        assertEquals(Fonte(TipoFonte.CONTROLE, 4, 0x15), c.principal)
        assertEquals(0, c.faixaMin)
        assertEquals(127, c.faixaMax)
        assertNull(c.centro)
    }

    @Test
    fun parDeCatorzeBits() {
        // valor de 0 a 16383 em passos de 100: grosso no controle 0x0A, fino no 0x2F; manda grosso e depois fino.
        val l = ArrayList<Evento>()
        var t = 0L
        for (v in 0..16383 step 100) {
            l += Evento(MensagemMidi(listOf(0xB5, 0x0A, v shr 7)), t); t += 1 * ms
            l += Evento(MensagemMidi(listOf(0xB5, 0x2F, v and 0x7F)), t); t += 15 * ms
        }
        // uma intrusa de outro canal no meio
        l.add(10, Evento(MensagemMidi(listOf(0xB8, 0x0A, 0x33)), l[10].tempoNs))
        val c = Classificador.classificar(l)
        assertEquals(TipoControle.CONTINUO_14, c.tipo)
        assertEquals(0x0A, c.grosso!!.numero)
        assertEquals(0x2F, c.fino!!.numero)
        assertEquals(6, c.grosso!!.canal)
        assertEquals(0, c.faixaMin)
        assertEquals(16300, c.faixaMax)
        assertEquals(1, c.intrusas.size)
        assertEquals(listOf(0x0A, 0x2F), c.fontes.map { it.numero })
    }

    @Test
    fun parComFinoChegandoPrimeiro() {
        val l = ArrayList<Evento>()
        var t = 0L
        for (v in 16383 downTo 0 step 77) {
            l += Evento(MensagemMidi(listOf(0xB0, 0x31, v and 0x7F)), t); t += 1 * ms
            l += Evento(MensagemMidi(listOf(0xB0, 0x11, v shr 7)), t); t += 12 * ms
        }
        val c = Classificador.classificar(l)
        assertEquals(TipoControle.CONTINUO_14, c.tipo)
        assertEquals(0x11, c.grosso!!.numero)
        assertEquals(0x31, c.fino!!.numero)
    }

    @Test
    fun doisKnobsSeparadosNaoViramPar() {
        // dois controles do mesmo canal, mas em momentos diferentes: o segundo é intruso
        val a = (0..127 step 4).mapIndexed { i, v -> Evento(MensagemMidi(listOf(0xB2, 0x01, v)), i * 30 * ms) }
        val b = (0..20 step 4).mapIndexed { i, v -> Evento(MensagemMidi(listOf(0xB2, 0x02, v)), 5_000 * ms + i * 30 * ms) }
        val c = Classificador.classificar(a + b)
        assertEquals(TipoControle.CONTINUO_7, c.tipo)
        assertEquals(b.size, c.intrusas.size)
    }

    @Test
    fun relativoComCentroNoMeio() {
        // centro inventado em 0x50: +1, +2, -1, -3
        val c = Classificador.classificar(ev(
            listOf(0xB1, 0x0D, 0x51), listOf(0xB1, 0x0D, 0x51), listOf(0xB1, 0x0D, 0x52),
            listOf(0xB1, 0x0D, 0x4F), listOf(0xB1, 0x0D, 0x4D), listOf(0xB1, 0x0D, 0x4F),
        ))
        assertEquals(TipoControle.RELATIVO, c.tipo)
        assertEquals(0x50, c.centro)
        assertEquals(-3, c.desvioMin)
        assertEquals(2, c.desvioMax)
    }

    @Test
    fun relativoEmComplementoDeDois() {
        val c = Classificador.classificar(ev(
            listOf(0xBA, 0x1C, 0x01), listOf(0xBA, 0x1C, 0x01), listOf(0xBA, 0x1C, 0x7F), listOf(0xBA, 0x1C, 0x7E),
        ))
        assertEquals(TipoControle.RELATIVO, c.tipo)
        assertEquals(0, c.centro)
        assertEquals(-2, c.desvioMin)
        assertEquals(1, c.desvioMax)
    }

    @Test
    fun relativoDeUmLadoSoFicaIndefinido() {
        val c = Classificador.classificar(ev(*Array(8) { listOf(0xB1, 0x0D, 0x51) }))
        assertEquals(TipoControle.INDEFINIDO, c.tipo)
    }

    @Test
    fun contaPassosDaVolta() {
        val f = Fonte(TipoFonte.CONTROLE, 3, 0x0E)
        val l = ev(
            listOf(0xB2, 0x0E, 0x51), listOf(0xB2, 0x0E, 0x52), listOf(0x92, 0x30, 0x7F), listOf(0xB2, 0x0E, 0x51),
            listOf(0xB2, 0x0E, 0x4F),
        )
        val (passos, n) = Classificador.contarPassos(l, f, 0x50)
        assertEquals(1 + 2 + 1 - 1, passos)
        assertEquals(4, n)
    }

    @Test
    fun desvioDaVoltaEm128() {
        assertEquals(1, Classificador.desvio(1, 0))
        assertEquals(-1, Classificador.desvio(127, 0))
        assertEquals(-2, Classificador.desvio(0x4E, 0x50))
    }

    @Test
    fun chegadaMediaEPior() {
        val c = Chegada()
        assertNull(c.mediaMs)
        c.somar(1.0); c.somar(3.0); c.somar(2.0)
        assertEquals(2.0, c.mediaMs!!, 1e-9)
        assertEquals(3.0, c.piorMs, 1e-9)
    }

    @Test
    fun toqueDoJogGuardaNotaEGiroSeparados() {
        // Toque com o prato se mexendo junto: o giro manda mais mensagens que a nota.
        val c = Classificador.classificarToque(ev(
            listOf(0x93, 0x41, 0x7F),
            listOf(0xB3, 0x2C, 0x41), listOf(0xB3, 0x2C, 0x3F), listOf(0xB3, 0x2C, 0x41), listOf(0xB3, 0x2C, 0x41),
            listOf(0x93, 0x41, 0x00),
        ))
        assertEquals(TipoControle.BOTAO, c.tipo)
        assertEquals(Fonte(TipoFonte.NOTA, 4, 0x41), c.principal)
        assertEquals(0, c.intrusas.size)
        assertEquals(2, c.todasAsFontes.size)
        val giro = c.todasAsFontes.first { it.fonte.tipo == TipoFonte.CONTROLE }
        assertEquals(Fonte(TipoFonte.CONTROLE, 4, 0x2C), giro.fonte)
        assertEquals(4, giro.mensagens)
        assertEquals(0x3F, giro.valorMin)
        assertEquals(0x41, giro.valorMax)
        assertEquals(true, c.obs.contains("controle canal 4 n 0x2C"))
        // Na classificação comum, o mesmo passo perderia a nota como intrusa.
        assertEquals(TipoFonte.CONTROLE, Classificador.classificar(ev(
            listOf(0x93, 0x41, 0x7F),
            listOf(0xB3, 0x2C, 0x41), listOf(0xB3, 0x2C, 0x3F), listOf(0xB3, 0x2C, 0x41), listOf(0xB3, 0x2C, 0x41),
            listOf(0x93, 0x41, 0x00),
        )).principal!!.tipo)
    }

    @Test
    fun toqueSemNotaRegistraTudo() {
        val c = Classificador.classificarToque(ev(
            listOf(0xB6, 0x11, 0x41), listOf(0xB6, 0x11, 0x3F), listOf(0xB6, 0x12, 0x05),
        ))
        assertEquals(0, c.intrusas.size)
        assertEquals(2, c.todasAsFontes.size)
        assertEquals(true, c.obs.contains("nenhuma nota chegou"))
        assertEquals(TipoControle.NADA, Classificador.classificarToque(emptyList()).tipo)
    }
}
