# Plano · mobile_DJ

Versão 1.5, de 11/12/2026. A 1.0 foi aprovada pelo Alan em 09/12; a 1.1 fechou a etapa 2 e pôs o teste de áudio na frente dos outros (D23); a 1.2 fechou o teste de áudio (D24); a 1.3 fechou a etapa 3B, a bancada de testes (D25 a D32); a 1.4 fechou o contrato (D34) e juntou as etapas 5, 6 e 7 numa rodada só, por decisão do Alan (D36); a 1.5 fecha essa rodada, com a primeira versão do app tocando no tablet (D37 a D39), e abre o pente-fino.

O escopo está em [`ESCOPO.md`](ESCOPO.md) e o porquê de cada escolha em [`DECISION_LOG.md`](DECISION_LOG.md). Este arquivo é a sequência de trabalho (D15), passo a passo, para acompanhar com ele aberto.

## Como usar

- Um passo por vez, de cima para baixo. `[x]` é feito, `[ ]` é pendente.
- Entre parênteses, quem faz: **Alan**, **Claude** (arquitetura, pesquisa, instruções, papelada) ou **Codinho** (código).
- Cada etapa termina num **portão**: validação do Alan, papelada gravada e commit feito por ele. Só então a etapa seguinte começa.
- Primeiro uso perto de 20/01/2027, com data fixa e corte de escopo (D11). O plano não tem orçamento de horas.
- Onde aparece **em paralelo**, vários agentes trabalham ao mesmo tempo. O resto é fila, quase sempre porque depende do tablet, que é um só.

## Etapa 0 · Fundação

- [x] Hardware testado no equipamento real: SB3, MIDI, energia, pendrive, 4 canais de áudio
- [x] Ambiente montado: Android Studio, SDK, NDK, depuração sem fio
- [x] Repositório aberto, com README, changelog e decision log
- [x] Escopo do MVP fechado: `docs/ESCOPO.md` v1.1, 32 funções com código
- [x] Commit e push do escopo (Alan)

## Etapa 1 · Mock da tela com memorial descritivo

Objetivo: o Alan ver a tela inteira e validar olhando, antes de qualquer pesquisa ou código.

- [x] Montar o mock em HTML standalone, na proporção da tela do tablet, com todos os elementos TL, LB e DK do escopo (Claude)
- [x] Memorial em tooltip: cada elemento mostra o código da função, o que faz e o controle da SB3 ligado a ele (Claude)
- [x] Esquema da SB3 ao lado da tela, desenhado por nós, com os controles do MVP ligados aos mesmos códigos (Claude)
- [x] Lista de consulta no fim da página: código, função, controle, elemento de tela, comportamento (Claude)
- [x] Revisão do mock, falada, com o que mudar (Alan)
- [x] Ajustes até aprovar (Claude)
- [x] Atualizar o `ESCOPO.md` com o que o mock tiver mudado (Claude)
- [x] Registrar o que ficou combinado em 09/12: o cue depois que o loop é desligado volta a valer o ponto anterior, e a etapa da primeira faixa entra na sequência (Claude)
- [ ] **Portão:** mock aprovado em `docs/mobile_DJ_mock_v0.1.html`, papelada gravada, commit (Alan)

## Etapa 2 · Pesquisa de insumos

Objetivo: reunir bibliotecas e documentação só do que o MVP usa. Cada item sai com uma pergunta que a etapa 3 responde no tablet. **Em paralelo**, sem tablet.

- [x] Informar quais formatos de arquivo existem no pendrive (Alan). Lido do pendrive GATTIBONI em 09/12: no lado do Serato são 373 m4a e 214 mp3, em 35 crates; as tags do Serato estão presentes nos dois formatos
- [x] Áudio: biblioteca de saída em baixa latência com 4 canais (Claude)
- [x] Key lock: bibliotecas candidatas de mudança de tempo sem mudar o tom, com licença e custo de processamento (Claude)
- [x] Decodificação: como abrir mp3 e m4a no Android (Claude)
- [x] Serato: formato dos crates, das tags de comentário, tom e BPM, do grid e da visão geral da faixa, em mp3 e em m4a (Claude)
- [x] MIDI: lista oficial de mensagens da DDJ-SB3, publicada pela Pioneer, para os controles do escopo e para os LEDs (Claude)
- [x] Pendrive: forma certa de o app ler o volume USB no Android (Claude)
- [x] Onda: forma de desenhar e rolar duas ondas sem engasgo (Claude)
- [x] `docs/INSUMOS.md`: cada insumo com licença, fonte e a pergunta do teste (Claude)
- [x] Três consultas ao Perplexity nos pontos nublados e retorno incorporado ao `INSUMOS.md` v0.2 (Alan e Claude)
- [x] Decisões da pesquisa: D18 a D23 (Alan)
- [ ] **Portão:** insumos revisados, papelada gravada, commit (Alan)

## Etapa 3 · Bancada de testes

Objetivo: responder no tablet as perguntas da etapa 2. O teste de áudio vai primeiro e sozinho, porque o resultado dele pode mudar a arquitetura (D23). Os outros quatro vão num APK só, com um botão por teste, escritos **em paralelo** e validados numa sessão.

### 3A · T1, áudio e latência

- [x] APK do T1 em `spikes/sb3-latencia`: clique disparado pelo botão CUE da SB3, em 2 e em 4 canais, pelo caminho padrão, em modo exclusivo e com atributos de mixer preferidos; mostra o buffer e a latência que o Android informa (Claude, como o teste de 08/12)
- [x] Compilar e instalar no tablet (Claude)
- [x] Sessão de teste com a SB3: o que o Alan sente na mão em cada modo (Alan)
- [x] Leitura dos números do sistema durante o teste (Claude)
- [x] Veredito: cerca de 150 ms em 4 canais, aceitos pelo Alan; a D05 fica como está (D24)
- [x] **Portão:** resultado no changelog, decisão registrada, commit (Alan)

### 3B · T2 a T5, num APK só

- [x] Instruções para o Codinho: uma por teste e uma instrução-mãe que abre um agente por teste (Claude)
- [x] T2 · Biblioteca: com a chave única ligada, ler `database V2` e os crates do pendrive, montar a tabela, extrair o grid de faixas reais em mp3 e m4a, e medir a diferença entre as batidas do grid e os bumbos do áudio decodificado (Codinho)
- [x] T3 · Onda: duas ondas em três bandas rolando na tela (Codinho)
- [x] T4 · MIDI: capturar cada controle do escopo, comparar com a lista da Pioneer e acender os LEDs (Codinho)
- [x] T5 · Key lock: Bungee e Signalsmith com dois decks a ±8% e o tom travado, medindo o processamento (Codinho)
- [x] Auditoria do código da bancada, com de-para contra os princípios (Claude) e aceite (Alan)
- [x] Compilar e instalar no tablet (Claude)
- [x] Sessão de teste, com o monitor aberto e retorno falado (Alan)
  - [x] T2 · Biblioteca (09/12): banco, crates e grid provados; alinhamento inconclusivo
  - [x] T4 · MIDI (10/12): 41 controles capturados, jog e volumes; luzes fechadas em 11/12
  - [x] T3 · Onda (10/12): 118 quadros por segundo, compensação indistinta entre 150 e 200 ms
  - [x] T5 · Key lock (10/12): as duas bibliotecas leves e iguais no ouvido; Signalsmith escolhida (D26)
- [x] Na mesma sessão: conferir que MASTER LEVEL e HEADPHONES LEVEL atuam na placa sem depender do app (Alan)
- [x] Correções da bancada, numa instrução só (Codinho), com diff conferido (Claude) e β no tablet em 11/12 (Alan): reinício ao conceder o acesso, relatório que não apaga, telas do T2, T4 e T5, medição de quadros do T3
- [x] Registrar o resultado de cada teste; o que reprovar muda o plano antes de seguir (Claude). Nada reprovou; o que mudou está nas decisões D26 a D32
- [x] **Portão:** resultados no changelog, papelada, commit (Alan)

## Etapa 4 · Contrato de dados

Objetivo: o documento que o Codinho e os agentes consultam. Duas metades: a lista de funções, que vem do mock, e a interface entre os módulos, que só fecha com os resultados dos testes.

- [x] `docs/CONTRATO.md`, metade 1: cada função do escopo com entrada, saída e estados (Claude)
- [x] `docs/CONTRATO.md`, metade 2: fronteira e interface de cada módulo (motor, biblioteca, MIDI, tela, app), com a fonte de biblioteca plugável da D06 (Claude)
- [x] Bibliotecas escolhidas e suas licenças registradas no decision log (Claude)
- [x] Conversor de taxa de 48 para 44,1 kHz: escolha e licença (Claude)
- [x] Entram no contrato, vindos da bancada: mapa MIDI capturado (D27), reinício pós-acesso (D28), compensação da onda (D29), correção do grid em mp3 (D30), áudio decodificado em memória nativa (D32)
- [x] LB-07 · Liberar pendrive: decidir se entra no MVP (Alan)
- [x] Revisão e aprovação do contrato (Alan)
- [x] Grafo ligado, antes do esqueleto (D33)
- [ ] Esqueleto do projeto: passou para a rodada única, como fase A (D36)
- [x] **Portão:** contrato aprovado, papelada, commit (Alan)

## Rodada única · app inteiro, primeira versão (D36)

Decisão do Alan em 11/12: com o contrato fechado, o Codinho e os subagentes implementam o app inteiro de uma vez, e o primeiro teste no tablet já é com duas faixas, do começo ao fim, na controladora. As etapas 5, 6 e 7 abaixo ficam como referência do que a rodada cobre; o que der errado volta como correção.

- [x] Instrução-mãe e uma instrução por trilha, em `instrucoes/` (Claude)
- [x] Fase A: esqueleto com os sete módulos e os tipos do contrato (Codinho)
- [x] Fase B: cinco trilhas em paralelo, cada uma no seu branch: motor, biblioteca e carga, MIDI, tela, controle (Codinho)
- [x] Fase C: junção, módulo do app, build, testes e um PR só (Codinho)
- [x] Diff e auditoria por de-para do PR (Claude)
- [x] Instalar do branch e testar no tablet com a SB3, antes do merge (D39): faixas tocadas e mixadas (Alan)
- [x] Correções 1, no mesmo branch: visor de BPM sem o jog (D37), sync na carga (D38), luzes na abertura, manifesto (Codinho), com diff conferido (Claude) e β no tablet (Alan)
- [x] Contrato 1.1 e escopo 1.6 (Claude)
- [x] **Portão:** primeira versão tocando e mixando no tablet, papelada, merge do PR, que é o commit humano (Alan)

As etapas 5, 6 e 7 abaixo foram cobertas por esta rodada e ficam só como registro; as caixas delas deixam de ser marcadas.

## Pente-fino · o app tocando de verdade

Objetivo: achar o que só aparece tocando uma ou duas horas seguidas. O Alan leva o tablet e a SB3 no fim de semana de 12 e 13/12, com uma playlist nova nos dois pendrives.

- [ ] Tocar uma a duas horas e reportar tudo, na ordem em que aparecer (Alan)
- [ ] No mesmo uso: crate novo aparecendo, ordem dos crates contra o Serato, bateria, falhas de áudio, faixa em 48 kHz (Alan)
- [ ] Correções 2, com o que o uso mostrar e com o que já está na fila (Codinho):
  - app sem caminho para as luzes quando outro app segura a porta da SB3: tentar de novo ou avisar na tela
  - falha num envio de luz abandona o resto do lote
  - marca "sem grid" na tabela (hoje só aparece no deck)
  - mixer mantém a última posição quando a SB3 cai e volta: decidir
  - separar "SB3 presente" de "saída aberta" no estado do app
- [ ] Mixer e loop testados com sinal sintético, que a seção 7 do contrato pede: achar um jeito sem compilador C++ para Windows, ou medir no tablet (Claude e Codinho)
- [ ] **Portão:** papelada, commit (Alan)

## Etapa 5 · Primeira faixa de ponta a ponta

Objetivo: pôr o contrato à prova com o caminho mais fino que atravessa todos os módulos. Um agente só. Esse código fica e as trilhas crescem em cima dele.

- [ ] Instrução para o Codinho (Claude)
- [ ] Escolher uma faixa na lista, carregar no deck A, apertar play na SB3 e ouvir no master (Codinho)
- [ ] Validação no tablet (Alan)
- [ ] Corrigir o contrato onde a prática desmentiu o papel, e congelar (Claude)
- [ ] Decidir o Orca para a etapa 6 (Alan)
- [ ] **Portão:** faixa tocando, contrato congelado, papelada, commit (Alan)

## Etapa 6 · Desenvolvimento em paralelo

Objetivo: cada módulo completo dentro da própria pasta, com testes no computador. Quatro trilhas **em paralelo**; nenhuma toca na pasta da outra.

- [ ] Instrução-mãe e uma instrução por trilha (Claude)
- [ ] Trilha Motor: segundo deck, cue, sync, pitch, key lock, auto loop, jog, equalização, filtro, faders, crossfader, pré-escuta (Codinho)
- [ ] Trilha Biblioteca: crates, tabela com as sete colunas, ordenação (Codinho)
- [ ] Trilha MIDI: todos os controles do escopo, Load e Browse, LEDs (Codinho)
- [ ] Trilha Tela: a tela do mock, com ondas, dados da faixa, relógio, visor do loop e faixa de estado (Codinho)
- [ ] Revisão trilha por trilha (Alan)
- [ ] **Portão:** testes de todas as trilhas passando, papelada, commit (Alan)

## Etapa 7 · Integração no equipamento

Objetivo: o app inteiro no tablet, validado função por função pelos códigos do escopo, na ordem de um set.

- [ ] Juntar as trilhas e instalar no tablet (Codinho e Claude)
- [ ] Biblioteca: LB-01 a LB-06 (Alan)
- [ ] Deck: DK-01 a DK-07 (Alan)
- [ ] Jog: JG-01 e JG-02 (Alan)
- [ ] Mixer: MX-01 a MX-10 (Alan)
- [ ] Tela: TL-01 a TL-07 (Alan)
- [ ] Correções, que podem ir **em paralelo**; cada revalidação no tablet é em fila (Codinho)
- [ ] **Portão:** as 32 funções validadas, papelada, commit (Alan)

## Etapa 8 · Palco

Objetivo: o app aguentar uma noite.

- [ ] Set de duas horas sem falha de áudio (Alan)
- [ ] Bateria medida com o app rodando (Alan)
- [ ] Hub alimentado de verdade comprado e testado (Alan, D03)
- [ ] Pendrive ou SB3 desconectados no meio do set: o app se comporta e se recupera (Alan)
- [ ] Tela sempre ligada, notificações caladas, app protegido de ser encerrado pelo sistema (Codinho)
- [ ] Faixa em 48 kHz tocando certo na placa de 44.100 Hz (Alan)
- [ ] **Portão:** papelada, commit (Alan)

## Etapa 9 · Ensaio geral e primeiro uso

- [ ] Set completo em casa com o equipamento do dia (Alan)
- [ ] Ajustes finais (Codinho)
- [ ] Primeiro uso, perto de 20/01/2027, com o notebook de reserva (Alan)

## Depois do MVP

Na ordem do `ESCOPO.md`, cada item com fase própria: Channel FX, unidades FX1 e FX2, loop manual, busca por texto, arrastar colunas, medidor de master na tela.

Ideia do Alan em 11/12, ainda sem decisão: os efeitos sobem para o topo da fila na forma do Channel FX do Serato, com quatro efeitos de opção na tela e o escolhido jogado no knob de FILTER.
