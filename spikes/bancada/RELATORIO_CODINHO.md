# Relatório do Codinho · Bancada de testes (etapa 3B)

09/12/2026. Instrução-mãe `instrucao_codinho_bancada_mae.md` e as quatro filhas (T2 a T5). Nada foi instalado no tablet nem rodado no dispositivo: o aceite de cada teste no tablet é do Alan.

## 1. Resultado

| Item | Situação |
|---|---|
| `./gradlew assembleDebug` | Passa. Gera `app/build/outputs/apk/debug/app-debug.apk` (4,9 MB) |
| `./gradlew test` | Passa. 83 testes de JVM, 0 falhas |
| Kotlin, CMake 4.1.2, NDK 30.0.16248370 | Compilam juntos nesta máquina, sem instalar nada |
| Bungee e Signalsmith | Compiladas para `arm64-v8a` pelo `FetchContent`, presas a commit |
| Tablet | Não testado (fora desta instrução) |

Testes por pasta: comum 2, T2 27, T3 19, T4 24, T5 11.

## 2. O que foi feito

**Fase A, orquestrador.**
- Projeto Gradle de um módulo em `spikes/bancada/`. Pacote `dev.gattiboni.bancada`, minSdk 36, compile e targetSdk 37, só `arm64-v8a`, Views sem AndroidX e sem Compose, wrapper do Gradle.
- Manifesto com `MANAGE_EXTERNAL_STORAGE`, `MODIFY_AUDIO_SETTINGS`, MIDI e paisagem.
- Tela inicial (`MainActivity`) com três estados atualizados ao vivo: SB3 como saída de áudio USB, SB3 como MIDI, e acesso a todos os arquivos (com botão para a tela do Android). Quatro botões, cada um abrindo o seu teste; se um falhar ao abrir, aparece um aviso e os outros seguem.
- Módulo comum (`dev.gattiboni.bancada.comum` e `app/src/main/cpp/comum/`):
  - **Relatorio:** logcat com a tag `BANCADA` e o prefixo do teste, mais `tN_relatorio.txt` em `getExternalFilesDir`. O arquivo é recriado a cada execução do teste.
  - **Decodificador:** mp3 e m4a para PCM de 16 bits por `MediaExtractor` e `MediaCodec`. Tenta primeiro `c2.android.inproc.*` pelo nome e cai para o padrão. Informa o decodificador usado, o tempo, `encoder-delay` e `encoder-padding`. Não converte taxa.
  - **Saída USB nativa** (`libcomum.so`): AAudio, 4 canais, 44.100 Hz, áudio espacial negado, no padrão do `t1.c`. A função de preenchimento é o único acoplamento. Expõe falhas, pedaço, quadros entregues, carimbo e latência estimada. Traz dois preenchimentos simples: PCM no master (T3) e tom contínuo no master e no fone (T4).
  - **SeletorFaixaActivity:** navegação de pastas nos volumes removíveis, só mp3 e m4a.
- CMake raiz com `add_subdirectory(comum)` e `add_subdirectory(t5)`, mais a casca do T5.
- Cascas das quatro Activities. Build e testes passando antes da fase B.

**Fase B, quatro subagentes em paralelo**, cada um com a sua instrução-filha inteira (resumos na seção 5).

**Fase C, orquestrador.**
- Juntei o trabalho dos quatro e conferi que nenhum escreveu fora da própria pasta.
- Fiz as correções de integração da seção 4.
- Conferi a anti-contaminação de T2, T3 e T4 por busca no código.
- Rodei build limpo e todos os testes.

## 3. Versões fixadas

Detalhe e fontes em [`VERSOES.md`](VERSOES.md).

| Peça | Versão | Observação |
|---|---|---|
| Gradle | 9.8.2 | |
| AGP | 9.5.3 | O AGP 9 traz o Kotlin embutido; o plugin `kotlin-android` não é aplicado |
| Kotlin | 2.5.0 | |
| JUnit | 4.13.2 | |
| JDK | 17 do PATH | O `jbr` do Android Studio não foi preciso |

`android.builder.sdkDownload=false` impede o Gradle de baixar pacote do SDK por conta própria.

## 4. Desvios da instrução-mãe e por quê

1. **Gradle 9.8.2, e não o último (9.9.3).** O Kotlin 2.5.0 só tem suporte pleno até a linha 9.8, e o AGP 9.5 pede 9.6 ou mais novo. O AGP 9.5.3 fica um pouco acima do máximo testado pelo Kotlin 2.5.0 (9.4.1). Compilou sem aviso; a reversão está no `VERSOES.md`.
2. **Uma cópia do projeto por subagente.** Quatro builds na mesma pasta se quebram: o código pela metade de um agente impede o outro de compilar. Cada agente trabalhou numa cópia em `spikes/bancada/.paralelo/tN/`, dentro do escopo permitido. Copiei de volta só as pastas de cada um, conferi que nada fora delas mudou e apaguei as cópias.
3. **Pedaço fixo de 882 quadros.** A instrução do T5 conta com pedaços de cerca de 20 ms. A saída pede isso ao AAudio (`setFramesPerDataCallback(882)`).
4. **Saída sem o ajuste de buffer do T1.** O T1 começava com 2 bursts e crescia a cada falha; aqui fica o buffer padrão do AAudio. Mexer no buffer mudaria a latência que o T3 mede. A latência e o buffer concedidos aparecem no texto de abertura e no relatório.
5. **Manifesto, na integração** (o manifesto é do orquestrador):
   - `largeHeap="true"`: o T2 avisou que uma faixa de 12 min a 48 kHz passa de 130 MB no heap, e T3 e T5 carregam faixas inteiras.
   - `configChanges` nos testes, para girar a tela ou ligar a SB3 e o pendrive não recriarem a Activity. O T5 avisou que a recriação fecha a saída e libera as faixas.
   - Reversão: tirar os dois atributos.
6. **Um teste do T4 removido.** O teste `codigoDoMapaNaoCitaHipoteses` lia arquivos de `src/main` do disco, o que a instrução-mãe proíbe (testes de JVM só leem `src/test/resources`). A mesma conferência foi feita por mim, por busca no código: nenhum número das hipóteses nem referência a `Hipoteses` em `Mapa.kt`, `Classificador.kt`, `Midi.kt`, `Controles.kt` e `MapaJson.kt`.
7. **Extras no contrato da saída**, todos só de consulta e sem mudar o que já estava definido: `carimbo()` (base para o T3 interpolar), `erro()` (SB3 desligada), `pcmTocar` e `pcmPosicionar`, e `tom()` para mudar o tom com a saída aberta.

## 5. O que cada subagente reportou

### T2 · Biblioteca do Serato e alinhamento do grid

- **Leitores** em Kotlin puro, atrás da interface `FonteBiblioteca` (D06), com o Serato como única fonte:
  - banco e crates;
  - grid do mp3 (ID3 2.3 e 2.4) e do m4a (`moov` no fim, base64 com quebras de linha);
  - Camelot.
- **Tela com três ações:** ler a biblioteca, ler o grid de todas as faixas, e medir o alinhamento em 10 mp3 e 10 m4a.
- **Medida do alinhamento:**
  - Método: passa-baixa em 150 Hz aplicado ida e volta (não atrasa o ataque), subida mais forte da energia a até ±60 ms de cada batida, nos primeiros 120 s, e mediana por faixa.
  - Sinal: positivo quando o áudio vem depois do grid.
  - Num sinal sintético, recupera o deslocamento com erro de até 0,6 ms.
- **Lido dos arquivos de teste:**
  - 1.174 registros, que dão 587 faixas depois de juntar (214 mp3, 373 m4a); nenhum tom fora da tabela.
  - Crate ACID HOUSE: 34 faixas, a primeira é `ACID HOUSE/303 AM.mp3`.
  - Crate Heavy House: 265 faixas.
  - Grid dos exemplos: 0,0670 s com 89,82 BPM, e 1,0529 s com 127,0 BPM.
- **Diferenças do que estava documentado:**
  - O crate `Quarantine 20202803` **não está vazio**: tem 1 faixa.
  - 27 caminhos têm **dois registros completos e idênticos** em vez de um completo e um vazio; fica o primeiro.
  - Depois de juntar, são 122 faixas a 44,1 kHz e 75 a 48 kHz. O `INSUMOS.md` diz 123 e 76 porque contou duplicados.
- **Extra sinalizado:** uma mediana só com os bumbos fortes, mostrada ao lado da mediana pedida. Reversão: apagar o campo e a linha na tela.

### T3 · Onda rolando

- **Análise:** cortes em 200 Hz e 2.000 Hz (crossover Linkwitz-Riley de 4ª ordem), 735 colunas por segundo (cobre até 238 BPM na tela de 2.960 pontos), cada banda escalada pelo próprio pico.
- **Desenho:** por `Canvas`, atrás da interface `DesenhistaOnda` (o ponto de extensão para OpenGL fica nomeado e não foi feito).
  - Cores e fundo do mock, 16 batidas na largura, números de compasso.
  - Nenhuma alocação por quadro.
  - A onda B é a mesma faixa adiantada 4 s.
- **Posição:** usa o cursor entregue ao AAudio (`pcmPosicao`), interpolado pelo `Choreographer`.
  - Assim o controle de compensação cobre o atraso inteiro de entrega até o som (o mesmo dos ~150 ms da D24), em vez de só um resto.
  - A correção da interpolação fica cerca de 10 ms à frente; essa diferença entra no valor que o Alan ajustar.
- **Medição:** `FrameMetrics` por 60 s, tocando. Dá taxa da tela, média, p95, p99, máximo e porcentagem de quadros acima do prazo.
- **Extra sinalizado:** sem a SB3, a faixa toca na saída padrão do tablet, com aviso na tela e no relatório. Reversão: exigir a SB3 em `abrirSaida`.

### T4 · Mapa MIDI

- **Lista única de 45 controles:**
  - 41 na captura guiada: os dois decks, os dois canais do mixer, crossfader, MASTER CUE e BROWSE;
  - 2 no passo de volume (MASTER LEVEL e HEADPHONES LEVEL);
  - 2 luzes de nível.
- **Classificação automática:**
  - botão;
  - contínuo de 7 bits;
  - par de 14 bits, com o grosso e o fino;
  - relativo, com o centro achado só pelos dados.
- **Abas:** Captura, Jog (3 voltas para cada lado, por deck), Luzes, Volumes (com o tom da saída comum), Monitor livre e Mapa.
- **`t4_mapa.json`:** gerado só do que foi capturado, com os passos pulados como pendentes.
- **Luz de nível:** é só de saída, então nunca há o que capturar. Usa sempre o número da hipótese e sai marcada como `fonte: hipotese` no mapa.
- **Envio para a SB3:** uma guarda deixa sair só notas e controles; nenhum SysEx.
- **SB3 desligada:** a tela avisa e reabre sozinha quando ela volta, sem perder o já capturado.
- **Ponto de extensão:** `FonteMidiNativa` (AMidi) fica nomeada e não foi feita.

### T5 · Key lock

- **Bungee** v2.4.43 (`f52feaf…`, MPL-2.0) e **Signalsmith Stretch** 1.4.0 (`a670068…`, MIT), por `FetchContent`.
  - O inventário completo com as dependências indiretas está em `app/src/main/cpp/t5/THIRD_PARTY.md`.
  - Indiretas: Eigen (MPL-2.0), PFFFT (licença FFTPACKv5), Signalsmith Linear (MIT), e cxxopts (MIT, não entra no APK).
- **Interface de esticador** comum às duas, com `preparar`, `processar`, `latência` e `reiniciar`.
- **Motor:**
  - Por deck: modo desligado (a linha de base medida), Bungee ou Signalsmith.
  - Deck A no master e deck B no fone, com uma chave que soma os dois no master.
  - Na função de áudio: sem alocação, sem trava e sem log.
- **Medição:** dentro da função de áudio, por variáveis atômicas e um histograma, com média, p99 e máximo. As falhas vêm da saída comum.
- **Tela:**
  - controles de andamento de ±8% com passo de 0,1%, e empurrões de ±4%;
  - teste de esforço de 60 s por modo, com o andamento varrendo os extremos;
  - nota de ouvido de 1 a 5.
- **Tamanho:** `libt5.so` acrescenta 190 KB ao APK de debug e 182 KB ao de release.
- **Escolhas locais:**
  - Signalsmith com o preset padrão.
  - O preparo aquece a Signalsmith com 2 s de ruído, porque ela redimensiona vetores no primeiro processamento.
  - `-O2` também no debug do T5, como o módulo comum já faz.

## 6. Pendências e pontos para o Alan decidir

1. **Licença da PFFFT, decisão do Alan.** A instrução do T5 manda parar se uma dependência indireta tiver licença fora de MIT, BSD, Apache-2.0, MPL-2.0 ou zlib.
   - A PFFFT, que a Bungee traz como submódulo, usa a licença FFTPACKv5 da UCAR. No conteúdo é uma BSD de 3 cláusulas, mas o texto não é o da BSD padrão.
   - O subagente seguiu e deixou isso marcado no `THIRD_PARTY.md`.
   - Se o Alan não aceitar, a reversão é tirar a Bungee do `cpp/t5/CMakeLists.txt` e da fábrica. A Signalsmith e o modo desligado seguem.
2. **Corrigir o `docs/INSUMOS.md`** (fora do meu escopo de escrita):
   - 122 e 75 faixas a 44,1 kHz e 48 kHz, e não 123 e 76;
   - o crate Quarantine tem 1 faixa;
   - existem registros completos duplicados;
   - o endereço da Bungee mudou de `kupix/bungee` para `bungee-audio-stretch/bungee`, que é o mesmo repositório.
3. **Alocação dentro das bibliotecas do T5.** Não foi provado que a Bungee não aloca durante o processamento; vale o que ela documenta. Na Signalsmith, o aquecimento reduz o risco, mas não prova.
4. **Ao parar no T3,** a onda congela na hora, mas os ~150 ms de áudio já entregues ainda soam. É esperado.
5. **Tudo do aceite β depende do tablet:** os números de cada teste, a compensação do T3, o mapa do T4 e a nota de ouvido do T5.

## 7. Como rodar

**Compilar** (na pasta `spikes/bancada`, bash do Git ou PowerShell):

```
./gradlew assembleDebug      # APK em app/build/outputs/apk/debug/app-debug.apk
./gradlew test               # 83 testes de JVM
```

O primeiro build baixa do GitHub as bibliotecas do T5. `local.properties` aponta para `C:\Android\Sdk` e não é versionado.

**Ordem de ligação no tablet:** hub, depois a SB3, depois o pendrive (README).

**Na primeira abertura:** na tela inicial, tocar em "Conceder acesso" e ligar o acesso a todos os arquivos. Conferir que os três estados ficam verdes.

**Os resultados saem** no logcat com a tag `BANCADA` e nos arquivos `t2_relatorio.txt` a `t5_relatorio.txt`, mais o `t4_mapa.json`, em `/sdcard/Android/data/dev.gattiboni.bancada/files/`.

| Teste | Precisa de | Passos |
|---|---|---|
| T2 · Biblioteca | Pendrive | 1) Ler biblioteca e escolher um crate para ver 20 faixas em Camelot. 2) Ler grids. 3) Medir alinhamento (decodifica 20 faixas; demora) |
| T3 · Onda | SB3; pendrive opcional | Faixa (só 44,1 kHz) ou Sintético; conferir BPM e 1ª batida; Tocar; ajustar a compensação até o bumbo cruzar a agulha no som; Medir 60 s; Registrar |
| T4 · MIDI | SB3 | Captura guiada controle por controle (confirmar, repetir ou pular); Jog, 3 voltas para cada lado em cada deck; Luzes, respondendo acendeu e apagou; Volumes, girando MASTER LEVEL e HEADPHONES LEVEL com o tom tocando; Mapa grava o `t4_mapa.json`; o Monitor serve para investigar |
| T5 · Key lock | SB3 e pendrive | Faixa em cada deck (só 44,1 kHz); tocar; trocar o modo (Desligado, Bungee, Signalsmith); mexer no andamento e nos empurrões, deck A no master e B no fone; teste de esforço de 60 s em cada modo; nota de ouvido de cada biblioteca |

## 8. Rodada de correções

10/12/2026. Instrução `instrucao_codinho_bancada_correcoes.md`. Um agente, sem subagentes. Nada foi instalado no tablet.

**Sinalizações:**
- Nenhum arquivo fora da lista do item 4.1 foi alterado. Manifesto, build e arquivos congelados ficaram como estavam.
- **Arquivo novo:** `app/src/test/java/dev/gattiboni/bancada/comum/RelatorioTest.kt`.
- **Dois testes antigos foram reescritos**, porque a assinatura que eles testavam mudou:
  - `estatisticaContaOsQuadros` virou `estatisticaDoFrameMetrics`, com as mesmas contas.
  - `posicaoEmSaltosViraMovimentoContinuo` (testa o `RelogioPosicao`, que está congelado) agora simula uma tela de 90 Hz em vez de 120 Hz. Foi só para tirar o 120 do código do T3.
  - O resto dos 83 passa sem mudança.
- **T3: a causa foi achada em parte** (detalhe no item do T3):
  - O "165" e os "100%" têm causa clara no código e na documentação.
  - Por que chegaram mais relatos do FrameMetrics do que uma tela de 120 Hz apresenta, o código não explica.
  - Não ajustei conta nenhuma. A medição nova mostra lado a lado a contagem do próprio Android e as outras duas, para a próxima sessão no tablet decidir.
- **T2 diverge da instrução:** o código já deixava só a área de resultado dentro da rolagem. Deixei o cabeçalho fixo de forma explícita e tirei o seletor de crate da linha dos botões. No código não achei o que fazia os botões rolarem; o tablet confirma.

| Item | Situação |
|---|---|
| `./gradlew assembleDebug` | Passa |
| `./gradlew test` | Passa. 93 testes de JVM, 0 falhas: os 83 de antes e 10 novos (comum 2, T3 6, T4 2) |
| Anti-contaminação do T3 | Nenhum 165 nem 120 no código da medição nem no teste dela. Sobram 120 que não são da medição: o BPM padrão de `OndaCanvasView` (congelado) e do `GradeTest`, e componentes de cor RGB |

### Arquivos alterados

**`MainActivity.kt`** (item 2.1)
- **Era:** o botão "Conceder acesso" abria a tela do Android e, na volta, a tela inicial mostrava "concedido". O processo continuava sem ler o pendrive até o app ser fechado à mão.
- **Passou a ser:**
  - Um objeto `Nascimento` guarda se o processo nasceu com o acesso. Ele é lido no primeiro `onCreate` da tela inicial.
  - No `onResume`, se o acesso existe agora mas não existia no nascimento, o app avisa ("reiniciando a Bancada para ler o pendrive") e, 0,6 s depois, se reinicia.
  - O reinício põe a tela inicial numa tarefa nova (`Intent.makeRestartActivityTask`), chama `finishAffinity()` e encerra o processo (`Runtime.exit(0)`). Como a tela pedida está no alto e visível, o Android cria um processo novo para ela, que já nasce com o acesso.
  - Para não entrar em laço, o reinício automático é tentado uma vez por processo. Se não acontecer, a linha fica "concedido, falta reiniciar a Bancada para valer" e o botão vira "Reiniciar a Bancada": um toque.
  - Se o processo já nasceu com o acesso, nada muda.
- **Por quê:** o Android só dá a leitura do pendrive no nascimento do processo.
- **Para o app de verdade (D19):** a mesma solução serve, com o estado do nascimento guardado num objeto do processo. Num app com `Application` próprio, o lugar certo para ler esse estado é o `Application.onCreate`. Aqui a Bancada não tem `Application`, e criar um exigiria mexer no manifesto.
- **Limite conhecido:** se o Android recriar o processo direto numa tela de teste, sem passar pela inicial, o nascimento é lido mais tarde. Isso não acontece no fluxo de conceder o acesso, que sai da tela inicial e volta para ela.

**`comum/Relatorio.kt`** (item 2.2)
- **Era:** o construtor apagava `tN_relatorio.txt` (`writeText("")`) e escrevia "relatorio iniciado em ...".
- **Passou a ser:**
  - O construtor nunca apaga. Acrescenta uma linha em branco, se o arquivo já tinha conteúdo, e o cabeçalho `TN ===== sessao AAAA-MM-DD HH:MM:SS =====`, que também vai para o logcat. As linhas seguintes vêm depois dele.
  - A parte que mexe só no arquivo virou a classe `ArquivoRelatorio` (Kotlin puro, no mesmo arquivo), para ser testada na JVM.
  - A assinatura usada pelos testes (`Relatorio(context, "tN")`, `linha()`, `arquivo`, `prefixo`) não mudou.
- **Por quê:** reabrir uma tela apagava os resultados da sessão anterior.
- **Testes novos** (`RelatorioTest`): duas sessões no mesmo arquivo ficam inteiras e em ordem; um arquivo que já existia não é apagado.

**`t2/T2Activity.kt`** (item 2.3)
- **Era:** título, linha com os três botões e o seletor de crate, e o progresso, tudo fora da rolagem; o resultado dentro de um `ScrollView` com peso 1.
- **Passou a ser:**
  - Um bloco fixo explícito no alto: título, os três botões dividindo a largura, o crate numa linha só dele, e o progresso.
  - Abaixo, só o resultado dentro do `ScrollView` (com `fillViewport`).
- **Por quê:** os botões das ações precisam ficar sempre à mão. A única candidata que achei para o defeito é um nome de crate comprido esticando a linha dos botões. A troca não muda o que o T2 mede.

**`t3/EstatisticaQuadros.kt`** e **`t3/T3Activity.kt`** (item 2.5)
- **Causas achadas no código e na documentação:**
  1. **O "165 q/s" era o teto do vetor.**
     - `MAX_QUADROS = 60 * 165` = 9.900. O resultado mostrou exatamente 9.900 quadros em 60 s, ou seja, o vetor encheu.
     - A conta dividiu o teto pelos 60 s e deu 165. Os relatos que passaram do teto foram descartados em silêncio.
     - O número real de relatos foi 9.900 ou mais, e por isso a estatística cobria só uma parte da medição.
  2. **Os "100% acima de 1 período" eram um critério errado.**
     - A fonte do Android (`FrameMetrics.java`) define `TOTAL_DURATION` como o tempo do vsync pretendido até o quadro ficar pronto, e o desenho é em fila: um quadro pode levar mais que um período sem atrasar nada.
     - A documentação do `DEADLINE` diz que o quadro chegou a tempo se `TOTAL_DURATION < DEADLINE`.
     - Comparar com um período da tela marcava todo quadro como estouro.
- **Causa não esclarecida:** por que chegaram 9.900 relatos ou mais (165 por segundo ou mais) numa tela que dizia 120 Hz no início e no fim.
  - O código desenha um quadro por vsync. A janela não tem `SurfaceView`. O ouvinte é registrado e removido em pares.
  - Ou o vsync real era mais rápido que o `Display.getRefreshRate()` informado, ou houve relatos a mais por quadro. Só o tablet diz qual.
  - A medição nova responde isso com as contagens lado a lado.
- **Era:**
  - vetores fixos de 9.900, sem aviso ao encher;
  - contagem só pelo FrameMetrics;
  - "estouro do prazo" com o período da tela no lugar do prazo, quando o prazo vinha zerado;
  - "acima de 1 período".
- **Passou a ser:**
  - **Vetores** calculados no início de cada medição: o dobro da maior taxa que a tela declara (`Display.supportedModes`) vezes 60 s, mais uma folga. O que não couber é contado como "excedentes" e aparece no resultado.
  - **Contagem do Android (a principal).** `window.rootSurfaceControl.registerOnJankDataListener` (API 36, dentro do minSdk) recebe, do compositor, a classificação de cada quadro apresentado desta janela.
    - Contam só os dados com identificador de vsync dentro da faixa vista pelo FrameMetrics na medição, porque os dados chegam em lotes e atrasados.
    - No fim, `flush()` e uma espera de 1,5 s antes da conta, para chegar o último lote.
    - O resultado traz: quadros apresentados, quadros por segundo e prazos perdidos informados pelo Android (`jankType != JANK_NONE`), separados por causa: app, compositor e outros.
    - Sem nenhum dado do compositor, a linha diz "sem dados do compositor" em vez de mostrar zero.
  - **FrameMetrics:** quadros desenhados pelo app, quantos vsyncs distintos (`FRAME_TIMELINE_VSYNC_ID`), excedentes, média, p95, p99 e máximo da duração total, e duração total acima do `DEADLINE`. Um quadro sem prazo não conta como estouro.
  - **Choreographer:** quantos vsyncs chegaram à tela do teste durante a medição e a taxa de vsync medida pelos carimbos.
  - **Removido:** "acima de 1 período", pelo motivo 2.
- **Como ler no tablet:**
  - Se "apresentados (Android)", "vsync medido" e "vsyncs distintos" baterem entre si e com a taxa da tela, a contagem está certa.
  - Se o vsync medido passar da taxa informada, a tela anda mais rápido do que o `Display` informa.
  - Se só os relatos do FrameMetrics passarem dos vsyncs distintos, havia relato repetido.
- **Testes:** `estatisticaDoFrameMetrics` (a conta antiga, reescrita), `duracaoLongaNaoEEstouroSemPrazo`, `compositorContaSoOsQuadrosDaMedicao`, `compositorSemVsyncConhecidoContaTudo`, `excedentesERepetidosAparecem`, `taxaDeVsyncPelosCarimbos` e `capacidadeCobreODobroDaMaiorTaxa`.

**`t4/Classificador.kt`** (item 2.4, toque do jog)
- **Era:** só havia `classificar()`. Ela escolhe como principal a fonte com mais mensagens e descarta as outras como intrusas. No toque do jog com o prato se mexendo junto, o giro manda mais mensagens que a nota, e a nota do toque era descartada. Na sessão, os dois decks gravaram o toque como "relativo, controle n 0x23", com 3 intrusas descartadas.
- **Passou a ser:**
  - Função nova `classificarToque()`. Nada vira intruso.
  - A principal é a nota com mais mensagens (é ela que diz que o topo foi tocado), classificada como botão. Se nenhuma nota chegou, vale a classificação comum.
  - Cada fonte que chegou vai separada no campo novo `Captura.todasAsFontes` (fonte, mensagens, valor mínimo e máximo, na classe nova `ResumoFonte`). As outras fontes também saem descritas no campo `obs`, que o mapa (congelado) já grava no `t4_mapa.json`.
  - `classificar()` não mudou; vale para todos os outros controles.
- **Por quê:** o toque do jog precisa registrar a nota e o giro, com as fontes separadas.
- **Testes:** `toqueDoJogGuardaNotaEGiroSeparados`, que também prova que a classificação comum perderia a nota, e `toqueSemNotaRegistraTudo`.

**`t4/T4Activity.kt`** (item 2.4)
- **Estado.**
  - **Era:** o `EstadoT4` e as posições da tela viviam na Activity e se perdiam ao sair.
  - **Passou a ser:** ficam num objeto do processo (`MemoriaT4`): capturas, voltas, luzes, volumes, a aba aberta, o controle da captura, o deck do jog, a lista de luzes e onde ela parou. Ao voltar, o relatório registra "estado retomado" com as contagens.
- **Captura sem armadilha.**
  - "Confirmar e gravar" é verde, em negrito, maior e com o dobro da largura dos outros botões.
  - Se chegaram mensagens e o usuário sai do passo por "Anterior", "Pular", "Próximo pendente" ou por outra aba, aparece uma faixa vermelha: "PLAY/PAUSE · deck 1 NÃO foi gravado. Chegaram N mensagens e você saiu por "Pular" sem tocar em Confirmar".
    - A faixa vem com uma mensagem rápida na tela e uma linha `NAO gravado` no relatório.
    - "Voltar e confirmar" volta ao passo com as mensagens que tinham chegado: basta confirmar.
    - "Seguir sem gravar" fecha a faixa.
  - "Pular" sem mensagens continua só registrando "pulado".
- **Toque do jog:** o passo "Jog (toque no topo)" usa `classificarToque()`. A tela lista todas as fontes que chegaram, e todas entram no registro.
- **Luzes.**
  - **Era:**
    - frase curta com os bytes;
    - botão sem captura usava o número da hipótese, ou ficava de fora;
    - a luz acesa ficava acesa ao recomeçar ou sair.
  - **Passou a ser:**
    - **Frase inteira**, por exemplo: "A Bancada mandou acender a luz do botão PLAY/PAUSE, no deck 1, lado esquerdo (mensagem 90 0B 7F). Olhe o botão: a luz acendeu?". Os botões de resposta dizem "Sim, acendeu" e "Não acendeu".
      - Onde fica: deck 1 é o lado esquerdo, deck 2 o lado direito, e o mixer pelo canal ou ao centro. É uma escolha local de texto.
    - **Botão sem captura:**
      - A fase nova `CAPTURAR` pede "Aperte e solte PLAY/PAUSE, no deck 1, lado esquerdo".
      - Quando chegam o liga e o desliga, ou só o liga e nada mais em 0,7 s, a captura é gravada como captura de verdade. Ela vale também para a aba Captura e para o mapa, e o relatório marca "(no passo das luzes)". Depois o passo segue para o teste da luz.
      - Se o que chegou não é botão, a tela diz e pede de novo.
    - **Hipótese:** só na luz de nível, como antes. O código de botão deixou de chamar `Hipoteses.luzBotao`.
    - **Apagar ao sair:**
      - A luz que a Bancada deixou acesa é apagada ao recomeçar a lista, ao pular, ao trocar de aba, ao sair da tela e ao fechar.
      - Uma varredura de nível em andamento é cancelada e apagada.
      - Ao voltar no meio de um botão, ele acende de novo.
- **Por quê:** os itens de 2.4. O que o T4 mede não mudou: o mesmo classificador nos mesmos passos, o mesmo mapa e as mesmas respostas.

**`t5/T5Activity.kt`** (item 2.6)
- **Sair da tela.**
  - **Era:** só o `onDestroy` fechava a saída. Ir para o início do Android ou abrir o seletor deixava o som tocando.
  - **Passou a ser:**
    - No `onPause`, um esforço em andamento é cancelado, os dois decks param e a saída fecha. O relatório registra "saida fechada: saiu da tela".
    - No `onResume`, a saída reabre; as faixas continuam no motor, porque `descarregarTudo` só é chamado no `onDestroy`.
    - Na primeira abertura, a saída só abre se a tela estiver visível quando o motor ficar pronto.
- **Modo visível.**
  - **Era:** uma lista suspensa.
  - **Passou a ser:** três botões lado a lado por deck (Desligado, Bungee, Signalsmith). O escolhido fica em azul, com texto branco e em negrito.
- **Desligado se explica.**
  - Abaixo dos botões: "Desligado: velocidade normal, sem key lock.", ou, nas bibliotecas, "key lock ligado; o andamento muda a velocidade sem mudar o tom".
  - O andamento aparece como "sem efeito no Desligado (toca em velocidade normal)". O motor já ignorava o andamento nesse modo (`motor.cpp`).
  - No esforço em Desligado, o texto fixa "velocidade normal, andamento sem efeito", sem porcentagens variando. O motor continua recebendo a varredura, como antes, então a medição não muda.
- **Esforço.**
  - Enquanto roda, uma faixa laranja em destaque: "TESTE DE ESFORÇO EM ANDAMENTO · Bungee · 23 de 60 s".
  - O botão "Cancelar esforço" registra `esforco <modo>: cancelado (<motivo>) aos N s, sem resultado` e devolve os controles. A parte comum com o fim normal virou `devolverControles()`.
  - Aviso fixo acima dos botões: "o deck A sai no master e o deck B só no fone".
- **Nota de ouvido.** Uma biblioteca por linha: nome em negrito com largura fixa, a nota, um campo de texto largo de 2 a 5 linhas e "Gravar nota". As quebras de linha viram espaço no relatório, para cada nota caber numa linha.
- **Por quê:** os itens de 2.6. O que o T5 mede não mudou: o mesmo motor, a mesma varredura e os mesmos números.

### Reversão

Os extras são estes:
- o objeto `Nascimento` e o botão "Reiniciar a Bancada" (2.1);
- "Voltar e confirmar", que guarda as mensagens do passo não gravado (2.4);
- a contagem do Choreographer e os vsyncs distintos (2.5).

Cada um está contido no próprio arquivo, e reverter é desfazer o trecho. O código anterior desta rodada não está no git (a pasta `spikes/bancada/` ainda não foi commitada). Por isso, a referência para comparar é este relatório.
