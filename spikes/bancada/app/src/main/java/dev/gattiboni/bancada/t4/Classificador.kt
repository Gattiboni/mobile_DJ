package dev.gattiboni.bancada.t4

import kotlin.math.abs

// Kotlin puro. Classificação automática do que chegou durante a captura de um controle.
// Regra anti-contaminação: nada aqui conhece números da SB3. Tudo sai das mensagens recebidas.

/** Mensagem com o instante de chegada (ns, mesmo relógio de System.nanoTime). */
data class Evento(val msg: MensagemMidi, val tempoNs: Long)

enum class TipoControle(val chave: String, val rotulo: String) {
    BOTAO("botao", "botão (liga e desliga)"),
    BOTAO_SO_LIGA("botao_so_liga", "botão, só chegou o liga"),
    CONTINUO_7("continuo_7", "contínuo de 7 bits"),
    CONTINUO_14("continuo_14", "contínuo de 14 bits"),
    RELATIVO("relativo", "relativo"),
    INDEFINIDO("indefinido", "indefinido"),
    NADA("nada", "nada chegou"),
}

/**
 * Resultado da captura de um controle.
 * - [principal]: a fonte com mais mensagens. Em 14 bits, [grosso] e [fino] são as duas fontes do par.
 * - [faixaMin]/[faixaMax]: valores vistos (14 bits: valor combinado grosso*128+fino; relativo: valores brutos).
 * - [centro], [desvioMin], [desvioMax]: só no relativo; desvio = valor menos o centro, com volta em 128.
 * - [liga]/[desliga]: bytes como chegaram, só no botão (as luzes reusam esses bytes).
 * - [intrusas]: mensagens de outras fontes; ficam fora do registro.
 * - [todasAsFontes]: só no toque do jog ([Classificador.classificarToque]); cada fonte que chegou, separada,
 *   e nada vira intrusa.
 */
data class Captura(
    val tipo: TipoControle,
    val principal: Fonte? = null,
    val grosso: Fonte? = null,
    val fino: Fonte? = null,
    val faixaMin: Int? = null,
    val faixaMax: Int? = null,
    val centro: Int? = null,
    val desvioMin: Int? = null,
    val desvioMax: Int? = null,
    val mensagens: Int = 0,
    val valoresDistintos: Int = 0,
    val liga: List<Int>? = null,
    val desliga: List<Int>? = null,
    val intrusas: List<Evento> = emptyList(),
    val obs: String = "",
    val todasAsFontes: List<ResumoFonte> = emptyList(),
) {
    /** Fontes que compõem o controle: o par (grosso, fino) em 14 bits, senão só a principal. */
    val fontes: List<Fonte>
        get() = if (grosso != null && fino != null) listOf(grosso, fino) else listOfNotNull(principal)

    fun resumo(): String {
        if (tipo == TipoControle.NADA) return "nada chegou"
        val sb = StringBuilder(tipo.rotulo)
        when (tipo) {
            TipoControle.CONTINUO_14 ->
                sb.append(": grosso ${grosso!!.descricao()}, fino n ${hex(fino!!.numero)}")
            else -> principal?.let { sb.append(": ${it.descricao()}") }
        }
        if (faixaMin != null) sb.append(", faixa $faixaMin a $faixaMax")
        if (centro != null) sb.append(", centro ${hex(centro)}, desvios $desvioMin a $desvioMax")
        sb.append(" ($mensagens msgs)")
        if (obs.isNotEmpty()) sb.append(" · ").append(obs)
        return sb.toString()
    }
}

/** Uma fonte que chegou num passo, com quantas mensagens e a faixa de valores. */
data class ResumoFonte(val fonte: Fonte, val mensagens: Int, val valorMin: Int, val valorMax: Int) {
    fun descricao(): String = "${fonte.descricao()} ($mensagens msgs, valores $valorMin a $valorMax)"
}

object Classificador {

    /** Janela para dizer que duas fontes de controle andam juntas (par de 14 bits). */
    const val JANELA_PAR_NS = 20_000_000L
    /** Fração das mensagens do candidato que precisa cair perto de uma mensagem da principal. */
    const val FRACAO_PAR = 0.8
    /** Maior desvio aceito em torno do centro para chamar de relativo. */
    const val DESVIO_MAX_RELATIVO = 16
    const val MAX_VALORES_RELATIVO = 16
    private const val VOLTA = 128

    fun classificar(eventos: List<Evento>): Captura {
        if (eventos.isEmpty()) return Captura(TipoControle.NADA)

        val porFonte = LinkedHashMap<Fonte, MutableList<Evento>>()
        eventos.forEach { porFonte.getOrPut(it.msg.fonte) { ArrayList() }.add(it) }
        // Principal: mais mensagens; empate fica com a que chegou primeiro (LinkedHashMap preserva a ordem).
        val principal = porFonte.entries.maxByOrNull { it.value.size }!!.key
        val dela = porFonte.getValue(principal)

        return when (principal.tipo) {
            TipoFonte.NOTA -> botao(principal, dela, intrusas(eventos, setOf(principal)))
            TipoFonte.CONTROLE -> {
                val par = acharPar(principal, dela, porFonte)
                if (par != null) catorzeBits(principal, par, eventos, porFonte)
                else seteBitsOuRelativo(principal, dela, intrusas(eventos, setOf(principal)))
            }
            TipoFonte.OUTRA -> Captura(
                TipoControle.INDEFINIDO, principal = principal, mensagens = dela.size,
                intrusas = intrusas(eventos, setOf(principal)), obs = "mensagem que não é nota nem controle",
            )
        }
    }

    /**
     * Toque no topo do jog. O toque costuma vir com o prato se mexendo junto, então chega uma nota (o toque)
     * e controles (o giro). Aqui nada é intruso: tudo entra no registro, cada fonte separada em
     * [Captura.todasAsFontes] e descrita na observação.
     * A principal é a nota com mais mensagens (é ela que diz que o topo foi tocado); se nenhuma nota chegou,
     * vale a classificação comum, com as outras fontes também registradas.
     */
    fun classificarToque(eventos: List<Evento>): Captura {
        if (eventos.isEmpty()) return Captura(TipoControle.NADA)
        val porFonte = LinkedHashMap<Fonte, MutableList<Evento>>()
        eventos.forEach { porFonte.getOrPut(it.msg.fonte) { ArrayList() }.add(it) }
        val todas = porFonte.map { (f, ev) ->
            val v = ev.map { it.msg.valor }
            ResumoFonte(f, ev.size, v.min(), v.max())
        }
        val nota = porFonte.entries.filter { it.key.tipo == TipoFonte.NOTA }.maxByOrNull { it.value.size }
        val base = if (nota != null) botao(nota.key, nota.value, emptyList()) else classificar(eventos)
        val outras = todas.filter { it.fonte !in base.fontes }
        val texto = buildString {
            if (nota == null) append("nenhuma nota chegou (o toque não mandou nota)")
            if (outras.isNotEmpty()) {
                if (isNotEmpty()) append("; ")
                append("também chegou: ").append(outras.joinToString("; ") { it.descricao() })
            }
        }
        return base.copy(
            intrusas = emptyList(),
            todasAsFontes = todas,
            obs = listOf(base.obs, texto).filter { it.isNotEmpty() }.joinToString(" · "),
        )
    }

    private fun intrusas(eventos: List<Evento>, do_controle: Set<Fonte>) = eventos.filter { it.msg.fonte !in do_controle }

    private fun botao(f: Fonte, ev: List<Evento>, intr: List<Evento>): Captura {
        val liga = ev.firstOrNull { it.msg.tipo == TipoMensagem.NOTA_LIGA }?.msg?.bytes
        val desliga = ev.firstOrNull { it.msg.tipo == TipoMensagem.NOTA_DESLIGA }?.msg?.bytes
        val valores = ev.map { it.msg.valor }
        val tipo = when {
            liga != null && desliga != null -> TipoControle.BOTAO
            liga != null -> TipoControle.BOTAO_SO_LIGA
            else -> TipoControle.INDEFINIDO
        }
        return Captura(
            tipo, principal = f, faixaMin = valores.min(), faixaMax = valores.max(), mensagens = ev.size,
            valoresDistintos = valores.toSet().size, liga = liga, desliga = desliga, intrusas = intr,
            obs = if (tipo == TipoControle.INDEFINIDO) "só chegou o desliga" else "",
        )
    }

    /** Outra fonte de controle no mesmo canal cujas mensagens caem quase todas junto das da principal. */
    private fun acharPar(principal: Fonte, dela: List<Evento>, porFonte: Map<Fonte, List<Evento>>): Fonte? {
        if (dela.size < 2) return null
        val tempos = dela.map { it.tempoNs }.sorted()
        var melhor: Fonte? = null
        var melhorFracao = 0.0
        for ((f, ev) in porFonte) {
            if (f == principal || f.tipo != TipoFonte.CONTROLE || f.canal != principal.canal || ev.size < 2) continue
            val perto = ev.count { e -> pertoDeAlgum(e.tempoNs, tempos) }
            val fracao = perto.toDouble() / ev.size
            if (fracao >= FRACAO_PAR && fracao > melhorFracao) { melhor = f; melhorFracao = fracao }
        }
        return melhor
    }

    private fun pertoDeAlgum(t: Long, ordenados: List<Long>): Boolean {
        var i = ordenados.binarySearch(t)
        if (i >= 0) return true
        i = -i - 1
        val antes = if (i > 0) t - ordenados[i - 1] else Long.MAX_VALUE
        val depois = if (i < ordenados.size) ordenados[i] - t else Long.MAX_VALUE
        return minOf(antes, depois) <= JANELA_PAR_NS
    }

    private fun variacao(ev: List<Evento>): Long {
        var s = 0L
        for (i in 1 until ev.size) s += abs(ev[i].msg.valor - ev[i - 1].msg.valor)
        return s
    }

    private fun catorzeBits(a: Fonte, b: Fonte, eventos: List<Evento>, porFonte: Map<Fonte, List<Evento>>): Captura {
        // O fino dá voltas inteiras enquanto o grosso anda devagar: o fino tem a maior variação somada.
        val (grosso, fino) = if (variacao(porFonte.getValue(a)) <= variacao(porFonte.getValue(b))) a to b else b to a
        // O valor combinado só é lido depois da segunda mensagem de cada par; senão aparece um valor de passagem
        // (grosso novo com fino velho). "Segunda" é a fonte que mais vezes vem logo depois da outra.
        val doPar = eventos.filter { it.msg.fonte == grosso || it.msg.fonte == fino }
        var finoDepois = 0
        var grossoDepois = 0
        for (i in 1 until doPar.size) {
            val ant = doPar[i - 1].msg.fonte
            val at = doPar[i].msg.fonte
            if (ant == grosso && at == fino) finoDepois++
            if (ant == fino && at == grosso) grossoDepois++
        }
        val segunda = if (finoDepois >= grossoDepois) fino else grosso
        var g = -1
        var f = -1
        var min = Int.MAX_VALUE
        var max = Int.MIN_VALUE
        var n = 0
        val valores = HashSet<Int>()
        for (e in eventos) {
            when (e.msg.fonte) {
                grosso -> g = e.msg.valor
                fino -> f = e.msg.valor
                else -> continue
            }
            n++
            if (g >= 0 && f >= 0 && e.msg.fonte == segunda) {
                val v = g * VOLTA + f
                valores += v
                if (v < min) min = v
                if (v > max) max = v
            }
        }
        return Captura(
            TipoControle.CONTINUO_14, principal = grosso, grosso = grosso, fino = fino,
            faixaMin = if (valores.isEmpty()) null else min, faixaMax = if (valores.isEmpty()) null else max,
            mensagens = n, valoresDistintos = valores.size, intrusas = intrusas(eventos, setOf(grosso, fino)),
        )
    }

    private fun seteBitsOuRelativo(f: Fonte, ev: List<Evento>, intr: List<Evento>): Captura {
        val valores = ev.map { it.msg.valor }
        val distintos = valores.toSet()
        val centro = centroRelativo(distintos)
        if (centro != null) {
            val desvios = valores.map { desvio(it, centro) }
            return Captura(
                TipoControle.RELATIVO, principal = f, faixaMin = valores.min(), faixaMax = valores.max(),
                centro = centro, desvioMin = desvios.min(), desvioMax = desvios.max(), mensagens = ev.size,
                valoresDistintos = distintos.size, intrusas = intr,
            )
        }
        val span = distintos.max() - distintos.min()
        val poucos = distintos.size <= 4 && span <= 8 && ev.size >= 4
        return Captura(
            if (poucos) TipoControle.INDEFINIDO else TipoControle.CONTINUO_7,
            principal = f, faixaMin = valores.min(), faixaMax = valores.max(), mensagens = ev.size,
            valoresDistintos = distintos.size, intrusas = intr,
            obs = if (poucos) "poucos valores e de um lado só: gire para os dois lados, ou de ponta a ponta" else "",
        )
    }

    /** Desvio de [v] em relação a [centro], com volta em 128: resultado entre -64 e +63. */
    fun desvio(v: Int, centro: Int): Int {
        val d = Math.floorMod(v - centro, VOLTA)
        return if (d >= VOLTA / 2) d - VOLTA else d
    }

    /**
     * Centro de um controle relativo, achado só pelos valores: um valor que nunca chega,
     * com valores dos dois lados dele, todos perto. Null se os valores não têm cara de relativo.
     */
    fun centroRelativo(valores: Set<Int>): Int? {
        if (valores.size < 2 || valores.size > MAX_VALORES_RELATIVO) return null
        var melhor: Int? = null
        var melhorDist = Int.MAX_VALUE
        var melhorAssimetria = Int.MAX_VALUE
        for (c in 0 until VOLTA) {
            if (c in valores) continue
            val d = valores.map { desvio(it, c) }
            val pos = d.filter { it > 0 }
            val neg = d.filter { it < 0 }
            if (pos.isEmpty() || neg.isEmpty()) continue
            val dist = d.maxOf { abs(it) }
            if (dist > DESVIO_MAX_RELATIVO) continue
            val assimetria = abs(pos.max() - neg.maxOf { abs(it) })
            if (dist < melhorDist || (dist == melhorDist && assimetria < melhorAssimetria)) {
                melhor = c; melhorDist = dist; melhorAssimetria = assimetria
            }
        }
        return melhor
    }

    /** Soma dos desvios das mensagens da [fonte]: passos (com sinal) de uma volta do jog. */
    fun contarPassos(eventos: List<Evento>, fonte: Fonte, centro: Int): Pair<Int, Int> {
        val dela = eventos.filter { it.msg.fonte == fonte }
        return dela.sumOf { desvio(it.msg.valor, centro) } to dela.size
    }
}

/** Tempo de chegada: diferença entre o carimbo do MIDI e o relógio na chegada. */
class Chegada {
    var mensagens = 0
        private set
    private var soma = 0.0
    var piorMs = 0.0
        private set

    fun somar(ms: Double) {
        if (mensagens == 0 || ms > piorMs) piorMs = ms
        soma += ms
        mensagens++
    }

    val mediaMs: Double? get() = if (mensagens == 0) null else soma / mensagens
}
