# Contrato de dados · mobile_DJ

Versão 1.1, de 11/12/2026. A 1.0 foi aceita pelo Alan em 11/12 (D34), com as sete decisões dele e as duas pesquisas que faltavam (sync e conversor de taxa), e fechou a etapa 4 do [`PLANO.md`](PLANO.md). A 1.1 traz o que o primeiro teste no tablet mudou (D37, D38) e o que a primeira implementação acrescentou aos dados.

Este é o documento que o Codinho e os agentes consultam. Ele diz o que cada módulo recebe, o que devolve e onde termina, e o que cada função do [`ESCOPO.md`](ESCOPO.md) faz em cada situação. O como é do agente. As decisões citadas como Dnn estão em [`DECISION_LOG.md`](DECISION_LOG.md); os números medidos, em [`INSUMOS.md`](INSUMOS.md), seção 13.

Marcações usadas no texto:

- **[A afinar]** é valor que só fecha de ouvido ou na mão, na etapa 5. Fica num lugar só do código, com nome.
- **[Extensão]** é ponto de extensão nomeado. Fica previsto na interface e sem implementação.

## 1. Vocabulário e unidades

| Termo | Significado |
|---|---|
| Quadro | Uma amostra de áudio de todos os canais. Dentro do app toda faixa tem 44.100 quadros por segundo |
| Posição | Lugar na faixa, em quadros, contado do primeiro quadro do áudio decodificado |
| Pedaço | O bloco que a saída de áudio pede por vez: 882 quadros, 20 ms |
| Andamento | Fator de velocidade do deck. 1,00 é a velocidade original |
| Pitch | A posição do fader TEMPO, em porcentagem: de 8% abaixo a 8% acima |
| BPM original | O BPM do grid do Serato |
| BPM atual | BPM original vezes o andamento do pitch ou do sync. O empurrão do jog fica fora (D37) |
| Grid | Posição da primeira batida e BPM, lidos do arquivo. Toda a biblioteca medida tem um marcador só; o leitor aceita vários |
| Nível | Valor de 0 a 1 de um controle contínuo, já convertido da mensagem MIDI |
| Latência da saída | O atraso que o Android informa entre entregar o áudio e ele soar. Medido entre 150 e 205 ms |

## 2. Módulos e fronteiras

Sete módulos Gradle. A fronteira é imposta pelo compilador: um módulo só enxerga o que o outro publica.

| Módulo | Responsabilidade | Tipo | Depende de |
|---|---|---|---|
| `:biblioteca` | Ler o pendrive: banco, crates, grid. Tom em Camelot. Ordenação | Kotlin puro | nada |
| `:controle` | As regras de DJ: estados de deck, cue, loop, sync, mixer lógico, luzes desejadas | Kotlin puro | `:biblioteca` (só os tipos de faixa e grid) |
| `:faixa` | Carregar uma faixa: decodificar, converter para 44.100 Hz, analisar a onda, aplicar a correção do grid | Android | `:biblioteca`, `:motor` |
| `:motor` | Áudio em tempo real, nativo: dois decks, key lock, mixer, medidores, saída de 4 canais | Android e C++ | nada |
| `:midi` | Falar com a SB3: mensagens que chegam viram eventos; luzes desejadas viram mensagens | Android | `:controle` (só os tipos de evento e de luz) |
| `:tela` | Desenhar o estado e recolher toques | Android | `:controle`, `:biblioteca` |
| `:app` | Juntar tudo: ciclo de vida, acesso a arquivos, reinício (D28), dispositivos que entram e saem | Android | todos |

Regras de fronteira:

1. Só o `:controle` decide. Tela e MIDI mandam eventos para ele e leem o estado que ele publica. Nenhum dos dois fala com o motor.
2. Só o `:motor` toca áudio. Ele não conhece Serato, MIDI nem tela.
3. Só a `:biblioteca` conhece o formato do Serato. Ela fica atrás de uma fonte de biblioteca plugável (D06). **[Extensão]** outra fonte, como a do rekordbox.
4. O `:controle` e a `:biblioteca` rodam e são testados no computador, sem tablet.
5. Nenhum módulo escreve no pendrive.

Pacote base: `dev.gattiboni.mobiledj`. Projeto Gradle na raiz do repositório; `spikes/` continua à parte. Android 16 como mínimo (API 36), alvo 37, só `arm64-v8a`. Interface por Views e Canvas (D29). Saída de áudio por AAudio direto.

### Linhas de execução

| Linha | Quem roda nela | Regra |
|---|---|---|
| Áudio | O preenchimento do `:motor` | Tempo real. Sem trava, sem alocação, sem log, sem chamada ao Kotlin |
| Controle | Todo o `:controle` | Uma linha só, em fila. Eventos entram em ordem e cada um é tratado inteiro antes do próximo |
| Carga | `:faixa` e leitura da `:biblioteca` | Trabalho pesado, com progresso |
| Tela | `:tela` | Só desenha e recolhe toque |

O controle fala com o áudio por parâmetros atômicos e por troca de ponteiro com aperto de mão, no padrão provado no motor da bancada (`spikes/bancada/app/src/main/cpp/t5/motor.cpp`). Faixa só é liberada da memória depois que o áudio confirma que largou dela.

## 3. Dados

### 3.1 Da biblioteca

**Faixa da biblioteca.** Caminho relativo à raiz do pendrive, título, artista, álbum, tom original, tom em Camelot, BPM do banco, duração, comentário, formato (mp3 ou m4a). Campo ausente é vazio.

**Crate.** Nome e lista de caminhos, na ordem do Serato.

**Grid.** Lista de marcadores: posição em segundos e, no último, o BPM. Vazio quando o arquivo não traz grid ou traz a marca vazia.

**Biblioteca lida.** Volume de origem, faixas, crates, e as contagens de leitura (faixas, crates, registros pulados).

### 3.2 Da carga

**Faixa carregada.** O que um deck precisa para tocar e a tela para desenhar:

| Campo | Conteúdo |
|---|---|
| Áudio | Estéreo, 16 bits, 44.100 Hz, em memória nativa (D32) |
| Grid do deck | Primeira batida em quadros e BPM, já com a correção do formato (D30). Ausente se a faixa não tem grid |
| Onda detalhada | Três séries de amplitude (grave, médio, agudo), 735 colunas por segundo, cortes em 200 e 2.000 Hz |
| Visão geral | Uma série de amplitude com número fixo de colunas para a faixa inteira |
| Dados | A faixa da biblioteca correspondente |

Correção do grid (D30): m4a sem correção; mp3 com uma correção fixa em milissegundos **[A afinar]**, partindo de 30 ms em 44.100 Hz.

### 3.3 Estado publicado pelo controle

O controle publica um retrato imutável a cada mudança. Tela e MIDI só leem.

**Estado de um deck.**

| Campo | Valores |
|---|---|
| Situação | vazio, carregando (com progresso), pausado, tocando, prévia de cue (tocando com o CUE seguro) |
| Faixa | Dados da faixa carregada, ou nada |
| Tem grid | sim ou não |
| Ponto de cue | Posição em quadros |
| Loop | desligado ou ligado; início em quadros; tamanho em batidas |
| Tamanho do loop escolhido | De 1/8 a 32 batidas, em potências de 2. Vale mesmo com o loop desligado |
| Pitch | Porcentagem, de 8 abaixo a 8 acima |
| Andamento efetivo | Fator realmente aplicado: pitch ou sync, mais o empurrão do jog |
| Key lock | ligado ou desligado |
| Sync | desligado ou ligado. Ligado, o deck segue o BPM do outro deck |
| BPM atual | BPM original vezes o andamento base, que é o do pitch ou o do sync, sem o empurrão do jog (D37). É o número que a tela mostra, e ele fica parado enquanto o jog gira. Ausente sem grid |

A posição de reprodução não faz parte do retrato. A tela lê a posição direto do motor, a cada quadro (seção 4.4).

**Estado do mixer.** Por canal: trim, HI, MID, LOW, filtro, fader, pré-escuta ligada ou não. Geral: crossfader, master no fone ligado ou não.

**Estado do app.** SB3 presente como áudio, SB3 presente como MIDI, pendrive lido (nome do volume) ou não, acesso a arquivos concedido ou não, falhas de áudio acumuladas, linha selecionada na tabela, crate aberto, ordenação. Desde a 1.1: as linhas da tabela já filtradas e ordenadas, escolhendo volume, lendo volume, pode tirar o pendrive, e o aviso corrente com um número que só cresce.

### 3.4 Eventos que entram no controle

Todo evento traz a origem (SB3 ou tela) e o instante.

| Família | Eventos |
|---|---|
| Deck | PLAY apertado; CUE apertado e CUE solto; SYNC apertado; KEY LOCK apertado; AUTO LOOP apertado; 1/2X apertado; 2X apertado; LOAD apertado; pitch mudou (nível); jog girou (passos, com sinal); toque na visão geral (fração da faixa) |
| Mixer | trim, HI, MID, LOW, filtro, fader mudou (canal e nível); crossfader mudou; CUE de fone apertado (canal); MASTER CUE apertado |
| Biblioteca | BROWSE girou (passos, com sinal); linha tocada; cabeçalho tocado; crate tocado; pendrive escolhido; Carregar A ou B tocado |
| Sistema | SB3 entrou ou saiu; pendrive entrou ou saiu; carga terminou, com a faixa carregada ou com o erro; falha de áudio |

**Acréscimos da primeira implementação (1.1).** Vieram do código e ficam valendo:

- **Tique.** Evento periódico mandado pelo `:app`, cerca de 30 vezes por segundo. Dele dependem a escada de nível, o fim de faixa, a volta do empurrão do jog a zero e o PLAY piscando. As falhas de áudio são lidas do motor nesse tique; o evento "falha de áudio" da tabela deixou de existir.
- **Eventos novos.** Carga progrediu; toque no indicador de sync (o "Desligar" da DK-03); primeiro plano mudou (regra da seção 4.6); leitura da biblioteca terminou.
- **LOAD e "Carregar A ou B"** são um evento só; a origem diz quem mandou.
- **Carga com número de pedido**, para o controle descartar resposta velha e liberar o áudio dela.
- **Duração da faixa em segundos**, como número, para a coluna Length ordenar certo. Faixa sem duração no banco recebe a duração medida no áudio ao ser carregada.
- **Posse do áudio nativo.** É do motor depois de instalado. Áudio que nunca foi instalado é liberado pelo controle.
- **Duas portas a mais no controle.** A da biblioteca, para a leitura na linha de carga, e a do sistema, para abrir as telas do Android do acesso a arquivos e do armazenamento.

### 3.5 Luzes desejadas

O controle publica, junto do estado, o conjunto de luzes: para cada botão com luz, acesa ou apagada; para cada canal, o nível de 0 a 1 da escada. O `:midi` manda só o que mudou e reenvia tudo quando a SB3 entra. Desde a 1.1: sempre que o app passa a falar com a SB3 (abertura, reinício da D28, volta à frente, SB3 que entra), todas as luzes saem com o valor desejado naquele instante, inclusive as apagadas, e nada é presumido sobre o que a SB3 tinha antes. Ao sair, o app apaga todas e guarda as desejadas para a volta.

| Luz | Acesa quando |
|---|---|
| PLAY | O deck está tocando. Pisca com faixa carregada e pausada **[A afinar]** |
| CUE | O deck está parado no ponto de cue, ou em prévia de cue |
| SYNC | Sync ligado |
| KEY LOCK | Key lock ligado |
| AUTO LOOP | Loop ligado |
| LOAD | Enquanto a faixa carrega naquele deck |
| CUE de fone, por canal | Pré-escuta do canal ligada |
| MASTER CUE | Master no fone ligado |
| Escada de nível, por canal | Nível do canal depois da equalização e antes do fader |

1/2X e 2X não têm luz (D27).

## 4. Interfaces

### 4.1 `:biblioteca`

| Operação | Entrada | Saída |
|---|---|---|
| Achar bibliotecas | Lista de raízes de volume | Para cada raiz, se tem biblioteca do Serato |
| Ler biblioteca | Raiz de um volume | Biblioteca lida |
| Ler grid | Caminho de um arquivo | Grid |
| Converter tom | Texto do tom | Camelot, ou o texto original se estiver fora da tabela |
| Ordenar | Lista de faixas, coluna, sentido | Lista ordenada. Coluna Key em ordem Camelot (D20) |

Origem do código: os leitores da bancada (`spikes/bancada/.../t2/`), que leram 587 arquivos sem erro. Migram para cá com os testes. Arquivo truncado ou campo desconhecido é pulado e contado, sem derrubar a leitura.

### 4.2 `:faixa`

| Operação | Entrada | Saída |
|---|---|---|
| Carregar | Caminho absoluto e a faixa da biblioteca | Progresso de 0 a 1 e, no fim, a faixa carregada ou um erro com motivo |
| Cancelar | A carga em curso | Nada fica na memória |

Passos internos, nesta ordem: decodificar pelo Android (D21); converter para 44.100 Hz se o arquivo estiver em outra taxa; copiar para memória nativa; analisar a onda; ler o grid e aplicar a correção.

Conversor de taxa: r8brain-free-src, licença MIT, trazido na compilação e preso a commit, como as bibliotecas da bancada (D25). É feito para conversão fora do tempo real, compila com um arquivo só e traz a própria FFT. O tempo de conversão de uma faixa de 6 minutos no tablet é medido na etapa 5; se passar do aceitável, a reserva é o conversor do Oboe (Apache 2.0), que é uma pasta independente e sem dependências.

Tempo de carga medido: de 4 a 16 segundos para uma faixa de 6 minutos, aceito (D32). **[Extensão]** tocar enquanto o resto decodifica.

### 4.3 `:motor`

Tudo o que o controle pede ao motor é um destes comandos. Cada um vale a partir do pedaço seguinte.

| Comando | Parâmetros |
|---|---|
| Abrir e fechar a saída | Dispositivo de áudio |
| Instalar faixa no deck | Deck, faixa carregada |
| Tirar a faixa do deck | Deck |
| Tocar, pausar | Deck |
| Ir para | Deck, posição em quadros |
| Andamento | Deck, fator |
| Key lock | Deck, ligado ou não |
| Loop | Deck, ligado ou não, início e fim em quadros |
| Mixer do canal | Canal, trim, HI, MID, LOW, filtro, fader |
| Crossfader | Nível |
| Fone | Pré-escuta do canal 1, do canal 2, master no fone |

O que o motor informa, lido sem travar o áudio:

| Leitura | Para quem |
|---|---|
| Posição de cada deck em quadros, com o instante em que foi medida | Tela (onda e relógio) e controle (cue, loop, fim de faixa) |
| Latência da saída | Tela |
| Nível de cada canal | Controle, para as escadas de luz |
| Falhas de áudio acumuladas | Controle |
| Fim de faixa em cada deck | Controle |

**Caminho do som em cada deck:** faixa → andamento (com ou sem key lock) → trim → equalização → filtro → [ponto de pré-escuta e de medição de nível] → fader → crossfader → master.

**Saída de 4 canais (D05):** canais 0 e 1 levam o master. Canais 2 e 3 levam o fone: a soma das pré-escutas ligadas e, com o MASTER CUE ligado, também o master.

**Key lock (D26):** ligado, o andamento passa pela Signalsmith Stretch, e o tom fica parado. Desligado, a faixa é lida mais rápido ou mais devagar, e o tom acompanha. Com o key lock ligado e o andamento em exatamente 1,00 o som continua passando pela biblioteca, para o pitch entrar e sair sem salto de 120 ms. Ao dar play ou pular para outro ponto, o motor prepara a biblioteca com o áudio que vem a seguir, para o som não sair 120 ms atrasado; isso é conferido na etapa 5. O que sobra do atraso próprio aparece só na resposta ao pitch e ao jog. **[Extensão]** outra biblioteca atrás da mesma interface de esticador.

**Valores do mixer [A afinar]:**

| Controle | Partida |
|---|---|
| TRIM | No meio, sem ganho. No máximo, 12 dB acima. No mínimo, silêncio |
| HI, MID, LOW | No meio, sem alteração. No máximo, 6 dB acima. No mínimo, corte total da banda |
| FILTER | No meio, desligado. Para a esquerda, passa-baixa que fecha até perto de 100 Hz. Para a direita, passa-alta que sobe até perto de 10 kHz |
| Fader de canal | De silêncio a volume cheio |
| Crossfader | Curva suave, sem queda de volume no meio |
| Master | Limitador simples, para a soma dos dois decks não estourar |

Toda mudança de ganho é suavizada dentro do pedaço, para não estalar.

**[Extensão]** efeitos por canal e unidades FX (itens 1 e 2 do roadmap) entram no caminho do som depois do filtro.

### 4.4 `:tela`

Lê o retrato do controle e, a cada quadro, a posição dos dois decks. A posição vem por uma porta só de leitura que o `:controle` define e o `:motor` cumpre, ligada pelo `:app`: a tela continua sem depender do motor. Manda ao controle os eventos de toque da seção 3.4.

- Disposição, cores e proporções: as do mock aprovado (D17), `docs/mobile_DJ_mock_v0.1.html`.
- Onda detalhada (TL-02): desenhada na posição de reprodução menos a latência da saída (D29). Movimento contínuo entre leituras, interpolado pelo relógio. Zoom fixo de 16 batidas na largura, agulha no centro.
- Sem tela de configuração e sem controle de compensação (D12, D29).
- Origem do código: análise e desenho da onda da bancada (`spikes/bancada/.../t3/`), que rodaram a 118 quadros por segundo.

### 4.5 `:midi`

| Operação | Entrada | Saída |
|---|---|---|
| Ligar e desligar | A SB3 entrou ou saiu | Evento de sistema |
| Receber | Bytes da SB3 | Eventos da seção 3.4, com valores já convertidos |
| Acender | Conjunto de luzes desejadas | Mensagens para a SB3, só do que mudou |

O mapa é um dado, separado do código que o interpreta (D27). Origem: `spikes/bancada/resultados/t4_mapa_2026-12-10.json` e o relatório de luzes de 11/12.

**Mapa da DDJ-SB3.** O primeiro byte é o da mensagem como chega. Deck 1 usa `0x90` e `0xB0`; deck 2, `0x91` e `0xB1`; o mixer, `0x96` e `0xB6`.

| Controle | Mensagem | Tipo |
|---|---|---|
| PLAY, CUE, SYNC | Nota `0x0B`, `0x0C`, `0x58`, no deck | Botão: 127 aperta, 0 solta |
| KEY LOCK, AUTO LOOP, 1/2X, 2X | Nota `0x1A`, `0x14`, `0x12`, `0x13`, no deck | Botão |
| CUE de fone | Nota `0x54`, no deck | Botão |
| LOAD do deck 1 e do deck 2 | Nota `0x46` e `0x47`, no mixer | Botão |
| MASTER CUE | Nota `0x5B`, no mixer | Botão |
| TEMPO | Controles `0x00` e `0x20`, no deck | 14 bits |
| TRIM, HI, MID, LOW | Controles `0x04` e `0x24`, `0x07` e `0x27`, `0x0B` e `0x2B`, `0x0F` e `0x2F`, no deck | 14 bits |
| Fader de canal | Controles `0x13` e `0x33`, no deck | 14 bits |
| FILTER do canal 1 e do canal 2 | Controles `0x17` e `0x37`, `0x18` e `0x38`, no mixer | 14 bits |
| Crossfader | Controles `0x1F` e `0x3F`, no mixer | 14 bits |
| Jog pelo topo e pela borda | Controle `0x23` e `0x21`, no deck | Relativo em torno de `0x40`. Cerca de 800 passos por volta |
| BROWSE | Controle `0x40`, no mixer | Relativo: 1 para um lado, 127 para o outro |
| MASTER LEVEL, HEADPHONES LEVEL | Controles `0x08` e `0x28`, `0x0D` e `0x2D`, no mixer | Ignorados: agem na placa (D27) |

Luzes: a mesma nota do botão, com 127 para acender e 0 para apagar. Escada de nível: controle `0x02` no deck, de 0 a 127.

Em valores de 14 bits o primeiro controle é o grosso e o segundo o fino. O sentido de cada fader e de cada knob (qual ponta é o zero) é conferido na etapa 5. Topo e borda do jog fazem o mesmo no MVP.

### 4.6 `:app`

- Na abertura: confere o acesso a arquivos. Se o processo nasceu sem ele e ele foi concedido depois, reinicia sozinho (D28).
- Acompanha a entrada e a saída da SB3 (áudio e MIDI) e dos pendrives, e avisa o controle.
- Sem a SB3, o app abre, mostra a biblioteca e não toca. Não há saída de áudio alternativa.
- Ao sair da frente ou ser fechado: para os decks e fecha a saída.

## 5. Funções do escopo

Para cada função: o que dispara, o que o controle faz, o que muda na tela e nas luzes. "Recusa" quer dizer que nada acontece e a tela dá um aviso curto.

### 5.1 Deck

| Código | Dispara | O que o controle faz |
|---|---|---|
| DK-01 | PLAY apertado | Pausado: toca. Tocando: pausa. Em prévia de cue: passa a tocar, e soltar o CUE não para mais. Deck vazio ou carregando: recusa. Fim da faixa: pausa no último quadro |
| DK-02 | CUE apertado, CUE solto | A tabela de cinco situações do escopo, sem mudança. Deck vazio ou carregando: recusa |
| DK-03 | SYNC apertado | O Simple Sync do Serato, detalhado abaixo da tabela |
| DK-04 | Pitch mudou | Sem sync: converte o nível em porcentagem, de 8 abaixo a 8 acima, e aplica o andamento. Com sync: vale o deslocamento do fader, medido a partir de onde ele estava (pitch relativo), como descrito no DK-03 |
| DK-05 | KEY LOCK apertado | Alterna. Toda faixa carregada começa com ele ligado |
| DK-06 | AUTO LOOP, 1/2X, 2X | AUTO LOOP liga o loop a partir da posição atual, com o tamanho escolhido, e desliga deixando a faixa seguir. 1/2X e 2X mudam o tamanho, com o loop ligado ou não, entre 1/8 e 32 batidas. O tamanho em quadros vem do BPM do grid; sem grid, do BPM do banco; sem os dois, recusa. Tamanho de partida: 4 batidas. O deck lembra o último tamanho usado ao trocar de faixa |
| DK-07 | LOAD apertado, ou Carregar A ou B tocado | Carrega a faixa selecionada. Deck tocando ou em prévia: recusa. Deck carregando: cancela a carga anterior e começa a nova. Sem linha selecionada: recusa. A faixa entra pausada, no começo, com o ponto de cue no começo, loop desligado, sync desligado, e o pitch na posição física do fader. A carga concluída desliga também o sync do outro deck, sem mexer no andamento dele (D38). O app guarda a última posição recebida de cada fader de pitch e aplica na faixa nova; a tela mostra o BPM original e o BPM atual. Fader ainda não mexido desde a abertura conta como zero |

**DK-03, o sync em detalhe.** Segue o Simple Sync do Serato, como a página de suporte dele descreve, na configuração que o Alan usa: encaixe no grid ligado e sync desfeito ao carregar faixa. O app usa sempre o grid, que é o que o Serato faz com a opção de encaixar no grid ligada; o app não detecta ataques no áudio.

| Situação | O que acontece |
|---|---|
| SYNC apertado, os dois decks com grid | O BPM do deck passa a ser o do outro deck, e a batida mais próxima é alinhada com a dele. A luz acende |
| SYNC apertado de novo, já ligado | Refaz o alinhamento. Serve quando a faixa escorregou |
| Pitch mexido num deck com sync | Muda o andamento dos decks em sync, pelo quanto o fader andou |
| Jog girado num deck com sync | Empurra a faixa (JG-01). O sync continua ligado, com o BPM igualado |
| Faixa sem grid, neste deck ou no outro | Recusa |
| Igualar exigiria mais de 8% | Recusa |
| Desligar | Toque no indicador de sync na tela. Na SB3 o Serato usa Shift mais SYNC, e o Shift está fora do MVP |
| Faixa carregada em qualquer dos dois decks | Desliga o sync dos dois, quando a carga termina com sucesso (D38). Carga que falha ou é cancelada deixa tudo como estava |
| Sync desligado, por toque ou por carga | O andamento do deck fica exatamente onde estava, sem salto no som. O fader de pitch dele segue relativo a partir dali: anda pelo quanto for movido. O fader só volta a valer pela posição física na próxima faixa carregada naquele deck |

Os dois pontos que a 1.0 deixava para conferir estão fechados. A página de sync do Serato diz que, com controladora, o pitch mexido num deck em sync muda o andamento de todos os decks em sync; que depois do sync desligado o pitch continua relativo, com o fader fora da posição do BPM real; e que recarregar a faixa devolve o pitch absoluto do fader. Desligar o sync também no outro deck ao carregar é decisão do Alan (D38): assim o fluxo é sempre carregar, apertar SYNC no deck novo e emparelhar, sem ir à tela.

### 5.2 Jog

| Código | Dispara | O que o controle faz |
|---|---|---|
| JG-01 | Jog girou, deck tocando | Soma ao andamento um empurrão proporcional à velocidade do giro, com teto. Parou de girar, o empurrão volta a zero. A proporção e o teto são **[A afinar]** |
| JG-02 | Jog girou, deck pausado | Anda pela faixa, um tanto fixo por passo **[A afinar]**. Não muda o ponto de cue |

### 5.3 Mixer

| Código | Dispara | O que o controle faz |
|---|---|---|
| MX-01 a MX-05 | Controle mudou | Guarda o nível e manda ao motor |
| MX-06, MX-07 | Nada | O app ignora as mensagens. O volume é da placa (D27) |
| MX-08 | MASTER CUE apertado | Alterna o master no fone |
| MX-09 | CUE de fone apertado | Alterna a pré-escuta daquele canal. As duas podem ficar ligadas juntas |
| MX-10 | Leitura periódica do nível | Publica o nível de cada canal para a escada de luz |

Ao ligar a SB3, o app não sabe onde estão os faders e os knobs até cada um ser mexido. Ele parte de valores seguros: trim, equalização e filtro no meio, crossfader no meio, e os dois faders de canal fechados. Cada controle assume a posição real na primeira vez em que é mexido. A arrumação que o Alan já faz antes de tocar (knobs no meio, faders embaixo, crossfader no meio) é o que ensina as posições ao app. Na etapa 5 testa-se se a SB3 responde a um pedido de posição de todos os controles; se responder, o app pede na abertura.

### 5.4 Biblioteca

| Código | Dispara | O que o controle faz |
|---|---|---|
| LB-01 | Pendrive entrou; botão tocado | Com um só pendrive com biblioteca, lê sozinho. Com mais de um, o botão mostra a lista. Pendrive sem biblioteca do Serato aparece como tal. Sem acesso a arquivos, o botão leva à concessão |
| LB-02 | Crate tocado | Abre o crate. As faixas aparecem na ordem do Serato. No alto da lista de crates fica "Todas as faixas", com a biblioteca inteira, como o Serato tem |
| LB-03 | Biblioteca lida | Tabela com as sete colunas fixas. Tom em Camelot |
| LB-04 | Cabeçalho tocado | Primeiro toque ordena crescente por aquela coluna; segundo, decrescente; terceiro volta à ordem do crate |
| LB-05 | BROWSE girou; linha tocada | Move a seleção uma linha por passo, parando nas pontas. A tabela rola para a seleção ficar visível |
| LB-06 | Faixa sem grid | Aparece na tabela com o BPM do banco, se houver, e uma marca de "sem grid". No deck: toca, sem sync e sem marcas de batida (D30) |
| LB-07 | Botão "Liberar pendrive" | Cancela carga em curso, fecha o que o app tiver aberto no pendrive, mostra "pode tirar" e abre a tela do Android onde se desmonta. O app não consegue desmontar sozinho. Faixas já carregadas nos decks continuam tocando |

Pendrive removido com faixa carregada: os decks seguem tocando, porque o áudio já está na memória. A biblioteca some da tela e a carga de faixa nova é recusada.

### 5.5 Tela

| Código | O que mostra | De onde vem |
|---|---|---|
| TL-01 | Tela única do mock | Retrato do controle |
| TL-02 | Onda detalhada com batidas e compassos | Faixa carregada e posição do motor, menos a latência |
| TL-03 | Visão geral; toque leva a agulha ao ponto | Faixa carregada e posição. O toque vale em qualquer situação do deck (D12) |
| TL-04 | Nome, artista, tom em Camelot, BPM original, duração | Faixa carregada |
| TL-05 | BPM atual, pitch, tempo decorrido e restante, anel | Estado do deck e posição |
| TL-06 | Tamanho do loop em batidas; destaque com o loop ligado | Estado do deck |
| TL-07 | SB3, pendrive, falhas de áudio | Estado do app |

## 6. Erros e situações de borda

| Situação | Comportamento |
|---|---|
| SB3 desligada com faixa tocando | O áudio para. Os decks ficam pausados onde estavam, com as faixas na memória. Quando a SB3 volta, a saída reabre e o DJ dá play |
| Arquivo que não decodifica | A carga termina com erro. O deck fica como estava. A tela diz qual faixa e por quê |
| Arquivo em taxa diferente de 44.100 Hz | Convertido na carga, sem aviso |
| Faixa que não cabe na memória | A carga termina com erro e nada fica alocado |
| Falha de áudio | Contada e mostrada em TL-07. O som segue |
| Banco do Serato truncado | Lê o que der, conta o que pulou, mostra a contagem |
| Dois eventos ao mesmo tempo, da SB3 e da tela | Entram na fila do controle na ordem de chegada |

## 7. Trilhas da etapa 6

Cada trilha é um agente com escrita fechada no próprio módulo. Os tipos das seções 3.3 a 3.5 nascem no esqueleto, antes das trilhas, e ficam congelados durante elas.

| Trilha | Módulos | Prova no computador | Prova no tablet |
|---|---|---|---|
| Motor | `:motor` | Mixer e loop com sinais sintéticos | Dois decks, mixer inteiro, fone |
| Biblioteca | `:biblioteca`, `:faixa` | Leitores contra os arquivos de teste da bancada | Carga de faixa de 44,1 e de 48 kHz |
| MIDI | `:midi` | Interpretação de bytes e geração de luzes | Todos os controles e todas as luzes |
| Tela | `:tela` | Contas de posição e de grade | Tela do mock, com estado simulado |

O `:controle` é escrito na etapa 5, junto com a primeira faixa de ponta a ponta, porque é ele que amarra os outros. O `:app` também.

## 8. O que este contrato não cobre

- O roadmap do escopo (efeitos, loop manual, busca por texto, driver USB).
- Gravação, rede, conta, análise de faixa.
- Aparência além do mock.
- Nomes de classe, de arquivo e de função: são do agente, dentro do módulo dele.

## 9. Decisões do Alan

Tomadas em 11/12, sobre a versão 0.1.

| # | Ponto | Decisão |
|---|---|---|
| 1 | Sync | O padrão do mercado, sem inventar: o Simple Sync do Serato, descrito no DK-03 |
| 2 | Key lock ao carregar | Ligado em toda faixa |
| 3 | Auto loop | Parte de 4 batidas e lembra o último tamanho |
| 4 | Faders e knobs ao ligar a SB3 | Começam em valores seguros e assumem ao serem mexidos. A arrumação de antes do set resolve |
| 5 | LB-07, Liberar pendrive | Entra no MVP |
| 6 | Conversor de 48 para 44,1 kHz | r8brain-free-src, com o conversor do Oboe de reserva |
| 7 | "Todas as faixas" acima dos crates | Entra |

Escolhas minhas aceitas por ele: o controle como módulo à parte; o som sempre pela Signalsmith com o key lock ligado; sem a SB3 o app não toca; valores de partida do mixer; decks seguem tocando com o pendrive retirado.

## Histórico

- 0.1, 11/12/2026: primeira versão, para aprovação.
- 0.2, 11/12/2026: sete decisões do Alan; sync pelo Simple Sync do Serato; conversor r8brain; faders com valores seguros; LB-07 e "Todas as faixas".
- 1.0, 11/12/2026: aceite do Alan; modo de sync confirmado no Serato dele; regra do pitch ao carregar faixa.
- 1.1, 11/12/2026: primeiro teste no tablet. BPM atual sem o jog (D37); carga desliga o sync dos dois decks e o pitch fica relativo até a próxima carga (D38); luzes impostas sempre que o app assume a SB3; acréscimos da primeira implementação aos eventos, ao estado e às portas.
