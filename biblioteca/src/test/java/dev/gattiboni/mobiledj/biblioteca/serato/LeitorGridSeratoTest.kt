package dev.gattiboni.mobiledj.biblioteca.serato

import dev.gattiboni.mobiledj.biblioteca.Grid

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.Base64

/** Grid do Serato contra as tags reais (mp3 e m4a) e casos montados. Portado da bancada (T2). */
class LeitorGridSeratoTest {

    private fun rec(n: String) = javaClass.getResourceAsStream("/volume/$n")!!.use { it.readBytes() }

    private fun ok(r: ResultadoGrid): Grid {
        assertTrue("esperava Ok, veio $r", r is ResultadoGrid.Ok)
        return (r as ResultadoGrid.Ok).grid
    }

    @Test
    fun mp3Real() {
        val g = ok(LeitorGridSerato.deId3(rec("ACID HOUSE/303 AM.mp3")))
        assertEquals(1, g.marcadores.size)
        assertEquals(0.0670, g.marcadores[0].posicaoS, 0.0005)
        assertEquals(89.82, g.marcadores[0].bpm!!, 0.005)
    }

    @Test
    fun m4aReal() {
        val g = ok(LeitorGridSerato.deMoov(rec("teste/do you love me.m4a")))
        assertEquals(1, g.marcadores.size)
        assertEquals(1.0529, g.marcadores[0].posicaoS, 0.0005)
        assertEquals(127.0, g.marcadores[0].bpm!!, 0.005)
    }

    @Test
    fun mp3ComoArquivo() {
        // Tag real seguida de "áudio" falso: o leitor lê só a tag.
        val arquivo = rec("ACID HOUSE/303 AM.mp3") + ByteArray(5000) { 0x55 }
        val g = ok(LeitorGridSerato.deMp3(BytesEmMemoria(arquivo)))
        assertEquals(89.82, g.marcadores[0].bpm!!, 0.005)
        // sem tag
        assertTrue(LeitorGridSerato.deMp3(BytesEmMemoria(ByteArray(100))) is ResultadoGrid.SemGrid)
        // tag truncada
        assertTrue(LeitorGridSerato.deMp3(BytesEmMemoria(rec("ACID HOUSE/303 AM.mp3").copyOf(500))) is ResultadoGrid.Erro)
    }

    @Test
    fun m4aComoArquivoComMoovNoFim() {
        val moov = rec("teste/do you love me.m4a")
        val ftyp = atomo("ftyp", "M4A ".toByteArray() + ByteArray(8))
        val mdat = atomo("mdat", ByteArray(20000) { 7 })
        val g = ok(LeitorGridSerato.deM4a(BytesEmMemoria(ftyp + mdat + moov)))
        assertEquals(127.0, g.marcadores[0].bpm!!, 0.005)

        // mdat com tamanho de 64 bits
        val mdat64 = ByteBuffer.allocate(16 + 3000).apply {
            putInt(1); put("mdat".toByteArray()); putLong(16L + 3000)
        }.array()
        ok(LeitorGridSerato.deM4a(BytesEmMemoria(ftyp + mdat64 + moov)))

        // sem moov, e moov cortado
        assertTrue(LeitorGridSerato.deM4a(BytesEmMemoria(ftyp + mdat)) is ResultadoGrid.Erro)
        assertTrue(LeitorGridSerato.deM4a(BytesEmMemoria(ftyp + mdat + moov.copyOf(moov.size - 10))) is ResultadoGrid.Erro)
    }

    @Test
    fun variosMarcadores() {
        val c = conteudo(listOf(0.5f to 32, 15.5f to 16), 30.0f, 124.0f)
        val g = ok(LeitorGridSerato.deConteudo(c))
        assertEquals(3, g.marcadores.size)
        assertEquals(0.5, g.marcadores[0].posicaoS, 0.0)
        assertEquals(null, g.marcadores[0].bpm)
        assertEquals(15.5, g.marcadores[1].posicaoS, 0.0)
        assertEquals(30.0, g.marcadores[2].posicaoS, 0.0)
        assertEquals(124.0, g.marcadores[2].bpm!!, 0.0)
    }

    @Test
    fun conteudoRuimNaoQuebra() {
        val c = conteudo(listOf(0.5f to 32), 30f, 124f)
        assertTrue(LeitorGridSerato.deConteudo(c.copyOf(10)) is ResultadoGrid.Erro)
        assertTrue(LeitorGridSerato.deConteudo(ByteArray(3)) is ResultadoGrid.Erro)
        assertTrue(LeitorGridSerato.deConteudo(byteArrayOf(1, 0, 0, 0, 0, 0, 0)) is ResultadoGrid.SemGrid)
        assertTrue(LeitorGridSerato.deConteudo(byteArrayOf(2, 0, 0, 0, 0, 1) + ByteArray(9)) is ResultadoGrid.Erro)
        assertTrue(LeitorGridSerato.deMoov(ByteArray(50) { 9 }) is ResultadoGrid.Erro)
        assertTrue(LeitorGridSerato.deId3("ID3".toByteArray() + ByteArray(40) { 0x7F }) !is ResultadoGrid.Ok)
    }

    @Test
    fun id3Versao23ComVariosMarcadores() {
        val c = conteudo(listOf(1.0f to 8), 4.75f, 101f)
        val geob = byteArrayOf(0) + "application/octet-stream".toByteArray() + 0 + 0 +
            "Serato BeatGrid".toByteArray() + 0 + c
        val outroGeob = byteArrayOf(0) + "application/octet-stream".toByteArray() + 0 + 0 +
            "Serato Overview".toByteArray() + 0 + ByteArray(30)
        val corpo = frame23("TIT2", byteArrayOf(0) + "x".toByteArray()) + frame23("GEOB", outroGeob) +
            frame23("GEOB", geob) + ByteArray(64)
        val tag = "ID3".toByteArray() + byteArrayOf(3, 0, 0) + syncsafe(corpo.size) + corpo
        val g = ok(LeitorGridSerato.deId3(tag))
        assertEquals(2, g.marcadores.size)
        assertEquals(1.0, g.marcadores[0].posicaoS, 0.0)
        assertEquals(101.0, g.marcadores[1].bpm!!, 0.0)

        // Sem o GEOB do grid: SemGrid
        val semGrid = frame23("TIT2", byteArrayOf(0) + "x".toByteArray()) + frame23("GEOB", outroGeob)
        val tag2 = "ID3".toByteArray() + byteArrayOf(3, 0, 0) + syncsafe(semGrid.size) + semGrid
        assertTrue(LeitorGridSerato.deId3(tag2) is ResultadoGrid.SemGrid)
    }

    @Test
    fun base64ComQuebrasESemPreenchimento() {
        val c = conteudo(emptyList(), 2.0f, 128f)
        val dec = "application/octet-stream".toByteArray() + 0 + 0 + "Serato BeatGrid".toByteArray() + 0 + c
        val b64 = Base64.getEncoder().withoutPadding().encodeToString(dec)
        val comQuebras = b64.chunked(20).joinToString("\n")
        val g = ok(LeitorGridSerato.deBase64(comQuebras.toByteArray()))
        assertEquals(128.0, g.marcadores[0].bpm!!, 0.0)
        assertTrue(LeitorGridSerato.deBase64("QUJD".toByteArray()) is ResultadoGrid.Erro)
    }

    companion object {
        /** Conteúdo do grid: versão, contagem, marcadores intermediários, último com BPM, rodapé. */
        fun conteudo(meio: List<Pair<Float, Int>>, posUltimo: Float, bpm: Float): ByteArray {
            val bb = ByteBuffer.allocate(6 + 8 * (meio.size + 1) + 1)
            bb.putShort(0x0100); bb.putInt(meio.size + 1)
            for ((p, n) in meio) { bb.putFloat(p); bb.putInt(n) }
            bb.putFloat(posUltimo); bb.putFloat(bpm); bb.put(0)
            return bb.array()
        }

        fun atomo(tipo: String, c: ByteArray): ByteArray =
            ByteBuffer.allocate(8 + c.size).putInt(8 + c.size).put(tipo.toByteArray()).put(c).array()

        fun frame23(id: String, d: ByteArray): ByteArray {
            val o = ByteArrayOutputStream()
            o.write(id.toByteArray()); o.write(ByteBuffer.allocate(4).putInt(d.size).array()); o.write(byteArrayOf(0, 0)); o.write(d)
            return o.toByteArray()
        }

        fun syncsafe(n: Int) = byteArrayOf((n shr 21 and 0x7F).toByte(), (n shr 14 and 0x7F).toByte(), (n shr 7 and 0x7F).toByte(), (n and 0x7F).toByte())

        private operator fun ByteArray.plus(b: Int): ByteArray = this + byteArrayOf(b.toByte())
    }
}
