# Graph Report - mobile_DJ  (2026-12-11)

## Corpus Check
- cluster-only mode — file stats not available

## Summary
- 1089 nodes · 2387 edges · 58 communities (25 shown, 33 thin omitted)
- Extraction: 96% EXTRACTED · 4% INFERRED · 0% AMBIGUOUS · INFERRED: 87 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `e2ef4911`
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
- Community 27
- Community 29
- Community 30
- Community 31
- Community 32
- Community 33
- Community 34
- Community 35
- Community 38
- Community 39
- Community 40
- Community 41
- Community 42
- Community 43
- Community 45
- Community 46
- Community 48
- Community 49

## God Nodes (most connected - your core abstractions)
1. `T3Activity` - 46 edges
2. `T5Activity` - 37 edges
3. `MotorT5` - 35 edges
4. `SaidaUsb` - 34 edges
5. `MainActivity` - 31 edges
6. `Deck` - 29 edges
7. `T2Activity` - 25 edges
8. `Motor` - 23 edges
9. `Fonte` - 21 edges
10. `LeitorGridSerato` - 21 edges

## Surprising Connections (you probably didn't know these)
- `EstadoT4` --calls--> `Chegada`  [INFERRED]
  spikes/bancada/app/src/main/java/dev/gattiboni/bancada/t4/Mapa.kt → spikes/bancada/app/src/main/java/dev/gattiboni/bancada/t4/Classificador.kt
- `ResultadoVolume` --references--> `Fonte`  [EXTRACTED]
  spikes/bancada/app/src/main/java/dev/gattiboni/bancada/t4/Mapa.kt → spikes/bancada/app/src/main/java/dev/gattiboni/bancada/t4/Midi.kt
- `Volta` --references--> `Fonte`  [EXTRACTED]
  spikes/bancada/app/src/main/java/dev/gattiboni/bancada/t4/Mapa.kt → spikes/bancada/app/src/main/java/dev/gattiboni/bancada/t4/Midi.kt
- `Receptor` --calls--> `InterpretadorMidi`  [INFERRED]
  spikes/bancada/app/src/main/java/dev/gattiboni/bancada/t4/ConexaoMidi.kt → spikes/bancada/app/src/main/java/dev/gattiboni/bancada/t4/Midi.kt
- `T3Activity` --calls--> `RelogioPosicao`  [INFERRED]
  spikes/bancada/app/src/main/java/dev/gattiboni/bancada/t3/T3Activity.kt → spikes/bancada/app/src/main/java/dev/gattiboni/bancada/t3/RelogioPosicao.kt

## Import Cycles
- None detected.

## Communities (58 total, 33 thin omitted)

### Community 0 - "Community 0"
Cohesion: 0.06
Nodes (29): Captura, Chegada, Classificador, Evento, ResumoFonte, TipoControle, BOTAO, BOTAO_SO_LIGA (+21 more)

### Community 1 - "Community 1"
Cohesion: 0.07
Nodes (36): bancada_pcm_carregar(), bancada_pcm_descarregar(), bancada_pcm_posicao(), bancada_pcm_posicionar(), bancada_pcm_tocar(), bancada_tom_configurar(), bancada_preencher_fn, bancada_saida_aberta() (+28 more)

### Community 3 - "Community 3"
Cohesion: 0.07
Nodes (4): AnaliseOnda, Biquad, SinalSintetico, AnaliseOndaTest

### Community 4 - "Community 4"
Cohesion: 0.12
Nodes (9): Atomo, BytesDeArquivo, BytesEmMemoria, FonteBytes, LeitorGridSerato, Erro, ResultadoGrid, SemGrid (+1 more)

### Community 5 - "Community 5"
Cohesion: 0.08
Nodes (5): Onda, DesenhistaOnda, Grade, OndaCanvasView, GradeTest

### Community 6 - "Community 6"
Cohesion: 0.11
Nodes (15): Controles, ItemControle, Passo, CAPTURA, LUZ_NIVEL, VOLUME, EstadoT4, FonteLuz (+7 more)

### Community 7 - "Community 7"
Cohesion: 0.11
Nodes (4): EstatisticaQuadros, ResultadoQuadros, RelogioPosicao, RelogioEQuadrosTest

### Community 9 - "Community 9"
Cohesion: 0.15
Nodes (7): Alinhamento, Biquad, MedidaFaixa, Grid, Marcador, Ok, AlinhamentoTest

### Community 11 - "Community 11"
Cohesion: 0.22
Nodes (17): Java_dev_gattiboni_bancada_t5_MotorT5_nAbrir(), Java_dev_gattiboni_bancada_t5_MotorT5_nAndamento(), Java_dev_gattiboni_bancada_t5_MotorT5_nCaixas(), Java_dev_gattiboni_bancada_t5_MotorT5_nCarregar(), Java_dev_gattiboni_bancada_t5_MotorT5_nContadores(), Java_dev_gattiboni_bancada_t5_MotorT5_nDeck(), Java_dev_gattiboni_bancada_t5_MotorT5_nDescarregarTudo(), Java_dev_gattiboni_bancada_t5_MotorT5_nFechar() (+9 more)

### Community 13 - "Community 13"
Cohesion: 0.12
Nodes (8): close_stream(), Java_dev_gattiboni_sb3lat_MainActivity_nStart(), Java_dev_gattiboni_sb3lat_MainActivity_nStats(), Java_dev_gattiboni_sb3lat_MainActivity_nStop(), Java_dev_gattiboni_sb3lat_MainActivity_nTrigger(), on_audio(), perf_name(), sharing_name()

### Community 14 - "Community 14"
Cohesion: 0.14
Nodes (6): agora_ns(), maximo_atomico(), Motor, controle_, decks_, iniciado_

### Community 15 - "Community 15"
Cohesion: 0.10
Nodes (9): criar_bungee(), EsticadorBungee, canais_, max_entrada_, stream_, stretcher_, taxa_, versao_bungee() (+1 more)

### Community 16 - "Community 16"
Cohesion: 0.15
Nodes (3): Item, SeletorFaixaActivity, ArrayAdapter

### Community 18 - "Community 18"
Cohesion: 0.14
Nodes (3): ConexaoMidi, FonteMidi, Receptor

### Community 20 - "Community 20"
Cohesion: 0.22
Nodes (4): Estatistica, Janela, Retrato, EstatisticaTest

### Community 22 - "Community 22"
Cohesion: 0.13
Nodes (7): Medicao, chamadas, hist, max_ns, soma_ns, soma_quadros, ultimo_quadros

### Community 23 - "Community 23"
Cohesion: 0.16
Nodes (3): Decodificado, Decodificador, DecodificadorContasTest

### Community 24 - "Community 24"
Cohesion: 0.11
Nodes (18): Deck, andamento, ativo, canais, entrada, esticadores, fase, latencia (+10 more)

### Community 27 - "Community 27"
Cohesion: 0.15
Nodes (6): MemoriaT4, T4Activity, TarefaLuz, TipoLuz, BOTAO, NIVEL

### Community 29 - "Community 29"
Cohesion: 0.25
Nodes (7): FonteSerato, Biblioteca, Crate, Faixa, FonteBiblioteca, ResultadoBanco, ResultadoCrate

### Community 32 - "Community 32"
Cohesion: 0.27
Nodes (3): BlocosSerato, LeitorBancoSerato, LeitorCrateSerato

### Community 35 - "Community 35"
Cohesion: 0.20
Nodes (3): EsticadorSignalsmith, canais_, stretch_

### Community 39 - "Community 39"
Cohesion: 0.29
Nodes (7): Aba, CAPTURA, JOG, LUZES, MAPA, MONITOR, VOLUMES

### Community 40 - "Community 40"
Cohesion: 0.29
Nodes (7): FaseLuz, ACENDEU, ACOMPANHOU, APAGOU, CAPTURAR, FIM, VARRER

### Community 48 - "Community 48"
Cohesion: 0.40
Nodes (5): Modo, MODO_BUNGEE, MODO_DESLIGADO, MODO_SIGNALSMITH, MODOS

## Knowledge Gaps
- **70 isolated node(s):** `SemGrid`, `BOTAO`, `BOTAO_SO_LIGA`, `CONTINUO_14`, `CONTINUO_7` (+65 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 220 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **33 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Relatorio` connect `Community 43` to `Community 36`, `Community 17`, `Community 19`, `Community 21`, `Community 26`, `Community 27`, `Community 28`, `Community 30`, `Community 31`?**
  _High betweenness centrality (0.214) - this node is a cross-community bridge._
- **What connects `SemGrid`, `BOTAO`, `BOTAO_SO_LIGA` to the rest of the system?**
  _70 weakly-connected nodes found - possible missing edges._
- **Should `Community 0` be split into smaller, more focused modules?**
  _Cohesion score 0.060759493670886074 - nodes in this community are weakly interconnected._
- **Why does `T3Activity` connect `Community 17` to `Community 5`, `Community 37`, `Community 7`, `Community 41`, `Community 10`, `Community 43`, `Community 44`, `Community 12`, `Community 45`, `Community 19`, `Community 26`?**
  _High betweenness centrality (0.164) - this node is a cross-community bridge._
- **Should `Community 1` be split into smaller, more focused modules?**
  _Cohesion score 0.07139079851930195 - nodes in this community are weakly interconnected._
- **Why does `T2Activity` connect `Community 30` to `Community 9`, `Community 10`, `Community 43`, `Community 29`, `Community 31`?**
  _High betweenness centrality (0.148) - this node is a cross-community bridge._
- **Should `Community 2` be split into smaller, more focused modules?**
  _Cohesion score 0.07769423558897243 - nodes in this community are weakly interconnected._