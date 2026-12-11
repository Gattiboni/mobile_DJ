# Graph Report - mobile_DJ  (2026-12-11)

## Corpus Check
- cluster-only mode — file stats not available

## Summary
- 2911 nodes · 6714 edges · 233 communities (64 shown, 169 thin omitted)
- Extraction: 94% EXTRACTED · 6% INFERRED · 0% AMBIGUOUS · INFERRED: 373 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `7283d9f2`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- Community 0
- Community 1
- Community 2
- Community 3
- Community 4
- Community 5
- Community 6
- Community 7
- Community 8
- Community 9
- Community 10
- Community 11
- Community 12
- Community 13
- Community 14
- Community 15
- Community 16
- Community 17
- Community 18
- Community 19
- Community 20
- Community 21
- Community 22
- Community 23
- Community 24
- Community 25
- Community 26
- Community 27
- Community 28
- Community 29
- Community 30
- Community 31
- Community 32
- Community 33
- Community 34
- Community 36
- Community 37
- Community 38
- Community 40
- Community 41
- Community 42
- Community 43
- Community 44
- Community 45
- Community 46
- Community 47
- Community 49
- Community 50
- Community 51
- Community 52
- Community 53
- Community 54
- Community 55
- Community 56
- Community 57
- Community 58
- Community 59
- Community 60
- Community 61
- Community 62
- Community 63
- Community 65
- Community 66
- Community 67
- Community 68
- Community 69
- Community 70
- Community 71
- Community 72
- Community 73
- Community 74
- Community 75
- Community 76
- Community 77
- Community 78
- Community 79
- Community 80
- Community 81
- Community 82
- Community 83
- Community 84
- Community 85
- Community 86
- Community 87
- Community 88
- Community 89
- Community 90
- Community 91
- Community 92
- Community 93
- Community 94
- Community 95
- Community 96
- Community 97
- Community 98
- Community 99
- Community 100
- Community 101
- Community 103
- Community 104
- Community 105
- Community 106
- Community 108
- Community 109
- Community 110
- Community 112
- Community 113
- Community 114
- Community 115
- Community 116
- Community 117
- Community 118
- Community 119
- Community 120
- Community 122
- Community 123
- Community 124
- Community 125
- Community 127
- Community 128
- Community 129
- Community 130
- Community 131
- Community 132
- Community 135
- Community 136

## God Nodes (most connected - your core abstractions)
1. `Deck` - 114 edges
2. `Deck` - 83 edges
3. `Bancada` - 77 edges
4. `Nucleo` - 65 edges
5. `Evento` - 51 edges
6. `Origem` - 51 edges
7. `T3Activity` - 47 edges
8. `FaixaBiblioteca` - 43 edges
9. `T5Activity` - 37 edges
10. `MotorT5` - 35 edges

## Surprising Connections (you probably didn't know these)
- `Jog` --references--> `Deck`  [EXTRACTED]
  midi/src/main/java/dev/gattiboni/mobiledj/midi/Mapa.kt → controle/src/main/java/dev/gattiboni/mobiledj/controle/Estado.kt
- `Pitch` --references--> `Deck`  [EXTRACTED]
  midi/src/main/java/dev/gattiboni/mobiledj/midi/Mapa.kt → controle/src/main/java/dev/gattiboni/mobiledj/controle/Estado.kt
- `T3Activity` --calls--> `Runnable`  [INFERRED]
  spikes/bancada/app/src/main/java/dev/gattiboni/bancada/t3/T3Activity.kt → tela/src/main/java/dev/gattiboni/mobiledj/tela/DemoTelaActivity.kt
- `FaixaPronta` --references--> `FaixaBiblioteca`  [EXTRACTED]
  faixa/src/main/java/dev/gattiboni/mobiledj/faixa/Carregador.kt → biblioteca/src/main/java/dev/gattiboni/mobiledj/biblioteca/Tipos.kt
- `FaixaPronta` --references--> `AudioNativo`  [EXTRACTED]
  faixa/src/main/java/dev/gattiboni/mobiledj/faixa/Carregador.kt → motor/src/main/java/dev/gattiboni/mobiledj/motor/Motor.kt

## Import Cycles
- None detected.

## Communities (233 total, 169 thin omitted)

### Community 0 - "Community 0"
Cohesion: 0.05
Nodes (29): Atomo, BytesDeArquivo, BytesEmMemoria, Erro, FonteBytes, LeitorGridSerato, Ok, ResultadoGrid (+21 more)

### Community 1 - "Community 1"
Cohesion: 0.05
Nodes (20): Alinhamento, Biquad, MedidaFaixa, FonteSerato, BlocosSerato, LeitorBancoSerato, LeitorCrateSerato, Biblioteca (+12 more)

### Community 2 - "Community 2"
Cohesion: 0.09
Nodes (14): Volume, TamanhoLoop, DEZESSEIS, DOIS, MEIO, OITAVO, OITO, QUARTO (+6 more)

### Community 3 - "Community 3"
Cohesion: 0.07
Nodes (31): Aviso, alvo, env, metodo, Java_dev_gattiboni_mobiledj_faixa_Nativo_alocar(), Java_dev_gattiboni_mobiledj_faixa_Nativo_converter(), Java_dev_gattiboni_mobiledj_faixa_Nativo_copiarEstereo(), Java_dev_gattiboni_mobiledj_faixa_Nativo_liberar() (+23 more)

### Community 4 - "Community 4"
Cohesion: 0.05
Nodes (10): PortaMotorAndroid, Deck, DOIS, UM, EstadoCanal, EstadoMixer, SyncDesligarTocado, VisaoGeralTocada (+2 more)

### Community 5 - "Community 5"
Cohesion: 0.07
Nodes (36): bancada_pcm_carregar(), bancada_pcm_descarregar(), bancada_pcm_posicao(), bancada_pcm_posicionar(), bancada_pcm_tocar(), bancada_tom_configurar(), bancada_preencher_fn, bancada_saida_aberta() (+28 more)

### Community 6 - "Community 6"
Cohesion: 0.06
Nodes (6): ContasVisaoGeral, DesenhistaOnda, GradeOnda, OndaCanvasView, ContasVisaoGeralTest, GradeOndaTest

### Community 7 - "Community 7"
Cohesion: 0.04
Nodes (51): Deck, andamento_atual_, armado_, cab_voltas_, caminho_kl_, emenda_, emenda_ajuste_, ent_dir_ (+43 more)

### Community 8 - "Community 8"
Cohesion: 0.09
Nodes (6): Dk03SyncTest, Dk04PitchTest, Dk07CargaDesligaOSyncDosDoisTest, doisDecksTocando(), fase(), JogTest

### Community 9 - "Community 9"
Cohesion: 0.11
Nodes (9): Atomo, BytesDeArquivo, BytesEmMemoria, FonteBytes, LeitorGridSerato, Erro, ResultadoGrid, SemGrid (+1 more)

### Community 10 - "Community 10"
Cohesion: 0.07
Nodes (7): AnaliseOnda, Biquad, Onda, DesenhistaOnda, Grade, OndaCanvasView, GradeTest

### Community 11 - "Community 11"
Cohesion: 0.17
Nodes (33): AcessoArquivosMudou, AutoLoopApertado, BotaoPendriveTocado, BrowseGirou, CanalMudou, CargaProgrediu, CrateTocado, CrossfaderMudou (+25 more)

### Community 12 - "Community 12"
Cohesion: 0.09
Nodes (7): assertRecusa(), avisoId(), Dk01PlayTest, Dk02CueTest, Dk05KeyLockTest, Dk06AutoLoopTest, Dk07CargaTest

### Community 13 - "Community 13"
Cohesion: 0.12
Nodes (5): VolumeEncontrado, CabecalhoTocado, LinhaTocada, Bancada, BibliotecaTest

### Community 14 - "Community 14"
Cohesion: 0.07
Nodes (35): ControleCanal, FADER, FILTRO, HI, LOW, MID, TRIM, AlvoContinuo (+27 more)

### Community 16 - "Community 16"
Cohesion: 0.12
Nodes (5): LeitorPosicao, DemoDados, DemoSimulador, Runnable, DemoTelaActivity

### Community 17 - "Community 17"
Cohesion: 0.09
Nodes (15): Camelot, Ordenacao, Coluna, ALBUM, ARTIST, BPM, COMMENT, KEY (+7 more)

### Community 18 - "Community 18"
Cohesion: 0.13
Nodes (5): AnalisadorOnda, AnaliseOnda, Biquad, OndaAnalisada, AnaliseOndaTest

### Community 21 - "Community 21"
Cohesion: 0.09
Nodes (12): Preencher, Saida, contexto_, entregues_, falhas_base_, falhas_cache_, instante_entrega_ns_, latencia_cache_ns_ (+4 more)

### Community 23 - "Community 23"
Cohesion: 0.10
Nodes (9): PortaBibliotecaAndroid, criarFonteBiblioteca(), Juncao, FonteSerato, FonteBiblioteca, PortaBiblioteca, LeitorFalso, Carga (+1 more)

### Community 24 - "Community 24"
Cohesion: 0.13
Nodes (4): CargaTerminou, BordasTest, LuzesTest, RetratoTest

### Community 30 - "Community 30"
Cohesion: 0.16
Nodes (3): EstatisticaQuadros, ResultadoQuadros, RelogioEQuadrosTest

### Community 31 - "Community 31"
Cohesion: 0.13
Nodes (8): close_stream(), Java_dev_gattiboni_sb3lat_MainActivity_nStart(), Java_dev_gattiboni_sb3lat_MainActivity_nStats(), Java_dev_gattiboni_sb3lat_MainActivity_nStop(), Java_dev_gattiboni_sb3lat_MainActivity_nTrigger(), on_audio(), perf_name(), sharing_name()

### Community 37 - "Community 37"
Cohesion: 0.17
Nodes (9): AudioDaFaixaNativa, paraControle(), PortaSistemaAndroid, AudioDaFaixa, FaixaCarregada, GridDeck, OndaDetalhada, AudioFalso (+1 more)

### Community 38 - "Community 38"
Cohesion: 0.11
Nodes (8): criar_bungee(), EsticadorBungee, canais_, max_entrada_, stream_, stretcher_, taxa_, versao_bungee()

### Community 40 - "Community 40"
Cohesion: 0.15
Nodes (8): BibliotecaLida, ContagensLeitura, FaixaBiblioteca, PortaCarga, PortaSistema, CargaFalsa, PedidoCarga, SistemaFalso

### Community 41 - "Community 41"
Cohesion: 0.14
Nodes (5): EntradaControle, Aviso, EstadoApp, FaixaEstadoView, Textos

### Community 42 - "Community 42"
Cohesion: 0.16
Nodes (3): Item, SeletorFaixaActivity, ArrayAdapter

### Community 44 - "Community 44"
Cohesion: 0.14
Nodes (3): ConexaoMidi, FonteMidi, Receptor

### Community 49 - "Community 49"
Cohesion: 0.14
Nodes (5): EstadoDeck, Retrato, PosicaoMedida, Simulado, TelaPrincipal

### Community 51 - "Community 51"
Cohesion: 0.10
Nodes (18): Deck, andamento, ativo, canais, entrada, esticadores, fase, latencia (+10 more)

### Community 52 - "Community 52"
Cohesion: 0.22
Nodes (4): Estatistica, Janela, Retrato, EstatisticaTest

### Community 53 - "Community 53"
Cohesion: 0.18
Nodes (4): escolherSb3(), SaidaCandidata, VigiaSb3Audio, EscolhaSb3Test

### Community 54 - "Community 54"
Cohesion: 0.17
Nodes (10): Alvo, AlvoBotao, AlvoFino, AlvoGrosso, AlvoIgnorado, AlvoRel, Chave, InterpretadorSb3 (+2 more)

### Community 55 - "Community 55"
Cohesion: 0.29
Nodes (5): Captura, Classificador, Evento, ResumoFonte, Fonte

### Community 56 - "Community 56"
Cohesion: 0.17
Nodes (9): Chegada, EstadoT4, FonteLuz, CAPTURA, HIPOTESE, ResultadoLuz, ResultadoVolume, Volta (+1 more)

### Community 57 - "Community 57"
Cohesion: 0.22
Nodes (7): BlocosSerato, Duracao, LeitorBancoSerato, LeitorCrateSerato, ResultadoBanco, ResultadoCrate, Crate

### Community 58 - "Community 58"
Cohesion: 0.16
Nodes (6): agora_ns(), maximo_atomico(), Motor, controle_, decks_, iniciado_

### Community 59 - "Community 59"
Cohesion: 0.19
Nodes (3): ArquivoRelatorio, Relatorio, RelatorioTest

### Community 60 - "Community 60"
Cohesion: 0.22
Nodes (4): MensagemMidi, Protocolo, SaidaPermitida, SaidaLuzes

### Community 61 - "Community 61"
Cohesion: 0.17
Nodes (7): Motor, controle_, deck_dir_, deck_esq_, decks_, iniciado_, saida_

### Community 63 - "Community 63"
Cohesion: 0.12
Nodes (12): hex(), MensagemMidi, SaidaPermitida, TipoFonte, CONTROLE, NOTA, OUTRA, TipoMensagem (+4 more)

### Community 66 - "Community 66"
Cohesion: 0.21
Nodes (7): Controles, ItemControle, Passo, CAPTURA, LUZ_NIVEL, VOLUME, Mapa

### Community 67 - "Community 67"
Cohesion: 0.16
Nodes (3): LayoutTela, RelogioView, Visual

### Community 71 - "Community 71"
Cohesion: 0.13
Nodes (15): Canal, alta, baixa, eq, fader, filtro, filtro_hz, hi (+7 more)

### Community 72 - "Community 72"
Cohesion: 0.16
Nodes (7): Svf, a1, a2, a3, ic1, ic2, k

### Community 77 - "Community 77"
Cohesion: 0.18
Nodes (6): MemoriaT4, T4Activity, TarefaLuz, TipoLuz, BOTAO, NIVEL

### Community 80 - "Community 80"
Cohesion: 0.27
Nodes (4): CargaCancelada, Decodificado, Decodificador, FalhaCarga

### Community 82 - "Community 82"
Cohesion: 0.18
Nodes (3): EsticadorSignalsmith, canais_, stretch_

### Community 83 - "Community 83"
Cohesion: 0.15
Nodes (4): criar_signalsmith(), EsticadorSignalsmith, canais_, stretch_

### Community 88 - "Community 88"
Cohesion: 0.17
Nodes (10): Ajustes, emenda_loop_s, eq_corte_agudo_hz, eq_corte_grave_hz, filtro_q, limitador_limiar, limitador_soltura_s, nivel_queda_db_s (+2 more)

### Community 89 - "Community 89"
Cohesion: 0.18
Nodes (8): agora_ns(), Sequencia, seq_, Posicao, andamento, instante_ns, quadro, tocando

### Community 90 - "Community 90"
Cohesion: 0.15
Nodes (12): Mixer, canais_, filtro_q_, lim_fone_, lim_master_, master_fone_, master_no_fone_, pedidos_ (+4 more)

### Community 95 - "Community 95"
Cohesion: 0.27
Nodes (3): Luzes, AntiContaminacaoTest, RelogioFalso

### Community 97 - "Community 97"
Cohesion: 0.20
Nodes (9): DivisorLR4, hp2, lp2, primeiro, Isolador, compensa, corte_agudo, corte_grave (+1 more)

### Community 98 - "Community 98"
Cohesion: 0.18
Nodes (7): Medicao, chamadas, hist, max_ns, soma_ns, soma_quadros, ultimo_quadros

### Community 108 - "Community 108"
Cohesion: 0.22
Nodes (8): Pedido, fader, filtro_hz, filtro_tipo, hi, low, mid, trim

### Community 109 - "Community 109"
Cohesion: 0.28
Nodes (4): limitar(), Rampa, alvo, atual

### Community 113 - "Community 113"
Cohesion: 0.25
Nodes (8): TipoControle, BOTAO, BOTAO_SO_LIGA, CONTINUO_14, CONTINUO_7, INDEFINIDO, NADA, RELATIVO

### Community 114 - "Community 114"
Cohesion: 0.29
Nodes (7): Aba, CAPTURA, JOG, LUZES, MAPA, MONITOR, VOLUMES

### Community 115 - "Community 115"
Cohesion: 0.29
Nodes (7): FaseLuz, ACENDEU, ACOMPANHOU, APAGOU, CAPTURAR, FIM, VARRER

### Community 116 - "Community 116"
Cohesion: 0.33
Nodes (6): Situacao, CARREGANDO, PAUSADO, PREVIA_CUE, TOCANDO, VAZIO

### Community 128 - "Community 128"
Cohesion: 0.40
Nodes (4): Limitador, env, limiar, soltura

### Community 130 - "Community 130"
Cohesion: 0.40
Nodes (5): Modo, MODO_BUNGEE, MODO_DESLIGADO, MODO_SIGNALSMITH, MODOS

## Knowledge Gaps
- **258 isolated node(s):** `Browse`, `Crossfader`, `SemGrid`, `M4A`, `MP3` (+253 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 638 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **169 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Origem` connect `Community 11` to `Community 2`, `Community 4`, `Community 37`, `Community 41`, `Community 13`, `Community 53`, `Community 85`, `Community 23`, `Community 24`, `Community 28`?**
  _High betweenness centrality (0.087) - this node is a cross-community bridge._
- **Are the 39 inferred relationships involving `Bancada` (e.g. with `Controle` and `.lb01_comMaisDeUmOBotaoMostraALista()`) actually correct?**
  _`Bancada` has 39 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Browse`, `Crossfader`, `SemGrid` to the rest of the system?**
  _258 weakly-connected nodes found - possible missing edges._
- **Should `Community 0` be split into smaller, more focused modules?**
  _Cohesion score 0.051018465638682654 - nodes in this community are weakly interconnected._
- **Why does `Deck` connect `Community 4` to `Community 2`, `Community 6`, `Community 8`, `Community 11`, `Community 13`, `Community 14`, `Community 16`, `Community 24`, `Community 37`, `Community 40`, `Community 41`, `Community 49`, `Community 50`, `Community 54`, `Community 67`, `Community 85`, `Community 92`, `Community 95`, `Community 106`?**
  _High betweenness centrality (0.072) - this node is a cross-community bridge._
- **Are the 4 inferred relationships involving `Nucleo` (e.g. with `Controle` and `BibliotecaViva`) actually correct?**
  _`Nucleo` has 4 INFERRED edges - model-reasoned connections that need verification._
- **Should `Community 1` be split into smaller, more focused modules?**
  _Cohesion score 0.05389876880984952 - nodes in this community are weakly interconnected._