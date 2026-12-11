package dev.gattiboni.mobiledj.biblioteca.serato

import dev.gattiboni.mobiledj.biblioteca.Camelot
import dev.gattiboni.mobiledj.biblioteca.Formato
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

/** Banco e crates contra os arquivos reais do pendrive (src/test/resources/volume). Portado da bancada (T2). */
class LeitorSeratoTest {

    private fun rec(n: String) = javaClass.getResourceAsStream("/volume/_Serato_/$n")!!.use { it.readBytes() }

    private val banco by lazy { LeitorBancoSerato.ler(rec("database V2")) }

    @Test
    fun bancoJuntaOsDuplicados() {
        assertEquals(1174, banco.registros)
        assertEquals(587, banco.faixas.size)
        assertEquals(587, banco.juntados)
        assertEquals(0, banco.semCaminho)
        assertEquals(0, banco.truncados)
        assertEquals(0, banco.blocosDesconhecidos)
        assertEquals(0, banco.pulados)
        assertEquals(587, banco.faixas.map { it.caminho }.toSet().size)
        assertTrue(banco.faixas.all { it.titulo.isNotEmpty() })
    }

    @Test
    fun bancoFormatosTonsBpmEDuracao() {
        val porFormato = banco.faixas.groupingBy { it.formato }.eachCount()
        assertEquals(214, porFormato[Formato.MP3])
        assertEquals(373, porFormato[Formato.M4A])
        assertEquals(2, porFormato.size)
        assertTrue(banco.faixas.all { it.tomOriginal.isNotEmpty() })
        assertTrue(banco.faixas.all { Camelot.naTabela(it.tomOriginal) })
        assertTrue(banco.faixas.all { Camelot.posicao(it.tomCamelot) != null })
        assertTrue(banco.faixas.all { it.bpmBanco != null })
        assertEquals(70.0, banco.faixas.minOf { it.bpmBanco!! }, 0.001)
        assertEquals(138.0, banco.faixas.maxOf { it.bpmBanco!! }, 0.001)
        assertEquals(21, banco.faixas.count { it.comentario.isEmpty() })
        // 228 registros completos não trazem a duração (campo ausente: nulo). As que trazem são legíveis
        // e nenhuma passa de 12 minutos.
        assertEquals(228, banco.faixas.count { it.duracaoS == null })
        assertTrue(banco.faixas.mapNotNull { it.duracaoS }.all { it > 0 && it < 12 * 60.0 })
    }

    @Test
    fun bancoPrimeiraFaixa() {
        val f = banco.faixas.first()
        assertEquals("ACID HOUSE/303 AM.mp3", f.caminho)
        assertEquals("303 AM", f.titulo)
        assertEquals("Roy of the Ravers", f.artista)
        assertEquals("", f.album) // campo ausente vira vazio
        assertEquals("Cm", f.tomOriginal)
        assertEquals("5A", f.tomCamelot)
        assertEquals(89.82, f.bpmBanco!!, 0.001)
        assertEquals(4 * 60 + 2.69, f.duracaoS!!, 1e-9) // "04:02.69"
        assertEquals(Formato.MP3, f.formato)
    }

    @Test
    fun bancoTruncadoNaoQuebra() {
        val b = rec("database V2")
        val r = LeitorBancoSerato.ler(b.copyOf(b.size / 2 + 3))
        assertTrue(r.truncados >= 1)
        assertTrue(r.pulados >= 1)
        assertTrue(r.faixas.size in 1 until 587)
        val lixo = LeitorBancoSerato.ler(ByteArray(37) { (it * 31).toByte() })
        assertEquals(0, lixo.faixas.size)
        assertTrue(lixo.pulados >= 1)
    }

    @Test
    fun ficaOPrimeiroCompleto() {
        val vazio = bloco("otrk", campo("pfil", "a/x.mp3") + campo("tbpm", "0.00"))
        val completo = bloco("otrk", campo("pfil", "a/x.mp3") + campo("tsng", "X") + campo("tkey", "Dbm") +
            campo("tbpm", "120.00") + campo("tlen", "03:02.00") + bloco("zzzz", byteArrayOf(1, 2, 3)))
        val outroCompleto = bloco("otrk", campo("pfil", "a/x.mp3") + campo("tsng", "Y"))
        val r = LeitorBancoSerato.ler(bloco("vrsn", ByteArray(4)) + vazio + completo + outroCompleto)
        assertEquals(1, r.faixas.size)
        assertEquals("X", r.faixas[0].titulo)
        assertEquals("12A", r.faixas[0].tomCamelot)
        assertEquals(120.0, r.faixas[0].bpmBanco!!, 0.0)
        assertEquals(182.0, r.faixas[0].duracaoS!!, 1e-9)
        assertEquals(1, r.camposIgnorados["zzzz"])
        assertEquals(2, r.juntados)
        assertEquals(0, r.pulados) // campo não usado não conta como pulado
    }

    @Test
    fun registroSemCaminhoEBlocoDesconhecidoSaoPuladosEContados() {
        val semCaminho = bloco("otrk", campo("tsng", "sem caminho"))
        val bom = bloco("otrk", campo("pfil", "b/y.m4a") + campo("tsng", "Y") + campo("tkey", "Xyz"))
        val r = LeitorBancoSerato.ler(bloco("vrsn", ByteArray(4)) + bloco("qqqq", ByteArray(2)) + semCaminho + bom)
        assertEquals(1, r.faixas.size)
        assertEquals("Xyz", r.faixas[0].tomCamelot) // fora da tabela: o texto como veio
        assertEquals(null, r.faixas[0].bpmBanco)
        assertEquals(null, r.faixas[0].duracaoS)
        assertEquals(1, r.semCaminho)
        assertEquals(1, r.blocosDesconhecidos)
        assertEquals(2, r.pulados)
    }

    @Test
    fun cratesReais() {
        val acid = LeitorCrateSerato.ler("ACID HOUSE", rec("Subcrates/ACID HOUSE.crate"))
        assertEquals(34, acid.crate.caminhos.size)
        assertEquals("ACID HOUSE/303 AM.mp3", acid.crate.caminhos.first())
        assertEquals(0, acid.truncados)

        val heavy = LeitorCrateSerato.ler("Heavy House", rec("Subcrates/Heavy House.crate"))
        assertEquals(265, heavy.crate.caminhos.size)
        assertEquals(0, heavy.truncados)

        val q = LeitorCrateSerato.ler("Quarantine 20202803", rec("Subcrates/Quarantine 20202803.crate"))
        assertEquals(listOf("Electros/Neutron Dance.m4a"), q.crate.caminhos)

        val caminhos = banco.faixas.map { it.caminho }.toSet()
        for (c in listOf(acid, heavy, q)) assertTrue(c.crate.caminhos.all { it in caminhos })
    }

    @Test
    fun crateTruncadoEVazioNaoQuebram() {
        val b = rec("Subcrates/ACID HOUSE.crate")
        val ultimo = (b.size - 4 downTo 0).first { String(b, it, 4, Charsets.ISO_8859_1) == "otrk" }
        val r = LeitorCrateSerato.ler("x", b.copyOf(ultimo + 20))
        assertEquals(33, r.crate.caminhos.size)
        assertEquals(1, r.truncados)
        assertEquals(0, LeitorCrateSerato.ler("vazio", ByteArray(0)).crate.caminhos.size)
        val soCabecalho = LeitorCrateSerato.ler("cab", bloco("vrsn", ByteArray(8)))
        assertEquals(0, soCabecalho.crate.caminhos.size)
        assertEquals(0, soCabecalho.truncados)
    }

    @Test
    fun nomeDoCrate() {
        assertEquals("ACID HOUSE", LeitorCrateSerato.nomeDoArquivo("ACID HOUSE.crate"))
        assertEquals("House / Deep", LeitorCrateSerato.nomeDoArquivo("House%%Deep.crate"))
    }

    @Test
    fun duracao() {
        assertEquals(182.0, Duracao.segundos("03:02.00")!!, 1e-9)
        assertEquals(242.69, Duracao.segundos("04:02.69")!!, 1e-9)
        assertEquals(3723.5, Duracao.segundos("1:02:03.5")!!, 1e-9)
        assertEquals(42.25, Duracao.segundos("42,25")!!, 1e-9)
        assertEquals(65.0, Duracao.segundos(" 1:05 ")!!, 1e-9)
        for (t in listOf("", "  ", "abc", "1::2", "1:2:3:4", "-1:00", "1:xx")) assertNull(t, Duracao.segundos(t))
    }

    companion object {
        fun bloco(nome: String, conteudo: ByteArray): ByteArray {
            val o = ByteArrayOutputStream()
            o.write(nome.toByteArray(Charsets.ISO_8859_1))
            val n = conteudo.size
            o.write(byteArrayOf((n ushr 24).toByte(), (n ushr 16).toByte(), (n ushr 8).toByte(), n.toByte()))
            o.write(conteudo)
            return o.toByteArray()
        }

        fun campo(nome: String, texto: String) = bloco(nome, texto.toByteArray(Charsets.UTF_16BE))
    }
}
