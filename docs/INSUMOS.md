# Insumos · mobile_DJ

Versão 0.4, de 11/12/2026. Resultado da etapa 2 do [`PLANO.md`](PLANO.md). A 0.1 foi lida e aceita pelo Alan; a 0.2 incorporou os três retornos do Perplexity que ele trouxe e o que ele decidiu; a 0.3 trouxe o resultado do teste de áudio; a 0.4, de 11/12, corrige três números do pendrive e traz os resultados da bancada (seção 13).

Cada insumo traz: o que é, licença, fonte, o que já foi conferido e a pergunta que a bancada de testes (etapa 3) responde no tablet. Versão exata de cada biblioteca é fixada na etapa 4, na hora de declarar a dependência.

Três tipos de afirmação aparecem aqui, marcados para não misturar:

- **Conferido:** lido hoje no pendrive GATTIBONI ou na documentação oficial.
- **Documentado:** está em documentação da comunidade ou de terceiros, sem conferência nossa.
- **A testar:** só o tablet responde.
- **Relatado:** veio dos retornos do Perplexity, com a fonte primária citada; conferi diretamente só onde está dito.

## 1. Resumo das recomendações

| Tema | Recomendação | Dependência nova | Teste |
|---|---|---|---|
| Biblioteca | Ler o arquivo `database V2` e os crates do Serato; tag por arquivo só na hora de carregar a faixa | Nenhuma, leitor próprio | T2 |
| Acesso ao pendrive | Permissão de acesso a todos os arquivos do Android | Nenhuma | T2 |
| Decodificação | Decodificador do próprio Android, faixa inteira na memória, já em 44.100 Hz | Nenhuma | T2 e T5 |
| Saída de áudio | Oboe, do Google. Testado em 09/12: cerca de 150 ms em 4 canais, aceitos pelo Alan (seção 6, D24) | Oboe | T1, feito |
| Key lock | Testar Bungee e Signalsmith Stretch; SoundTouch de reserva | Uma das três | T5 |
| MIDI | Lista oficial da Pioneer; API nativa de MIDI do Android | Nenhuma | T4 |
| Onda | Calculada do áudio ao carregar, desenhada por nós | Nenhuma | T3 |

## 2. O que o pendrive mostrou

Lido em 09/12 pelo computador, só leitura. Tudo nesta seção é **conferido**.

- **587 faixas** no lado do Serato: 373 m4a e 214 mp3. Nenhum outro formato.
- **35 crates** em `_Serato_/Subcrates`, um arquivo por crate, com o caminho de cada faixa relativo à raiz do pendrive. O maior tem 23 KB.
- **`_Serato_/database V2`**, um arquivo de 575 KB, traz de todas as 587 faixas: título, artista, álbum, tom, BPM, duração, comentário, tipo e taxa de bits. Toda faixa tem tom e BPM; 21 não têm comentário.
- **Duração:** média de 6,2 minutos, máxima de 11,9.
- **BPM:** de 70 a 138.
- **Taxa de amostragem:** das 197 faixas que trazem o campo, 122 estão em 44.100 Hz e **75 em 48.000 Hz**. As outras 390 não trazem o campo. A versão 0.3 dizia 199, 123 e 76, por ter contado registros duplicados. Num lote de 20 faixas decodificadas no tablet, 10 estavam em 48 kHz: 8 de 10 mp3 e 2 de 10 m4a.

Quatro achados que mudam o desenho:

1. **A lista de faixas sai de um arquivo só.** Abrir 587 arquivos num pendrive FAT32 para montar a tabela seria lento; o `database V2` entrega a tabela inteira de uma vez.
2. **Cada faixa aparece duas vezes no `database V2`:** na maioria dos casos um registro completo e um registro vazio, com BPM 0,00 e sem título; em 27 caminhos os dois registros são completos e idênticos. O leitor junta pelo caminho e fica com o primeiro completo.
3. **O tom está gravado em notação musical** (Fm, G#m, Ebm, Bbm), com sustenido e bemol misturados. O Serato do Alan mostra em Camelot (1A, 2A), então o app converte para mostrar e para ordenar. É detalhe novo do LB-03 e do LB-04.
4. **48 kHz é comum, perto de 4 em cada 10 faixas com o campo e metade de um lote decodificado.** Como a placa da SB3 só aceita 44.100 Hz (D05), a conversão de taxa entra no MVP como peça central.

## 3. Biblioteca do Serato

**O que é.** Três leituras, da mais barata à mais cara: o `database V2` para a tabela, os arquivos `.crate` para as listas, e as tags dentro de cada arquivo de música para o grid e a visão geral.

**Formato, conferido nos arquivos do Alan:**

- `database V2` e `.crate` são sequências de blocos: quatro letras de nome, quatro bytes de tamanho, conteúdo. Texto em UTF-16. No banco, cada faixa é um bloco `otrk` com campos como `pfil` (caminho), `tsng` (título), `tart`, `talb`, `tkey`, `tbpm`, `tlen`, `tcom`. No crate, cada faixa é um `otrk` com um `ptrk` (caminho).
- **Grid no mp3:** frame GEOB "Serato BeatGrid" do ID3 2.4. Na faixa testada: 15 bytes, um marcador com posição do primeiro tempo (0,067 s) e BPM (89,82).
- **Grid no m4a:** átomo `----:com.serato.dj:beatgrid`, em base64. Decodificado, tem o mesmo conteúdo do mp3 depois de um prefixo fixo. Na faixa testada: primeiro tempo em 1,053 s, BPM 127,0.
- **Visão geral no m4a:** átomo `overview`, 240 colunas de 16 bytes. O significado de cada byte é **documentado** só como "informação de frequência"; o desenho do mock (D17) dispensa essa tag.
- No m4a testado, o índice do arquivo (`moov`) fica no fim, então o leitor de tag vai ao fim do arquivo.

**Limite do que foi conferido:** duas faixas, as duas com um marcador só. O formato **documentado** prevê vários marcadores para faixa com BPM variável; o leitor precisa aceitar, e o teste precisa achar uma faixa assim na biblioteca.

**Leitor próprio ou biblioteca pronta.**

| Opção | A favor | Contra |
|---|---|---|
| Leitor próprio em Kotlin | Sem dependência; são dois formatos e duas tags; o texto já vem do banco | Casos de borda do ID3 e do MP4 são por nossa conta |
| TagLib (C++, LGPL ou MPL) | Madura, cobre os casos de borda | Código nativo com ponte para Kotlin; dependência a manter |

Recomendo o leitor próprio, com testes em cima de tags reais extraídas do pendrive. Só os bytes das tags entram no repositório; os arquivos de música ficam fora.

**Fontes e licenças.** A documentação da comunidade (Holzhaus/serato-tags) é CC BY-SA 4.0 e serve de referência de formato. O triseratops (Rust) e o Mixxx (GPL) também leem essas tags; valem como documentação dos fatos e nenhum trecho de código é copiado (D07).

**Pergunta para o T2:** o leitor monta a tabela das 587 faixas e os 35 crates a partir do pendrive, no tablet, e em quanto tempo? Extrai o grid de dez faixas mp3 e dez m4a, incluindo uma com BPM variável?

## 4. Acesso ao pendrive

| Opção | Como funciona | A favor | Contra |
|---|---|---|---|
| Acesso a todos os arquivos (`MANAGE_EXTERNAL_STORAGE`) | O Alan liga uma vez nas configurações do Android | Caminho direto para a raiz do pendrive, leitura rápida, vale para qualquer pendrive | A loja do Google restringe; para app instalado por APK não pesa |
| Seletor de pasta do Android (SAF) | O Alan escolhe a pasta a cada pendrive novo | É o caminho aceito pela loja | Acesso indireto, mais lento arquivo a arquivo |

**Conferido** na documentação do Android: a permissão dá acesso à raiz de pendrives USB e a caminho direto de arquivo.

Recomendo a primeira. Como a fonte de biblioteca é plugável (D06), trocar pelo seletor de pasta no futuro mexe num módulo só. Com ela, o LB-01 vira "escolher entre os pendrives montados".

**Pergunta para o T2:** com a permissão ligada, o app enxerga o pendrive, lê a pasta `_Serato_` e percebe quando o pendrive sai e volta?

## 5. Decodificação e conversão de taxa

**O que é.** Abrir mp3 e m4a e entregar ao motor o áudio já em 44.100 Hz, com a faixa inteira na memória.

**Recomendação.** O decodificador do próprio Android (MediaExtractor e MediaCodec). Sem dependência e sem licença a carregar.

**Conferido** na documentação do Android: o Android 17, que é o do tablet, traz decodificadores que rodam dentro do processo do app, com perto de 40% menos latência de decodificação e menos processamento. O de AAC (m4a) chega no Android 17; o de mp3, na atualização 17 QPR2. São opcionais e pedidos pelo nome, com queda para o decodificador padrão.

**Memória.** Em 16 bits, 44.100 Hz, estéreo: cerca de 10 MB por minuto. A maior faixa da biblioteca (11,9 min) ocupa perto de 126 MB; dois decks, no pior caso, perto de 250 MB.

**Conversão de 48 para 44,1 kHz.** Feita uma vez, ao carregar. O Oboe inclui um conversor de taxa que pode ser usado fora da saída de áudio.

**Risco: alinhamento do grid.** O grid do Serato marca posições em segundos contados a partir do começo do áudio como o Serato decodifica. Decodificadores diferentes entregam um começo ligeiramente diferente em formatos com perda.

- **mp3, relatado.** A causa conhecida é um quadro de 26 ms no começo do arquivo, que uns decodificadores tocam e outros pulam. O Mixxx, ao importar do Serato, aplica uma correção fixa de 26 ms a 44,1 kHz e de 24 ms a 48 kHz para os decodificadores que ele usa no Windows e no Linux. O Lexicon fala em 26 ou 50 ms numa parcela dos arquivos.
- **m4a, relatado.** Ninguém publicou medição. O que se sabe é o tamanho do preparo do AAC, 2.112 amostras, perto de 48 ms. O Mixxx não corrige nada em m4a vindo do Serato. No m4a testado do Alan não há a informação de atraso do codificador (`iTunSMPB`).
- **Android.** Não há fonte sobre como o decodificador do Android trata esse começo, em nenhum dos dois formatos.

Como 64% da biblioteca é m4a e ali não existe número de ninguém, a medição é nossa. Ela pode ser automática: para um lote de faixas, o teste compara a posição das batidas do grid com os ataques de bumbo que ele detecta no áudio decodificado, e tira a diferença média por formato. Se a diferença for constante, vira uma constante de correção.

**Perguntas para o T2 e o T5:** quanto tempo leva para carregar uma faixa de 7 minutos, em mp3 e em m4a, a 44,1 e a 48 kHz? Qual é a diferença média, em milissegundos, entre as batidas do grid e os bumbos do áudio decodificado, em mp3 e em m4a, e ela é constante?

## 6. Saída de áudio

**O que é.** Oboe, biblioteca do Google para áudio de baixa latência no Android. Licença Apache 2.0.

**Conferido:** o teste de 08/12 provou os 4 canais pela API Java (D05), sem medir latência. **Documentado:** no Oboe, pedir os canais por máscara só vale do Android 12L (API 32) em diante; o tablet é API 37. O Android permite tirar uma trilha do efeito espacial (`SPATIALIZATION_BEHAVIOR_NEVER`).

**O risco, conferido por mim na fonte.** Um relato no repositório do Oboe (issue 942, "Very high latency when more than 2 audio channels are used"), feito justamente com controladoras de DJ da Pioneer e da Reloop:

| Aparelho | 2 canais por USB | 4 canais por USB |
|---|---|---|
| Pixel 3a e Galaxy S10 | cerca de 5 ms | 150 a 200 ms |
| Pixel 6 | sem dado | 114 ms entre tocar e ouvir, sem caminho rápido |
| Galaxy S9 | cerca de 80 ms | cerca de 80 ms |
| Moto G5 | igual | igual, com buffer pequeno |

A explicação dos mantenedores: em muitos aparelhos o caminho de baixa latência só é dado a trilhas de até 2 canais, e alguns aparelhos da Samsung não têm caminho rápido por USB nem em 2 canais. O caso foi encaminhado à Samsung e fechado sem correção registrada. São aparelhos e versões de Android antigos; para o Galaxy Tab com Android 17 não existe medição publicada.

**O que isso significa.** Com 100 ms ou mais entre o gesto e o som, o cue em batidinhas e o ajuste pelo jog ficam atrasados na mão. Minha régua, que é estimativa e o ouvido do Alan confirma ou derruba: até 20 ms é imediato, até 40 ms dá para tocar, acima de 60 ms atrapalha.

**Caminhos, do mais barato ao mais caro:**

1. O caminho padrão, pedindo modo exclusivo e baixa latência. Pode ser que o tablet entregue.
2. Atributos de mixer preferidos, recurso do Android 14 em diante que só existe para USB: quando formato, canais e taxa batem com a placa, a trilha passa por fora do mixer e dos efeitos do sistema. **Relatado:** um caso de travamento do sistema num aparelho de outro fabricante ao usar essa chamada.
3. Driver USB próprio dentro do app, falando direto com a placa da SB3. É a alternativa (b) da D05. Dá controle total da latência e custa bem mais trabalho: semanas, com risco próprio.

**Perguntas para o T1:** em 4 canais na SB3, qual é o tamanho do buffer que o Android dá e a latência entre o gesto e o som, medida e sentida, no caminho padrão, em modo exclusivo e com atributos de mixer preferidos? Em 2 canais, para comparação, quanto dá? O efeito espacial da Samsung fica fora?

**Resultado do T1, em 09/12, no tablet com a SB3.** O clique foi disparado pelo botão CUE da controladora, em sete modos.

| Modo | O que o Android concedeu | Latência informada | Na mão do Alan |
|---|---|---|---|
| 2 canais, AudioTrack | caminho normal | cerca de 70 ms | quase zero |
| 2 canais, AAudio exclusivo | compartilhado, caminho normal, sem MMAP | 61 a 81 ms | quase zero |
| 4 canais, AudioTrack | caminho normal | 140 a 169 ms | delay, já toquei pior |
| 4 canais, mixer preferido | caminho normal; a placa só oferece comportamento padrão, sem bit-perfect | 133 a 173 ms | delay mais perceptível |
| 4 canais, AAudio exclusivo, compartilhado e quad | compartilhado, caminho normal, sem MMAP | 131 a 169 ms | delay, não horroroso |

- O modo exclusivo e o caminho de baixa latência foram negados em todos os modos, com 2 ou com 4 canais.
- Em 4 canais a placa abre em 44.100 Hz, 24 bits, com pedaços de 882 quadros (20 ms).
- O sistema mantém para a SB3 uma saída rápida em estéreo, a 48 kHz, com pedaços de 256 quadros e 27 ms informados. O limite é de política do Android para mais de 2 canais, como no relato.
- A "latência informada" é a conta do sistema entre o que o app entregou e o que saiu; não inclui o tempo do MIDI nem o da placa. Não houve medição acústica.

**Decisão (D24).** O Alan aceitou os cerca de 150 ms. Pelo caminho padrão do Android não sobra nada a tentar neste tablet; a única forma de baixar é o driver USB próprio, que vai para o roadmap. A minha régua da versão 0.2 estava errada para ele: 70 ms ele sentiu como quase zero.

## 7. Key lock

É o item mais pesado do MVP e o único em que a escolha depende do ouvido do Alan.

| Biblioteca | Licença | O que se sabe | Observação |
|---|---|---|---|
| Bungee | MPL 2.0 | C++, tem versão pronta para Android, modo que aceita qualquer velocidade, inclusive ré e parada | Dependências: Eigen e PFFFT |
| Signalsmith Stretch | MIT | C++, um cabeçalho; o autor diz que soa melhor entre 0,75x e 1,5x e que faz "muita conta" | ±8% está bem dentro da faixa boa |
| SoundTouch | LGPL 2.1 | Antiga e leve; método mais simples | **Relatado:** usuários do Mixxx descrevem o som como trêmulo, e a própria documentação fala em cerca de 100 ms de latência ao esticar |
| Rubber Band | GPL ou licença comercial paga | Referência de qualidade | A GPL obrigaria o app inteiro a ser GPL se um dia for distribuído |

Recomendo testar Bungee e Signalsmith lado a lado, as duas de licença permissiva, com SoundTouch de reserva se o processamento apertar. Rubber Band fica fora pela licença, a menos que as outras reprovem.

Desenho que vale para qualquer uma: com o pitch em zero, o key lock sai do caminho e o áudio passa intacto.

**Relatado:** não existe medição pública de processamento em ARM para nenhuma das quatro, nem teste de escuta em música de pista a ±8%. Os aplicativos comerciais (djay, Cross DJ) usam uma biblioteca paga, a élastique, que não está entre as candidatas. O Mixxx usa SoundTouch e Rubber Band. Bungee e Signalsmith não aparecem em nenhum app de DJ conhecido: são as de licença melhor e as menos provadas em palco. Os números e a escuta saem do T5.

**Decidido pelo Alan em 09/12:** Bungee e Signalsmith no teste, SoundTouch de reserva, Rubber Band fora pela licença. Ressalva que o retorno trouxe: a latência do SoundTouch enfraquece a reserva; se as duas primeiras reprovarem, a decisão volta para a mesa com a Rubber Band comercial e a élastique como opções pagas.

**Perguntas para o T5:** com dois decks a ±8% e o tom travado, quanto do processador cada biblioteca usa no tablet? Qual soa melhor para o Alan em faixa de disco e de house, com bumbo e vocal? O ajuste fino pelo jog continua liso com o key lock ligado?

## 8. MIDI da DDJ-SB3

**Fonte.** "DDJ-SB3 List of MIDI Messages", PDF oficial da Pioneer DJ.

**Documentado** (a extração automática do PDF saiu embaralhada; o T4 confirma capturando no tablet):

- Deck 1 e deck 2 nos canais MIDI 1 e 2; mixer e Browse no canal 7; efeitos nos canais 5 e 6; pads nos canais 8 e 9.
- PLAY, CUE e SYNC são notas; TEMPO, FILTER e os knobs são controles de 14 bits, em dois números.
- O jog manda giro relativo, em torno de um valor central; o toque no topo é uma nota à parte, que o app ignora.
- BROWSE manda giro relativo. Bate com o que o monitor mostrou em 07/12: as mensagens `B6 40` eram o Browse.
- **LEDs de nível:** o app manda um controle por canal, de 0 a 127.

**MASTER LEVEL e HEADPHONES LEVEL (MX-06 e MX-07).** O manual do Mixxx para a SB3 diz que esses dois knobs atuam na placa da própria controladora, e a lista da Pioneer mostra que também mandam mensagem. O volume é resolvido no hardware e o app não precisa fazer nada com eles. Fecha a dúvida do escopo, com confirmação no T4.

**API.** O Android abre o dispositivo MIDI pelo lado Kotlin e entrega ao código nativo (AMidi), que lê as mensagens direto na linha de áudio, sem passar por Kotlin a cada giro do jog. **Conferido** na documentação do Android: a leitura nativa não bloqueia e pode ser feita dentro da chamada de áudio.

**Perguntas para o T4:** cada controle do escopo manda a mensagem que a lista diz? Qual a resolução do jog por volta? Os LEDs de nível, de play, cue e sync acendem pelo app?

## 9. Onda

Sem biblioteca. Ao carregar, o app passa o áudio por três filtros (grave, médio, agudo), guarda o resumo e desenha.

**Pergunta para o T3:** duas ondas em três bandas rolam na taxa da tela do tablet sem perder quadro, com o desenho direto do Android? Se perder, o caminho seguinte é desenhar pela placa de vídeo (OpenGL).

## 10. Riscos e escolhas que a pesquisa trouxe

| Ponto | Peso | O que decide |
|---|---|---|
| Latência do áudio USB em 4 canais | Medido em 09/12: cerca de 150 ms, sem caminho rápido. **Aceito pelo Alan** (D24). Driver USB próprio no roadmap | Resolvido |
| Key lock | Médio. O mais caro em processamento; as duas candidatas preferidas nunca foram usadas em app de DJ conhecido | Resolvido: Signalsmith Stretch (D26) |
| Alinhamento do grid entre o Serato e o decodificador do Android | Médio. Em mp3 o deslocamento conhecido é da ordem de 26 ms; em m4a ninguém mediu | Medido no olho contra o Serato: m4a alinhado, mp3 cerca de 30 ms adiantado. Correção fixa em mp3 (D30) |
| Tempo de carga da faixa | Baixo a médio. Decodificar e converter 7 a 12 minutos de áudio antes de tocar | Medido: 2 a 14 s por faixa, variação sem explicação. Aceito, melhoria no roadmap (D32) |
| Tom em notação musical | Baixo: tabela de conversão para Camelot | Confirmação do Alan |
| Registros duplicados no banco do Serato | Baixo: juntar pelo caminho | Já conferido |

## 11. Decisões

| Ponto | Situação em 09/12 |
|---|---|
| Key lock: Bungee e Signalsmith no teste, SoundTouch de reserva, Rubber Band fora | **Decidido pelo Alan** (D22) |
| Tom mostrado e ordenado em Camelot, como o Serato dele mostra | **Decidido pelo Alan** (D20) |
| Pendrive lido pela permissão de acesso a todos os arquivos | **Decidido pelo Alan** (D19) |
| Leitor próprio das tags do Serato, sem biblioteca de terceiros | **Decidido pelo Alan** (D18) |
| T1 de áudio primeiro e sozinho, antes dos outros testes | **Decidido e feito** (D23, D24) |

## 12. Retornos do Perplexity

O Alan rodou em 09/12 os três prompts que a versão 0.1 trazia. O que cada retorno acrescentou está nas seções 5, 6 e 7. Em resumo:

- **Latência de USB no Android:** trouxe o achado mais importante da pesquisa, o relato de latência alta com mais de 2 canais. Não achou medição para Galaxy Tab nem para Android 14 a 17.
- **Key lock em ARM:** confirmou que não há medição pública e que os apps comerciais usam biblioteca paga.
- **Alinhamento do grid:** trouxe os números do mp3 e confirmou que em m4a ninguém mediu.

Os três retornos dizem, cada um, onde a evidência é fraca. Nenhum substitui o teste no tablet.

## 13. Resultados da bancada (etapa 3B)

Medidos no tablet com a SB3 e o pendrive, em 09, 10 e 11/12. Os relatórios brutos estão em `spikes/bancada/resultados`.

| Pergunta | Resposta | Decisão |
|---|---|---|
| O app lê o pendrive com a chave única? | Sim. 587 faixas e 35 crates em cerca de 150 ms. O processo precisa nascer depois da concessão | D19 provada, D28 |
| O leitor próprio lê o grid dos arquivos reais? | Sim. 587 arquivos em 4,6 s, sem erro. 586 com grid de um marcador; 1 com a marca vazia | D18 provada, D30 |
| O grid do Serato cai nos bumbos? | m4a: sim, dentro de 10 ms. mp3: áudio cerca de 30 ms adiantado. Uma faixa de cada, no olho | D30 |
| O tablet desenha duas ondas sem engasgar? | Sim, por Canvas: 117,9 quadros por segundo numa tela de 120 Hz, nenhum acima do prazo | D29 |
| Que atraso a onda precisa? | Entre 150 e 200 ms o Alan não distingue. O Android informou de 170 a 205 ms | D29 |
| Que mensagem cada controle manda? | 41 controles capturados. Três diferenças para a lista da Pioneer: LOAD, FILTER e jog | D27 |
| O app comanda as luzes? | Sim, 15 botões e as 2 escadas de nível. 1/2X e 2X não têm luz | D27 |
| MASTER LEVEL e HEADPHONES LEVEL dependem do app? | Não. Agem na placa da SB3 | D27 |
| Quantos passos o jog dá por volta? | Cerca de 800 | D27 |
| O tablet aguenta dois decks com key lock? | Sim. Média de 6% do pedaço de 20 ms, pior caso de 20%, zero falha | D26 |
| Qual biblioteca soa melhor? | Empate no ouvido do Alan. Atraso próprio: Bungee cerca de 220 ms, Signalsmith 120 ms | D26 |
| Quanto demora carregar uma faixa? | De 2 a 14 s para decodificar 6 minutos, mais 2 s de análise da onda | D32 |

**O que a bancada não respondeu:** o desvio do grid em mp3 de 48 kHz, porque não há conversor ainda; se a correção do mp3 é a mesma em toda a biblioteca; o consumo de bateria com o app; a causa da variação no tempo de carga.

## Fontes

- [Android: Manage all files on a storage device](https://developer.android.com/training/data-storage/manage-all-files?hl=en)
- [Android: in-process decoders](https://developer.android.com/media/platform/in-process-codecs?hl=en)
- [Android: Native MIDI API](https://developer.android.com/ndk/guides/audio/midi?hl=en)
- [Oboe: AudioStreamBuilder](https://google.github.io/oboe/classoboe_1_1_audio_stream_builder.html)
- [Oboe, issue 942: latência alta com mais de 2 canais](https://github.com/google/oboe/issues/942)
- [Oboe, issue 1710: latência por USB varia por aparelho](https://github.com/google/oboe/issues/1710)
- [Android: atributos de mixer preferidos para USB](https://source.android.google.cn/docs/core/audio/preferred-mixer-attr?hl=en)
- [Pioneer DJ: DDJ-SB3 List of MIDI Messages](https://www.pioneerdj.com/-/media/pioneerdj/software-info/controller/ddj-sb3/ddj-sb3_midi_message_list_e2.pdf)
- [Mixxx: DDJ-SB3](https://manual.mixxx.org/2.6/ca/hardware/controllers/pioneer_ddj_sb3)
- [Mixxx: importing from Serato](https://mixxx.org/news/2021-02-08-new-in-2-3-serato-support)
- [Mixxx, PR 2526: correção de tempo ao importar do Serato](https://github.com/mixxxdj/mixxx/pull/2526)
- [Mixxx, issue 10464: preparo do AAC](https://github.com/mixxxdj/mixxx/issues/10464)
- [Lexicon: cues e grids deslocados](https://www.lexicondj.com/guide/my-cues-and-beatgrids-have-shifted-slightly)
- [Holzhaus/serato-tags](https://github.com/Holzhaus/serato-tags) e [formatos por tipo de arquivo](https://github.com/Holzhaus/serato-tags/blob/main/docs/fileformats.md)
- [triseratops: beatgrid](https://docs.rs/crate/triseratops/latest/source/src/tag/beatgrid.rs)
- [Bungee](https://github.com/bungee-audio-stretch/bungee) (o endereço antigo, kupix/bungee, leva ao mesmo repositório)
- [Signalsmith Stretch](https://github.com/Signalsmith-Audio/signalsmith-stretch)
- [SoundTouch: README](https://soundtouch.surina.net/README.html)
- [Mixxx 2.4: opções de key lock](https://mixxx.org/news/2024-02-16-mixxx-2-4-0-features/)
