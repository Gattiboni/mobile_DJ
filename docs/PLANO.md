# Plano · mobile_DJ

Versão 1.0, aprovada pelo Alan em 09/12/2026.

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
- [ ] Áudio: biblioteca de saída em baixa latência com 4 canais (Claude)
- [ ] Key lock: bibliotecas candidatas de mudança de tempo sem mudar o tom, com licença e custo de processamento (Claude)
- [ ] Decodificação: como abrir mp3 e m4a no Android (Claude)
- [ ] Serato: formato dos crates, das tags de comentário, tom e BPM, do grid e da visão geral da faixa, em mp3 e em m4a (Claude)
- [ ] MIDI: lista oficial de mensagens da DDJ-SB3, publicada pela Pioneer, para os controles do escopo e para os LEDs (Claude)
- [ ] Pendrive: forma certa de o app ler o volume USB no Android (Claude)
- [ ] Onda: forma de desenhar e rolar duas ondas sem engasgo (Claude)
- [ ] `docs/INSUMOS.md`: cada insumo com versão, licença, fonte e a pergunta do teste (Claude)
- [ ] **Portão:** insumos revisados, papelada, commit (Alan)

## Etapa 3 · Bancada de testes

Objetivo: responder no tablet as perguntas da etapa 2. Um APK só, com um botão por teste. Os testes são escritos **em paralelo**; a sessão no tablet é uma só.

- [ ] Instruções para o Codinho: uma por teste e uma instrução-mãe que abre um agente por teste (Claude)
- [ ] T1 · Áudio: 4 canais pela biblioteca escolhida e medição da latência (Codinho)
- [ ] T2 · Biblioteca: ler a pasta `_Serato_` do pendrive, listar os crates e extrair comentário, tom, BPM, grid e visão geral de faixas reais (Codinho)
- [ ] T3 · Onda: duas ondas em três bandas rolando na tela (Codinho)
- [ ] T4 · MIDI: capturar cada controle do escopo, comparar com a lista da Pioneer e acender os LEDs (Codinho)
- [ ] T5 · Key lock: dois decks tocando com o tempo alterado e o tom travado, medindo o processamento (Codinho)
- [ ] Revisão do código da bancada (Alan)
- [ ] Compilar e instalar no tablet (Claude)
- [ ] Sessão única de teste, com o monitor aberto e retorno falado (Alan)
- [ ] Na mesma sessão: conferir se MASTER LEVEL e HEADPHONES LEVEL mandam MIDI (Alan)
- [ ] Registrar o resultado de cada teste; o que reprovar muda o plano antes de seguir (Claude)
- [ ] **Portão:** resultados no changelog, papelada, commit (Alan)

## Etapa 4 · Contrato de dados

Objetivo: o documento que o Codinho e os agentes consultam. Duas metades: a lista de funções, que vem do mock, e a interface entre os módulos, que só fecha com os resultados dos testes.

- [ ] `docs/CONTRATO.md`, metade 1: cada função do escopo com entrada, saída e estados (Claude)
- [ ] `docs/CONTRATO.md`, metade 2: fronteira e interface de cada módulo (motor, biblioteca, MIDI, tela, app), com a fonte de biblioteca plugável da D06 (Claude)
- [ ] Bibliotecas escolhidas e suas licenças registradas no decision log (Claude)
- [ ] Revisão e aprovação do contrato (Alan)
- [ ] Esqueleto do projeto: compila vazio, módulos criados, testes rodando no computador, grafo ligado (Codinho)
- [ ] **Portão:** contrato aprovado, esqueleto compilando, papelada, commit (Alan)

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
