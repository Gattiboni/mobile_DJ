# Relatório do Codinho · app mobile_DJ, primeira versão (D36)

11/12/2026. Instrução-mãe `instrucao_codinho_app_mae.md` e as cinco filhas (motor, biblioteca, MIDI, tela, controle). Branch `app-v1`, PR para a `main` sem merge. Nada foi instalado no tablet e nada rodou no dispositivo.

## Resultado

| Item | Situação |
|---|---|
| `./gradlew clean assembleDebug test` no `app-v1` depois da junção | Passa. APK de debug em `app/build/outputs/apk/debug/app-debug.apk` (cerca de 5 MB) |
| Testes de JVM | 316, 0 falhas: `:controle` 122, `:midi` 53, `:biblioteca` 31, `:motor` 48, `:tela` 39, `:faixa` 20, `:app` 3 (contados uma vez por módulo, na variante debug) |
| Versões | As da bancada (`spikes/bancada/VERSOES.md`): Gradle 9.8.2, AGP 9.5.3, Kotlin 2.5.0, NDK 30.0.16248370, CMake 4.1.2, JUnit 4.13.2, JDK 17 |
| Dependências de terceiros | Signalsmith Stretch 1.4.0, Signalsmith Linear 0.6.4, r8brain-free-src 7.7, todas MIT, por `FetchContent` presas a commit. Detalhes em `THIRD_PARTY.md` |
| Tablet | Não testado |

### Como foi feito

- **Fase A, coordenador.** Projeto Gradle na raiz com os sete módulos da §2. Os tipos da §3 e as portas da §4 ficaram congelados em `biblioteca/.../Tipos.kt`, `controle/.../{Estado,Eventos,Luzes,Portas,Controle}.kt`. Também ficaram congeladas as fachadas públicas `Motor`/`AudioNativo`, `CarregadorFaixa`, `MidiSb3` e `TelaPrincipal`. Commit `eab9a44`.
- **Fase B, cinco subagentes em paralelo.** Cada um trabalhou num `git worktree` em `C:\mobile_DJ_wt\<trilha>`, no branch `trilha/<trilha>`. Nenhum mexeu em tipo congelado nem escreveu fora do próprio módulo: conferi pelo diff de cada branch.
- **Fase C, coordenador.**
  - Merge `--no-ff` dos cinco branches, sem conflito.
  - O módulo `:app`.
  - Uma correção de anti-contaminação na demonstração da tela.
  - Build limpo e todos os testes.

## 1. De-para por função

"Só no tablet" quer dizer que não há teste de JVM que prove a função, porque ela depende de som, de toque, da SB3 ou do pendrive. O controle é o que decide em cada função, e as regras dele estão em `controle/src/main/java/dev/gattiboni/mobiledj/controle/Nucleo.kt`. Os testes ficam em `controle/src/test/java/dev/gattiboni/mobiledj/controle/`.

| Código | Módulo | Onde | Como foi testado |
|---|---|---|---|
| DK-01 Tocar e pausar | `:controle`, `:motor`, `:midi` | `Nucleo.play`; `motor/src/main/cpp/deck.cpp` (rampas, fim de faixa) | JVM: `DeckTest`, 7 testes, incluindo prévia, recusas, fim de faixa e sem SB3. O som só no tablet |
| DK-02 Cue | `:controle` | `Nucleo.cueApertado`, `cueSolto`, `cueEfetivo` | JVM: `DeckTest`, 8 testes, um por situação da tabela do escopo |
| DK-03 Sync | `:controle`, `:tela` | `Nucleo.syncApertado`; indicador em `tela/.../CabecalhoDeckView.kt` | JVM: `SyncPitchJogTest`, 18 testes, um por linha da tabela do sync. Contra o Serato, só no tablet |
| DK-04 Pitch | `:controle`, `:midi` | `Nucleo.pitch`; TEMPO em `midi/.../MapaSb3.kt` | JVM: `SyncPitchJogTest` (6) e `MapaSb3Test` |
| DK-05 Key lock | `:controle`, `:motor` | `Nucleo.keyLock`; `motor/src/main/cpp/esticador_signalsmith.cpp`, `deck.cpp` | JVM: `DeckTest` (2). O som só no tablet |
| DK-06 Auto loop | `:controle`, `:motor` | `Nucleo.autoLoop`, `mudarTamanho`; loop com emenda em `deck.cpp` | JVM: `DeckTest` (10) e `ValidacaoTest` do motor. A emenda sem estalo só no tablet |
| DK-07 Carregar | `:controle`, `:faixa`, `:app` | `Nucleo.load`; `faixa/.../Carregador.kt`; `app/.../Adaptadores.kt` (`PortaCargaAndroid`) | JVM: `DeckTest` (10, com erros de carga). A decodificação e a conversão só no tablet |
| JG-01 Ajuste fino | `:controle` | `Nucleo.jog`; valores em `Afinar.kt` | JVM: `SyncPitchJogTest`. O toque só no tablet |
| JG-02 Busca | `:controle` | `Nucleo.jog` | JVM: `SyncPitchJogTest` |
| MX-01 Trim | `:controle`, `:motor` | `motor/src/main/cpp/mixer.cpp`; `motor/.../Conversoes.kt` | JVM: `MixerTest` e `ConversoesTest`. O som só no tablet |
| MX-02 EQ | `:motor` | `mixer.cpp` (isolador Linkwitz-Riley); `Conversoes.eqGanho` | JVM: `ConversoesTest`, `MixerTest`. O som só no tablet |
| MX-03 Filtro | `:motor` | `mixer.cpp` (filtro de estado variável); `Conversoes.filtro*` | JVM: `ConversoesTest`, `MixerTest`. O som só no tablet |
| MX-04 Fader de canal | `:motor` | `mixer.cpp`; `Conversoes.faderGanho` | JVM: `ConversoesTest`, `MixerTest` |
| MX-05 Crossfader | `:motor` | `mixer.cpp`; `Conversoes.crossfaderGanho*` | JVM: `ConversoesTest` (sem degrau, sem queda no meio) |
| MX-06 Master level | `:midi` | `MapaSb3.kt`, como linha ignorada | JVM: `MapaSb3Test` (descartado em silêncio) |
| MX-07 Headphones level | `:midi` | `MapaSb3.kt`, como linha ignorada | JVM: `MapaSb3Test` |
| MX-08 Master no fone | `:controle`, `:motor` | `Nucleo` (`MasterCueApertado`); fone em `mixer.cpp` | JVM: `MixerTest`. Os canais 2 e 3 só no tablet |
| MX-09 Pré-escuta | `:controle`, `:motor` | `Nucleo` (`CueFoneApertado`); `mixer.cpp` | JVM: `MixerTest`. O som só no tablet |
| MX-10 Nível do canal | `:motor`, `:controle`, `:midi` | medidor em `mixer.cpp`; leitura no `Tique`; escada em `midi/.../SaidaLuzes.kt` | JVM: `MixerTest` (teto de 30/s) e `SaidaLuzesTest`. Os LEDs só no tablet |
| LB-01 Escolher pendrive | `:controle`, `:app`, `:tela` | `controle/.../BibliotecaViva.kt`, `Nucleo`; `app/.../Dispositivos.kt` (`VigiaVolumes`); `tela/.../CratesView.kt` | JVM: `BibliotecaTest`. Os volumes do Android só no tablet |
| LB-02 Lista de crates | `:biblioteca`, `:controle`, `:tela` | `biblioteca/.../serato/LeitorSerato.kt`, `FonteSerato.kt`; `BibliotecaViva.kt`; `CratesView.kt` | JVM: testes da `:biblioteca` contra os arquivos reais e `BibliotecaTest` |
| LB-03 Tabela | `:biblioteca`, `:tela` | `Operacoes.kt` (Camelot); `tela/.../TabelaView.kt`, `ContasTabela.kt` | JVM: `ContasTabelaTest` e o Camelot da `:biblioteca`. O desenho só no tablet |
| LB-04 Ordenar | `:biblioteca`, `:controle` | `Operacoes.kt` (`Ordenacao`); três toques em `BibliotecaViva.kt` | JVM: ordenação Camelot e estável na `:biblioteca`; `BibliotecaTest` |
| LB-05 Navegar | `:controle`, `:midi`, `:tela` | `BibliotecaViva.kt`; BROWSE em `MapaSb3.kt`; seleção visível em `ContasTabela.kt` | JVM: `BibliotecaTest`, `InterpretadorSb3Test`, `ContasTabelaTest` |
| LB-06 Sem análise | `:biblioteca`, `:faixa`, `:controle`, `:tela` | grid vazio em `LeitorGridSerato.kt`; `GridCorrigido` nulo; sync recusa; "SEM GRID" em `CabecalhoDeckView.kt` | JVM: `SyncPitchJogTest`, `DeckTest`, grid da `:biblioteca`. Na tabela não há marca (lacuna 9) |
| LB-07 Liberar pendrive | `:controle`, `:app`, `:tela` | `Nucleo`; `PortaSistemaAndroid.abrirTelaDesmontar`; `BarraBibliotecaView.kt` | JVM: `BibliotecaTest`. A tela do Android só no tablet |
| TL-01 Tela única | `:tela` | `TelaPrincipal.kt`, `LayoutTela.kt` | Só no tablet. A demonstração abre pelo ícone "mobile_DJ demo" no build de debug |
| TL-02 Onda detalhada | `:faixa`, `:tela` | `faixa/.../AnaliseOnda.kt`; `tela/.../OndaCanvasView.kt`, `GradeOnda.kt`, `PosicaoNaTela.kt` | JVM: `GradeOndaTest`, `PosicaoNaTelaTest`, testes da onda no `:faixa`. A fluidez e a agulha contra o som só no tablet |
| TL-03 Visão geral | `:faixa`, `:tela`, `:controle` | visão geral em `AnaliseOnda.kt`; `CabecalhoDeckView.kt`, `ContasVisaoGeral.kt`; `VisaoGeralTocada` no `Nucleo` | JVM: `ContasVisaoGeralTest`, `DeckTest` |
| TL-04 Dados da faixa | `:tela` | `CabecalhoDeckView.kt` | Só no tablet (o texto vem do retrato) |
| TL-05 Relógio | `:tela` | `RelogioView.kt`, `Formatos.kt` | JVM: `FormatosTest` (tempos e anel) |
| TL-06 Visor do loop | `:tela` | `CabecalhoDeckView.kt` (rótulo de `TamanhoLoop`) | Só no tablet |
| TL-07 Faixa de estado | `:tela`, `:app` | `FaixaEstadoView.kt`; SB3 em `Dispositivos.kt` (`escolherSb3`) | JVM: `EscolhaSb3Test`. O resto só no tablet |

## 2. Lacunas do contrato e o que foi escolhido

**Do coordenador, nos tipos congelados:**

1. **Tique.** A §3.4 não tem evento periódico, mas a MX-10, o fim de faixa, o empurrão do jog e o PLAY piscando dependem do tempo. Criei `Tique`, mandado pelo `:app` cerca de 30 vezes por segundo (`Juncao.PERIODO_TIQUE_MS`). As falhas de áudio também são lidas do motor nesse tique, e não chegam como um evento "falha de áudio" à parte.
2. **Eventos que faltavam:**
   - `CargaProgrediu`, para o progresso da carga;
   - `SyncDesligarTocado`, o toque no indicador da DK-03;
   - `PrimeiroPlanoMudou`, para a regra da §4.6;
   - `BibliotecaTerminou`, a resposta da leitura feita na linha de carga.
3. **Um evento só para LOAD e "Carregar A/B".** `LoadApertado` vale para os dois; a origem diz quem mandou.
4. **Carga com número de pedido.** A carga leva um `pedido`, para o controle descartar resposta velha e liberar o áudio dela.
5. **Duração da faixa em segundos** (`duracaoS`), e não como texto, para a coluna Length ordenar como número.
6. **Posse do áudio nativo.** É do motor depois de `instalar`. Se nunca foi instalado, o controle libera.
7. **Duas portas a mais.** `PortaBiblioteca` (leitura na linha de carga) e `PortaSistema` (abrir as telas do Android do acesso e do desmontar).
8. **Estado do app com o que a tela precisa:**
   - `linhas`, a tabela já filtrada e ordenada;
   - `escolhendoVolume`, `lendoVolume`, `podeTirar`;
   - `aviso`, com número crescente, para a "recusa".

**Das trilhas, todas marcadas `// LACUNA:` no código ou descritas no item 4:**

9. **LB-06 na tabela.** `FaixaBiblioteca` não diz se a faixa tem grid, e isso só se sabe lendo o arquivo. A tabela mostra o BPM do banco, sem a marca "sem grid"; a marca aparece no deck. Pedido em aberto: um campo `temGrid` na faixa da biblioteca, que custaria ler o grid de todas as faixas na leitura.
10. **Sync.** O deck em sync acompanha quando o pitch do outro deck é mexido. Depois de desligar o sync, o fader segue relativo até a próxima carga. O alinhamento só acontece com os dois decks andando. São os dois pontos que a §5.1 manda conferir contra o Serato do Alan.
11. **Loop:**
    - Pausado fora do começo com o loop ligado, o CUE leva ao começo do loop.
    - 1/2X com a agulha depois do novo fim: o controle manda a agulha de volta para dentro do loop, porque o motor seguiria reto.
    - Um loop que passaria do fim da faixa termina no fim dela.
12. **Valores na saída.** A posição publicada pelo motor é a do fim do pedaço, com o instante da entrega. O que soa no instante T é `quadro + (T − instante − latência) × andamento × 44.100 / 1e9`. A tela usa a mesma conta; conferi as duas trilhas.
13. **Crossfader** cheio dos dois lados no meio, caindo em cosseno. **Nível** da escada em pico, de −48 dB a 0 dB.
14. **Sinais.** Jog acima de `0x40` anda para a frente. BROWSE com 1 desce. O sentido de cada fader parte de "como chega".
15. **Correção do grid do mp3.** `primeira batida = (posição do Serato − 0,030 s) × 44.100`. O caso do D30 dá 0,1831 s contra os 0,18 s medidos. A 48 kHz o certo talvez seja cerca de 24 ms; fica para conferir.
16. **Faixa sem duração no banco** (228 no pendrive de teste). A carga preenche a duração medida no áudio.
17. **Pendrive:**
    - Sem nenhum volume, ou com um só e sem biblioteca, o botão dá aviso.
    - Depois do LB-07, o volume não é relido até sair e voltar.
    - Pendrive retirado com carga em curso cancela a carga.
18. **SB3 MIDI que volta.** O mixer fica na última posição conhecida e não volta aos valores seguros.
19. **Pedido do controle, não feito.** Um campo `saidaAberta` no estado do app, para separar "SB3 presente" de "saída aberta". Hoje uma falha ao abrir a saída aparece como aviso.

## 3. Desvios da instrução e por quê

1. **[A afinar] do motor em `motor/.../Afinar.kt`, e não num cabeçalho C++.** A instrução pede as conversões testadas na JVM, e um cabeçalho C++ não roda na JVM. O `Afinar.kt` manda ao nativo, na abertura, o que é dele. Reversão: mover para um cabeçalho e perder esses testes.
2. **Limitador também no fone, não só no master.** As duas pré-escutas mais o master podem estourar. Reversão: tirar `lim_fone_` em `mixer.cpp`.
3. **O mixer e o loop não foram testados no computador com sinais sintéticos** (§7 do contrato). A máquina não tem compilador C++ para Windows; o NDK só gera Android. Fica para o tablet.
4. **Grafo não regenerado.** A D33 manda rodar `graphify extract` e `cluster-only` no fechamento, mas esta instrução põe `graphify-out/` como só leitura. Fica para o Alan rodar na revisão do PR.
5. **Demonstração da tela.** A trilha usou títulos, artistas, comentários e nomes de crate do mock, que vieram do Serato do Alan. A instrução-mãe proíbe dado do pendrive em `src/main`, então troquei por textos inventados (commit `2f077e0`).
6. **Extras sinalizados, com reversão:**
   - No debug, um segundo ícone "mobile_DJ demo" abre a demonstração da tela (`app/src/debug/AndroidManifest.xml`). Reversão: apagar o arquivo.
   - `MidiSb3.mensagensDescartadas`, uma leitura para diagnóstico. Reversão: apagar a linha.
   - `Camelot.naTabela` e `Camelot.posicao`, públicos.
7. **Builds em paralelo.** O daemon do Gradle é um só para as cinco pastas, e um `--stop` de uma trilha derrubou o build de outra. A trilha repetiu e passou. Sem efeito no resultado.

## 4. O que cada trilha reportou

- **Motor** (`trilha/motor`, 48 testes):
  - A saída AAudio de 4 canais da bancada, virada classe, com falhas acumuladas e latência pelo carimbo do AAudio.
  - Decks com o aperto de mão de Dekker do T5.
  - Key lock sempre pela Signalsmith, que no play e no pulo usa o `outputSeek` dela, para não sair atrasado.
  - Sem key lock, interpolação cúbica.
  - Loop com emenda misturada, rampas em play, pausa e pulo.
  - Mixer na ordem da §4.3 e medidor de pico.
  - `fecharSaida` pausa os decks. `instalar` desliga o loop.
- **Biblioteca e faixa** (`trilha/biblioteca`, 51 testes):
  - Leitores do Serato e Camelot da bancada; duplicados juntados pelo caminho.
  - Ordenação estável, com Collator.
  - `FonteSerato` sem argumentos; os crates saem em ordem alfabética do nome (a ordem do Serato dentro de cada crate é mantida; a ordem entre crates é para conferir no tablet contra o Serato).
  - Carga numa linha por pedido, na ordem da §4.2: decodifica direto em memória nativa, converte pelo r8brain com progresso e cancelamento, analisa a onda em blocos, e lê e corrige o grid.
  - Cancelar não deixa nada alocado. O pico de memória é cerca de 265 MB numa faixa de 12 minutos a 48 kHz.
- **MIDI** (`trilha/midi`, 53 testes):
  - Mapa como dado em `MapaSb3.kt`, o único lugar com os números da §4.5.
  - Interpretador com par de 14 bits e relativos.
  - Luzes que mandam só a diferença e reenviam tudo quando a SB3 entra; escada limitada a 30 por segundo.
  - Reconexão sozinha. Teste de anti-contaminação com mapa embaralhado.
- **Tela** (`trilha/tela`, 39 testes):
  - Views e Canvas nas proporções do mock, sem alocação por quadro.
  - Onda da bancada, posição soando com transições suaves no play e na pausa, tabela rolando só pelas linhas visíveis.
  - Divergências do mock: o botão Liberar pendrive, a lista de pendrives no lugar dos crates, os indicadores "SEM GRID" e "PRÉVIA", números com ponto.
  - Demonstração em `dev.gattiboni.mobiledj.tela.DemoTelaActivity`.
- **Controle** (`trilha/controle`, 122 testes):
  - Fila numa linha só. Retrato publicado só quando muda.
  - Testes organizados pelo código da função e pelas situações do cue, do sync e da §6.
  - Um defeito numa regra vira o aviso "Erro interno" e não derruba a linha.

## 5. Onde estão os valores [A afinar]

| Módulo | Arquivo | Valores |
|---|---|---|
| `:motor` | `motor/src/main/java/dev/gattiboni/mobiledj/motor/Afinar.kt` | TRIM (`TRIM_MAX_DB` 12), EQ (`EQ_MAX_DB` 6, cortes 200 e 2.000 Hz), FILTER (zona morta, passa-baixa de 20 kHz a 100 Hz, passa-alta de 20 Hz a 10 kHz, Q), curvas dos faders e do crossfader, limitador (−1 dB, 0,1 s), rampas e emenda do loop (5 ms), medidor (piso de −48 dB, queda de 24 dB/s) |
| `:faixa` | `faixa/src/main/java/dev/gattiboni/mobiledj/faixa/Ajustes.kt` | `CORRECAO_GRID_MP3_MS` = 30, `COLUNAS_VISAO_GERAL` = 1024 |
| `:controle` | `controle/src/main/java/dev/gattiboni/mobiledj/controle/Afinar.kt` | `JOG_SENSIBILIDADE`, `JOG_TETO` (8%), `JOG_JANELA_NS` (60 ms), `BUSCA_QUADROS_POR_PASSO` (110), `PLAY_PISCA_MEIO_PERIODO_NS` (500 ms), `NIVEL_LEITURAS_POR_SEGUNDO` (30) |
| `:midi` | `midi/src/main/java/dev/gattiboni/mobiledj/midi/MapaSb3.kt` | campo `sentido` de cada fader, knob, jog e BROWSE, todos partindo de "como chega" |
| `:tela` | `tela/src/main/java/dev/gattiboni/mobiledj/tela/Visual.kt` | `DURACAO_AVISO_MS` = 3500 |
| `:app` | `app/src/main/java/dev/gattiboni/mobiledj/app/Juncao.kt` | `PERIODO_TIQUE_MS` = 33 (escolha minha, não marcada no contrato) |

## 6. O que não deu para verificar sem o tablet

- **Se o app abre.** O motor nativo inicia no construtor e, se falhar, o app fecha na abertura. Nenhum código nativo rodou em lugar nenhum: nem o motor, nem o r8brain, nem a ponte JNI.
- **Som:**
  - dois decks, mixer inteiro, master nos canais 0 e 1 e fone nos canais 2 e 3;
  - estalos no play, na pausa, no pulo, na troca de key lock, na emenda do loop e nas mudanças de ganho;
  - falhas de áudio e tempo de processamento com o mixer e o isolador somados ao key lock;
  - se a Signalsmith aloca na linha de áudio depois do aquecimento.
- **Key lock.** Se o `outputSeek` tira mesmo o atraso no play e no pulo.
- **Posição e onda.**
  - Se a agulha bate com o som pela latência informada.
  - Se as transições de play e pausa da tela não pulam.
  - Se o cue e o loop, tomados da posição medida sem descontar a latência, caem onde o DJ espera.
- **Carga:**
  - tempo de decodificação e de conversão de 48 para 44,1 kHz (não medido);
  - pico de memória;
  - cancelar no meio de cada etapa;
  - o grid de 48 kHz depois da conversão.
- **Correção do mp3.** Os 30 ms, de ouvido, com dois decks em sync.
- **MIDI e luzes:**
  - o sentido real de cada fader, knob, jog e BROWSE;
  - as luzes do mixer no canal 7 e a escada no controle `0x02`;
  - a reconexão ao tirar e religar o cabo, e as luzes apagando ao sair.
- **SB3 e pendrives:**
  - a escolha da SB3 entre as saídas USB, e o que acontece quando ela é desligada com a faixa tocando;
  - o `StorageVolumeCallback` com os pendrives entrando e saindo;
  - o reinício depois do acesso (D28) neste app novo;
  - se a tela de armazenamento do Android é a certa para o LB-07.
- **Tela.**
  - Proporções contra o mock.
  - Fluidez a 120 Hz.
  - A tabela com centenas de linhas.
  - Tamanhos de toque.
- **Sync contra o Serato do Alan.** Os dois pontos da §5.1 (lacuna 10).
- **Valores de ouvido.** Todos os [A afinar].

## Como rodar

```
./gradlew assembleDebug      # APK em app/build/outputs/apk/debug/app-debug.apk
./gradlew test               # 331 testes de JVM
```

O primeiro build baixa do GitHub a Signalsmith e o r8brain. `local.properties` aponta para `C:\Android\Sdk` e não é versionado. No tablet: hub, SB3, pendrive. Na primeira abertura, o botão de pendrive leva à concessão do acesso, e o app se reinicia sozinho ao voltar. O ícone "mobile_DJ demo" do build de debug abre só a tela, com estado simulado e sem áudio.

## Correções 1 (11/12)

Instrução `instrucoes/instrucao_codinho_correcoes1.md`, depois do primeiro teste no tablet. Quatro commits no `app-v1`, um por item. `./gradlew clean assembleDebug test` passa: 331 testes, 15 deles novos, nenhuma falha.

### De-para por item

| Item | Arquivo | O que mudou | Teste |
|---|---|---|---|
| 1. Visor de BPM sem o jog (muda §3.3) | `controle/.../Nucleo.kt` (`estadoDeck`), `controle/.../Estado.kt` (comentário de `bpmAtual`) | `bpmAtual` = BPM do grid × `base(d)` (pitch ou sync, sem o empurrão). `andamentoEfetivo` não mudou. | `SyncPitchJogTest.kt`, `JogTest`: `jg01_visorDeBpmFicaParadoComOJogGirandoSemSync` e `...ComSync` |
| 2. Carga desliga o sync dos dois (muda §5.1) | `controle/.../Nucleo.kt` (`instalar`, `desligarSync`, novo `soltarSync`) | No fim de `instalar`, `soltarSync` no outro deck. É o mesmo cálculo do "Desligar" da DK-03 (andamento onde estava, `ajustePitch` para o fader seguir relativo), mas sem chamar o motor. `desligarSync` passou a usar `soltarSync` e depois manda o andamento, como antes. | `SyncPitchJogTest.kt`, classe nova `Dk07CargaDesligaOSyncDosDoisTest` (10 testes, ver abaixo) |
| 3. Luzes da SB3 na abertura | `midi/.../SaidaLuzes.kt` (`apagarTudo`), `app/.../Juncao.kt` (`init`) | `apagarTudo` não zera mais as luzes desejadas. A junção entrega ao `:midi` as luzes do retrato inicial antes de `controle.iniciar()`. | `SaidaLuzesTest`: `voltaDepoisDeApagarReimpoeOEstadoDoAppComAsApagadas`, `luzesDesejadasSemSb3SaemInteirasQuandoElaEntra`; `AntiContaminacaoTest`: `reimposicaoDepoisDeApagarSoUsaOMapa` (mapa embaralhado) |
| 4. Manifesto | `app/src/main/AndroidManifest.xml` | Saíram `android:largeHeap="true"` e `MODIFY_AUDIO_SETTINGS`. | Build. Nada no código depende delas: o app só lê dispositivos de áudio (`getDevices`, `registerAudioDeviceCallback`), o que não pede a permissão, e nenhum outro manifesto de módulo a declara. |

Testes do item 2, um por regra e por borda: os dois sync e as duas luzes apagam; o outro deck tem o mesmo andamento no motor (igualdade exata) e nenhum comando com `DOIS` depois da carga; o deck novo entra na posição física do fader; pitch mexido no deck novo não muda o outro; o fader do outro deck segue relativo; SYNC no deck novo emparelha na hora; carga que falha não muda nada; carga cancelada (LB-07 no meio, resposta chegando tarde) não muda nada; outro deck vazio; outro deck sem sync.

Conferência de que os testes pegam o defeito: com a linha antiga posta de volta por um instante, falharam os 2 do item 1, 2 do item 2 (os da regra nova; os de borda já valiam antes) e os 2 do item 3 que tratam da volta depois de apagar.

### Causa do item 3

**Achada no código, em `midi/.../SaidaLuzes.kt`:** `apagarTudo()` zerava as luzes desejadas (`desejadas = Luzes()`). O caminho com defeito é o app saindo da frente e voltando no mesmo processo: botão Home, tela desligada, troca de app (a Bancada, por exemplo) ou a ida à tela de acesso do D28.

1. Ao sair, `MidiSb3.desligar` apaga tudo e esquece as luzes desejadas.
2. Ao voltar, a SB3 conecta e `reenviarTudo` impõe o apagado, e não o estado do app.
3. O controle só publica retrato quando algo muda. Com os decks vazios ou parados e sem toque, nada republica. As luzes ficam erradas até a próxima mudança de cada uma: MASTER CUE apagado com o master no fone, KEY LOCK apagado com key lock ligado.
4. A diferença entre aberturas vem de uma corrida. Ao sair, o controle trata `PrimeiroPlanoMudou(false)` na linha dele, e o retrato que publica pode chegar ao `:midi` antes ou depois do apagar. Se chega depois, as desejadas voltam a valer e tudo casa.

**Segundo ponto, em `app/.../Juncao.kt`:** o retrato inicial do controle nunca era entregue ao `:midi`, que só recebe retratos que mudaram. Uma SB3 que conectasse antes da primeira mudança recebia as luzes de fábrica do `:midi`, com os dois KEY LOCK apagados enquanto o app os tem ligados.

**O que o código não explica sozinho:** a metade "MASTER CUE aceso com o master fora", num processo novo. Ali a reimposição manda o MASTER CUE apagado ao conectar, então a luz acesa só fica se as mensagens não chegam à SB3. O candidato mais forte está no achado A abaixo. Os outros caminhos da instrução foram descartados:
- *Mensagem antes de a porta abrir:* o servidor MIDI do Android abre o dispositivo dentro da própria chamada `openInputPort` (`MidiDeviceServer.openInputPort` → `updateDeviceStatus`, nas fontes do SDK 37), antes de devolver a porta.
- *Processo que morre sem apagar:* fica coberto pela regra nova.
- *SB3 que entra com o app aberto:* já passava por `reenviarTudo` com as desejadas guardadas.

### Testes existentes alterados

Nenhum. Nenhum teste afirmava o comportamento antigo:
- o `jogGiradoNumDeckComSyncEmpurraEOSyncContinuaComOBpmIgualado` lê `bpmAtual` só depois de o empurrão voltar a zero;
- o `apagaTudoAoSair` termina com `desejar(apagadas)` vazio, o que continua valendo.

### Para o CONTRATO 1.1 (o Claude atualiza)

- §3.3, `bpmAtual`: BPM original × andamento base (pitch ou sync, sem o empurrão). Ausente sem grid.
- §5.1: a carga concluída desliga o sync dos dois decks. No outro deck, o andamento fica onde estava, o fader segue relativo até a próxima carga nele, e nenhuma mensagem vai ao motor. A lacuna 10 fecha com a página de sync do Serato e a decisão do Alan de 11/12.
- §3.5: a reimposição usa o estado do app no instante, inclusive depois de o app ter apagado tudo ao sair.

### Achados, sem correção

- **A. Porta de entrada da SB3 ocupada = sessão inteira sem luzes, em silêncio** (`midi/.../MidiSb3.kt`, `abrir`).
  - A porta que leva mensagens à SB3 é exclusiva no Android: `openInputPort` devolve nulo se outro app a tem aberta.
  - Nesse caso o app só registra "SB3 sem porta de entrada: sem luzes" e não tenta de novo. Os controles funcionam, porque a porta de saída da SB3 é compartilhada.
  - A Bancada T4 mantém a conexão MIDI aberta até o `onDestroy`, inclusive em segundo plano (`spikes/bancada/.../T4Activity.kt`).
  - Com a Bancada aberta atrás, o mobile_DJ abriria sem impor nenhuma luz, e as luzes da SB3 ficariam como a Bancada deixou. Isso explicaria o MASTER CUE aceso com o master fora.
  - Para conferir: fechar a Bancada de vez antes do teste e procurar essa linha no logcat.
  - Correção possível, fora do escopo: tentar a porta de entrada de novo, ou mostrar na tela que as luzes estão sem caminho.
- **B. Falha num envio abandona o resto do lote** (`MidiSb3.mandar`, `return` no `catch`). A `SaidaLuzes` já anotou essas mensagens como mandadas, então elas só voltam a sair quando a luz mudar.
- **C. Arredondamento no outro deck depois da carga.** `soltarSync` refaz o andamento como `1 + (pitchFader + ajustePitch) / 100`. Isso pode diferir do andamento em vigor na 16ª casa. O motor não recebe nada na hora, e a diferença só sai no próximo andamento mandado por outro motivo (jog, pitch), que já muda o valor de verdade. Inaudível.

### Escolhas locais

- O nome `soltarSync` para o desligar sem motor.
- Os testes do item 2 numa classe nova no `SyncPitchJogTest.kt`, junto dos de sync.
- A demonstração da tela não simula jog e não foi mexida.

### O que só o tablet confirma

- **Critério 1:** o visor parado com o jog girando, com e sem sync, e parado na mesa por um minuto, sem oscilar 0,1.
- **Critério 2:** o deck 2 segue sem salto e com a luz de SYNC apagada; o deck 1 entra no BPM do fader físico; o SYNC no deck 1 emparelha sem ir à tela.
- **Critério 3:** fechar com o MASTER CUE e outras luzes acesas e abrir de novo, tanto voltando ao app quanto num processo novo. Com a Bancada fechada de vez (achado A).
- **Manifesto:** o app sem `largeHeap` carregando faixas longas nos dois decks.
