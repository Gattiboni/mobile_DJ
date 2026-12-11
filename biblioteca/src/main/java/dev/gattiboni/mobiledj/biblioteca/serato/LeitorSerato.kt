package dev.gattiboni.mobiledj.biblioteca.serato

import dev.gattiboni.mobiledj.biblioteca.Camelot
import dev.gattiboni.mobiledj.biblioteca.Crate
import dev.gattiboni.mobiledj.biblioteca.FaixaBiblioteca

/*
 * Leitores do banco (`database V2`) e dos crates (`.crate`) do Serato.
 * Portados da bancada (T2), que leu os 587 arquivos do pendrive sem erro. Formato conferido nos arquivos
 * do Alan; escrito do zero, sem código de outro leitor (D07, D18).
 */

/**
 * Percorre a sequência de blocos do Serato: 4 letras de nome, 4 bytes de tamanho big-endian, conteúdo.
 * Bloco cortado (cabeçalho incompleto ou tamanho além do fim) é pulado e contado.
 */
internal object BlocosSerato {

    /** Chama [visitar] com (nome, início do conteúdo, tamanho). Devolve o número de blocos truncados. */
    fun percorrer(b: ByteArray, inicio: Int, fim: Int, visitar: (String, Int, Int) -> Unit): Int {
        var p = inicio
        var truncados = 0
        while (p < fim) {
            if (fim - p < 8) { truncados++; break }
            val nome = String(b, p, 4, Charsets.ISO_8859_1)
            val tam = u32(b, p + 4)
            val ini = p + 8
            if (tam < 0 || tam > fim - ini) { truncados++; break }
            visitar(nome, ini, tam.toInt())
            p = ini + tam.toInt()
        }
        return truncados
    }

    fun u32(b: ByteArray, p: Int): Long =
        ((b[p].toLong() and 0xFF) shl 24) or ((b[p + 1].toLong() and 0xFF) shl 16) or
            ((b[p + 2].toLong() and 0xFF) shl 8) or (b[p + 3].toLong() and 0xFF)

    /** Texto UTF-16 big-endian; byte ímpar no fim é descartado; nulos no fim são tirados. */
    fun texto(b: ByteArray, ini: Int, tam: Int): String =
        String(b, ini, tam and 1.inv(), Charsets.UTF_16BE).trimEnd('\u0000')
}

/** Resultado do leitor do banco. */
internal data class ResultadoBanco(
    /** Faixas já com os duplicados juntados, na ordem da primeira aparição do caminho. */
    val faixas: List<FaixaBiblioteca>,
    /** Registros `otrk` lidos. */
    val registros: Int,
    /** Registros juntados a outro do mesmo caminho (não são "pulados": a faixa ficou). */
    val juntados: Int,
    /** Registros sem `pfil` (pulados). */
    val semCaminho: Int,
    /** Blocos cortados (tamanho além do fim) que foram pulados. */
    val truncados: Int,
    /** Blocos de primeiro nível que não são `vrsn` nem `otrk` (pulados). */
    val blocosDesconhecidos: Int,
    /** Campos de faixa não usados pelo leitor, por nome, com o número de ocorrências (só diagnóstico). */
    val camposIgnorados: Map<String, Int>,
) {
    /** O que entra na contagem de "registros pulados" da §3.1. */
    val pulados: Int get() = semCaminho + truncados + blocosDesconhecidos
}

/** Leitor do `_Serato_/database V2`. */
internal object LeitorBancoSerato {

    private val usados = setOf("ttyp", "pfil", "tsng", "tart", "talb", "tgen", "tlen", "tbpm", "tcom", "tkey", "tsmp")

    fun ler(b: ByteArray): ResultadoBanco {
        val registros = ArrayList<Map<String, String>>()
        val ignorados = HashMap<String, Int>()
        var internos = 0
        var desconhecidos = 0
        val externos = BlocosSerato.percorrer(b, 0, b.size) { nome, ini, tam ->
            if (nome == "otrk") {
                val campos = HashMap<String, String>()
                internos += BlocosSerato.percorrer(b, ini, ini + tam) { c, ci, ct ->
                    if (c in usados) campos[c] = BlocosSerato.texto(b, ci, ct)
                    else ignorados[c] = (ignorados[c] ?: 0) + 1
                }
                registros += campos
            } else if (nome != "vrsn") {
                desconhecidos++
            }
        }

        // Junta pelo caminho: fica o primeiro registro completo (com título); sem nenhum completo, o primeiro.
        val escolhido = LinkedHashMap<String, Map<String, String>>()
        var semCaminho = 0
        for (r in registros) {
            val caminho = r["pfil"]
            if (caminho.isNullOrEmpty()) { semCaminho++; continue }
            val atual = escolhido[caminho]
            if (atual == null || (!completo(atual) && completo(r))) escolhido[caminho] = r
        }
        val faixas = escolhido.map { (caminho, r) -> faixa(caminho, r) }
        return ResultadoBanco(
            faixas = faixas,
            registros = registros.size,
            juntados = registros.size - semCaminho - faixas.size,
            semCaminho = semCaminho,
            truncados = externos + internos,
            blocosDesconhecidos = desconhecidos,
            camposIgnorados = ignorados,
        )
    }

    private fun completo(r: Map<String, String>): Boolean = !r["tsng"].isNullOrEmpty()

    private fun faixa(caminho: String, r: Map<String, String>): FaixaBiblioteca {
        val tom = r["tkey"].orEmpty().trim()
        return FaixaBiblioteca(
            caminho = caminho,
            titulo = r["tsng"].orEmpty(),
            artista = r["tart"].orEmpty(),
            album = r["talb"].orEmpty(),
            tomOriginal = tom,
            tomCamelot = if (tom.isEmpty()) "" else Camelot.converter(tom),
            bpmBanco = r["tbpm"]?.trim()?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it.isFinite() },
            duracaoS = Duracao.segundos(r["tlen"].orEmpty()),
            comentario = r["tcom"].orEmpty(),
        )
    }
}

/** Duração do banco, texto como "03:02.00" (min:s.centésimos), para segundos. */
internal object Duracao {
    /** Aceita "s", "m:s" e "h:m:s", cada um com fração opcional nos segundos (ponto ou vírgula). Nulo se ilegível. */
    fun segundos(texto: String): Double? {
        val t = texto.trim().replace(',', '.')
        if (t.isEmpty()) return null
        val partes = t.split(':')
        if (partes.size > 3 || partes.any { it.isEmpty() }) return null
        val seg = partes.last().toDoubleOrNull() ?: return null
        var total = seg
        var mult = 60.0
        for (p in partes.dropLast(1).asReversed()) {
            val n = p.toIntOrNull() ?: return null
            if (n < 0) return null
            total += n * mult
            mult *= 60.0
        }
        return if (total.isFinite() && total >= 0) total else null
    }
}

/** Resultado do leitor de um crate. */
internal data class ResultadoCrate(val crate: Crate, val truncados: Int, val semCaminho: Int)

/** Leitor de um `_Serato_/Subcrates/<nome>.crate`. */
internal object LeitorCrateSerato {

    /** Nome do crate a partir do nome do arquivo: sem a extensão; `%%` (crate dentro de crate) vira " / ". */
    fun nomeDoArquivo(arquivo: String): String =
        arquivo.removeSuffix(".crate").removeSuffix(".CRATE").replace("%%", " / ")

    fun ler(nome: String, b: ByteArray): ResultadoCrate {
        val caminhos = ArrayList<String>()
        var semCaminho = 0
        var internos = 0
        val truncados = BlocosSerato.percorrer(b, 0, b.size) { bloco, ini, tam ->
            if (bloco == "otrk") {
                var caminho: String? = null
                internos += BlocosSerato.percorrer(b, ini, ini + tam) { c, ci, ct ->
                    if (c == "ptrk" && caminho == null) caminho = BlocosSerato.texto(b, ci, ct)
                }
                val cam = caminho
                if (cam.isNullOrEmpty()) semCaminho++ else caminhos += cam
            }
        }
        return ResultadoCrate(Crate(nome, caminhos), truncados + internos, semCaminho)
    }
}
