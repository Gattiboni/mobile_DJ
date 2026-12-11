package dev.gattiboni.bancada.t2

import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.os.Environment
import android.os.SystemClock
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import dev.gattiboni.bancada.comum.Decodificador
import dev.gattiboni.bancada.comum.Relatorio
import dev.gattiboni.bancada.comum.SeletorFaixaActivity
import java.util.Locale

/**
 * T2 · Biblioteca do Serato e alinhamento do grid.
 * Três ações: ler a biblioteca do pendrive; ler o grid de todas as faixas; medir o alinhamento grid × bumbo.
 * Tudo o que aparece na tela vai também para o relatório (prefixo T2). Só lê o pendrive.
 */
class T2Activity : Activity() {

    private lateinit var relatorio: Relatorio
    private lateinit var saida: TextView
    private lateinit var rolagem: ScrollView
    private lateinit var progresso: TextView
    private lateinit var seletorCrate: Spinner
    private val botoes = ArrayList<Button>()

    @Volatile private var fonte: FonteSerato? = null
    @Volatile private var biblioteca: Biblioteca? = null
    @Volatile private var nomeVolume: String = ""
    /** Grids já lidos (ação 2), reaproveitados na escolha do lote da ação 3. */
    private val grids = java.util.concurrent.ConcurrentHashMap<String, ResultadoGrid>()
    @Volatile private var ocupado = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        relatorio = Relatorio(this, "t2")
        montarTela()
        if (!Environment.isExternalStorageManager()) {
            mostrar("aviso: acesso a todos os arquivos desligado; ligue pela tela inicial")
        }
    }

    // ------------------------------------------------------------------ tela

    /**
     * Duas partes empilhadas: o cabeçalho (título, as três ações, o crate e o progresso) fica fixo no alto;
     * só a área de resultado, abaixo, rola.
     */
    private fun montarTela() {
        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            setPadding(32, 24, 32, 24)
        }
        val fixo = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fixo.addView(TextView(this).apply {
            text = "T2 · Biblioteca do Serato e grid"
            textSize = 20f
        })
        val linha = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun botao(rotulo: String, acao: () -> Unit) = Button(this).apply {
            text = rotulo
            isAllCaps = false
            setOnClickListener { executar(rotulo, acao) }
        }.also { botoes += it; linha.addView(it, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)) }
        botao("1 · Ler biblioteca") { acaoLerBiblioteca() }
        botao("2 · Ler grids") { acaoLerGrids() }
        botao("3 · Medir alinhamento") { acaoMedirAlinhamento() }
        fixo.addView(linha)
        // O crate fica numa linha só dele: um nome comprido não empurra os botões.
        val linhaCrate = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        linhaCrate.addView(TextView(this).apply { text = "Crate: "; textSize = 16f })
        seletorCrate = Spinner(this).apply { isEnabled = false }
        linhaCrate.addView(seletorCrate, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        fixo.addView(linhaCrate)
        progresso = TextView(this).apply { textSize = 16f; text = "pronto" }
        fixo.addView(progresso)
        raiz.addView(fixo, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        saida = TextView(this).apply {
            typeface = Typeface.MONOSPACE
            textSize = 13f
            setTextIsSelectable(true)
        }
        rolagem = ScrollView(this).apply {
            isFillViewport = true
            addView(saida)
        }
        raiz.addView(rolagem, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(raiz)
    }

    /** Linha para a tela e para o relatório. */
    private fun mostrar(texto: String) {
        relatorio.linha(texto)
        runOnUiThread {
            saida.append(texto)
            saida.append("\n")
            rolagem.post { rolagem.fullScroll(View.FOCUS_DOWN) }
        }
    }

    /** Progresso: só na tela (é passageiro). */
    private fun progresso(texto: String) = runOnUiThread { progresso.text = texto }

    /** Roda a ação fora da linha de interface, com os botões travados. */
    private fun executar(nome: String, acao: () -> Unit) {
        if (ocupado) return
        ocupado = true
        botoes.forEach { it.isEnabled = false }
        Thread({
            try {
                acao()
            } catch (e: Throwable) {
                mostrar("erro em '$nome': ${e.javaClass.simpleName}: ${e.message}")
            } finally {
                ocupado = false
                runOnUiThread {
                    botoes.forEach { it.isEnabled = true }
                    progresso.text = "pronto"
                }
            }
        }, "t2-$nome").start()
    }

    // ------------------------------------------------------------------ ação 1

    private fun acaoLerBiblioteca() {
        mostrar("")
        mostrar("== 1 · Ler a biblioteca ==")
        progresso("procurando pendrives")
        val volumes = SeletorFaixaActivity.volumesRemoviveis(this)
        mostrar("volumes removiveis montados: ${volumes.size}")
        if (volumes.isEmpty()) { mostrar("nenhum pendrive montado"); return }
        var achou = false
        for ((descricao, raiz) in volumes) {
            val f = FonteSerato.encontrar(raiz)
            if (f == null) {
                mostrar("volume '$descricao' ($raiz): sem _Serato_ com database V2")
                continue
            }
            progresso("lendo o banco e os crates de '$descricao'")
            val t0 = SystemClock.elapsedRealtimeNanos()
            val bib = f.lerBiblioteca()
            val ms = (SystemClock.elapsedRealtimeNanos() - t0) / 1_000_000.0
            val b = bib.banco
            val porFormato = bib.faixas.groupingBy { it.formato }.eachCount().toSortedMap()
            val fora = bib.tonsForaDaTabela
            mostrar("volume: '$descricao' ($raiz)")
            mostrar("faixas (duplicados juntados): ${bib.faixas.size}")
            mostrar("  registros otrk no banco: ${b.registros}, descartados ao juntar: ${b.descartados}, sem caminho: ${b.semCaminho}")
            mostrar("  por formato: " + porFormato.entries.joinToString(", ") { "${it.key}=${it.value}" })
            mostrar("crates: ${bib.crates.size}" + if (bib.cratesComErro.isEmpty()) "" else ", com erro: ${bib.cratesComErro.size}")
            bib.cratesComErro.forEach { (n, m) -> mostrar("  crate com erro: $n: $m") }
            mostrar("tempo de leitura (banco + crates): ${fmt(ms, 0)} ms")
            mostrar("tons fora da tabela: ${fora.size}" +
                if (fora.isEmpty()) "" else " (" + fora.groupingBy { it.tomOriginal }.eachCount().entries.joinToString(", ") { "${it.key}=${it.value}" } + ")")
            mostrar("faixas sem tom: ${bib.semTom}")
            mostrar("blocos truncados: banco ${b.truncados}, crates ${bib.cratesTruncados}")
            mostrar("campos ignorados no banco: ${b.camposIgnorados.size} tipos (" +
                b.camposIgnorados.keys.sorted().joinToString(" ") + ")")
            val foraDoBanco = bib.crates.sumOf { c -> c.caminhos.count { bib.faixa(it) == null } }
            mostrar("caminhos de crate fora do banco: $foraDoBanco")
            if (!achou) {
                achou = true
                fonte = f
                biblioteca = bib
                nomeVolume = descricao
                grids.clear()
                runOnUiThread { preencherCrates(bib) }
            }
        }
        if (!achou) mostrar("nenhum volume com biblioteca do Serato")
        else if (volumes.size > 1) mostrar("acoes 2 e 3 usam o volume '$nomeVolume'")
    }

    private fun preencherCrates(bib: Biblioteca) {
        val nomes = bib.crates.map { "${it.nome} (${it.caminhos.size})" }
        seletorCrate.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, nomes)
        seletorCrate.isEnabled = nomes.isNotEmpty()
        seletorCrate.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                bib.crates.getOrNull(pos)?.let { mostrarCrate(bib, it) }
            }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
    }

    private fun mostrarCrate(bib: Biblioteca, crate: Crate) {
        val n = minOf(LIMITE_CRATE, crate.caminhos.size)
        mostrar("")
        mostrar("crate '${crate.nome}': ${crate.caminhos.size} faixas; as $n primeiras:")
        mostrar(String.format(Locale.ROOT, "%3s  %-4s %-4s %7s  %s", "#", "Cam", "Tom", "BPM", "Artista - Titulo"))
        crate.caminhos.take(n).forEachIndexed { i, cam ->
            val f = bib.faixa(cam)
            if (f == null) {
                mostrar(String.format(Locale.ROOT, "%3d  (fora do banco) %s", i + 1, cam))
            } else {
                val bpm = f.bpm?.let { fmt(it, 2) } ?: "-"
                mostrar(String.format(Locale.ROOT, "%3d  %-4s %-4s %7s  %s - %s", i + 1, f.tomCamelot, f.tomOriginal, bpm, f.artista, f.titulo))
            }
        }
    }

    // ------------------------------------------------------------------ ação 2

    private class Contagem {
        var lidas = 0
        var ok = 0
        var semGrid = 0
        var erro = 0
        var multi = 0
        var ms = 0.0
        val erros = ArrayList<String>()
        val sem = ArrayList<String>()
        val multis = ArrayList<String>()
    }

    private fun garantirBiblioteca(): Pair<FonteSerato, Biblioteca>? {
        if (fonte == null || biblioteca == null) acaoLerBiblioteca()
        val f = fonte
        val b = biblioteca
        return if (f == null || b == null) null else f to b
    }

    private fun gridDe(f: FonteSerato, faixa: Faixa): ResultadoGrid =
        grids.getOrPut(faixa.caminho) { f.lerGrid(faixa) }

    private fun acaoLerGrids() {
        val (f, bib) = garantirBiblioteca() ?: return
        mostrar("")
        mostrar("== 2 · Ler o grid de todas as faixas ('$nomeVolume') ==")
        val por = sortedMapOf<String, Contagem>()
        val t0 = SystemClock.elapsedRealtimeNanos()
        bib.faixas.forEachIndexed { i, faixa ->
            if (isDestroyed) return
            if (i % 10 == 0) progresso("grid ${i + 1}/${bib.faixas.size}")
            val c = por.getOrPut(faixa.formato) { Contagem() }
            val ti = SystemClock.elapsedRealtimeNanos()
            val r = f.lerGrid(faixa)
            c.ms += (SystemClock.elapsedRealtimeNanos() - ti) / 1_000_000.0
            grids[faixa.caminho] = r
            c.lidas++
            when (r) {
                is ResultadoGrid.Ok -> {
                    c.ok++
                    if (r.grid.marcadores.size > 1) { c.multi++; c.multis += "${faixa.caminho} (${r.grid.marcadores.size} marcadores)" }
                }
                is ResultadoGrid.SemGrid -> { c.semGrid++; c.sem += "${faixa.caminho}: ${r.motivo}" }
                is ResultadoGrid.Erro -> { c.erro++; c.erros += "${faixa.caminho}: ${r.motivo}" }
            }
        }
        val total = (SystemClock.elapsedRealtimeNanos() - t0) / 1_000_000.0
        for ((formato, c) in por) {
            mostrar("[$formato] faixas: ${c.lidas}, com grid: ${c.ok}, sem grid: ${c.semGrid}, com erro: ${c.erro}, " +
                "mais de um marcador: ${c.multi}, tempo: ${fmt(c.ms, 0)} ms")
            c.erros.forEach { mostrar("  erro: $it") }
            c.sem.forEach { mostrar("  sem grid: $it") }
            c.multis.forEach { mostrar("  varios marcadores: $it") }
        }
        val erros = por.values.sumOf { it.erro }
        mostrar("tempo total: ${fmt(total, 0)} ms; erros no total: $erros" + if (erros == 0) " (lista vazia)" else "")
    }

    // ------------------------------------------------------------------ ação 3

    private fun acaoMedirAlinhamento() {
        val (f, bib) = garantirBiblioteca() ?: return
        mostrar("")
        mostrar("== 3 · Medir o alinhamento grid x bumbo ('$nomeVolume') ==")
        mostrar("metodo: grave < ${fmt(Alinhamento.CORTE_GRAVE_HZ, 0)} Hz, janela +-${fmt(Alinhamento.JANELA_MS, 0)} ms, " +
            "batidas nos primeiros ${fmt(Alinhamento.ATE_S, 0)} s, mediana por faixa")
        mostrar("diferenca = ataque no audio - batida do grid (positivo: audio depois do grid)")
        for (formato in FORMATOS) {
            if (isDestroyed) return
            val candidatos = bib.faixas.filter { it.formato == formato }
            progresso("[$formato] escolhendo o lote")
            val lote = Alinhamento.escolherLote(candidatos, TAMANHO_LOTE) { gridDe(f, it) is ResultadoGrid.Ok }
                .map { candidatos[it] }
            mostrar("")
            mostrar("[$formato] lote: ${lote.size} faixas (de ${candidatos.size})")
            val difs = ArrayList<Double>()
            lote.forEachIndexed { i, faixa ->
                if (isDestroyed) return
                val grid = (gridDe(f, faixa) as ResultadoGrid.Ok).grid
                val nome = faixa.caminho
                try {
                    val dec = Decodificador.decodificar(f.arquivo(faixa).absolutePath) { p ->
                        progresso("[$formato] ${i + 1}/${lote.size} decodificando ${(p * 100).toInt()}%")
                    }
                    progresso("[$formato] ${i + 1}/${lote.size} medindo")
                    val m = Alinhamento.medir(dec.pcm, dec.canais, dec.taxa, grid)
                    val atraso = dec.atrasoCodificador?.let { "$it quadros (${fmt(it * 1000.0 / dec.taxa, 1)} ms)" } ?: "nao informado"
                    mostrar("${i + 1}. $nome")
                    mostrar("   formato $formato, taxa ${dec.taxa} Hz, canais ${dec.canais}, decodificador ${dec.decodificador}" +
                        (if (dec.dentroDoProcesso) " (dentro do processo)" else " (padrao)") +
                        ", atraso do codificador $atraso, decodificacao ${dec.tempoMs} ms, duracao ${fmt(dec.duracaoS, 1)} s")
                    mostrar("   marcadores ${grid.marcadores.size}, batidas ${m.batidasMedidas}/${m.batidasNoGrid}, " +
                        "diferenca ${fmtOu(m.diferencaMs)} ms, IQR ${fmtOu(m.iqrMs)} ms, na borda ${m.naBorda}, " +
                        "so bumbo forte ${fmtOu(m.diferencaFortesMs)} ms (${m.fortes} batidas)")
                    m.diferencaMs?.let { difs += it }
                } catch (e: Throwable) {
                    mostrar("${i + 1}. $nome: erro ao decodificar ou medir: ${e.javaClass.simpleName}: ${e.message}")
                }
            }
            if (difs.isEmpty()) {
                mostrar("[$formato] nenhuma faixa medida")
            } else {
                mostrar("[$formato] RESUMO: faixas medidas ${difs.size}, mediana ${fmt(Alinhamento.mediana(difs), 1)} ms, " +
                    "desvio padrao ${fmt(Alinhamento.desvioPadrao(difs), 1)} ms, " +
                    "min ${fmt(difs.min(), 1)} ms, max ${fmt(difs.max(), 1)} ms, " +
                    "IQR ${fmt(Alinhamento.percentil(difs, 0.75) - Alinhamento.percentil(difs, 0.25), 1)} ms")
            }
        }
    }

    private fun fmt(v: Double, casas: Int) = String.format(Locale.ROOT, "%.${casas}f", v)
    private fun fmtOu(v: Double?) = v?.let { fmt(it, 1) } ?: "-"

    companion object {
        private const val LIMITE_CRATE = 20
        private const val TAMANHO_LOTE = 10
        private val FORMATOS = listOf("mp3", "m4a")
    }
}
