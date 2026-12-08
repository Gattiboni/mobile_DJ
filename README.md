# mobile_DJ

App Android de uso pessoal para tocar com a Pioneer DDJ-SB3 ligada ao Galaxy Tab S11 Ultra, lendo as faixas de um pendrive exportado pelo Serato. Dois decks, mixer, eco e reverb, biblioteca só de leitura. Instalado por APK direto no tablet, sem loja e sem conectividade.

Repositório privado: o projeto lê formatos e conversa com equipamento de terceiros (Serato, Pioneer DJ), e a situação de marca e de direito autoral ainda não foi examinada.

## Estado em 08/12/2026

| Frente | Situação |
|---|---|
| Fase de testes | Fechada em 08/12, sem trava. Hardware, energia, MIDI, pendrive e os 4 canais de áudio provados no equipamento real (tabela abaixo) |
| Código do app | Nada escrito. O único código que existe é o APK de teste dos 4 canais, fora deste repositório |
| Requisitos, plano e arquitetura | Próxima rodada |
| Ambiente | Android Studio, SDK, NDK e CMake instalados; tablet com depuração liberada para este computador |
| Prazo | Primeiro uso previsto para perto de 20/01/2027 |

O porquê de cada escolha está em [`docs/DECISION_LOG.md`](docs/DECISION_LOG.md); a história da fase de testes, em [`docs/CHANGELOG.md`](docs/CHANGELOG.md).

## O que o app faz

Escopo fechado pelo Alan em 14/11 (D01):

- Duas faixas de onda horizontais no topo, deck A e deck B. Só dois canais.
- Tudo que a DDJ-SB3 comanda responde no app: ajuste de BPM, sync e o resto do painel. A lista controle a controle sai do levantamento de requisitos.
- Dois efeitos, eco e reverb, na tela e na controladora.
- Biblioteca só de leitura: as playlists (crates) e as faixas do pendrive que estiver conectado, com comentário, tom e BPM de cada faixa.
- Visual escuro, padrão de mercado.

Fora do escopo: loja, conta, rede, streaming, mais de dois decks, edição ou gerenciamento de biblioteca.

O Alan toca por tom, sem cue points, e usa o comentário da faixa como etiqueta. O que aparece na tela de seleção de faixa será definido por ele na rodada de interface.

## Hardware validado

| Item | O que foi provado | Como |
|---|---|---|
| Tablet | Galaxy Tab S11 Ultra (SM-X930), Android 17, API 37 | `adb shell getprop` |
| DDJ-SB3 | Áudio e MIDI no padrão USB, sem driver do fabricante (VID 2B73, PID 0019) | Leitura dos dispositivos no Windows: áudio pelo `usbaudio` genérico e porta MIDI "DDJ-SB3 [0]" |
| MIDI | Entrada e saída reconhecidas pelo Android; todo controle do painel gera mensagem | Monitor MIDI no tablet, 4.147 mensagens |
| Energia | O tablet alimenta e comanda a SB3 pelo hub, sem carregador | Notificação "Charging connected device via USB"; som no master e no fone |
| Áudio | 4 canais independentes em 44.100 Hz: canais 0 e 1 no master (RCA), canais 2 e 3 no fone | APK de teste: tom de 220 Hz só na caixa, tom de 880 Hz só no fone, sem vazamento |
| Formatos de áudio | PCM de 16 bits, 24 bits e float; a placa só aceita 44.100 Hz | `dumpsys audio` |
| Pendrive | Lido junto com a SB3 no mesmo hub, sem queda de áudio | Faixa tocada do pendrive com a SB3 em uso |
| Bateria | Cerca de 2h30 com hub e SB3 ligados e o tablet em 86% | Observação do Alan, sem o app rodando: falta medir com o app |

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

A estrutura de código entra aqui junto com o primeiro esqueleto do app.

## Regras

- Um passo por vez. Um arquivo completo por vez.
- Hardware e acesso externo são testados antes de qualquer desenho que dependa deles (D02).
- Referência técnica só em fonte pública ou open source; nenhum app comercial é descompilado (D07).
- Documentação (decision log, changelog, este README) no fim da rodada, quando o Alan chamar. Commit depois da documentação, feito pelo Alan. Agente de código nunca faz commit.
- Trabalho direto na `main`.

## Pendências

- Levantamento de requisitos, plano e arquitetura: próxima rodada.
- Escolha do editor ou IDE em que o Alan vai acompanhar o código.
- Hub alimentado de verdade, para tocar com o tablet carregando; compra e teste antes de 20/01/2027 (D03).
- Conversão de taxa de amostragem para faixas em 48 kHz, já que a placa só aceita 44.100 Hz.
- O efeito espacial da Samsung (Spatial Audio) liga sozinho para a SB3 no áudio comum do sistema. O APK de teste pediu que ele ficasse fora e os canais saíram separados; falta confirmar que foi o pedido que resolveu.
- Leitura do pendrive pelo app: o canal de depuração não enxerga o volume USB (permissão do Android), então a pasta `_Serato_` do pendrive ainda não foi inspecionada e o app vai precisar de permissão própria de acesso.
- Formato do grid do Serato não é publicado pelo fabricante: a leitura se apoia em documentação da comunidade (D06).
- Pareamento sem fio definitivo; suspeita de bloqueio pelo antivírus, não confirmada.
- O APK de teste mora em `C:\dev\sb3-spike`, fora do repositório: decidir se entra aqui como registro ou se é apagado.
- Grafo do código (graphify) e `.gitignore`: entram com o primeiro código.

## Fontes

- [djay para Android: controladoras suportadas](https://help.algoriddim.com/user-manual/djay-android/hardware/connecting)
- [Fórum da Algoriddim: pré-escuta no fone em aparelhos Android](https://community.algoriddim.com/t/pre-cue-headphones-doesn-t-work-on-android-10-usb-c-with-djay-3-0-4-and-reloop-mixtour/13260?page=4)
- [Mixxx, código aberto](https://github.com/mixxxdj/mixxx)
- [OneLibrary, anúncio da AlphaTheta](https://alphatheta.com/en/information/dj-brands-unite-to-launch-onelibrary/)
