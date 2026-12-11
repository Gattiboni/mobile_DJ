# Escopo do MVP · mobile_DJ

Versão 1.6, de 11/12/2026. Fechada com o Alan em 08/12 (D10 a D12); a 1.1 detalhou o cue (DK-02), a 1.2 fechou o cue depois do loop e apontou o mock aprovado (D17), a 1.3 trouxe o que a pesquisa de insumos mudou (tom em Camelot, pendrive por chave única, os dois knobs de volume resolvidos na placa; D19, D20), a 1.4 registrou a latência medida e aceita (D24), a 1.5 trouxe o que o contrato fechou: sync pelo Simple Sync do Serato, LB-07 e a lista Todas as faixas (D34), e a 1.6 acerta o sync na carga depois do primeiro teste no tablet (D38). Origem: três prints do Serato DJ Pro e um da DDJ-SB3, marcados por ele, e a conversa em cima deles.

Este documento é a lista de consulta do que o app faz. Dele sai o mock da tela com o memorial descritivo, e do mock sai o contrato de dados que o Codinho e os agentes vão seguir (D15). Cada função tem um código; o mock, o contrato e as instruções citam a função pelo código.

O mock aprovado está em [`mobile_DJ_mock_v0.1.html`](mobile_DJ_mock_v0.1.html): a tela, o esquema da controladora e esta mesma lista, com o memorial de cada função ao passar o mouse.

## 1. Régua

O MVP é o app que toca um set do jeito que o Alan toca: dois decks, por tom, de ouvido, sem cue points, com key lock ligado, olhando duas ondas horizontais. O que ele usa entra. O que ele usa pouco vai para o roadmap, com ordem. O que ele não usa fica fora.

Data fixa, perto de 20/01/2027, com corte de escopo (D11).

## 2. Funções do MVP

Colunas: o controle na DDJ-SB3, o que aparece na tela do tablet, e o comportamento.

### Deck (vale para o deck 1 e para o deck 2)

| Código | Função | Na SB3 | Na tela | Comportamento |
|---|---|---|---|---|
| DK-01 | Tocar e pausar | PLAY/PAUSE | Estado do deck | Alterna entre tocar e pausar. Apertado com o CUE seguro, faz a faixa seguir tocando depois que os dois são soltos |
| DK-02 | Cue | CUE | Marca do ponto de cue na onda | Comportamento padrão da Pioneer e do Serato, detalhado abaixo da tabela |
| DK-03 | Sync | SYNC | Indicador de sync; um toque nele desliga | O Simple Sync do Serato: iguala o BPM ao do outro deck e alinha a batida mais próxima pelo grid. Fica ligado até o toque no indicador ou a carga de uma faixa em qualquer dos dois decks (D38). O ajuste fino é do jog (JG-01). Faixa sem grid fica sem sync (LB-06). Detalhe no contrato |
| DK-04 | Pitch | Fader TEMPO | BPM atual e percentual no relógio (TL-05) | Faixa fixa de ±8%. Trocar a faixa exige o Shift, que está fora |
| DK-05 | Key lock | KEY LOCK | Indicador | Muda o BPM sem mudar o tom. O Alan toca com ele ligado |
| DK-06 | Auto loop | AUTO LOOP, 1/2X, 2X | Visor com o número de batidas (TL-06) | Um botão liga e desliga o loop; os outros dois cortam pela metade e dobram. Depende do BPM da faixa |
| DK-07 | Carregar faixa | LOAD | Botões "Carregar A" e "Carregar B" acima da lista | Carrega a faixa selecionada na lista. Nunca começa a tocar sozinha. Deck que está tocando recusa a carga |

**DK-02, o cue em detalhe.** Cada deck tem um ponto de cue temporário. Ao carregar a faixa ele fica no começo dela. Não é gravado no arquivo.

| Situação | Ao apertar CUE |
|---|---|
| Faixa tocando | Volta ao ponto de cue e pausa |
| Faixa pausada no ponto de cue | Toca enquanto o botão estiver seguro; ao soltar, volta ao ponto de cue e pausa. Serve para dar batidinhas e acertar a entrada de mão |
| CUE seguro e PLAY apertado | A faixa segue tocando depois que os dois são soltos |
| Faixa pausada fora do ponto de cue | O ponto de cue passa a ser a posição atual |
| Auto loop ligado | O ponto de cue passa a ser o começo do loop. Desligado o loop, volta a valer o ponto anterior |

As quatro primeiras linhas estão no manual do Serato (Temporary Cue). A última é o comportamento do Serato com a SB3, descrito e confirmado pelo Alan em 09/12: com o loop desligado, apertar CUE volta ao começo da faixa, que era o ponto anterior. A documentação do Serato não fala de loop.

### Jog

| Código | Função | Na SB3 | Comportamento |
|---|---|---|---|
| JG-01 | Ajuste fino com a faixa tocando | Jog | Acelera ou segura a faixa enquanto gira, para acertar o que o sync não pegou |
| JG-02 | Busca com a faixa parada | Jog | Anda pela faixa |

O jog trabalha sempre nesse modo. Scratch e o botão VINYL estão fora.

### Mixer

| Código | Função | Na SB3 | Comportamento |
|---|---|---|---|
| MX-01 | Ganho de entrada | TRIM, um por canal | |
| MX-02 | Equalização | HI, MID e LOW, por canal | |
| MX-03 | Filtro | FILTER, um por canal | Passa-baixa para um lado, passa-alta para o outro. É o único efeito do MVP |
| MX-04 | Volume do canal | Fader de canal | |
| MX-05 | Crossfader | Crossfader | |
| MX-06 | Volume do master | MASTER LEVEL | O knob atua direto na placa da SB3 (observado em 07/12; o manual do Mixxx diz o mesmo). O app não faz nada com ele. Confirmado na bancada (D27) |
| MX-07 | Volume do fone | HEADPHONES LEVEL | Mesma observação do MX-06 |
| MX-08 | Master no fone | MASTER CUE | Manda o master para os canais do fone |
| MX-09 | Pré-escuta por deck | CUE 1 e CUE 2 | Manda o deck escolhido para os canais do fone |
| MX-10 | Nível do canal | LEDs CHANNEL LEVEL | O app acende os LEDs conforme o nível de cada canal |

### Biblioteca

| Código | Função | Na SB3 | Na tela | Comportamento |
|---|---|---|---|---|
| LB-01 | Escolher o pendrive | | Botão na área da biblioteca | Mostra os pendrives montados e lê o escolhido. O Alan liga uma vez, nas configurações do Android, o acesso a todos os arquivos; daí em diante qualquer pendrive aparece sozinho (D19). Sem outras fontes |
| LB-02 | Lista de crates | | Coluna à esquerda | Mostra os crates como estão organizados no Serato, com "Todas as faixas" no alto. Sem criar, renomear ou mover |
| LB-03 | Tabela de faixas | | Colunas fixas, nesta ordem: Song, Key, BPM, Artist, Length, Comment, Album | O comentário é o sistema de etiquetas do Alan. O tom aparece em Camelot (1A a 12B), como no Serato dele: o arquivo guarda Fm, G#m, e o app converte ao mostrar (D20) |
| LB-04 | Ordenar | | Toque no cabeçalho da coluna | O Alan ordena por tom. A coluna Key ordena na sequência Camelot, 1A, 1B, 2A até 12B, e não em ordem de texto (D20). Com a ordem alfabética disponível, a busca por texto vai para o roadmap |
| LB-05 | Navegar pela lista | BROWSE | Linha selecionada | Girar anda pela lista. Tocar na linha também seleciona |
| LB-06 | Faixa sem análise do Serato | | Aparece sem BPM | Toca normalmente, sem sync. Mesmo comportamento do Serato |
| LB-07 | Liberar pendrive | | Botão na área da biblioteca | Fecha o que o app tiver aberto no pendrive, avisa que pode tirar e abre a tela do Android onde se desmonta. O app não consegue desmontar sozinho |

O app não analisa faixa. BPM, tom e grid vêm prontos do pendrive.

### Tela

| Código | Elemento | Comportamento |
|---|---|---|
| TL-01 | Tela única | Deck 1 em cima, deck 2 embaixo, como a vista Extended do Serato. Escura. Sem tela de configurações, sem perfil, sem outras vistas |
| TL-02 | Onda detalhada, uma por deck | Horizontal, em três bandas de cor (grave, médio, agudo), com marca de batida e número de compasso. Zoom fixo: dois compassos à frente da agulha. Desenho próprio, com a mesma informação do Serato. A onda é desenhada com o mesmo atraso da saída de áudio, cerca de 150 ms, para a agulha bater com o que se ouve (D24) |
| TL-03 | Visão geral da faixa, uma por deck | A faixa inteira numa tira, desenhada como no mock: uma cor, com a parte já tocada apagada. Tocar nela leva a agulha para o ponto tocado, com o deck parado ou tocando |
| TL-04 | Dados da faixa carregada | Nome, artista, tom, BPM original e duração, como no cabeçalho do deck do Serato |
| TL-05 | Relógio do deck | BPM atual, percentual do pitch, faixa de ±8%, tempo decorrido e tempo restante. O anel mostra o avanço da faixa |
| TL-06 | Visor do loop | Número de batidas do auto loop |
| TL-07 | Faixa de estado | SB3 conectada, pendrive lido, contador de falhas de áudio. Discreta |

## 3. Roadmap, em ordem de prioridade

1. **Channel FX:** dub echo, reverb e noise no knob de filtro, com um seletor na tela, que pode ser uma lista na barra de cima.
2. **Unidades FX1 e FX2:** echo, ping pong delay e reverb, com os três botões e o knob LEVEL de cada lado.
3. Loop manual com in e out.
4. Busca de faixa por texto.
5. Arrastar para mudar a ordem das colunas.
6. Medidor de nível do master na tela.
7. Driver USB próprio, para baixar a latência de cerca de 150 ms para a casa de 10 ms. Só se o atraso incomodar no uso (D24).

Cada item entra com fase própria, inteiro. Nada é feito pela metade no MVP.

## 4. Fora

- **Controladora:** decks 3 e 4; Shift e tudo que depende dele; scratch, VINYL e SLIP; os oito pads e seus modos (hot cue, FX fade, pad scratch, sampler, beat jump, roll, slicer, trans).
- **Serato:** link, gravação, perfil e login, configurações, history, prepare, files, análise de faixa, coluna plays, vistas além da Extended.
- **Sempre fora (D01):** loja, conta, rede, streaming, gerenciamento de biblioteca.
