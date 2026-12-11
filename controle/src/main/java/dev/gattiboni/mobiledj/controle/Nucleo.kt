package dev.gattiboni.mobiledj.controle

import dev.gattiboni.mobiledj.biblioteca.FaixaBiblioteca
import dev.gattiboni.mobiledj.biblioteca.Volume
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToLong

/** Faixa do fader TEMPO, em porcentagem, para cada lado (DK-04). Do contrato, não é [A afinar]. */
internal const val PITCH_MAXIMO = 8.0

/** Distância, em quadros, abaixo da qual o deck está "no ponto de cue" (DK-02). */
internal const val TOLERANCIA_CUE_QUADROS = 1.0

/** Estado vivo de um deck, só da linha de controle. */
internal class DeckVivo(val deck: Deck) {
    var situacao = Situacao.VAZIO
    var faixa: FaixaCarregada? = null
    var faixaCarregando: FaixaBiblioteca? = null
    var progresso = 0f

    /** Pedido da carga em curso; 0 sem carga. */
    var pedido = 0L

    /** Ponto de cue guardado; com o loop ligado vale o começo do loop (DK-02, última linha). */
    var cue = 0L
    var loopLigado = false
    var loopInicio = 0L
    var loopFim = 0L
    var tamanho = TamanhoLoop.PARTIDA
    var keyLock = true

    var sync = false

    /** Com sync: BPM que o deck segue, sem o deslocamento do fader. */
    var bpmAlvo = 0.0

    /** Com sync: pontos de pitch que o fader andou desde que o sync foi apertado (DK-04, pitch relativo). */
    var deslocamentoSync = 0.0

    /** Última posição recebida do fader TEMPO, em %. Nunca mexido desde a abertura: zero (DK-07). */
    var pitchFader = 0.0

    /** Depois de desligar o sync, o pitch segue relativo a partir de onde estava. Zera ao carregar. */
    var ajustePitch = 0.0

    /** JG-01: empurrão somado ao andamento. */
    var empurrao = 0.0
    val jogInstantes = ArrayDeque<Long>()
    val jogPassos = ArrayDeque<Int>()

    /** Posição que o controle mandou o deck parado ocupar (o motor só aplica no pedaço seguinte). */
    var posicaoAlvo: Long? = null

    /** Último andamento mandado ao motor, para não repetir comando. */
    var andamentoMandado = Double.NaN

    val avancando: Boolean get() = situacao == Situacao.TOCANDO || situacao == Situacao.PREVIA_CUE

    /** Situação para onde o deck volta quando a carga não entra (§6: "o deck fica como estava"). */
    val situacaoSemCarga: Situacao get() = if (faixa != null) Situacao.PAUSADO else Situacao.VAZIO
}

/**
 * As regras (§5 e §6). Não é segura entre linhas: a fachada [Controle] garante uma linha só.
 */
internal class Nucleo(
    private val motor: PortaMotor,
    private val carga: PortaCarga,
    private val leitor: PortaBiblioteca,
    private val sistema: PortaSistema,
    private val relogioNs: () -> Long,
) {
    private val decks = arrayOf(DeckVivo(Deck.UM), DeckVivo(Deck.DOIS))
    private fun dv(d: Deck) = decks[d.indice]

    private var mixer = EstadoMixer()

    // --- app
    private var sb3Audio = false
    private var dispositivo: Int? = null
    private var saidaAberta = false
    private var naFrente = true // LACUNA: o app nasce na frente.
    private var sb3Midi = false
    private var acesso = false
    private var volumes: List<VolumeEncontrado> = emptyList()
    private var escolhendoVolume = false
    private var lendoVolume: Volume? = null
    private var volumeLido: Volume? = null
    private var registrosPulados = 0
    private var podeTirar = false
    private var volumeLiberado: Volume? = null
    private var falhas = 0L
    private var aviso: Aviso? = null
    private var proximoAviso = 0L
    private var proximoPedido = 0L
    private val biblio = BibliotecaViva()

    // --- MX-10
    private val niveis = FloatArray(2)
    private val leiturasNivel = LongArray(Afinar.NIVEL_LEITURAS_POR_SEGUNDO) { Long.MIN_VALUE }
    private var proximaLeitura = 0

    private val medida = PosicaoMedida()

    fun tratar(e: Evento) {
        when (e) {
            is PlayApertado -> play(dv(e.deck))
            is CueApertado -> cueApertado(dv(e.deck))
            is CueSolto -> cueSolto(dv(e.deck))
            is SyncApertado -> syncApertado(dv(e.deck))
            is SyncDesligarTocado -> desligarSync(dv(e.deck))
            is KeyLockApertado -> keyLock(dv(e.deck))
            is AutoLoopApertado -> autoLoop(dv(e.deck))
            is LoopMetadeApertado -> mudarTamanho(dv(e.deck), dv(e.deck).tamanho.metade())
            is LoopDobroApertado -> mudarTamanho(dv(e.deck), dv(e.deck).tamanho.dobro())
            is LoadApertado -> load(dv(e.deck))
            is PitchMudou -> pitch(dv(e.deck), e.nivel)
            is JogGirou -> jog(dv(e.deck), e.passos)
            is VisaoGeralTocada -> visaoGeral(dv(e.deck), e.fracao)

            is CanalMudou -> canal(e.canal, e.controle, e.nivel)
            is CrossfaderMudou -> {
                mixer = mixer.copy(crossfader = e.nivel.coerceIn(0f, 1f))
                motor.crossfader(mixer.crossfader)
            }
            is CueFoneApertado -> {
                val c = mixer.canal(e.canal)
                trocarCanal(e.canal, c.copy(preEscuta = !c.preEscuta), mandarMixer = false)
                mandarFone()
            }
            is MasterCueApertado -> {
                mixer = mixer.copy(masterNoFone = !mixer.masterNoFone)
                mandarFone()
            }

            is BrowseGirou -> biblio.girar(e.passos)
            is LinhaTocada -> biblio.tocarLinha(e.indice)
            is CabecalhoTocado -> biblio.tocarCabecalho(e.coluna)
            is CrateTocado -> biblio.abrirCrate(e.indice)
            is BotaoPendriveTocado -> botaoPendrive()
            is PendriveEscolhido -> pendriveEscolhido(e.volume)
            is LiberarPendriveTocado -> liberarPendrive()

            is Sb3AudioMudou -> sb3AudioMudou(e.dispositivo)
            is Sb3MidiMudou -> sb3Midi = e.presente
            is VolumesMudaram -> volumesMudaram(e.volumes)
            is AcessoArquivosMudou -> {
                acesso = e.concedido
                lerSozinho()
            }
            is CargaProgrediu -> cargaProgrediu(e)
            is CargaTerminou -> cargaTerminou(e)
            is BibliotecaTerminou -> bibliotecaTerminou(e)
            is Tique -> tique()
            is PrimeiroPlanoMudou -> primeiroPlano(e.naFrente)
        }
    }

    fun avisar(texto: String) {
        proximoAviso++
        aviso = Aviso(proximoAviso, texto)
    }

    // =============================================================== Deck

    /** DK-01. */
    private fun play(d: DeckVivo) {
        when (d.situacao) {
            Situacao.VAZIO -> avisar("Deck ${nome(d)} vazio")
            Situacao.CARREGANDO -> avisar("Deck ${nome(d)} carregando")
            Situacao.PAUSADO -> {
                if (!saidaAberta) {
                    avisar("Sem a SB3 como saída de áudio")
                    return
                }
                motor.tocar(d.deck, true)
                d.situacao = Situacao.TOCANDO
                d.posicaoAlvo = null
            }
            Situacao.TOCANDO -> {
                motor.tocar(d.deck, false)
                d.situacao = Situacao.PAUSADO
                d.posicaoAlvo = null
            }
            // Em prévia: passa a tocar, e soltar o CUE não para mais.
            Situacao.PREVIA_CUE -> d.situacao = Situacao.TOCANDO
        }
    }

    private fun cueEfetivo(d: DeckVivo): Long = if (d.loopLigado) d.loopInicio else d.cue

    /** DK-02, tabela de cinco situações. */
    private fun cueApertado(d: DeckVivo) {
        when (d.situacao) {
            Situacao.VAZIO -> avisar("Deck ${nome(d)} vazio")
            Situacao.CARREGANDO -> avisar("Deck ${nome(d)} carregando")
            // Faixa tocando: volta ao ponto de cue e pausa.
            Situacao.TOCANDO -> pausarEm(d, cueEfetivo(d))
            Situacao.PAUSADO -> {
                val c = cueEfetivo(d)
                val p = posicao(d)
                when {
                    // Pausada no ponto de cue: toca enquanto o botão estiver seguro.
                    abs(p - c) < TOLERANCIA_CUE_QUADROS -> {
                        if (!saidaAberta) {
                            avisar("Sem a SB3 como saída de áudio")
                            return
                        }
                        motor.tocar(d.deck, true)
                        d.situacao = Situacao.PREVIA_CUE
                        d.posicaoAlvo = null
                    }
                    // LACUNA: com o loop ligado o ponto de cue é o começo do loop; pausada fora dele,
                    // vai até ele e fica pausada (não move o começo do loop).
                    d.loopLigado -> {
                        motor.irPara(d.deck, c)
                        d.posicaoAlvo = c
                    }
                    // Pausada fora do ponto de cue: o ponto de cue passa a ser a posição atual.
                    else -> d.cue = p.roundToLong()
                }
            }
            Situacao.PREVIA_CUE -> Unit
        }
    }

    private fun cueSolto(d: DeckVivo) {
        // Só a prévia reage. Se o PLAY foi apertado com o CUE seguro, o deck já está tocando.
        if (d.situacao == Situacao.PREVIA_CUE) pausarEm(d, cueEfetivo(d))
    }

    private fun pausarEm(d: DeckVivo, quadro: Long) {
        motor.tocar(d.deck, false)
        motor.irPara(d.deck, quadro)
        d.situacao = Situacao.PAUSADO
        d.posicaoAlvo = quadro
    }

    /** DK-03, Simple Sync. */
    private fun syncApertado(d: DeckVivo) {
        val o = dv(d.deck.outro)
        val f = d.faixa
        if (f == null || d.situacao == Situacao.CARREGANDO) {
            avisar("Deck ${nome(d)} sem faixa para sync")
            return
        }
        val g = f.grid
        val go = o.faixa?.grid
        if (g == null || go == null) {
            avisar("Sem grid: sem sync")
            return
        }
        val bpmOutro = go.bpm * base(o)
        val razao = bpmOutro / g.bpm
        if (abs(razao - 1.0) * 100.0 > PITCH_MAXIMO + 1e-9) {
            avisar("Sync passaria de 8%")
            return
        }
        d.sync = true
        d.bpmAlvo = bpmOutro
        d.deslocamentoSync = 0.0
        mandarAndamento(d)
        // LACUNA: o alinhamento da batida só é feito com os dois decks andando.
        if (d.avancando && o.avancando) alinhar(d, o)
    }

    /** Alinha a batida mais próxima do deck [d] com a do deck [o], pelo grid. */
    private fun alinhar(d: DeckVivo, o: DeckVivo) {
        val f = d.faixa ?: return
        val g = f.grid ?: return
        val go = o.faixa?.grid ?: return
        val p = posicao(d)
        val po = posicao(o)
        val fase = fracao((p - g.primeiraBatida) / g.quadrosPorBatida)
        val faseOutro = fracao((po - go.primeiraBatida) / go.quadrosPorBatida)
        var dif = faseOutro - fase
        if (dif >= 0.5) dif -= 1.0
        if (dif < -0.5) dif += 1.0
        val novo = (p + dif * g.quadrosPorBatida).roundToLong().coerceIn(0, maxOf(0, f.quadros - 1))
        motor.irPara(d.deck, novo)
    }

    /** DK-03, "Desligar". */
    private fun desligarSync(d: DeckVivo) {
        if (!d.sync) return
        soltarSync(d)
        mandarAndamento(d)
    }

    /**
     * Desliga o sync sem mandar nada ao motor: o andamento fica onde estava e o fader segue relativo
     * até a próxima carga, sem salto (§5.1; página de sync do Serato: o pitch relativo continua
     * depois do sync desligado e recarregar a faixa devolve o pitch absoluto do fader).
     */
    private fun soltarSync(d: DeckVivo) {
        if (!d.sync) return
        val b = base(d)
        d.sync = false
        d.ajustePitch = (b - 1.0) * 100.0 - d.pitchFader
    }

    /** DK-04. */
    private fun pitch(d: DeckVivo, nivel: Float) {
        val novo = ((nivel.coerceIn(0f, 1f) - 0.5) * 2.0 * PITCH_MAXIMO)
        val delta = novo - d.pitchFader
        val antes = base(d)
        d.pitchFader = novo
        if (d.sync) d.deslocamentoSync += delta
        val depois = base(d)
        mandarAndamento(d)
        // Os decks em sync acompanham, pelo quanto o andamento deste mudou.
        // LACUNA (conferir no Serato, §5.1): o deck em sync acompanha o pitch do outro deck.
        val o = dv(d.deck.outro)
        if (o.sync && d.faixa != null && depois != antes) {
            o.bpmAlvo *= depois / antes
            mandarAndamento(o)
        }
    }

    /** Andamento sem o empurrão do jog. */
    private fun base(d: DeckVivo): Double {
        val g = d.faixa?.grid
        return if (d.sync && g != null) {
            (d.bpmAlvo / g.bpm + d.deslocamentoSync / 100.0)
                .coerceIn(1.0 - PITCH_MAXIMO / 100.0, 1.0 + PITCH_MAXIMO / 100.0)
        } else {
            1.0 + (d.pitchFader + d.ajustePitch).coerceIn(-PITCH_MAXIMO, PITCH_MAXIMO) / 100.0
        }
    }

    private fun efetivo(d: DeckVivo): Double = base(d) + d.empurrao

    private fun mandarAndamento(d: DeckVivo) {
        if (d.faixa == null) return
        val a = efetivo(d)
        if (a == d.andamentoMandado) return
        motor.andamento(d.deck, a)
        d.andamentoMandado = a
    }

    /** DK-05. */
    private fun keyLock(d: DeckVivo) {
        d.keyLock = !d.keyLock
        motor.keyLock(d.deck, d.keyLock)
    }

    /** BPM para o tamanho do loop em quadros (DK-06): grid; sem grid, banco; sem os dois, nulo. */
    private fun bpmDoLoop(d: DeckVivo): Double? {
        val f = d.faixa ?: return null
        return f.grid?.bpm ?: f.dados.bpmBanco?.takeIf { it > 0.0 }
    }

    private fun quadrosDoLoop(bpm: Double, t: TamanhoLoop): Long =
        maxOf(1L, (t.batidas * QUADROS_POR_SEGUNDO * 60.0 / bpm).roundToLong())

    /** DK-06, AUTO LOOP. */
    private fun autoLoop(d: DeckVivo) {
        val f = d.faixa
        if (f == null || d.situacao == Situacao.CARREGANDO) {
            avisar("Deck ${nome(d)} sem faixa para loop")
            return
        }
        if (d.loopLigado) {
            d.loopLigado = false
            motor.loop(d.deck, false, d.loopInicio, d.loopFim)
            return
        }
        val bpm = bpmDoLoop(d)
        if (bpm == null) {
            avisar("Sem BPM: sem loop")
            return
        }
        val inicio = posicao(d).roundToLong().coerceIn(0, maxOf(0, f.quadros - 1))
        // LACUNA: loop que passaria do fim da faixa termina no fim da faixa.
        val fim = minOf(inicio + quadrosDoLoop(bpm, d.tamanho), f.quadros)
        d.loopLigado = true
        d.loopInicio = inicio
        d.loopFim = fim
        motor.loop(d.deck, true, inicio, fim)
    }

    /** DK-06, 1/2X e 2X: mudam o tamanho, com o loop ligado ou não. */
    private fun mudarTamanho(d: DeckVivo, novo: TamanhoLoop) {
        d.tamanho = novo
        if (!d.loopLigado) return
        val f = d.faixa ?: return
        val bpm = bpmDoLoop(d) ?: return
        val tam = quadrosDoLoop(bpm, novo)
        d.loopFim = minOf(d.loopInicio + tam, f.quadros)
        motor.loop(d.deck, true, d.loopInicio, d.loopFim)
        // LACUNA: se a agulha ficou depois do novo fim, volta para dentro do loop (o motor seguiria reto).
        val p = posicao(d)
        if (p >= d.loopFim) {
            val dentro = d.loopInicio + ((p.roundToLong() - d.loopInicio) % (d.loopFim - d.loopInicio))
            motor.irPara(d.deck, dentro)
            if (!d.avancando) d.posicaoAlvo = dentro
        }
    }

    /** DK-07. */
    private fun load(d: DeckVivo) {
        if (d.avancando) {
            avisar("Deck ${nome(d)} tocando")
            return
        }
        val vol = volumeLido
        val faixa = biblio.faixaSelecionada()
        if (vol == null || faixa == null) {
            avisar("Nenhuma faixa selecionada")
            return
        }
        if (d.situacao == Situacao.CARREGANDO) carga.cancelar(d.deck)
        proximoPedido++
        d.pedido = proximoPedido
        d.situacao = Situacao.CARREGANDO
        d.progresso = 0f
        d.faixaCarregando = faixa
        carga.carregar(d.deck, d.pedido, vol.raiz.trimEnd('/') + "/" + faixa.caminho.trimStart('/'), faixa)
    }

    private fun cancelarCarga(d: DeckVivo) {
        if (d.situacao != Situacao.CARREGANDO) return
        carga.cancelar(d.deck)
        d.pedido = 0
        d.situacao = d.situacaoSemCarga
        d.faixaCarregando = null
        d.progresso = 0f
    }

    private fun cargaProgrediu(e: CargaProgrediu) {
        val d = dv(e.deck)
        if (d.situacao == Situacao.CARREGANDO && e.pedido == d.pedido) d.progresso = e.progresso.coerceIn(0f, 1f)
    }

    private fun cargaTerminou(e: CargaTerminou) {
        val d = dv(e.deck)
        val nova = e.faixa
        if (d.situacao != Situacao.CARREGANDO || e.pedido != d.pedido) {
            nova?.audio?.liberar() // pedido velho ou cancelado: o áudio nunca foi instalado
            return
        }
        val pedida = d.faixaCarregando
        d.pedido = 0
        d.faixaCarregando = null
        d.progresso = 0f
        if (nova == null || e.erro != null) {
            nova?.audio?.liberar()
            d.situacao = d.situacaoSemCarga
            val titulo = pedida?.let { it.titulo.ifBlank { it.caminho } } ?: "faixa"
            avisar("Não carregou $titulo: ${e.erro ?: "erro desconhecido"}")
            return
        }
        instalar(d, nova)
    }

    /**
     * A faixa entra pausada, no começo, cue no começo, loop e sync desligados, key lock ligado.
     * Contrato 1.1, §5.1: o sync do outro deck também desliga, sem mudar o andamento dele.
     */
    private fun instalar(d: DeckVivo, f: FaixaCarregada) {
        motor.instalar(d.deck, f)
        d.faixa = f
        d.situacao = Situacao.PAUSADO
        d.cue = 0
        d.loopLigado = false
        d.loopInicio = 0
        d.loopFim = 0
        motor.loop(d.deck, false, 0, 0)
        d.keyLock = true
        motor.keyLock(d.deck, true)
        d.sync = false
        d.deslocamentoSync = 0.0
        d.ajustePitch = 0.0 // pitch na posição física do fader
        d.empurrao = 0.0
        d.jogInstantes.clear()
        d.jogPassos.clear()
        d.posicaoAlvo = 0
        d.andamentoMandado = Double.NaN
        mandarAndamento(d)
        // O outro deck é a faixa da pista: nenhuma mensagem ao motor muda andamento ou posição dele.
        soltarSync(dv(d.deck.outro))
    }

    /** JG-01 e JG-02. */
    private fun jog(d: DeckVivo, passos: Int) {
        val f = d.faixa ?: return
        when {
            // LACUNA: em prévia de cue o jog empurra, como tocando.
            d.avancando -> {
                d.jogInstantes.addLast(relogioNs())
                d.jogPassos.addLast(passos)
                atualizarEmpurrao(d)
            }
            d.situacao == Situacao.PAUSADO -> {
                val alvo = (posicao(d).roundToLong() + passos * Afinar.BUSCA_QUADROS_POR_PASSO)
                    .coerceIn(0, maxOf(0, f.quadros - 1))
                motor.irPara(d.deck, alvo)
                d.posicaoAlvo = alvo
            }
            else -> Unit
        }
    }

    private fun atualizarEmpurrao(d: DeckVivo) {
        val agora = relogioNs()
        while (d.jogInstantes.isNotEmpty() && agora - d.jogInstantes.first() >= Afinar.JOG_JANELA_NS) {
            d.jogInstantes.removeFirst()
            d.jogPassos.removeFirst()
        }
        val novo = if (!d.avancando || d.jogPassos.isEmpty()) {
            0.0
        } else {
            val porSegundo = d.jogPassos.sum() / (Afinar.JOG_JANELA_NS / 1e9)
            (porSegundo * Afinar.JOG_SENSIBILIDADE).coerceIn(-Afinar.JOG_TETO, Afinar.JOG_TETO)
        }
        if (novo != d.empurrao) {
            d.empurrao = novo
            mandarAndamento(d)
        }
    }

    /** TL-03: leva a agulha ao ponto, em qualquer situação do deck com faixa. */
    private fun visaoGeral(d: DeckVivo, fracao: Float) {
        val f = d.faixa ?: return
        val alvo = (fracao.coerceIn(0f, 1f) * f.quadros).toLong().coerceIn(0, maxOf(0, f.quadros - 1))
        motor.irPara(d.deck, alvo)
        if (!d.avancando) d.posicaoAlvo = alvo
    }

    /** Posição atual do deck, em quadros. */
    private fun posicao(d: DeckVivo): Double {
        if (!d.avancando) d.posicaoAlvo?.let { return it.toDouble() }
        motor.lerPosicao(d.deck, medida)
        var p = medida.quadro
        if (d.avancando && medida.tocando && medida.instanteNs != 0L) {
            p += (relogioNs() - medida.instanteNs) / 1e9 * QUADROS_POR_SEGUNDO * medida.andamento
            if (d.loopLigado && medida.quadro < d.loopFim && p >= d.loopFim && d.loopFim > d.loopInicio) {
                p = d.loopInicio + (p - d.loopInicio) % (d.loopFim - d.loopInicio)
            }
        }
        val q = d.faixa?.quadros ?: 0L
        return p.coerceIn(0.0, maxOf(0L, q).toDouble())
    }

    // =============================================================== Mixer

    /** MX-01 a MX-05: guarda o nível e manda ao motor. */
    private fun canal(c: Deck, controle: ControleCanal, nivel: Float) {
        val n = nivel.coerceIn(0f, 1f)
        val atual = mixer.canal(c)
        val novo = when (controle) {
            ControleCanal.TRIM -> atual.copy(trim = n)
            ControleCanal.HI -> atual.copy(hi = n)
            ControleCanal.MID -> atual.copy(mid = n)
            ControleCanal.LOW -> atual.copy(low = n)
            ControleCanal.FILTRO -> atual.copy(filtro = n)
            ControleCanal.FADER -> atual.copy(fader = n)
        }
        trocarCanal(c, novo, mandarMixer = true)
    }

    private fun trocarCanal(c: Deck, novo: EstadoCanal, mandarMixer: Boolean) {
        val lista = mixer.canais.toMutableList()
        lista[c.indice] = novo
        mixer = mixer.copy(canais = lista)
        if (mandarMixer) motor.mixerCanal(c, novo)
    }

    private fun mandarFone() {
        motor.fone(mixer.canal(Deck.UM).preEscuta, mixer.canal(Deck.DOIS).preEscuta, mixer.masterNoFone)
    }

    // =============================================================== Biblioteca

    private fun comBiblioteca(): List<VolumeEncontrado> = volumes.filter { it.temBiblioteca }

    private fun ler(v: Volume) {
        lendoVolume = v
        escolhendoVolume = false
        leitor.ler(v)
    }

    /** LB-01: com acesso e um só pendrive com biblioteca, lê sozinho. */
    private fun lerSozinho() {
        if (!acesso || volumeLido != null || lendoVolume != null) return
        val com = comBiblioteca()
        if (com.size == 1 && com[0].volume != volumeLiberado) ler(com[0].volume)
    }

    private fun botaoPendrive() {
        if (!acesso) {
            sistema.abrirTelaAcesso()
            return
        }
        when {
            volumes.size > 1 -> escolhendoVolume = true
            volumes.isEmpty() -> avisar("Nenhum pendrive")
            volumes[0].temBiblioteca -> {
                volumeLiberado = null
                ler(volumes[0].volume)
            }
            else -> avisar("${volumes[0].volume.nome}: sem biblioteca do Serato")
        }
    }

    private fun pendriveEscolhido(v: Volume) {
        escolhendoVolume = false
        val achado = volumes.firstOrNull { it.volume == v }
        when {
            achado == null -> avisar("Pendrive não está mais montado")
            !achado.temBiblioteca -> avisar("${v.nome}: sem biblioteca do Serato")
            else -> {
                volumeLiberado = null
                ler(v)
            }
        }
    }

    private fun bibliotecaTerminou(e: BibliotecaTerminou) {
        if (e.volume != lendoVolume) return // leitura que não vale mais
        lendoVolume = null
        val b = e.biblioteca
        if (b == null || e.erro != null) {
            avisar("Não leu ${e.volume.nome}: ${e.erro ?: "erro desconhecido"}")
            return
        }
        volumeLido = e.volume
        registrosPulados = b.contagens.registrosPulados
        podeTirar = false
        biblio.mostrar(b)
    }

    private fun volumesMudaram(lista: List<VolumeEncontrado>) {
        volumes = lista
        val presentes = lista.map { it.volume }.toSet()
        if (volumeLiberado != null && volumeLiberado !in presentes) {
            volumeLiberado = null
            podeTirar = false
        }
        if (lendoVolume != null && lendoVolume !in presentes) lendoVolume = null
        val lido = volumeLido
        if (lido != null && lido !in presentes) {
            // §5.4: decks seguem; a biblioteca some e carga nova é recusada.
            // LACUNA: carga em curso do pendrive retirado é cancelada.
            decks.forEach { cancelarCarga(it) }
            volumeLido = null
            registrosPulados = 0
            biblio.limpar()
        }
        if (escolhendoVolume && lista.size <= 1) escolhendoVolume = false
        lerSozinho()
    }

    /** LB-07. */
    private fun liberarPendrive() {
        decks.forEach { cancelarCarga(it) }
        lendoVolume = null
        escolhendoVolume = false
        // LACUNA: o volume liberado deixa de ser lido sozinho até sair e voltar, e a biblioteca some
        // da tela (carga nova abriria arquivo no pendrive).
        volumeLiberado = volumeLido ?: comBiblioteca().singleOrNull()?.volume
        volumeLido = null
        registrosPulados = 0
        biblio.limpar()
        podeTirar = true
        sistema.abrirTelaDesmontar()
    }

    // =============================================================== Sistema

    private fun sb3AudioMudou(disp: Int?) {
        dispositivo = disp
        if (disp == null) {
            sb3Audio = false
            fecharSaida()
        } else {
            sb3Audio = true
            if (naFrente) abrirSaida(disp)
        }
    }

    private fun abrirSaida(disp: Int) {
        if (saidaAberta) motor.fecharSaida()
        saidaAberta = motor.abrirSaida(disp)
        if (!saidaAberta) {
            avisar("Não abriu a saída de áudio da SB3")
            return
        }
        reenviar()
    }

    /** §6: o áudio para, os decks ficam pausados onde estavam, com as faixas na memória. */
    private fun fecharSaida() {
        for (d in decks) {
            if (d.avancando) {
                motor.tocar(d.deck, false)
                d.situacao = Situacao.PAUSADO
                d.posicaoAlvo = null
            }
            if (d.empurrao != 0.0) {
                d.empurrao = 0.0
                d.jogInstantes.clear()
                d.jogPassos.clear()
                mandarAndamento(d)
            }
        }
        if (saidaAberta) motor.fecharSaida()
        saidaAberta = false
    }

    /** Saída reaberta: o motor recebe de novo o mixer e o estado dos decks. */
    private fun reenviar() {
        for (c in Deck.entries) motor.mixerCanal(c, mixer.canal(c))
        motor.crossfader(mixer.crossfader)
        mandarFone()
        for (d in decks) {
            if (d.faixa == null) continue
            d.andamentoMandado = Double.NaN
            mandarAndamento(d)
            motor.keyLock(d.deck, d.keyLock)
            motor.loop(d.deck, d.loopLigado, d.loopInicio, d.loopFim)
        }
    }

    private fun primeiroPlano(frente: Boolean) {
        if (frente == naFrente) return
        naFrente = frente
        if (!frente) {
            fecharSaida()
        } else {
            dispositivo?.let { abrirSaida(it) }
        }
    }

    private fun tique() {
        for (d in decks) {
            if (d.avancando && motor.fimDeFaixa(d.deck)) {
                // DK-01: fim da faixa, pausa no último quadro.
                motor.tocar(d.deck, false)
                d.situacao = Situacao.PAUSADO
                d.posicaoAlvo = null
            }
            atualizarEmpurrao(d)
        }
        falhas = motor.falhas()
        lerNiveis()
    }

    /** MX-10, sem passar de [Afinar.NIVEL_LEITURAS_POR_SEGUNDO] leituras em qualquer segundo. */
    private fun lerNiveis() {
        val agora = relogioNs()
        val maisVelha = leiturasNivel[proximaLeitura]
        if (maisVelha != Long.MIN_VALUE && agora - maisVelha < 1_000_000_000L) return
        leiturasNivel[proximaLeitura] = agora
        proximaLeitura = (proximaLeitura + 1) % leiturasNivel.size
        for (c in Deck.entries) niveis[c.indice] = motor.nivel(c).coerceIn(0f, 1f)
    }

    // =============================================================== Retrato

    fun montar(versao: Long): Retrato {
        val agora = relogioNs()
        val estados = decks.map { estadoDeck(it) }
        val piscaAceso = (agora / Afinar.PLAY_PISCA_MEIO_PERIODO_NS) % 2L == 0L
        val luzesDecks = decks.mapIndexed { i, d ->
            LuzesDeck(
                // LACUNA: em prévia de cue o PLAY fica aceso (o deck está tocando); o KEY LOCK
                // acende pelo estado, mesmo com o deck vazio.
                play = d.avancando || (d.situacao == Situacao.PAUSADO && d.faixa != null && piscaAceso),
                cue = d.situacao == Situacao.PREVIA_CUE ||
                    (d.situacao == Situacao.PAUSADO && abs(posicao(d) - cueEfetivo(d)) < TOLERANCIA_CUE_QUADROS),
                sync = d.sync,
                keyLock = d.keyLock,
                autoLoop = d.loopLigado,
                load = d.situacao == Situacao.CARREGANDO,
                cueFone = mixer.canais[i].preEscuta,
                nivel = niveis[i],
            )
        }
        return Retrato(
            versao = versao,
            decks = estados,
            mixer = mixer,
            app = EstadoApp(
                sb3Audio = sb3Audio,
                sb3Midi = sb3Midi,
                acessoArquivos = acesso,
                volumes = volumes,
                escolhendoVolume = escolhendoVolume,
                lendoVolume = lendoVolume,
                volumeLido = volumeLido,
                registrosPulados = registrosPulados,
                crates = biblio.crates,
                crateAberto = biblio.crateAberto,
                ordenacao = biblio.ordenacao,
                linhas = biblio.linhas,
                selecionada = biblio.selecionada,
                podeTirar = podeTirar,
                falhasAudio = falhas,
                aviso = aviso,
            ),
            luzes = Luzes(decks = luzesDecks, masterCue = mixer.masterNoFone),
        )
    }

    private fun estadoDeck(d: DeckVivo): EstadoDeck {
        val f = d.faixa
        val carregando = d.situacao == Situacao.CARREGANDO
        val ef = efetivo(d)
        return EstadoDeck(
            situacao = d.situacao,
            progressoCarga = if (carregando) d.progresso else 0f,
            faixaCarregando = if (carregando) d.faixaCarregando else null,
            faixa = f,
            temGrid = f?.grid != null,
            pontoCue = cueEfetivo(d),
            loopLigado = d.loopLigado,
            loopInicio = d.loopInicio,
            loopFim = d.loopFim,
            tamanhoLoop = d.tamanho,
            pitch = (base(d) - 1.0) * 100.0,
            andamentoEfetivo = ef,
            keyLock = d.keyLock,
            sync = d.sync,
            // Contrato 1.1, §3.3: o visor não mexe com o jog; o empurrão só entra no andamentoEfetivo.
            bpmAtual = f?.grid?.let { it.bpm * base(d) },
        )
    }

    private fun nome(d: DeckVivo) = if (d.deck == Deck.UM) "1" else "2"

    private fun fracao(x: Double): Double = x - floor(x)
}
