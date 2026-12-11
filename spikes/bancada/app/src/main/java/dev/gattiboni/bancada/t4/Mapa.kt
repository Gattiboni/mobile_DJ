package dev.gattiboni.bancada.t4

// Kotlin puro. Monta a árvore do t4_mapa.json SÓ do que foi capturado e respondido.
// Anti-contaminação: este arquivo não conhece nenhum número da SB3 nem usa o objeto das hipóteses.
// Números que vieram da hipótese só entram pelo ResultadoLuz com fonte HIPOTESE (item 2.2), e saem marcados.

enum class FonteLuz(val chave: String) { CAPTURA("captura"), HIPOTESE("hipotese") }

/**
 * Luz testada. [resultado]: "acende_e_apaga", "acende_nao_apaga", "nao_acende" (botão) ou
 * "acompanha", "acompanha_em_parte", "nao_acende" (nível). [bytesLiga]: o que foi mandado para acender.
 */
data class ResultadoLuz(
    val resultado: String,
    val fonte: FonteLuz,
    val bytesLiga: List<Int>,
    val bytesDesliga: List<Int>?,
    val obs: String = "",
)

data class Volta(val sentidoPedido: Int, val passos: Int, val mensagens: Int, val fonte: Fonte, val centro: Int) {
    val sentidoNome: String get() = if (sentidoPedido > 0) "horario" else "anti_horario"
}

data class ResultadoVolume(val fontes: List<Fonte>, val mensagens: Int, val volumeMudou: Boolean) {
    val mandouMidi: Boolean get() = mensagens > 0
}

/** Tudo o que o T4 já obteve. Vive na Activity; sobrevive a SB3 desligada no meio. */
class EstadoT4 {
    val capturas = LinkedHashMap<String, Captura>()
    val luzes = LinkedHashMap<String, ResultadoLuz>()
    val voltas = mapOf(1 to ArrayList<Volta>(), 2 to ArrayList<Volta>())
    val volumes = LinkedHashMap<String, ResultadoVolume>()
    val chegada = Chegada()
}

object Mapa {

    const val VOLTAS_POR_SENTIDO = 3

    fun montar(
        estado: EstadoT4,
        geradoEm: String,
        dispositivo: String?,
        controles: List<ItemControle> = Controles.LISTA,
    ): Map<String, Any?> {
        val itens = controles.map { item(it, estado) }
        val pendentes = itens.count { it["estado"] == "pendente" } +
            listOf(1, 2).count { estado.voltas.getValue(it).size < 2 * VOLTAS_POR_SENTIDO }
        return linkedMapOf(
            "teste" to "t4",
            "versao_formato" to 1,
            "gerado_em" to geradoEm,
            "dispositivo_midi" to dispositivo,
            "canais" to "canal MIDI de 1 a 16, como nos manuais; numeros em decimal, com a copia em hexadecimal ao lado",
            "pendentes" to pendentes,
            "chegada_ms" to linkedMapOf(
                "mensagens" to estado.chegada.mensagens,
                "media" to estado.chegada.mediaMs,
                "pior" to if (estado.chegada.mensagens == 0) null else estado.chegada.piorMs,
            ),
            "controles" to itens,
            "jog" to listOf(1, 2).map { jog(it, estado) },
        )
    }

    private fun base(it: ItemControle): LinkedHashMap<String, Any?> = linkedMapOf(
        "id" to it.id,
        "funcao" to it.funcao,
        "nome" to it.nome,
        "deck" to (it.deck ?: "mixer"),
        "passo" to it.passo.chave,
    )

    private fun item(it: ItemControle, e: EstadoT4): Map<String, Any?> {
        val m = base(it)
        when (it.passo) {
            Passo.CAPTURA -> {
                val c = e.capturas[it.id]
                if (c == null || c.tipo == TipoControle.NADA) {
                    m["estado"] = "pendente"
                } else {
                    m["estado"] = "capturado"
                    m.putAll(captura(c))
                }
                if (it.testarLuz) m["luz"] = luz(e.luzes[it.id])
            }
            Passo.VOLUME -> {
                val v = e.volumes[it.id]
                if (v == null) m["estado"] = "pendente" else {
                    m["estado"] = "respondido"
                    m["mandou_midi"] = v.mandouMidi
                    m["mensagens"] = v.mensagens
                    m["fontes"] = v.fontes.map { fonte(it) }
                    m["volume_mudou_sem_o_app"] = v.volumeMudou
                }
            }
            Passo.LUZ_NIVEL -> {
                val l = e.luzes[it.id]
                m["estado"] = if (l == null) "pendente" else "respondido"
                m["luz"] = luz(l)
            }
        }
        return m
    }

    fun fonte(f: Fonte): Map<String, Any?> = linkedMapOf(
        "mensagem" to f.tipo.chave, "canal" to f.canal, "numero" to f.numero, "numero_hex" to hex(f.numero),
    )

    private fun captura(c: Captura): Map<String, Any?> {
        val m = linkedMapOf<String, Any?>("tipo" to c.tipo.chave)
        val p = c.principal
        if (p != null) {
            m["mensagem"] = p.tipo.chave
            m["canal"] = p.canal
            m["numeros"] = c.fontes.map { it.numero }
            m["numeros_hex"] = c.fontes.map { hex(it.numero) }
        }
        if (c.tipo == TipoControle.CONTINUO_14) {
            m["grosso"] = c.grosso!!.numero
            m["fino"] = c.fino!!.numero
        }
        if (c.faixaMin != null) m["faixa"] = linkedMapOf("min" to c.faixaMin, "max" to c.faixaMax)
        if (c.centro != null) {
            m["centro"] = c.centro
            m["desvio"] = linkedMapOf("min" to c.desvioMin, "max" to c.desvioMax)
        }
        if (c.liga != null) m["bytes_liga"] = c.liga.map { hex(it) }
        if (c.desliga != null) m["bytes_desliga"] = c.desliga.map { hex(it) }
        m["mensagens"] = c.mensagens
        if (c.obs.isNotEmpty()) m["obs"] = c.obs
        return m
    }

    private fun luz(l: ResultadoLuz?): Map<String, Any?> {
        if (l == null) return linkedMapOf("estado" to "pendente")
        val m = linkedMapOf<String, Any?>(
            "estado" to "respondido",
            "resultado" to l.resultado,
            "fonte" to l.fonte.chave,
            "canal" to (l.bytesLiga[0] and 0x0F) + 1,
            "numero" to l.bytesLiga[1],
            "numero_hex" to hex(l.bytesLiga[1]),
            "bytes_liga" to l.bytesLiga.map { hex(it) },
        )
        if (l.bytesDesliga != null) m["bytes_desliga"] = l.bytesDesliga.map { hex(it) }
        if (l.obs.isNotEmpty()) m["obs"] = l.obs
        return m
    }

    private fun jog(deck: Int, e: EstadoT4): Map<String, Any?> {
        val voltas = e.voltas.getValue(deck)
        val topo = e.capturas["d$deck.jog.topo"]?.takeIf { it.tipo != TipoControle.NADA }
        val borda = e.capturas["d$deck.jog.borda"]?.takeIf { it.tipo != TipoControle.NADA }
        val difere: Any = if (topo == null || borda == null) "pendente" else topo.fontes != borda.fontes
        return linkedMapOf(
            "deck" to deck,
            "estado" to if (voltas.size >= 2 * VOLTAS_POR_SENTIDO) "capturado" else "pendente",
            "voltas" to voltas.map {
                linkedMapOf(
                    "sentido_pedido" to it.sentidoNome,
                    "passos" to it.passos,
                    "mensagens" to it.mensagens,
                    "fonte" to fonte(it.fonte),
                    "centro" to it.centro,
                )
            },
            "borda_difere_do_topo" to difere,
        )
    }
}
