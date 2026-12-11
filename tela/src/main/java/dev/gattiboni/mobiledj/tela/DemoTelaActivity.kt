package dev.gattiboni.mobiledj.tela

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import dev.gattiboni.mobiledj.biblioteca.Coluna
import dev.gattiboni.mobiledj.biblioteca.Crate
import dev.gattiboni.mobiledj.biblioteca.FaixaBiblioteca
import dev.gattiboni.mobiledj.biblioteca.Sentido
import dev.gattiboni.mobiledj.biblioteca.Volume
import dev.gattiboni.mobiledj.controle.AudioDaFaixa
import dev.gattiboni.mobiledj.controle.Aviso
import dev.gattiboni.mobiledj.controle.BotaoPendriveTocado
import dev.gattiboni.mobiledj.controle.CabecalhoTocado
import dev.gattiboni.mobiledj.controle.CrateTocado
import dev.gattiboni.mobiledj.controle.Deck
import dev.gattiboni.mobiledj.controle.EntradaControle
import dev.gattiboni.mobiledj.controle.EstadoApp
import dev.gattiboni.mobiledj.controle.EstadoDeck
import dev.gattiboni.mobiledj.controle.Evento
import dev.gattiboni.mobiledj.controle.FaixaCarregada
import dev.gattiboni.mobiledj.controle.GridDeck
import dev.gattiboni.mobiledj.controle.LeitorPosicao
import dev.gattiboni.mobiledj.controle.LiberarPendriveTocado
import dev.gattiboni.mobiledj.controle.LinhaTocada
import dev.gattiboni.mobiledj.controle.LoadApertado
import dev.gattiboni.mobiledj.controle.OndaDetalhada
import dev.gattiboni.mobiledj.controle.PendriveEscolhido
import dev.gattiboni.mobiledj.controle.PosicaoMedida
import dev.gattiboni.mobiledj.controle.QUADROS_POR_SEGUNDO
import dev.gattiboni.mobiledj.controle.Retrato
import dev.gattiboni.mobiledj.controle.Situacao
import dev.gattiboni.mobiledj.controle.SyncDesligarTocado
import dev.gattiboni.mobiledj.controle.TODAS_AS_FAIXAS
import dev.gattiboni.mobiledj.controle.TamanhoLoop
import dev.gattiboni.mobiledj.controle.VisaoGeralTocada
import dev.gattiboni.mobiledj.controle.VolumeEncontrado
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin
import dev.gattiboni.mobiledj.biblioteca.Ordenacao as Ordenar
import dev.gattiboni.mobiledj.controle.Ordenacao as OrdemTabela

/**
 * Tela de demonstração, interna: a [TelaPrincipal] com estado simulado e sem áudio, para ver a tela
 * mesmo sem o resto do app. Abrir pelo `:app` em depuração (Activity não exportada, só paisagem).
 *
 * Tudo o que é dado de exemplo (nomes de faixa, crates, pendrives) mora só aqui.
 * O simulador ([DemoSimulador]) responde aos toques de um jeito simplificado; não é o controle.
 */
class DemoTelaActivity : Activity() {

    private lateinit var simulador: DemoSimulador

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        lateinit var tela: TelaPrincipal
        simulador = DemoSimulador(Handler(Looper.getMainLooper())) { tela.mostrar(it) }
        tela = TelaPrincipal(this, simulador, simulador)
        setContentView(tela)
        window.insetsController?.let {
            it.hide(WindowInsets.Type.systemBars())
            it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        simulador.iniciar()
    }

    override fun onDestroy() {
        simulador.parar()
        super.onDestroy()
    }
}

/**
 * Estado simulado da demonstração: faz o papel do controle (recebe toques, publica retratos) e do
 * motor (posição dos decks, em pedaços de 20 ms, com latência de 170 ms). Roda na linha principal.
 */
internal class DemoSimulador(
    private val linha: Handler,
    private val publicar: (Retrato) -> Unit,
) : LeitorPosicao, EntradaControle {

    private class Simulado(var estado: EstadoDeck, var ancoraQuadro: Double = 0.0, var ancoraNs: Long = 0L)

    private val todas = DemoDados.faixas()
    private val crates = DemoDados.crates(todas)
    private val volumes = listOf(
        VolumeEncontrado(Volume("/storage/DEMO1", "GATTIBONI"), true),
        VolumeEncontrado(Volume("/storage/DEMO2", "FOTOS"), false),
    )
    private val decks = arrayOf(Simulado(EstadoDeck()), Simulado(EstadoDeck()))
    private var app = EstadoApp(
        sb3Audio = true, sb3Midi = true, acessoArquivos = true, volumes = volumes,
        volumeLido = volumes[0].volume, crates = crates, linhas = todas, selecionada = 4,
    )
    private var versao = 0L
    private var avisos = 0L
    private var ligado = false
    private val base = System.nanoTime()

    private val alternarDeck2 = object : Runnable {
        override fun run() {
            if (!ligado) return
            val s = decks[1]
            if (s.estado.faixa != null && (s.estado.situacao == Situacao.PAUSADO || s.estado.situacao == Situacao.TOCANDO)) {
                tocar(1, s.estado.situacao != Situacao.TOCANDO)
                publicarRetrato()
            }
            linha.postDelayed(this, if (s.estado.situacao == Situacao.TOCANDO) 7000L else 3000L)
        }
    }

    private val vigiarFim = object : Runnable {
        override fun run() {
            if (!ligado) return
            for (i in 0..1) {
                val s = decks[i]
                val f = s.estado.faixa ?: continue
                if (s.estado.situacao == Situacao.TOCANDO && posicaoAgora(i, System.nanoTime()) >= f.quadros) {
                    s.ancoraQuadro = f.quadros.toDouble()
                    s.ancoraNs = System.nanoTime()
                    s.estado = s.estado.copy(situacao = Situacao.PAUSADO)
                    publicarRetrato()
                }
            }
            linha.postDelayed(this, 200L)
        }
    }

    fun iniciar() {
        ligado = true
        val a = todas[0]
        val b = todas[1]
        instalar(0, a, Situacao.TOCANDO, segundos = 63.4, pitch = 1.2)
        instalar(1, b, Situacao.PAUSADO, segundos = 32.0, pitch = 0.0)
        val f1 = decks[1].estado.faixa!!
        val qpb = f1.grid!!.quadrosPorBatida
        val inicio = (f1.grid!!.primeiraBatida + 64 * qpb).toLong()
        decks[1].ancoraQuadro = inicio + 2 * qpb
        decks[1].estado = decks[1].estado.copy(
            sync = true, loopLigado = true, loopInicio = inicio, loopFim = (inicio + 8 * qpb).toLong(),
            tamanhoLoop = TamanhoLoop.OITO, pontoCue = inicio,
        )
        publicarRetrato()
        linha.postDelayed(alternarDeck2, 4000L)
        linha.post(vigiarFim)
    }

    fun parar() {
        ligado = false
        linha.removeCallbacksAndMessages(null)
    }

    // ------------------------------------------------------------ porta de posição (papel do motor)

    override fun lerPosicao(deck: Deck, destino: PosicaoMedida) {
        val agora = System.nanoTime()
        // Medição como a do motor: no último pedaço de 20 ms entregue.
        val pedaco = agora - (agora - base) % PEDACO_NS
        val s = decks[deck.indice]
        val tocando = s.estado.situacao == Situacao.TOCANDO
        val instante = maxOf(pedaco, s.ancoraNs)
        destino.quadro = posicaoAgora(deck.indice, instante)
        destino.instanteNs = instante
        destino.andamento = s.estado.andamentoEfetivo
        destino.tocando = tocando
    }

    override fun latenciaSaidaNs(): Long = LATENCIA_NS

    private fun posicaoAgora(i: Int, ns: Long): Double {
        val s = decks[i]
        val e = s.estado
        val f = e.faixa ?: return 0.0
        if (e.situacao != Situacao.TOCANDO) return s.ancoraQuadro
        var q = s.ancoraQuadro + (ns - s.ancoraNs).coerceAtLeast(0L) * e.andamentoEfetivo * QUADROS_POR_SEGUNDO / 1e9
        if (e.loopLigado && e.loopFim > e.loopInicio && s.ancoraQuadro < e.loopFim && q >= e.loopFim) {
            val tam = (e.loopFim - e.loopInicio).toDouble()
            q = e.loopInicio + (q - e.loopInicio) % tam
        }
        return q.coerceIn(0.0, f.quadros.toDouble())
    }

    private fun reancorar(i: Int, quadro: Double) {
        decks[i].ancoraQuadro = quadro
        decks[i].ancoraNs = System.nanoTime()
    }

    private fun tocar(i: Int, sim: Boolean) {
        reancorar(i, posicaoAgora(i, System.nanoTime()))
        decks[i].estado = decks[i].estado.copy(situacao = if (sim) Situacao.TOCANDO else Situacao.PAUSADO)
    }

    // ------------------------------------------------------------ toques (papel simplificado do controle)

    override fun enviar(evento: Evento) {
        linha.post { tratar(evento) }
    }

    private fun tratar(e: Evento) {
        when (e) {
            is LinhaTocada -> app = app.copy(selecionada = e.indice)
            is CabecalhoTocado -> ordenar(e.coluna)
            is CrateTocado -> abrirCrate(e.indice)
            is LoadApertado -> carregar(e.deck.indice)
            is VisaoGeralTocada -> {
                val f = decks[e.deck.indice].estado.faixa
                if (f != null) reancorar(e.deck.indice, (e.fracao * f.quadros).toDouble())
            }
            is SyncDesligarTocado -> decks[e.deck.indice].let { it.estado = it.estado.copy(sync = false) }
            is BotaoPendriveTocado -> app = app.copy(escolhendoVolume = !app.escolhendoVolume, podeTirar = false)
            is PendriveEscolhido -> escolherPendrive(e.volume)
            is LiberarPendriveTocado -> {
                app = app.copy(podeTirar = true, volumeLido = null, crates = emptyList(), linhas = emptyList(), selecionada = -1)
                avisar("Pode tirar o pendrive")
            }
            else -> return
        }
        publicarRetrato()
    }

    private fun ordenar(c: Coluna) {
        val atual = app.ordenacao
        val nova = when {
            atual == null || atual.coluna != c -> OrdemTabela(c, Sentido.CRESCENTE)
            atual.sentido == Sentido.CRESCENTE -> OrdemTabela(c, Sentido.DECRESCENTE)
            else -> null
        }
        app = app.copy(ordenacao = nova)
        refazerLinhas()
    }

    private fun abrirCrate(indice: Int) {
        app = app.copy(crateAberto = indice, selecionada = 0)
        refazerLinhas()
    }

    private fun refazerLinhas() {
        val sel = app.linhas.getOrNull(app.selecionada)
        val base = if (app.crateAberto == TODAS_AS_FAIXAS) todas else {
            val caminhos = app.crates.getOrNull(app.crateAberto)?.caminhos ?: emptyList()
            val porCaminho = todas.associateBy { it.caminho }
            caminhos.mapNotNull { porCaminho[it] }
        }
        val o = app.ordenacao
        val linhas = if (o == null) base else Ordenar.ordenar(base, o.coluna, o.sentido)
        val i = if (sel == null) 0 else linhas.indexOf(sel).coerceAtLeast(0)
        app = app.copy(linhas = linhas, selecionada = if (linhas.isEmpty()) -1 else i)
    }

    private fun escolherPendrive(v: Volume) {
        val achado = volumes.firstOrNull { it.volume == v } ?: return
        if (!achado.temBiblioteca) {
            app = app.copy(escolhendoVolume = false)
            avisar("${v.nome}: sem biblioteca do Serato")
            return
        }
        app = app.copy(escolhendoVolume = false, lendoVolume = v, volumeLido = null, linhas = emptyList(), crates = emptyList(), podeTirar = false)
        linha.postDelayed({
            app = app.copy(lendoVolume = null, volumeLido = v, crates = crates, crateAberto = TODAS_AS_FAIXAS, selecionada = 0)
            refazerLinhas()
            publicarRetrato()
        }, 1200L)
    }

    private fun carregar(i: Int) {
        val s = decks[i]
        if (s.estado.situacao == Situacao.TOCANDO) { avisar("Deck ${i + 1} está tocando: carga recusada"); return }
        val faixa = app.linhas.getOrNull(app.selecionada)
        if (faixa == null) { avisar("Nenhuma faixa selecionada"); return }
        s.estado = s.estado.copy(situacao = Situacao.CARREGANDO, progressoCarga = 0f, faixaCarregando = faixa)
        var passo = 0
        val avancar = object : Runnable {
            override fun run() {
                if (!ligado || s.estado.faixaCarregando !== faixa) return
                passo++
                if (passo < 15) {
                    s.estado = s.estado.copy(progressoCarga = passo / 15f)
                    linha.postDelayed(this, 100L)
                } else {
                    instalar(i, faixa, Situacao.PAUSADO, 0.0, s.estado.pitch)
                }
                publicarRetrato()
            }
        }
        linha.postDelayed(avancar, 100L)
    }

    private fun instalar(i: Int, dados: FaixaBiblioteca, situacao: Situacao, segundos: Double, pitch: Double) {
        val f = DemoDados.faixaCarregada(dados)
        val andamento = 1.0 + pitch / 100.0
        val anterior = decks[i].estado
        decks[i].estado = EstadoDeck(
            situacao = situacao, faixa = f, temGrid = f.grid != null, pitch = pitch, andamentoEfetivo = andamento,
            keyLock = true, tamanhoLoop = anterior.tamanhoLoop, bpmAtual = f.grid?.bpm?.times(andamento),
        )
        reancorar(i, segundos * QUADROS_POR_SEGUNDO)
    }

    private fun avisar(texto: String) {
        app = app.copy(aviso = Aviso(++avisos, texto))
    }

    private fun publicarRetrato() {
        publicar(Retrato(versao = ++versao, decks = listOf(decks[0].estado, decks[1].estado), app = app))
    }

    private companion object {
        const val PEDACO_NS = 20_000_000L
        const val LATENCIA_NS = 170_000_000L
    }
}

/** Dados de exemplo da demonstração: biblioteca e ondas sintéticas (como a `bands` do mock). */
internal object DemoDados {

    private val titulos = listOf(
        "Kawasaki - Original Mix", "Where They At???", "Buzq Blues", "The Tribute", "Going Down", "WATP 2",
        "Jardin", "In Silence", "Companions", "Live Your Dream - Piano Dub Edit", "Funk That", "Boogieman",
        "Cherry Bomb", "Midnight Express", "Hold Me Close", "Acid Rain", "Sunday Groove", "Lost in Time",
    )
    private val artistas = listOf(
        "2000 And One", "AceMo, John FM", "Acid Arab", "Acid Jerks", "Adam Beyer, Dense_Pika", "Addison Groove",
        "Agoria, Jacques", "Amelie Lens", "Amtrac", "Angelo Ferreri", "Anja Schneider", "ANOTR", "ANT LaROCK",
    )
    private val comentarios = listOf("YES YES YES Tubular COOL", "", "HH YYY Kinda acidy repetitive", "Voice Over Sexy YES", "Housey Electro YES YES YES Alan Classic", "DH jazzy Piano kinda chill")
    private val nomesCrates = listOf(
        "ACID HOUSE", "ACID TECHNO", "Chilled & Happy", "Disco & Nu Disco", "Disco House", "Disquet 20240309",
        "Electros", "Heavy House", "HH 202203", "HH 202506", "House Pop", "Housey AMZN", "Oak 20202502",
        "Zee Germans", "ZG AMZN", "Warm Up", "Peak Time", "Closing", "Vinyl Rips", "Edits", "Promos 2026",
    )

    fun faixas(): List<FaixaBiblioteca> = List(420) { i ->
        val semAnalise = i % 37 == 13
        val tom = "${i % 12 + 1}${if (i % 3 == 0) "B" else "A"}"
        FaixaBiblioteca(
            caminho = "Music/demo/faixa_$i.mp3",
            titulo = if (i < titulos.size) titulos[i] else "${titulos[i % titulos.size]} (Remix ${i / titulos.size})",
            artista = artistas[(i * 7) % artistas.size],
            album = if (i % 4 == 0) "" else "Álbum ${i % 23}",
            tomCamelot = if (semAnalise) "" else tom,
            bpmBanco = if (semAnalise) null else (118 + (i * 5) % 17).toDouble() + if (i % 5 == 0) 0.5 else 0.0,
            duracaoS = 180.0 + (i * 37) % 300,
            comentario = comentarios[i % comentarios.size],
        )
    }

    fun crates(faixas: List<FaixaBiblioteca>): List<Crate> = nomesCrates.mapIndexed { k, nome ->
        Crate(nome, faixas.filterIndexed { i, _ -> (i + k) % (k % 5 + 3) == 0 }.map { it.caminho })
    }

    /** Faixa "carregada" com onda sintética; sem BPM no banco, sem grid (LB-06). */
    fun faixaCarregada(dados: FaixaBiblioteca): FaixaCarregada {
        val segundos = dados.duracaoS ?: 300.0
        val quadros = (segundos * QUADROS_POR_SEGUNDO).toLong()
        val cps = 735
        val n = (segundos * cps).toInt()
        val grave = FloatArray(n); val medio = FloatArray(n); val agudo = FloatArray(n)
        val bpm = dados.bpmBanco ?: 124.0
        val id = dados.caminho.hashCode() and 0xffff
        val primeira = 0.05 + (id % 40) / 100.0
        for (c in 0 until n) {
            val beat = (c.toDouble() / cps - primeira) * bpm / 60.0
            val fr = beat - floor(beat)
            val secao = if (rnd(id + 3.0, floor(beat / 32)) < 0.22) 0.15 else 1.0
            grave[c] = (exp(-fr * 7) * (0.8 + 0.2 * rnd(id.toDouble(), floor(beat))) * secao).toFloat()
            agudo[c] = ((exp(-kotlin.math.abs(fr - 0.5) * 16) * 0.55 + exp(-((fr * 4) % 1) * 9) * 0.22) * (0.6 + 0.4 * secao)).toFloat()
            medio[c] = ((0.18 + 0.42 * rnd(id + 9.0, floor(beat * 6))) * (0.55 + 0.45 * rnd(id + 5.0, floor(beat / 8)))).toFloat()
        }
        val visao = FloatArray(1200) { k ->
            val c0 = (k.toLong() * n / 1200).toInt()
            val c1 = ((k + 1).toLong() * n / 1200).toInt().coerceAtLeast(c0 + 1).coerceAtMost(n)
            var v = 0f
            for (c in c0 until c1) v = maxOf(v, grave[c] * 0.7f + medio[c] * 0.5f)
            v
        }
        val grid = dados.bpmBanco?.let { GridDeck(primeira * QUADROS_POR_SEGUNDO, it) }
        val audio = object : AudioDaFaixa {
            override val quadros = quadros
            override fun liberar() {}
        }
        return FaixaCarregada(audio, grid, OndaDetalhada(cps, grave, medio, agudo), visao, dados)
    }

    private fun rnd(a: Double, b: Double): Double {
        val x = sin(a * 127.1 + b * 311.7) * 43758.5453
        return x - floor(x)
    }
}
