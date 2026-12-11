package dev.gattiboni.mobiledj.biblioteca.serato

import dev.gattiboni.mobiledj.biblioteca.Grid
import dev.gattiboni.mobiledj.biblioteca.Marcador
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.util.Base64

/*
 * Portado da bancada (T2). Formato conferido nos arquivos do pendrive e em documentação pública;
 * escrito do zero (D07, D18). Os tipos de saída são os congelados da biblioteca ([Grid], [Marcador]).
 */

/** Resultado da leitura do grid, com o motivo quando não há grid (diagnóstico e testes). */
internal sealed class ResultadoGrid {
    data class Ok(val grid: Grid) : ResultadoGrid()
    data class SemGrid(val motivo: String) : ResultadoGrid()
    data class Erro(val motivo: String) : ResultadoGrid()

    /** O grid, ou [Grid.VAZIO] quando não há ou não foi entendido. */
    val gridOuVazio: Grid get() = (this as? Ok)?.grid ?: Grid.VAZIO
}

/** Bytes com acesso por posição: um arquivo aberto ou um vetor em memória. */
internal interface FonteBytes {
    val tamanho: Long
    /** Lê até [n] bytes a partir de [pos]; devolve menos se o fim chegar antes. */
    fun ler(pos: Long, n: Int): ByteArray
}

internal class BytesEmMemoria(private val b: ByteArray) : FonteBytes {
    override val tamanho: Long get() = b.size.toLong()
    override fun ler(pos: Long, n: Int): ByteArray {
        if (pos >= b.size || pos < 0) return ByteArray(0)
        val fim = minOf(b.size.toLong(), pos + n).toInt()
        return b.copyOfRange(pos.toInt(), fim)
    }
}

/** Arquivo aberto só para leitura. */
internal class BytesDeArquivo(private val raf: RandomAccessFile) : FonteBytes {
    override val tamanho: Long = raf.length()
    override fun ler(pos: Long, n: Int): ByteArray {
        if (pos >= tamanho || pos < 0) return ByteArray(0)
        val k = minOf(tamanho - pos, n.toLong()).toInt()
        val out = ByteArray(k)
        raf.seek(pos)
        raf.readFully(out)
        return out
    }
}

/**
 * Leitor do grid do Serato ("Serato BeatGrid"):
 *  - mp3: frame GEOB do ID3v2 (2.3 ou 2.4) com descrição "Serato BeatGrid";
 *  - m4a: átomo `----` com mean `com.serato.dj` e name `beatgrid`, em base64, dentro de moov/udta/meta/ilst.
 * Nada aqui lança exceção para fora: o que não for entendido vira [ResultadoGrid.Erro] ou [ResultadoGrid.SemGrid].
 */
internal object LeitorGridSerato {

    private const val DESCRICAO = "Serato BeatGrid"

    // ------------------------------------------------------------------ conteúdo comum

    /**
     * Conteúdo útil do grid: 2 bytes de versão, 4 bytes com o número de marcadores, 8 bytes por marcador,
     * 1 byte de rodapé (opcional para a leitura).
     */
    fun deConteudo(b: ByteArray): ResultadoGrid {
        if (b.size < 6) return ResultadoGrid.Erro("grid curto (${b.size} bytes)")
        val bb = ByteBuffer.wrap(b) // big-endian por padrão
        val versao = bb.short.toInt() and 0xFFFF
        if (versao != 0x0100) return ResultadoGrid.Erro("versao de grid desconhecida: %04x".format(versao))
        val n = bb.int.toLong() and 0xFFFFFFFFL
        if (n == 0L) return ResultadoGrid.SemGrid("grid sem marcadores")
        if (n > (b.size - 6) / 8) return ResultadoGrid.Erro("grid truncado: $n marcadores em ${b.size} bytes")
        val ms = ArrayList<Marcador>(n.toInt())
        for (i in 0 until n.toInt()) {
            // Intermediário: posição e número de batidas até o próximo (não usado no MVP). Último: posição e BPM.
            val pos = bb.float.toDouble()
            if (i < n - 1) { bb.int; ms += Marcador(pos) } else ms += Marcador(pos, bpm = bb.float.toDouble())
        }
        return ResultadoGrid.Ok(Grid(ms))
    }

    // ------------------------------------------------------------------ mp3 / ID3

    /** Lê só a tag ID3 do começo do arquivo e extrai o grid. */
    fun deMp3(f: FonteBytes): ResultadoGrid = protegido {
        val cab = f.ler(0, 10)
        if (cab.size < 10 || cab[0] != 'I'.code.toByte() || cab[1] != 'D'.code.toByte() || cab[2] != '3'.code.toByte()) {
            return@protegido ResultadoGrid.SemGrid("sem tag ID3")
        }
        val tam = syncsafe(cab, 6)
        val corpo = f.ler(10, tam)
        if (corpo.size < tam) return@protegido ResultadoGrid.Erro("tag ID3 truncada")
        deId3(cab + corpo)
    }

    /** Extrai o grid de uma tag ID3v2 inteira (cabeçalho de 10 bytes + corpo). */
    fun deId3(tag: ByteArray): ResultadoGrid = protegido {
        if (tag.size < 10 || String(tag, 0, 3, Charsets.ISO_8859_1) != "ID3") return@protegido ResultadoGrid.SemGrid("sem tag ID3")
        val versao = tag[3].toInt()
        val flags = tag[5].toInt() and 0xFF
        if (versao != 3 && versao != 4) return@protegido ResultadoGrid.Erro("ID3 versao 2.$versao nao suportada")
        val tam = syncsafe(tag, 6)
        var corpo = tag.copyOfRange(10, minOf(tag.size, 10 + tam))
        val dessincTag = flags and 0x80 != 0
        if (dessincTag && versao == 3) corpo = desfazerUnsync(corpo)
        var p = 0
        if (flags and 0x40 != 0 && corpo.size >= 4) { // cabeçalho estendido
            p = if (versao == 3) 4 + BlocosSerato.u32(corpo, 0).toInt() else syncsafe(corpo, 0)
        }
        var achouOutroErro: String? = null
        while (p + 10 <= corpo.size) {
            if (corpo[p] == 0.toByte()) break // preenchimento
            val id = String(corpo, p, 4, Charsets.ISO_8859_1)
            if (!id.all { it in 'A'..'Z' || it in '0'..'9' }) return@protegido ResultadoGrid.Erro("frame ID3 ilegivel na posicao $p")
            val tamFrame = tamanhoFrame(corpo, p, versao)
            val fFlags = corpo[p + 9].toInt() and 0xFF
            val ini = p + 10
            if (tamFrame < 0 || ini + tamFrame > corpo.size) return@protegido ResultadoGrid.Erro("frame $id truncado")
            if (id == "GEOB") {
                var dados = corpo.copyOfRange(ini, ini + tamFrame)
                var problema: String? = null
                if (versao == 4) {
                    var q = 0
                    if (fFlags and 0x40 != 0) q += 1 // grupo
                    if (fFlags and 0x0C != 0) problema = "GEOB comprimido ou cifrado"
                    if (fFlags and 0x01 != 0) q += 4 // indicador de tamanho
                    dados = dados.copyOfRange(minOf(q, dados.size), dados.size)
                    if (fFlags and 0x02 != 0 || dessincTag) dados = desfazerUnsync(dados)
                } else {
                    if (fFlags and 0xC0 != 0) problema = "GEOB comprimido ou cifrado"
                    if (fFlags and 0x20 != 0) dados = dados.copyOfRange(minOf(1, dados.size), dados.size)
                }
                if (problema == null) {
                    val geob = lerGeob(dados)
                    if (geob != null && geob.first == DESCRICAO) return@protegido deConteudo(geob.second)
                    if (geob == null) achouOutroErro = "GEOB ilegivel"
                } else {
                    achouOutroErro = problema
                }
            }
            p = ini + tamFrame
        }
        achouOutroErro?.let { ResultadoGrid.Erro(it) } ?: ResultadoGrid.SemGrid("sem GEOB Serato BeatGrid")
    }

    /**
     * Tamanho do frame. Na 2.4 é syncsafe, mas há gravadores que escrevem inteiro comum: se o syncsafe
     * não leva a um próximo frame válido e o inteiro comum leva, usa o comum.
     */
    private fun tamanhoFrame(c: ByteArray, p: Int, versao: Int): Int {
        val comum = BlocosSerato.u32(c, p + 4)
        if (versao == 3) return if (comum > Int.MAX_VALUE) -1 else comum.toInt()
        val ss = syncsafe(c, p + 4)
        if (ss.toLong() == comum) return ss
        val temByteAlto = (0..3).any { c[p + 4 + it].toInt() and 0x80 != 0 }
        if (temByteAlto) return if (comum > Int.MAX_VALUE) -1 else comum.toInt()
        if (proximoValido(c, p + 10 + ss)) return ss
        if (comum <= Int.MAX_VALUE && proximoValido(c, p + 10 + comum.toInt())) return comum.toInt()
        return ss
    }

    private fun proximoValido(c: ByteArray, q: Int): Boolean {
        if (q == c.size) return true
        if (q < 0 || q > c.size) return false
        if (c[q] == 0.toByte()) return true
        if (q + 4 > c.size) return false
        return (0..3).all { val ch = c[q + it].toInt().toChar(); ch in 'A'..'Z' || ch in '0'..'9' }
    }

    /** GEOB: codificação, mime (latin-1, nulo), nome do arquivo, descrição, objeto. Devolve (descrição, objeto). */
    private fun lerGeob(d: ByteArray): Pair<String, ByteArray>? {
        if (d.isEmpty()) return null
        val cod = d[0].toInt()
        var p = 1
        val fimMime = indiceNulo(d, p, 1) ?: return null
        p = fimMime + 1
        val larg = if (cod == 1 || cod == 2) 2 else 1
        val fimNome = indiceNulo(d, p, larg) ?: return null
        p = fimNome + larg
        val fimDesc = indiceNulo(d, p, larg) ?: return null
        val desc = when (cod) {
            0 -> String(d, p, fimDesc - p, Charsets.ISO_8859_1)
            1 -> String(d, p, fimDesc - p, Charsets.UTF_16)
            2 -> String(d, p, fimDesc - p, Charsets.UTF_16BE)
            else -> String(d, p, fimDesc - p, Charsets.UTF_8)
        }.trimStart('﻿')
        p = fimDesc + larg
        return desc to d.copyOfRange(p, d.size)
    }

    /** Índice do terminador nulo (de 1 ou 2 bytes, alinhado) a partir de [ini]. */
    private fun indiceNulo(d: ByteArray, ini: Int, larg: Int): Int? {
        var i = ini
        while (i + larg <= d.size) {
            if (d[i] == 0.toByte() && (larg == 1 || d[i + 1] == 0.toByte())) return i
            i += larg
        }
        return null
    }

    private fun desfazerUnsync(b: ByteArray): ByteArray {
        val out = java.io.ByteArrayOutputStream(b.size)
        var i = 0
        while (i < b.size) {
            out.write(b[i].toInt())
            if (b[i] == 0xFF.toByte() && i + 1 < b.size && b[i + 1] == 0.toByte()) i++
            i++
        }
        return out.toByteArray()
    }

    private fun syncsafe(b: ByteArray, p: Int): Int =
        ((b[p].toInt() and 0x7F) shl 21) or ((b[p + 1].toInt() and 0x7F) shl 14) or
            ((b[p + 2].toInt() and 0x7F) shl 7) or (b[p + 3].toInt() and 0x7F)

    // ------------------------------------------------------------------ m4a / MP4

    private class Atomo(val tipo: String, val inicioConteudo: Long, val tamanhoConteudo: Long)

    /** Percorre os átomos de primeiro nível do arquivo, acha o `moov` (pode estar no fim) e extrai o grid. */
    fun deM4a(f: FonteBytes): ResultadoGrid = protegido {
        var p = 0L
        while (p + 8 <= f.tamanho) {
            val a = cabecalhoAtomo(f.ler(p, 16), p, f.tamanho - p) ?: return@protegido ResultadoGrid.Erro("atomo ilegivel em $p")
            if (a.tipo == "moov") {
                if (a.tamanhoConteudo > Int.MAX_VALUE - 8) return@protegido ResultadoGrid.Erro("moov grande demais")
                val cab = (a.inicioConteudo - p).toInt()
                val bytes = f.ler(p, (cab + a.tamanhoConteudo).toInt())
                if (bytes.size < cab + a.tamanhoConteudo) return@protegido ResultadoGrid.Erro("moov truncado")
                return@protegido deMoov(bytes)
            }
            p = a.inicioConteudo + a.tamanhoConteudo
        }
        ResultadoGrid.Erro("sem moov")
    }

    /** Extrai o grid de um átomo `moov` inteiro (com o cabeçalho). */
    fun deMoov(b: ByteArray): ResultadoGrid = protegido {
        val raiz = cabecalhoAtomo(b, 0, b.size.toLong()) ?: return@protegido ResultadoGrid.Erro("moov ilegivel")
        if (raiz.tipo != "moov") return@protegido ResultadoGrid.Erro("nao e moov: ${raiz.tipo}")
        val fimMoov = minOf(b.size.toLong(), raiz.inicioConteudo + raiz.tamanhoConteudo).toInt()
        // moov/udta/meta/ilst (iTunes) ou moov/meta/ilst.
        val udta = filho(b, raiz.inicioConteudo.toInt(), fimMoov, "udta")
        val meta = udta?.let { filho(b, it.inicioConteudo.toInt(), fimDe(it), "meta") }
            ?: filho(b, raiz.inicioConteudo.toInt(), fimMoov, "meta")
            ?: return@protegido ResultadoGrid.SemGrid("sem meta")
        val ilst = filhoDeMeta(b, meta) ?: return@protegido ResultadoGrid.SemGrid("sem ilst")
        var res: ResultadoGrid = ResultadoGrid.SemGrid("sem beatgrid do Serato")
        filhos(b, ilst.inicioConteudo.toInt(), fimDe(ilst)) { item ->
            if (item.tipo == "----" && res is ResultadoGrid.SemGrid) {
                var mean: String? = null
                var name: String? = null
                var dado: ByteArray? = null
                filhos(b, item.inicioConteudo.toInt(), fimDe(item)) { c ->
                    val ci = c.inicioConteudo.toInt()
                    val cf = fimDe(c)
                    when (c.tipo) {
                        "mean" -> if (cf - ci >= 4) mean = String(b, ci + 4, cf - ci - 4, Charsets.UTF_8)
                        "name" -> if (cf - ci >= 4) name = String(b, ci + 4, cf - ci - 4, Charsets.UTF_8)
                        "data" -> if (cf - ci >= 8) dado = b.copyOfRange(ci + 8, cf)
                    }
                }
                if (mean == "com.serato.dj" && name == "beatgrid") {
                    val d = dado
                    res = if (d == null) ResultadoGrid.Erro("beatgrid sem data") else deBase64(d)
                }
            }
        }
        res
    }

    /** `data` do m4a: base64 sem preenchimento, com quebras; decodificado tem o prefixo do GEOB antes do conteúdo. */
    fun deBase64(texto: ByteArray): ResultadoGrid {
        val limpo = StringBuilder()
        for (x in texto) {
            val ch = (x.toInt() and 0xFF).toChar()
            if (ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch == '+' || ch == '/') limpo.append(ch)
        }
        if (limpo.length % 4 == 1) limpo.setLength(limpo.length - 1) // resto impossível em base64
        while (limpo.length % 4 != 0) limpo.append('=')
        val dec = try { Base64.getDecoder().decode(limpo.toString()) } catch (e: IllegalArgumentException) {
            return ResultadoGrid.Erro("base64 invalido")
        }
        val marca = (DESCRICAO + "\u0000").toByteArray(Charsets.ISO_8859_1)
        val i = indiceDe(dec, marca) ?: return ResultadoGrid.Erro("beatgrid sem a marca Serato BeatGrid")
        return deConteudo(dec.copyOfRange(i + marca.size, dec.size))
    }

    private fun indiceDe(b: ByteArray, alvo: ByteArray): Int? {
        outer@ for (i in 0..b.size - alvo.size) {
            for (j in alvo.indices) if (b[i + j] != alvo[j]) continue@outer
            return i
        }
        return null
    }

    private fun fimDe(a: Atomo): Int = (a.inicioConteudo + a.tamanhoConteudo).toInt()

    /** Cabeçalho de átomo a partir de [b] (que começa no átomo); [resto] é quanto há até o fim do pai. */
    private fun cabecalhoAtomo(b: ByteArray, posAbs: Long, resto: Long): Atomo? {
        if (b.size < 8 || resto < 8) return null
        val tam32 = BlocosSerato.u32(b, 0)
        val tipo = String(b, 4, 4, Charsets.ISO_8859_1)
        return when (tam32) {
            0L -> Atomo(tipo, posAbs + 8, resto - 8)
            1L -> {
                if (b.size < 16 || resto < 16) return null
                val t64 = ByteBuffer.wrap(b, 8, 8).long
                if (t64 < 16 || t64 > resto) null else Atomo(tipo, posAbs + 16, t64 - 16)
            }
            else -> if (tam32 < 8 || tam32 > resto) null else Atomo(tipo, posAbs + 8, tam32 - 8)
        }
    }

    private fun filhos(b: ByteArray, ini: Int, fim: Int, visitar: (Atomo) -> Unit) {
        var p = ini
        while (p + 8 <= fim) {
            val a = cabecalhoAtomo(b.copyOfRange(p, minOf(fim, p + 16)), p.toLong(), (fim - p).toLong()) ?: return
            visitar(a)
            p = fimDe(a)
        }
    }

    private fun filho(b: ByteArray, ini: Int, fim: Int, tipo: String): Atomo? {
        var achado: Atomo? = null
        filhos(b, ini, fim) { if (achado == null && it.tipo == tipo) achado = it }
        return achado
    }

    /** `meta` normalmente é átomo completo (4 bytes de versão e flags antes dos filhos); às vezes não. */
    private fun filhoDeMeta(b: ByteArray, meta: Atomo): Atomo? {
        val ini = meta.inicioConteudo.toInt()
        val fim = fimDe(meta)
        return filho(b, ini + 4, fim, "ilst") ?: filho(b, ini, fim, "ilst")
    }

    private inline fun protegido(bloco: () -> ResultadoGrid): ResultadoGrid =
        try { bloco() } catch (e: Exception) { ResultadoGrid.Erro("${e.javaClass.simpleName}: ${e.message}") }
}
