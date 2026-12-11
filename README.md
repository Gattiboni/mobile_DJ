# mobile_DJ

App Android de uso pessoal para tocar com a Pioneer DDJ-SB3 ligada ao Galaxy Tab S11 Ultra, lendo as faixas de um pendrive exportado pelo Serato. Dois decks, mixer, biblioteca só de leitura. Instalado por APK direto no tablet, sem loja e sem conectividade.

Repositório privado: o projeto lê formatos e conversa com equipamento de terceiros (Serato, Pioneer DJ), e a situação de marca e de direito autoral ainda não foi examinada.

## Estado em 11/12/2026

| Frente | Situação |
|---|---|
| Fase de testes | Fechada em 08/12, sem trava. Hardware, energia, MIDI, pendrive e os 4 canais de áudio provados no equipamento real (tabela abaixo) |
| Escopo do MVP | Fechado em 08/12: [`docs/ESCOPO.md`](docs/ESCOPO.md), 32 funções com código, roadmap em ordem e o que fica fora (D10) |
| Código do app | Primeira versão tocando no tablet em 11/12 (D36): sete módulos na raiz, 331 testes de JVM, dois decks mixados com a SB3 e o pendrive. Relatório do Codinho com de-para pelas 33 funções em [`RELATORIO_CODINHO.md`](RELATORIO_CODINHO.md) |
| Mock da tela | Aprovado em 09/12 (D17): [`docs/mobile_DJ_mock_v0.1.html`](docs/mobile_DJ_mock_v0.1.html), com memorial de cada função, esquema da controladora e lista de consulta |
| Pesquisa de insumos | Fechada em 09/12: [`docs/INSUMOS.md`](docs/INSUMOS.md) e as decisões D18 a D23. Biblioteca lida do banco do Serato com leitor próprio, pendrive por chave única, tom em Camelot, decodificação pelo Android, key lock a decidir no teste |
| Plano | [`docs/PLANO.md`](docs/PLANO.md) (D16). Etapas 0 a 4 e a rodada única do app fechadas. Em curso: o pente-fino, com o Alan tocando uma a duas horas seguidas |
| Contrato de dados | Versão 1.1, de 11/12: [`docs/CONTRATO.md`](docs/CONTRATO.md), a fonte das instruções do Codinho. A 1.0 foi aceita em 11/12 (D34); a 1.1 traz o que o primeiro teste no tablet mudou (D37, D38) |
| Latência de áudio | Medida em 09/12: cerca de 150 ms em 4 canais, sem caminho rápido do Android. Aceita pelo Alan; driver USB próprio no fim do roadmap (D24) |
| Bancada de testes | Fechada em 11/12 (D25 a D32): biblioteca e grid lidos do pendrive pelo app, onda a 118 quadros por segundo, mapa MIDI capturado com as luzes, key lock com dois decks. Signalsmith escolhida; correção de grid só em mp3. Resultados em [`docs/INSUMOS.md`](docs/INSUMOS.md), seção 13 |
| Ambiente | Android Studio, SDK, NDK e CMake instalados; tablet com depuração liberada para este computador |
| Prazo | Primeiro uso previsto para perto de 20/01/2027 |

O porquê de cada escolha está em [`docs/DECISION_LOG.md`](docs/DECISION_LOG.md); a história da fase de testes, em [`docs/CHANGELOG.md`](docs/CHANGELOG.md).

## O que o app faz

A lista completa, função por função, com o controle da SB3 e o elemento de tela de cada uma, está em [`docs/ESCOPO.md`](docs/ESCOPO.md). Em resumo (D01, revisada pela D10):

- Dois decks, deck 1 em cima e deck 2 embaixo, cada um com a sua onda horizontal em três bandas de cor.
- Por deck: play, cue, sync, pitch em ±8%, key lock e auto loop. Jog para ajuste fino e para busca.
- Mixer inteiro: trim, equalização de três bandas, filtro, faders, crossfader, pré-escuta no fone.
- Biblioteca só de leitura: os crates do pendrive do Serato, com Song, Key, BPM, Artist, Length, Comment e Album, ordenáveis pelo cabeçalho.
- Tela única, escura, sem configurações.

No roadmap, nesta ordem: Channel FX, unidades FX1 e FX2, loop manual, busca por texto. Fora: pads, Shift, scratch, decks 3 e 4, loja, conta, rede, streaming, gerenciamento de biblioteca.

O Alan toca por tom, de ouvido, sem cue points, com key lock ligado, e usa o comentário da faixa como etiqueta.

## Hardware validado

| Item | O que foi provado | Como |
|---|---|---|
| Tablet | Galaxy Tab S11 Ultra (SM-X930), Android 17, API 37 | `adb shell getprop` |
| DDJ-SB3 | Áudio e MIDI no padrão USB, sem driver do fabricante (VID 2B73, PID 0019) | Leitura dos dispositivos no Windows: áudio pelo `usbaudio` genérico e porta MIDI "DDJ-SB3 [0]" |
| MIDI | Entrada e saída reconhecidas pelo Android; todo controle do painel gera mensagem | Monitor MIDI no tablet, 4.147 mensagens |
| Energia | O tablet alimenta e comanda a SB3 pelo hub, sem carregador | Notificação "Charging connected device via USB"; som no master e no fone |
| Áudio | 4 canais independentes em 44.100 Hz: canais 0 e 1 no master (RCA), canais 2 e 3 no fone | APK de teste: tom de 220 Hz só na caixa, tom de 880 Hz só no fone, sem vazamento |
| Latência | Cerca de 150 ms em 4 canais e cerca de 70 ms em 2, pelo caminho padrão do Android; modo exclusivo e baixa latência negados | APK de teste de 09/12: clique disparado pelo CUE da SB3, números lidos do log do tablet |
| Formatos de áudio | PCM de 16 bits, 24 bits e float; a placa só aceita 44.100 Hz | `dumpsys audio` |
| Pendrive | Lido junto com a SB3 no mesmo hub, sem queda de áudio | Faixa tocada do pendrive com a SB3 em uso |
| Luzes da SB3 | O app acende e apaga 15 botões e move as duas escadas de nível; 1/2X e 2X não têm luz | Bancada, T4, em 10 e 11/12 |
| Mapa MIDI | 41 controles capturados na controladora; MASTER LEVEL e HEADPHONES LEVEL agem na placa, sem o app | Bancada, T4: `spikes/bancada/resultados/t4_mapa_2026-12-10.json` |
| Pendrive lido pelo app | 587 faixas e 35 crates em cerca de 150 ms, com a chave única; grid lido dos 587 arquivos | Bancada, T2 |
| Onda | Duas ondas em três bandas a 118 quadros por segundo, sem falha de áudio | Bancada, T3 |
| Key lock | Dois decks a ±8% com cerca de 6% do tempo de processamento disponível | Bancada, T5 |
| Bateria | Cerca de 2h30 com hub e SB3 ligados e o tablet em 86%, sem o app. Com o app tocando: de 59% para 49% em 45 minutos | Observação do Alan, e leitura única do sistema em 11/12, com tela ligada e adb por Wi-Fi: falta medir num uso longo |

## Regras de montagem

- **Nada na porta USB-C (Power Delivery) do hub.** O hub atual (Lotus, 7 em 1) repassa a energia do carregador para o tablet; os dois renegociam quem manda na conexão e a SB3 cai ou volta sem áudio. Sem carregador, o tablet alimenta a SB3 e tudo fica estável (D03).
- **A tela "USB controlled by" do tablet engana.** Ela mostra "Connected device" tanto no estado que funciona quanto no que falha. O sinal que vale é a notificação: "Charging connected device via USB".
- **Ordem de ligação:** hub no tablet, depois a SB3 no hub, depois o pendrive.

## Ambiente

| Peça | Versão ou local |
|---|---|
| Android Studio | Rabbit 3, 2026.2.3, em `C:\Program Files\Android\Android Studio` |
| Android SDK | `C:\Android\Sdk`: plataforma android-37.0, build-tools 36.0.0 |
| NDK e CMake | NDK 30.0.16248370, CMake 4.1.2 |
| Java | JDK 17.0.17 (Temurin) |
| Repositório | `C:\mobile_DJ`, um só para código e documentação |

SDK e repositório ficam em caminho sem espaço: o NDK falha quando o caminho tem espaço, e a pasta de usuário do Windows desta máquina tem (D08).

**Depuração sem fio.** O pareamento por código e por QR falhou três vezes nesta rede. O que funciona: ligar o tablet no computador por cabo com a Depuração USB ativa, rodar `adb tcpip 5555` e depois `adb connect <IP do tablet>:5555`, aceitar a autorização no tablet e tirar o cabo. O vínculo cai quando o tablet reinicia e o procedimento se repete.

## Estrutura

| Caminho | O que guarda |
|---|---|
| `README.md` | Este arquivo: estado, escopo, hardware validado, ambiente e regras |
| `docs/CHANGELOG.md` | O que aconteceu em cada rodada, mais novo em cima |
| `docs/DECISION_LOG.md` | Decisões numeradas, com contexto, alternativas, racional e relações |
| `docs/ESCOPO.md` | Escopo do MVP: lista de funções com código, roadmap e o que fica fora. Lista de consulta do mock e do contrato de dados |
| `docs/CONTRATO.md` | Contrato de dados: módulos, dados, interfaces, mapa MIDI e o comportamento de cada função. Fonte das instruções do Codinho |
| `docs/PLANO.md` | Sequência de trabalho em checklist, etapa por etapa, com quem faz cada passo |
| `docs/mobile_DJ_mock_v0.1.html` | Mock aprovado da tela, standalone. Referência visual do Codinho, junto com o contrato de dados |
| `docs/INSUMOS.md` | Pesquisa de insumos: o que o pendrive mostrou, bibliotecas, licenças, riscos e a pergunta que cada teste responde |
| `spikes/` | Código de teste, uma pasta por teste (D14). `sb3-4ch` é o teste dos 4 canais de 08/12; `sb3-latencia`, o de latência de 09/12; `bancada` é o projeto Gradle com os testes T2 a T5, mantido como laboratório (D25), com os relatórios de cada sessão em `bancada/resultados` |
| `instrucoes/` | Instruções do Codinho da rodada em curso. Fora do Git e apagadas no fechamento (D31) |
| `graphify-out/` | Grafo do código, gerado pelo graphify no fechamento de cada rodada (D33). Entram no Git o relatório, o grafo e o HTML |
| `.graphifyignore` | Escopo do grafo: o que fica de fora além do `.gitignore` |
| `.gitignore` | Deixa de fora saída de build, APKs gerados, chaves de assinatura e arquivos locais |

O app é um projeto Gradle na raiz, com sete módulos e fronteira imposta pelo compilador (contrato, seção 2):

| Caminho | O que guarda |
|---|---|
| `biblioteca/` | Leitura do pendrive do Serato: banco, crates, grid, Camelot, ordenação. Kotlin puro |
| `controle/` | As regras de DJ: decks, cue, loop, sync, mixer lógico, luzes desejadas. Kotlin puro. O único que decide |
| `faixa/` | Carga da faixa: decodificação, conversão para 44.100 Hz, análise da onda, correção do grid |
| `motor/` | Áudio em tempo real, em C++: dois decks, key lock, mixer, medidores, saída de 4 canais. O único que toca |
| `midi/` | Conversa com a SB3: mensagens viram eventos, luzes desejadas viram mensagens. Os números da controladora ficam só em `MapaSb3.kt` |
| `tela/` | A tela única, em Views e Canvas |
| `app/` | Junção: ciclo de vida, acesso a arquivos, reinício, dispositivos que entram e saem |
| `RELATORIO_CODINHO.md` | Relatório da rodada única e das correções, com o de-para pelas 33 funções |
| `THIRD_PARTY.md` | Código de terceiros e licenças |

Para compilar: `gradlew assembleDebug`, com o APK em `app/build/outputs/apk/debug/`. Para testar no computador: `gradlew test`.

## Regras

- Um passo por vez. Um arquivo completo por vez.
- Hardware e acesso externo são testados antes de qualquer desenho que dependa deles (D02).
- Referência técnica só em fonte pública ou open source; nenhum app comercial é descompilado (D07).
- Documentação (decision log, changelog, este README) no fim da rodada, quando o Alan chamar. Commit depois da documentação, feito pelo Alan. Agente de código nunca faz commit na `main`.
- A `main` é a linha única. Com agentes, cada um trabalha no seu branch e a entrada na `main` é por PR, com merge do Alan (D35). O PR só entra depois de o app tocar no tablet, instalado do próprio branch (D39).
- Ambiente: VS Code com o Codinho para escrever, Android Studio para rodar, ler log e depurar (D13).
- Instrução do Codinho: gravada em `instrucoes/`, entregue com um de-para contra os princípios e o plano; no retorno, auditoria por de-para em código novo e diff em código alterado (D31).

## Pendências

- Pente-fino: o Alan toca uma a duas horas seguidas e reporta; a fila das correções 2 está no plano.
- Com outro app segurando a porta MIDI da SB3 (a Bancada aberta atrás, por exemplo), o app fica sem luzes e sem aviso. Fechar a Bancada antes de abrir o app, até a correção.
- Mixer e loop sem teste com sinal sintético no computador, que o contrato pede: a máquina não tem compilador C++ para Windows.
- Ordem dos crates no app contra a do Serato: falta conferir.
- Tempo de conversão do r8brain no tablet: falta medir (D34).
- Correção do grid em mp3: cerca de 30 ms medidos numa faixa de 44,1 kHz. Confirmar com mais faixas, de ouvido com dois decks em sync, e em 48 kHz (D30).
- Tempo de carga de 2 a 14 s por faixa, com variação sem explicação. Aceito; acelerar está no roadmap (D32).
- Orca: ainda por decidir (D13). O fluxo de branch por agente e PR único já vale (D35).
- Hub alimentado de verdade, para tocar com o tablet carregando; compra e teste antes de 20/01/2027 (D03).
- Bateria com o app rodando: uma leitura de 45 minutos em 11/12, cerca de 13% por hora. Falta um uso longo.
- Palco: a estreia prevista é num barco. Sol na tela, maresia e energia entram no teste da etapa 8.
- O efeito espacial da Samsung (Spatial Audio) liga sozinho para a SB3 no áudio comum do sistema. Os testes pedem que ele fique fora e os canais saem separados; falta confirmar que foi o pedido que resolveu.
- Formato do grid do Serato não é publicado pelo fabricante: a leitura se apoia em documentação da comunidade (D06).
- Pareamento sem fio definitivo; suspeita de bloqueio pelo antivírus, não confirmada.

## Fontes

- [Serato: Temporary Cue](https://support.serato.com/hc/en-us/articles/233435527-Temporary-Cue)
- [djay para Android: controladoras suportadas](https://help.algoriddim.com/user-manual/djay-android/hardware/connecting)
- [Fórum da Algoriddim: pré-escuta no fone em aparelhos Android](https://community.algoriddim.com/t/pre-cue-headphones-doesn-t-work-on-android-10-usb-c-with-djay-3-0-4-and-reloop-mixtour/13260?page=4)
- [Mixxx, código aberto](https://github.com/mixxxdj/mixxx)
- [OneLibrary, anúncio da AlphaTheta](https://alphatheta.com/en/information/dj-brands-unite-to-launch-onelibrary/)
