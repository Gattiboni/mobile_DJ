package dev.gattiboni.bancada.t2

/*
 * Leitores do banco (`database V2`) e dos crates (`.crate`) do Serato.
 * Formato conferido nos arquivos do pendrive (ver instrução do T2); escrito do zero (D07).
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

/** Leitor do `_Serato_/database V2`. */
object LeitorBancoSerato {

    private val usados = setOf(
        "ttyp", "pfil", "tsng", "tart", "talb", "tgen", "tlen", "tbpm", "tcom", "tkey", "tsmp",
    )

    fun ler(b: ByteArray): ResultadoBanco {
        val registros = ArrayList<Map<String, String>>()
        val ignorados = HashMap<String, Int>()
        var internos = 0
        val externos = BlocosSerato.percorrer(b, 0, b.size) { nome, ini, tam ->
            if (nome == "otrk") {
                val campos = HashMap<String, String>()
                internos += BlocosSerato.percorrer(b, ini, ini + tam) { c, ci, ct ->
                    if (c in usados) campos[c] = BlocosSerato.texto(b, ci, ct)
                    else ignorados[c] = (ignorados[c] ?: 0) + 1
                }
                registros += campos
            } else if (nome != "vrsn") {
                ignorados[nome] = (ignorados[nome] ?: 0) + 1
            }
        }
        val truncados = externos + internos

        // Junta pelo caminho: fica o registro que tem título; sem nenhum com título, fica o primeiro.
        val escolhido = LinkedHashMap<String, Map<String, String>>()
        var semCaminho = 0
        for (r in registros) {
            val caminho = r["pfil"]
            if (caminho.isNullOrEmpty()) { semCaminho++; continue }
            val atual = escolhido[caminho]
            if (atual == null || (atual["tsng"].isNullOrEmpty() && !r["tsng"].isNullOrEmpty())) {
                escolhido[caminho] = r
            }
        }
        val faixas = escolhido.map { (caminho, r) -> faixa(caminho, r) }
        return ResultadoBanco(
            faixas = faixas,
            registros = registros.size,
            descartados = registros.size - semCaminho - faixas.size,
            semCaminho = semCaminho,
            truncados = truncados,
            camposIgnorados = ignorados,
        )
    }

    private fun faixa(caminho: String, r: Map<String, String>): Faixa {
        val tom = r["tkey"].orEmpty().trim()
        return Faixa(
            caminho = caminho,
            titulo = r["tsng"].orEmpty(),
            artista = r["tart"].orEmpty(),
            album = r["talb"].orEmpty(),
            genero = r["tgen"].orEmpty(),
            tomOriginal = tom,
            tomCamelot = if (tom.isEmpty()) "" else Camelot.mostrar(tom),
            bpm = r["tbpm"]?.trim()?.replace(',', '.')?.toDoubleOrNull(),
            duracao = r["tlen"].orEmpty(),
            comentario = r["tcom"].orEmpty(),
            tipo = r["ttyp"].orEmpty(),
            taxa = r["tsmp"].orEmpty(),
        )
    }
}

/** Leitor de um `_Serato_/Subcrates/<nome>.crate`. */
object LeitorCrateSerato {

    /** Nome do crate a partir do nome do arquivo: sem a extensão; `%%` (crate dentro de crate) vira " / ". */
    fun nomeDoArquivo(arquivo: String): String =
        arquivo.removeSuffix(".crate").replace("%%", " / ")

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
