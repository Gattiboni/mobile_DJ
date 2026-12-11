package dev.gattiboni.bancada.t2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

/** Banco e crates contra os arquivos reais do pendrive (src/test/resources/serato). */
class LeitorSeratoTest {

    private fun rec(n: String) = javaClass.getResourceAsStream("/serato/$n")!!.use { it.readBytes() }

    private val banco by lazy { LeitorBancoSerato.ler(rec("database_V2.bin")) }

    @Test
    fun bancoJuntaOsDuplicados() {
        assertEquals(1174, banco.registros)
        assertEquals(587, banco.faixas.size)
        assertEquals(587, banco.descartados)
        assertEquals(0, banco.semCaminho)
        assertEquals(0, banco.truncados)
        assertEquals(587, banco.faixas.map { it.caminho }.toSet().size)
        assertTrue(banco.faixas.all { it.titulo.isNotEmpty() })
    }

    @Test
    fun bancoFormatosTonsEBpm() {
        val porFormato = banco.faixas.groupingBy { it.formato }.eachCount()
        assertEquals(214, porFormato["mp3"])
        assertEquals(373, porFormato["m4a"])
        assertEquals(2, porFormato.size)
        // Todo registro completo tem tom, e todos os tons estão na tabela de Camelot.
        assertTrue(banco.faixas.all { it.tomOriginal.isNotEmpty() })
        assertTrue(banco.faixas.all { Camelot.converter(it.tomOriginal) != null })
        assertTrue(banco.faixas.all { it.bpm != null })
        assertEquals(70.0, banco.faixas.minOf { it.bpm!! }, 0.001)
        assertEquals(138.0, banco.faixas.maxOf { it.bpm!! }, 0.001)
        assertEquals(21, banco.faixas.count { it.comentario.isEmpty() })
        // Taxa: depois de juntar, 122 em 44.1k e 75 em 48.0k (o INSUMOS conta 123 e 76 porque inclui duplicados).
        val taxas = banco.faixas.groupingBy { it.taxa }.eachCount()
        assertEquals(122, taxas["44.1k"])
        assertEquals(75, taxas["48.0k"])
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
        assertEquals(89.82, f.bpm!!, 0.001)
        assertEquals("04:02.69", f.duracao)
        assertEquals("mp3", f.tipo)
    }

    @Test
    fun bancoTruncadoNaoQuebra() {
        val b = rec("database_V2.bin")
        val cortado = b.copyOf(b.size / 2 + 3)
        val r = LeitorBancoSerato.ler(cortado)
        assertTrue(r.truncados >= 1)
        assertTrue(r.faixas.size in 1 until 587)
        // lixo puro
        val lixo = LeitorBancoSerato.ler(ByteArray(37) { (it * 31).toByte() })
        assertEquals(0, lixo.faixas.size)
    }

    @Test
    fun registroVazioAntesDoCompletoFicaOCompleto() {
        val vazio = bloco("otrk", campo("pfil", "a/x.mp3") + campo("tbpm", "0.00"))
        val completo = bloco("otrk", campo("pfil", "a/x.mp3") + campo("tsng", "X") + campo("tkey", "Dbm") +
            campo("tbpm", "120.00") + bloco("zzzz", byteArrayOf(1, 2, 3)))
        val r = LeitorBancoSerato.ler(bloco("vrsn", ByteArray(4)) + vazio + completo)
        assertEquals(1, r.faixas.size)
        assertEquals("X", r.faixas[0].titulo)
        assertEquals("12A", r.faixas[0].tomCamelot)
        assertEquals(120.0, r.faixas[0].bpm!!, 0.0)
        assertEquals(1, r.camposIgnorados["zzzz"])
        assertEquals(1, r.descartados)
    }

    @Test
    fun cratesReais() {
        val acid = LeitorCrateSerato.ler("ACID HOUSE", rec("ACID HOUSE.crate"))
        assertEquals(34, acid.crate.caminhos.size)
        assertEquals("ACID HOUSE/303 AM.mp3", acid.crate.caminhos.first())
        assertEquals(0, acid.truncados)

        val heavy = LeitorCrateSerato.ler("Heavy House", rec("Heavy House.crate"))
        assertEquals(265, heavy.crate.caminhos.size)
        assertEquals(0, heavy.truncados)

        // O menor crate não está vazio: tem uma faixa.
        val q = LeitorCrateSerato.ler("Quarantine 20202803", rec("Quarantine 20202803.crate"))
        assertEquals(listOf("Electros/Neutron Dance.m4a"), q.crate.caminhos)

        // Todo caminho dos crates existe no banco.
        val caminhos = banco.faixas.map { it.caminho }.toSet()
        for (c in listOf(acid, heavy, q)) assertTrue(c.crate.caminhos.all { it in caminhos })
    }

    @Test
    fun crateTruncadoEVazioNaoQuebram() {
        val b = rec("ACID HOUSE.crate")
        // corta no meio do último otrk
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
    fun faixaAusenteNaBibliotecaENula() {
        val bib = Biblioteca(banco.faixas, emptyList(), banco, 0, emptyList())
        assertNull(bib.faixa("nao/existe.mp3"))
        assertEquals("303 AM", bib.faixa("ACID HOUSE/303 AM.mp3")!!.titulo)
        assertEquals(0, bib.tonsForaDaTabela.size)
        assertEquals(0, bib.semTom)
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
