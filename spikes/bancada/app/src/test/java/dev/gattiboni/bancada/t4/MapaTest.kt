package dev.gattiboni.bancada.t4

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapaTest {

    @Suppress("UNCHECKED_CAST")
    private fun controles(a: Map<String, Any?>) = a["controles"] as List<Map<String, Any?>>

    /** Anti-contaminação: sem a SB3, o mapa sai todo pendente e sem nenhum número MIDI. */
    @Test
    fun semCapturaTudoPendenteESemNumeros() {
        val a = Mapa.montar(EstadoT4(), "agora", null)
        val cs = controles(a)
        assertEquals(Controles.LISTA.size, cs.size)
        assertTrue(cs.all { it["estado"] == "pendente" })
        assertTrue(cs.none { "canal" in it || "numeros" in it })
        assertTrue(cs.filter { "luz" in it }.all { (it["luz"] as Map<*, *>)["estado"] == "pendente" })
        assertEquals(Controles.LISTA.size + 2, a["pendentes"])
    }

    @Test
    fun capturaEntraComoChegou() {
        val e = EstadoT4()
        val ev = listOf(
            Evento(MensagemMidi(listOf(0x9C, 0x44, 0x7F)), 0),
            Evento(MensagemMidi(listOf(0x9C, 0x44, 0x00)), 1),
        )
        e.capturas["d1.play"] = Classificador.classificar(ev)
        val play = controles(Mapa.montar(e, "agora", "teste")).first { it["id"] == "d1.play" }
        assertEquals("capturado", play["estado"])
        assertEquals("botao", play["tipo"])
        assertEquals(13, play["canal"])
        assertEquals(listOf(0x44), play["numeros"])
        assertEquals(listOf("0x44"), play["numeros_hex"])
    }

    @Test
    fun luzDaHipoteseSaiMarcada() {
        val e = EstadoT4()
        e.luzes["d2.sync"] = ResultadoLuz("acende_e_apaga", FonteLuz.HIPOTESE, listOf(0x95, 0x22, 0x7F), listOf(0x95, 0x22, 0x00))
        val sync = controles(Mapa.montar(e, "agora", null)).first { it["id"] == "d2.sync" }
        val luz = sync["luz"] as Map<*, *>
        assertEquals("hipotese", luz["fonte"])
        assertEquals(6, luz["canal"])
        assertEquals("pendente", sync["estado"]) // a captura segue pendente
    }

    @Test
    fun listaCobreOEscopo() {
        val funcoes = Controles.LISTA.map { it.funcao }.toSet()
        listOf("DK-01", "DK-02", "DK-03", "DK-04", "DK-05", "DK-06", "DK-07", "JG-01/JG-02",
            "MX-01", "MX-02", "MX-03", "MX-04", "MX-05", "MX-06", "MX-07", "MX-08", "MX-09", "MX-10", "LB-05",
        ).forEach { assertTrue("falta $it", it in funcoes) }
        assertEquals(Controles.LISTA.size, Controles.LISTA.map { it.id }.toSet().size)
    }

    // Anti-contaminação do código-fonte (nenhum número das hipóteses em Mapa, Classificador, Midi e Controles):
    // conferida pelo orquestrador por busca no código, não aqui; teste de JVM não lê disco fora de src/test/resources.
}
