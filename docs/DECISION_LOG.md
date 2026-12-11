# Decision Log · mobile_DJ

Decisões numeradas, mais nova embaixo. Uma decisão nunca é apagada: quando muda, o status aponta para a que a substituiu.

Formato: **Contexto · Alternativas · Decisão · Racional · Relações · Responsável · Status.**

## Tipos de relação

A linha `**Relações.**` de uma decisão diz como ela se liga a decisões anteriores: `tipo Dnn (detalhe opcional)`, itens separados por ` · `. Fica na decisão mais nova; a volta é derivada por quem lê. Só vale tipo que está nesta tabela, e acrescentar um tipo é acrescentar uma linha aqui. Ao escrever uma decisão nova, a coluna "Como reconhecer" é a consulta para escolher o tipo.

| Tipo | Quando usar | Como reconhecer | Volta, lida na decisão antiga | Equivalente de mercado |
|---|---|---|---|---|
| substitui | a antiga deixa de valer inteira | A nova ocupa o lugar da antiga, e quem lê a antiga não segue mais nada dela. Se sobrar um pedaço valendo, é revisa. | substituída por | supersedes |
| revisa | muda parte; o resto da antiga segue valendo | A antiga continua de pé, menos um pedaço. O pedaço vai sempre nomeado no detalhe: item, trecho, regra. | revisada por | amends |
| detalha | acrescenta regra ou implementa, sem mudar a antiga | A antiga é uma decisão grande que reverbera em microdecisões; a nova abre um nó dela (regra, schema, implementação). Sem a nova, a antiga seguia valendo, só menos precisa. | detalhada por | refines |
| herda | aplica ou reforça o mesmo princípio em outro lugar | Assunto diferente, mesma razão. A nova não mexe na antiga: cita para dizer que segue o mesmo princípio. | princípio usado em | sem equivalente direto |
| depende de | só faz sentido enquanto a outra valer | É bloqueio: a nova usa algo que a outra criou. Se a outra cair ou for substituída, esta tem de ser revista. | condiciona | enables, constrains |
| consequência de | existe porque a outra foi tomada | É filha: a outra, uma vez tomada, implica esta. Escolher uma biblioteca leva à decisão de atualizá-la. Não abre um nó da outra (isso é detalha) nem fica bloqueada por ela (isso é depende de). | gera | derived from |
| contradiz | duas vigentes em tensão, ainda sem resolução | As duas valem e puxam para lados opostos. Fica registrado até uma terceira decisão resolver. | contradiz | conflicts with |
| relacionada | contexto útil que não cabe nos outros | Último recurso: as duas no mesmo nível, sem hierarquia. Se outro tipo couber, é o outro. | relacionada | related |

Em `substitui` e `revisa`, o status da decisão antiga aponta para a nova. Alternativa descartada não é relação: fica dentro da decisão que a descartou.

---

## D01 — 14/11/2026 · App pessoal, instalado por APK, com escopo fechado

**Contexto.** O Alan quer mobilidade para tocar: o Galaxy Tab S11 Ultra no lugar do notebook, com a DDJ-SB3, um hub USB e um pendrive.
**Alternativas.** (a) app de loja, genérico; (b) app próprio só com o que ele usa, instalado direto no tablet.
**Decisão.** (b). Dois decks com as ondas horizontais no topo; tudo que a DDJ-SB3 comanda responde no app; eco e reverb como únicos efeitos, na tela e na controladora; biblioteca só de leitura a partir do pendrive conectado; visual escuro padrão de mercado. Fora: loja, conta, rede, streaming, mais de dois decks, gerenciamento de biblioteca.
**Racional.** É para uso dele. A régua é sentir que nada falta, sem nada sobrando.
**Responsável.** Alan. **Status.** Revisada pela D10 (08/12) em dois pontos: eco e reverb saem do MVP, e "tudo que a DDJ-SB3 comanda" passa a ser a lista de funções do `docs/ESCOPO.md`. O resto segue vigente.

## D02 — 14/11/2026 · Hardware testado antes de qualquer código

**Contexto.** Três riscos podiam matar o projeto antes da primeira tela: o Android reconhecer a SB3, a saída separada de master e fone, e a energia pelo hub. Nenhum se resolve por leitura.
**Alternativas.** (a) testar o hardware com o que já existe e decidir depois; (b) partir do Mixxx; (c) escrever do zero direto.
**Decisão.** (a).
**Racional.** Um teste de minutos no equipamento real vale mais que qualquer palpite, e o resultado muda o tamanho do projeto.
**Responsável.** Alan. **Status.** Cumprida em 08/12: todos os riscos de hardware foram testados e nenhum travou. Segue como regra para todo desenho que dependa de equipamento ou de acesso externo.

## D03 — 08/12/2026 · Hub sem carregador; hub alimentado de verdade fica para janeiro

**Contexto.** Com o carregador na porta Power Delivery do hub (Lotus, 7 em 1), o áudio da SB3 caía, voltava em lugar errado ou sumia. Sem o carregador, o tablet alimenta a SB3 e tudo fica estável. O hub repassa a energia para o tablet em vez de alimentar as próprias portas.
**Alternativas.** (a) comprar agora um hub com fonte própria; (b) tocar na bateria com o hub atual, sem carregador, e deixar a compra para antes do primeiro uso.
**Decisão.** (b). Nada na porta Power Delivery do hub. Hub alimentado de verdade é comprado e testado antes de 20/01/2027.
**Racional.** O desenvolvimento não precisa do tablet carregando, e há mais de um mês até o primeiro uso.
**Relações.** consequência de D02 (achado do teste de hardware)
**Responsável.** Alan. **Status.** Vigente. Falta medir a bateria com o app rodando; a única medida é de hub e SB3 ligados por cerca de 2h30 com o tablet em 86%, sem o app.

## D04 — 08/12/2026 · App próprio; apps prontos descartados

**Contexto.** Antes de construir, valia saber se um app pronto resolvia.
**Alternativas.** (a) djay, da Algoriddim; (b) edjing; (c) partir do Mixxx; (d) app próprio.
**Decisão.** (d).
**Racional.** O djay ignorou a SB3 no tablet e só aceita no Android as controladoras da própria lista. O edjing exige plano pago para abrir e, mesmo aberto, fica sem ler o pendrive. O hardware faz tudo que precisa (D05), então o que falta é o software.
**Alternativas descartadas.** (c) ficou sem avaliação a fundo: o repositório oficial do Mixxx tem ambiente de build para Android e nenhuma release oficial para Android foi achada. Reavaliar no desenho do motor de áudio, como código de referência ou como base.
**Relações.** depende de D05 (só vale construir porque o áudio em 4 canais funciona) · detalha D01
**Responsável.** Alan. **Status.** Vigente.

## D05 — 08/12/2026 · Áudio pelo caminho padrão do Android, em 4 canais

**Contexto.** Para mixar, o app precisa mandar uma coisa para a pista e outra para o fone. A SB3 tem uma placa de 4 canais, e há relato público de aparelho Android que só entrega estéreo para esse tipo de placa.
**Alternativas.** (a) áudio padrão do Android, pedindo os 4 canais; (b) driver USB próprio dentro do app, falando direto com a placa.
**Decisão.** (a). Trilha de 4 canais por máscara de índice, em 44.100 Hz, com a SB3 como dispositivo de saída: canais 0 e 1 são o master, canais 2 e 3 são o fone. O efeito espacial do sistema fica fora do caminho.
**Racional.** Provado em 08/12 no equipamento real: 220 Hz só na caixa, 880 Hz só no fone, sem vazamento, com o log do tablet confirmando 4 canais roteados para a SB3. O caminho padrão é menos código e menos risco que um driver próprio.
**Alternativas descartadas.** (b): desnecessária neste tablet. Reavaliar se a latência do caminho padrão for alta demais para tocar, ou se o app for usado em outro aparelho.
**Relações.** consequência de D02
**Responsável.** Alan. **Status.** Vigente. Consequência já conhecida: a placa só aceita 44.100 Hz, então faixa em 48 kHz passa por conversão. Latência ainda sem medição, e é o maior risco em aberto: há relato público de 80 a 200 ms com 4 canais por USB em aparelhos mais antigos, inclusive Samsung (issue 942 do Oboe). O teste T1 mediu em 09/12: cerca de 150 ms em 4 canais, sem caminho rápido. O Alan aceitou e esta decisão segue vigente; a alternativa (b) foi para o roadmap (D24).

## D06 — 08/12/2026 · Biblioteca: Serato primeiro, atrás de módulo plugável

**Contexto.** O app mostra as playlists e as faixas do pendrive com comentário, tom e BPM, e usa o grid para o sync. O Alan prepara tudo no Serato e, quando leva pendrive para CDJ, converte para rekordbox pelo Lexicon. A turma que toca com ele usa Serato.
**Alternativas.** (a) pastas e arquivos, com o app analisando tudo sozinho; (b) export do rekordbox ou OneLibrary; (c) biblioteca do Serato.
**Decisão.** (c), como primeiro módulo de uma interface de fonte de biblioteca. Crates lidos da pasta `_Serato_` do pendrive; comentário, tom e BPM dos campos padrão do arquivo; grid da tag do Serato. Outro formato entra como outro módulo, sem reescrever o resto.
**Racional.** O pendrive já sai do Serato com a pasta `_Serato_`, e ninguém precisa passar pendrive pelo Lexicon para tocar no tablet. O comentário, que é como o Alan organiza a biblioteca, mora num campo padrão do arquivo.
**Alternativas descartadas.** (a) perde crates e obriga o app a analisar grid; (b) mantém o passo do Lexicon. OneLibrary existe desde 2025 (AlphaTheta, Algoriddim, Native Instruments); a participação do Serato e o formato por dentro ficaram sem verificação. Reavaliar como segundo módulo.
**Relações.** detalha D01 (biblioteca só de leitura)
**Responsável.** Alan. **Status.** Vigente. Pasta `_Serato_` inspecionada em 09/12 pelo computador: 35 crates, 587 faixas (373 m4a e 214 mp3) e as tags do Serato presentes nos dois formatos. Riscos que seguem: o formato do grid é documentado pela comunidade e o fabricante pode mudá-lo; no m4a as tags ficam guardadas de outro jeito que no mp3; a leitura do volume USB de dentro do app ainda está sem teste. Substitui a resposta de 14/11, "só pastas e arquivos".

## D07 — 08/12/2026 · Referência técnica só em fonte pública e open source

**Contexto.** O Alan trouxe duas skills de terceiros para agentes de código, uma de arquitetura Android e uma de engenharia reversa de apps, esta para ver como os apps de DJ da loja tratam o áudio.
**Alternativas.** (a) adotar as duas; (b) descartar as duas e trabalhar com fonte pública.
**Decisão.** (b). Referência: o código aberto do Mixxx, a especificação pública de áudio e de MIDI sobre USB, a tabela de mensagens MIDI que o fabricante publica para a SB3 e a documentação da comunidade sobre as tags do Serato. Nenhum app comercial é descompilado.
**Racional.** A skill de arquitetura impõe módulos, banco e rede de app corporativo, e o coração deste app é um motor de áudio nativo que ela nem menciona. A de engenharia reversa extrai API HTTP; o áudio de um app de DJ fica em biblioteca nativa compilada, e descompilar app pago é terreno jurídico ruim.
**Relações.** relacionada D08 (repositório privado pela mesma cautela)
**Responsável.** Alan. **Status.** Vigente. Reavaliar com uma necessidade concreta na mão.

## D08 — 08/12/2026 · Um repositório, em caminho sem espaço, privado, na main

**Contexto.** O SDK tinha sido instalado na pasta de usuário do Windows, que tem espaço no nome, e o NDK falha com espaço no caminho. A primeira pasta do projeto estava no Desktop, com o mesmo problema.
**Alternativas.** (a) documentação no Desktop e código em outra pasta; (b) tudo num repositório só, fora da pasta de usuário.
**Decisão.** (b). SDK em `C:\Android\Sdk`, repositório em `C:\mobile_DJ`, código e documentação juntos. Repositório privado em `github.com/Gattiboni/mobile_DJ`. Trabalho direto na `main`.
**Racional.** Dois lugares para o mesmo projeto é convite a divergência. Privado porque marca e direito autoral de terceiros ainda estão sem exame.
**Responsável.** Alan. **Status.** Vigente. O APK de teste de 08/12 entrou no repositório em `spikes/sb3-4ch` (D14).

## D09 — 08/12/2026 · Documentação no padrão do Career OS

**Contexto.** O Alan já tem um padrão de README, changelog e decision log, do qual gera grafo, e não quer modelo novo.
**Decisão.** `README.md` na raiz; `docs/CHANGELOG.md`, mais novo em cima, uma linha por entrada; `docs/DECISION_LOG.md`, decisões numeradas com a tabela de tipos de relação. Documentação no fim da rodada, quando o Alan chamar; o agente grava os arquivos e a mensagem de commit, o Alan lê, aprova e faz o commit. Agente nunca faz commit.
**Racional.** O formato independe de plataforma. O que muda para Android é conteúdo: o README ganha a tabela de hardware validado, porque o projeto depende de equipamento físico, e a versão do APK passa a aparecer no changelog quando houver APK do app.
**Relações.** herda D02 (o que está no README como validado foi testado no equipamento)
**Responsável.** Alan. **Status.** Vigente. Grafo do código e `.gitignore` entram com o primeiro código.

## D10 — 08/12/2026 · Escopo do MVP pelo mapa de função

**Contexto.** O roadmap v0.1, que eu escrevi em 08/12, saiu sem mapa de função: pedia horas e apertava prazo em cima de um escopo que ninguém tinha olhado controle por controle. O Alan parou e propôs olhar a tela do Serato e a controladora juntos, marcando o que ele usa.
**Alternativas.** (a) seguir com o roadmap v0.1 e fechar o escopo numa sessão de requisitos depois; (b) fechar o escopo primeiro, em cima dos prints marcados.
**Decisão.** (b). O escopo do MVP é a lista de funções do `docs/ESCOPO.md`. Entram: dois decks com play, cue, sync, pitch em ±8%, **key lock** e **auto loop**; jog para ajuste fino e busca; mixer inteiro com filtro passa-baixa e passa-alta; biblioteca só com os crates do pendrive e sete colunas ordenáveis; Load e Browse da controladora. Saem do MVP os efeitos: Channel FX primeiro e FX1 e FX2 depois, no roadmap. Ficam fora os pads, o Shift, o scratch e os decks 3 e 4.
**Racional.** A régua é o que o Alan usa num set: toca por tom, de ouvido, sem cue points. O filtro e a equalização bastam para mixar; os efeitos entram depois, com o app rodando.
**Alternativas descartadas.** Loop manual com in e out: na SB3 exige o Shift, que o Alan não usa; o auto loop é conta simples sobre o BPM. Fica no roadmap.
**Relações.** revisa D01 (efeitos e alcance dos controles) · detalha D01
**Responsável.** Alan. **Status.** Vigente. O roadmap v0.1 foi deixado de lado sem entrar no repositório; o plano que vale é o `docs/PLANO.md` (D16).

## D11 — 08/12/2026 · Data fixa com corte de escopo, no ritmo do Alan

**Contexto.** O primeiro uso está previsto para perto de 20/01/2027. O roadmap v0.1 pedia um orçamento de horas por semana.
**Alternativas.** (a) data fixa e escopo com linha de corte; (b) escopo fixo e data solta.
**Decisão.** (a). Sem orçamento de horas: o Alan toca o projeto no ritmo dele e avalia o calendário quando tiver o plano na mão.
**Racional.** O que protege a data é o corte de escopo, já feito na D10.
**Relações.** depende de D10
**Responsável.** Alan. **Status.** Vigente.

## D12 — 08/12/2026 · Tela: configuração zero e regras de interação

**Contexto.** A tela do Serato tem dezenas de opções que o Alan não usa, e o tablet tem toque, que o notebook não tem.
**Decisão.** (1) **Sem tela de configurações:** valores fixos no código, ajustados para o Alan; tela única, escura, na vista Extended. (2) **Onda em três bandas de cor**, com marca de batida e número de compasso, zoom fixo de dois compassos à frente da agulha, em desenho próprio. (3) **Carga por seleção:** tocar na linha seleciona, e os botões "Carregar A" e "Carregar B" carregam; os botões LOAD e o BROWSE da controladora fazem o mesmo. Faixa carregada nunca toca sozinha, e deck tocando recusa carga. (4) **Tocar na visão geral da faixa leva a agulha ao ponto tocado, com o deck parado ou tocando.** (5) **Ordenar pelo cabeçalho da coluna;** ordem das colunas fixa. (6) **Faixa de estado discreta** com SB3, pendrive e contador de falhas de áudio.
**Racional.** O app é ajustado para uma pessoa e para um jeito de tocar. O Load e o Browse da controladora custam quase nada depois que a seleção existe na tela, e tocar com eles é mais gostoso.
**Alternativas descartadas.** Arrastar a faixa para o deck: numa lista que rola, dá carga acidental. Busca por toque só com o deck parado, proposta minha: o Alan cortou. Sem Shift e sem os botões de busca, chegar ao drop de uma faixa pelo jog levaria dezenas de voltas, e ninguém encosta na tela de quem está tocando; quem cuida disso é o DJ, com o volume e o fader. Onda de uma cor só, estilo CDJ antiga: mais barata por pouco, e perde a distinção entre bumbo e chimbal; eu tinha chamado a colorida de cara e errei, o custo está em rolar a onda sem engasgo, que toda opção paga.
**Relações.** detalha D10 · herda D07 (desenho próprio, sem copiar o visual do Serato)
**Responsável.** Alan. **Status.** Vigente.

## D13 — 08/12/2026 · Ambiente: VS Code com o Codinho, Android Studio como bancada

**Contexto.** O Alan nunca desenvolveu para Android e estava a ponto de adotar o Orca como ambiente de agentes neste projeto.
**Alternativas.** (a) VS Code com o Codinho, que é o fluxo de sempre, e Android Studio para rodar, ler log e depurar; (b) Orca desde já.
**Decisão.** (a). O Orca é decidido depois, antes da fase paralela, com o projeto já compilando.
**Racional.** O Android Studio é necessário de qualquer jeito e já está instalado. O projeto compila por linha de comando, então o Codinho compila e testa sozinho. O Orca só ajudaria na fase paralela, e a documentação dele ficou sem leitura: a busca devolveu só os repositórios.
**Responsável.** Alan. **Status.** Vigente.

## D14 — 08/12/2026 · APKs de teste moram no repositório, em `spikes/`

**Contexto.** O APK de teste dos 4 canais estava em `C:\dev\sb3-spike`, fora do repositório, e vêm outros testes pela frente.
**Decisão.** Todo APK de teste entra em `spikes/`, uma pasta por teste. O de 08/12 foi movido para `spikes/sb3-4ch`. O `.gitignore` deixa de fora a saída de build, os APKs gerados e as chaves de assinatura; entra só o código.
**Racional.** Um lugar só para o projeto (D08), e o teste é o registro do que foi provado.
**Relações.** detalha D08 · herda D02
**Responsável.** Alan. **Status.** Vigente.

## D15 — 08/12/2026 · Sequência de trabalho: escopo, mock, pesquisa, testes, contrato, paralelo

**Contexto.** Com o escopo fechado, faltava a ordem das etapas até o código. O Alan propôs a sequência, e eu acrescentei dois ajustes.
**Decisão.** (1) **Escopo** documentado (`docs/ESCOPO.md`). (2) **Mock da tela** em HTML standalone, com memorial descritivo de cada função e do botão associado na controladora, em tooltip e em lista de consulta, para o Alan validar olhando. (3) **Pesquisa de insumos:** bibliotecas e documentação, só do que o MVP usa. (4) **Testes num APK só**, uma bancada com um botão por teste: os agentes escrevem os testes em paralelo, o Alan instala uma vez, testa tudo numa sessão com o monitor aberto e devolve um retorno só, falado. Revisado pela D23: o teste de áudio vai antes, sozinho. (5) **Contrato de dados** no repositório, fonte de consulta do Codinho e dos agentes. (6) **Desenvolvimento em paralelo.**
**Racional.** O mock não depende de biblioteca nenhuma e deixa claro o que a pesquisa precisa buscar. A lista de consulta do mock vira o contrato.
**Relações.** depende de D10 · herda D02 (teste antes de desenho que dependa dele)
**Responsável.** Alan. **Status.** Vigente. Confirmada pelo Alan em 09/12 a etapa curta entre o contrato e o paralelo: um agente só liga o caminho mais fino de ponta a ponta (escolher a faixa na lista, carregar no deck, apertar play na SB3, ouvir no master), para o contrato ser posto à prova antes de quatro agentes construírem em cima dele. Esse código fica. O contrato tem duas metades: a lista de funções, que o mock fechou, e a interface técnica entre os módulos, que só fecha depois dos testes. O passo a passo está no `docs/PLANO.md` (D16).

## D16 — 09/12/2026 · Plano em checklist, um arquivo aberto durante o trabalho

**Contexto.** Com o escopo e a sequência fechados, o Alan pediu o plano passo a passo, com caixas de marcar, antes do mock. Ele trabalha com o arquivo aberto ao lado e vai conferindo o que passa.
**Decisão.** `docs/PLANO.md`, dez etapas (0 a 9), cada passo com quem faz (Alan, Claude ou Codinho) e cada etapa fechada por um portão: validação do Alan, papelada e commit dele. Sem datas e sem horas, só o alvo de 20/01/2027 (D11). O plano marca onde há trabalho em paralelo: pesquisa, escrita dos testes, as quatro trilhas de desenvolvimento e as correções da integração.
**Racional.** O tablet é um só, então a validação é fila; o plano concentra o paralelo onde ele rende e deixa visível o que depende do Alan.
**Relações.** detalha D15 · depende de D10
**Responsável.** Alan. **Status.** Vigente, v1.0 aprovada em 09/12. Ocupa o lugar do roadmap v0.2, que não chegou a ser escrito.

## D17 — 09/12/2026 · Mock aprovado: referência visual do Codinho

**Contexto.** Etapa 1 do plano: um HTML standalone com a tela do tablet, o esquema da DDJ-SB3 desenhado por nós e a lista de consulta, tudo gerado de uma lista única de funções com os códigos do escopo. Passar o mouse mostra o memorial de cada função e acende o par dela na outra parte; play, cue, sync, key lock, auto loop, load, browse, seleção, ordenação e busca por toque respondem a clique.
**Decisão.** Mock v0.1 aprovado pelo Alan sem ressalva. Ele guardou o arquivo em `docs/mobile_DJ_mock_v0.1.html`, e é ali que o Codinho consulta a tela: junto com o contrato de dados, o mock é a referência do que construir. Ficam valendo do jeito que estão no mock: a disposição da tela, o cabeçalho do deck, o relógio em anel, a posição dos botões de carga, o zoom da onda e o desenho da visão geral da faixa em uma cor.
**Racional.** O escopo foi estressado antes, então o mock saiu sem surpresa. Validar olhando custa minutos; descobrir a mesma coisa no tablet custaria uma rodada de código.
**Alternativas descartadas.** Usar na visão geral o desenho que o Serato grava no arquivo: fica como opção se a pesquisa mostrar que é simples de ler; o desenho do mock já serve.
**Relações.** detalha D12 · depende de D10 · consequência de D15
**Responsável.** Alan. **Status.** Vigente. A onda detalhada do mock é sintética: serve de referência para zoom, cores e marcas de compasso, e o desenho real vem do áudio.

## D18 — 09/12/2026 · Biblioteca lida do banco do Serato, com leitor próprio

**Contexto.** A pesquisa de insumos leu o pendrive GATTIBONI pelo computador. O arquivo `_Serato_/database V2`, de 575 KB, traz título, artista, álbum, tom, BPM, duração e comentário das 587 faixas; os 35 crates trazem as listas, com caminho relativo ao pendrive; o grid e a visão geral ficam em tags dentro de cada arquivo de música.
**Alternativas.** (a) abrir os 587 arquivos para montar a tabela; (b) ler o `database V2` para a tabela, os crates para as listas, e a tag do arquivo só ao carregar a faixa no deck. Para ler: (c) biblioteca TagLib; (d) leitor próprio em Kotlin.
**Decisão.** (b) e (d). O leitor junta os dois registros que o banco traz para cada faixa, um completo e um vazio, ficando com o completo. Lê o grid no mp3 (frame GEOB "Serato BeatGrid" do ID3 2.4) e no m4a (átomo `com.serato.dj:beatgrid`, em base64). É validado rodando nas 587 faixas do pendrive, com toda falha listada. Só os bytes das tags entram no repositório como caso de teste; os arquivos de música ficam fora.
**Racional.** Abrir 587 arquivos num pendrive FAT32 seria lento, e o banco entrega a tabela inteira de uma vez. O que há para ler é pouco e foi conferido byte a byte nos arquivos do Alan; a TagLib é código nativo com ponte a manter, não lê o banco nem os crates, e usaríamos uma fração dela.
**Alternativas descartadas.** (c): reavaliar se o leitor próprio falhar em arquivos fora do padrão.
**Relações.** detalha D06 · herda D07 (formato conferido nos arquivos e em documentação pública, sem copiar código)
**Responsável.** Alan. **Status.** Vigente. Limite do que foi conferido: o grid de duas faixas, as duas com um marcador só; faixa com BPM variável ainda sem exemplo.

## D19 — 09/12/2026 · Pendrive lido por chave única de acesso a arquivos

**Contexto.** No Android, cada app precisa de permissão própria para ler um pendrive. O que leu o pendrive em 07/12 foram o app Arquivos e o YouTube Music.
**Alternativas.** (a) acesso a todos os arquivos (`MANAGE_EXTERNAL_STORAGE`), que o Alan liga uma vez nas configurações; (b) seletor de pasta do Android, a cada pendrive novo.
**Decisão.** (a).
**Racional.** Um toque na instalação e qualquer pendrive aparece sozinho, com caminho direto e leitura rápida. A restrição a essa permissão é da loja do Google, e o app é instalado por APK (D01).
**Alternativas descartadas.** (b): é o caminho aceito pela loja. Como a fonte de biblioteca é plugável (D06), a troca mexeria num módulo só.
**Relações.** detalha D06 · depende de D01
**Responsável.** Alan. **Status.** Vigente. Falta o teste no tablet (T2).

## D20 — 09/12/2026 · Tom em Camelot, como no Serato do Alan

**Contexto.** O banco do Serato guarda o tom em notação musical (Fm, G#m, Ebm), com sustenido e bemol misturados. O Serato do Alan mostra em Camelot (1A, 4A), convertendo na hora de exibir.
**Decisão.** O app converte ao mostrar e ordena a coluna Key na sequência Camelot, 1A, 1B, 2A até 12B.
**Racional.** O Alan toca subindo o tom e lê Camelot. Ordem de texto poria o 10A antes do 2A.
**Relações.** detalha D10 (LB-03 e LB-04)
**Responsável.** Alan. **Status.** Vigente.

## D21 — 09/12/2026 · Decodificação pelo Android, faixa inteira na memória em 44.100 Hz

**Contexto.** A biblioteca tem só mp3 e m4a. Das 199 faixas que trazem a taxa de amostragem, 76 estão em 48.000 Hz, e a placa da SB3 só aceita 44.100 Hz (D05). A maior faixa tem 11,9 minutos.
**Alternativas.** (a) decodificador do próprio Android; (b) decodificador embarcado no app.
**Decisão.** (a). A faixa é decodificada inteira ao carregar no deck e convertida para 44.100 Hz nessa hora, uma vez. O Android 17 do tablet traz decodificadores que rodam dentro do processo do app; são pedidos pelo nome, com queda para o padrão.
**Racional.** Sem dependência e sem licença a carregar. Faixa na memória simplifica busca, loop e onda; no pior caso são perto de 250 MB para os dois decks.
**Alternativas descartadas.** (b): reavaliar se o tempo de carga ou o alinhamento do grid reprovarem no teste.
**Relações.** consequência de D05 (taxa única da placa) · detalha D10
**Responsável.** Alan. **Status.** Vigente. Dois riscos com teste marcado: o tempo de carga, e o deslocamento entre o começo do áudio como o Serato decodifica e como o Android decodifica. Em mp3 o deslocamento conhecido é da ordem de 26 ms; em m4a, que é 64% da biblioteca, ninguém publicou medição.

## D22 — 09/12/2026 · Key lock: Bungee e Signalsmith no teste

**Contexto.** O key lock está no MVP (D10) e é o item mais caro em processamento. Não existe medição pública em ARM para nenhuma biblioteca, e os apps comerciais usam uma biblioteca paga, a élastique.
**Alternativas.** Bungee (MPL 2.0); Signalsmith Stretch (MIT); SoundTouch (LGPL); Rubber Band (GPL ou licença paga).
**Decisão.** Bungee e Signalsmith vão ao teste T5, lado a lado. SoundTouch fica de reserva. Rubber Band fica fora pela licença. Com o pitch em zero, o key lock sai do caminho e o áudio passa intacto.
**Racional.** As duas primeiras têm licença que não amarra o app. A escolha entre elas é pelo ouvido do Alan e pelo uso do processador no tablet.
**Alternativas descartadas.** Rubber Band: a GPL obrigaria o app inteiro a ser GPL se um dia for distribuído. Reavaliar, junto com a élastique, se as duas primeiras reprovarem: a documentação do SoundTouch fala em cerca de 100 ms de latência, o que enfraquece a reserva.
**Relações.** detalha D10 (DK-05) · relacionada D08 (cautela com licença)
**Responsável.** Alan. **Status.** Vigente, revisada pela D26: o teste foi feito e a escolha recaiu na Signalsmith. Bungee e Signalsmith não aparecem em nenhum app de DJ conhecido: são as menos provadas em palco.

## D23 — 09/12/2026 · Teste de áudio primeiro e sozinho

**Contexto.** O retorno do Perplexity sobre latência trouxe um relato no repositório do Oboe (issue 942), que eu conferi na fonte: com controladoras de DJ por USB, 2 canais davam cerca de 5 ms e 4 canais davam 150 a 200 ms num Pixel 3a e num Galaxy S10; 114 ms num Pixel 6; cerca de 80 ms num Galaxy S9 já em 2 canais. A explicação dos mantenedores é que muitos aparelhos só dão o caminho rápido a trilhas de até 2 canais. O app precisa de 4. O teste de 08/12 provou os canais separados e não mediu atraso. Para o Galaxy Tab com Android 17 não há medição publicada.
**Alternativas.** (a) manter o T1 dentro do APK único, junto dos outros quatro; (b) fazer o T1 antes, sozinho.
**Decisão.** (b). O T1 dispara som pelo botão CUE da SB3 em 2 e em 4 canais, pelo caminho padrão, em modo exclusivo e com atributos de mixer preferidos (recurso do Android 14 em diante, só para USB). Se a latência em 4 canais reprovar nos três, a D05 reabre com o driver USB próprio na mesa, antes de qualquer outra frente andar.
**Racional.** Nas palavras do Alan, latência é das coisas mais frustrantes de quem mexe com áudio: resolve-se agora, sem deixar pendência. É o único resultado de teste que pode mudar a arquitetura, e o teste é pequeno.
**Relações.** revisa D15 (item 4: os testes deixam de ir todos num APK só; o T1 vai antes) · depende de D05
**Responsável.** Alan. **Status.** Cumprida em 09/12; resultado e veredito na D24. A régua provisória que eu tinha posto aqui (acima de 60 ms atrapalha) não valeu para o Alan.

## D24 — 09/12/2026 · Latência de cerca de 150 ms aceita; áudio segue pelo caminho padrão

**Contexto.** O teste T1 rodou no tablet com a SB3, com um clique disparado pelo botão CUE em sete modos. Em nenhum o Android concedeu modo exclusivo, baixa latência ou MMAP. Com 2 canais, a latência informada ficou em cerca de 70 ms e o Alan sentiu quase zero. Com 4 canais ficou em cerca de 150 ms em todos os modos, inclusive com atributos de mixer preferidos, e o Alan sentiu um atraso que descreveu como contornável. O sistema tem uma saída rápida para a SB3, de 27 ms, só em estéreo. A 128 BPM, 150 ms é perto de um terço de batida.
**Alternativas.** (a) aceitar os 150 ms e seguir pelo caminho padrão; (b) driver USB próprio, que traz a latência para a casa de 10 ms, custa semanas, provavelmente leva o MIDI junto e põe o prazo de 20/01 em risco; (c) um teste a mais, com bumbo a 128 BPM, antes de decidir.
**Decisão.** (a). O teste do bumbo não foi feito: não era coisa de cinco minutos, e o Alan dispensou. A onda na tela é desenhada com o mesmo atraso da saída, para a agulha bater com o que se ouve.
**Racional.** Nas palavras do Alan: é o mesmo atraso que ele sempre sentiu no Serato, com uma única exceção num Mac novo; em 03/12 ele tocou em duas CDJs de ponta, num clube com sistema de som muito bom, corrigindo perto de meia batida de ouvido. Quem toca na noite corrige de ouvido. Sync, mixagem e pré-escuta não são afetados, porque os dois decks e as duas saídas atrasam igual.
**Alternativas descartadas.** (b) vai para o roadmap, como último item: só entra se o atraso incomodar no uso real, no cue em batidinhas ou no ajuste pelo jog.
**Relações.** consequência de D23 · detalha D05 (mantida, com a latência medida)
**Responsável.** Alan. **Status.** Vigente. Limites da medição: o número é o que o sistema informa, sem medição acústica, e não inclui o tempo do MIDI nem o da placa.

## D25 — 09/12/2026 · Bancada de testes num projeto só, mantida como laboratório

**Contexto.** A etapa 3B pedia quatro testes no tablet (biblioteca, onda, MIDI e key lock). Os testes anteriores foram APKs soltos, compilados sem Gradle. O app vai precisar de Gradle, Kotlin, CMake e NDK juntos, e isso nunca tinha rodado nesta máquina.
**Alternativas.** (a) quatro APKs soltos, como os anteriores; (b) um projeto Gradle com um botão por teste e um módulo comum; (c) começar direto pelo esqueleto do app.
**Decisão.** (b), em `spikes/bancada`, pacote `dev.gattiboni.bancada`. Bibliotecas de terceiros são baixadas na compilação, presas a commit, e registradas em `THIRD_PARTY.md`; nenhum código de terceiros entra no repositório. A bancada fica versionada depois dos testes, como laboratório para dúvidas futuras de luz, controle, latência ou biblioteca. Os relatórios de cada sessão ficam em `spikes/bancada/resultados`. Leitores do Serato e decodificador saem dela para o app na etapa 4.
**Racional.** Um projeto só prova a cadeia de compilação antes do app e divide o que é comum. Manter a bancada custa pouco e evita sujar o app com experimento. A licença da PFFFT, dependência indireta da Bungee com texto próprio no estilo BSD, foi aceita pelo Alan: o app é pessoal e não é distribuído.
**Relações.** detalha D14 (a bancada é mais um teste em `spikes/`) · detalha D15 (item dos testes antes do contrato)
**Responsável.** Alan. **Status.** Vigente.

## D26 — 10/12/2026 · Key lock com Signalsmith Stretch

**Contexto.** O T5 rodou as duas candidatas da D22 no tablet, com dois decks varrendo o andamento de 8% abaixo a 8% acima por 60 segundos cada. As duas ficaram em cerca de 6% do tempo disponível por pedaço de áudio, sem falha. O Alan não ouviu diferença entre elas nem para o original, numa faixa com linha de baixo que denunciaria mudança de tom. O atraso próprio da Bungee foi de cerca de 220 ms e o da Signalsmith, 120 ms.
**Alternativas.** (a) Bungee; (b) Signalsmith Stretch; (c) manter as duas atrás da mesma interface e escolher depois.
**Decisão.** (b). Com o key lock desligado, o deck toca como toca-discos, sem biblioteca e sem esse atraso.
**Racional.** Som e processamento empatam. O atraso próprio se soma ao da saída e aparece quando o DJ mexe no pitch ou empurra o jog: 100 ms a menos pesa para quem acerta a batida de ouvido. A licença é MIT, só cabeçalhos, e a questão da PFFFT some do app. A Bungee converteria 48 kHz para 44,1 de brinde, mas o conversor é necessário de qualquer jeito para o key lock desligado.
**Relações.** revisa D22 (a escolha entre as duas candidatas está feita; SoundTouch segue de reserva e Rubber Band fora) · consequência de D25
**Responsável.** Alan. **Status.** Vigente. Limite: duas faixas m4a, 60 segundos por modo; a etapa 5 confirma no uso.

## D27 — 11/12/2026 · Mapa MIDI do app vem da captura na SB3; luzes pela nota do próprio botão

**Contexto.** A lista oficial da Pioneer tinha sido lida por extração automática com defeito e valia só como hipótese. O T4 capturou os 41 controles do escopo na SB3 do Alan e testou as luzes. A captura desmentiu a hipótese em três pontos: LOAD vem no canal 7, FILTER usa um par de controles por canal (0x17 e 0x37, 0x18 e 0x38), e o jog manda controles diferentes pelo topo (0x23) e pela borda (0x21).
**Alternativas.** (a) mapa escrito a partir da lista da Pioneer; (b) mapa gerado da captura na controladora real.
**Decisão.** (b). O mapa do app nasce de `spikes/bancada/resultados/t4_mapa_2026-12-10.json` (controles) e do relatório de luzes de 11/12. Luz de botão acende mandando de volta a nota do botão com valor 127 e apaga com 0, sem mensagem de abertura e sem áudio aberto. Luz de nível: controle 0x02 no canal do deck. 1/2X e 2X não têm luz. MASTER LEVEL e HEADPHONES LEVEL agem na placa da SB3 e o app ignora os dois. Topo e borda do jog fazem a mesma coisa no MVP, que não tem scratch.
**Racional.** A controladora real é a fonte de verdade. O mapa em arquivo permite conferir e refazer sem reler código.
**Relações.** detalha D10 (funções MX-06, MX-07 e MX-10 e os controles de cada função) · herda D02 (hardware testado antes do desenho)
**Responsável.** Alan. **Status.** Vigente. A luz de nível não tem botão para capturar: o número veio da lista da Pioneer e foi confirmado no olho.

## D28 — 11/12/2026 · Chave única: o app se reinicia sozinho depois da concessão

**Contexto.** No primeiro uso do T2 o app achou o pendrive e não leu nada. O Android só dá a um processo o direito de ler o volume USB no nascimento do processo: conceder o acesso com o app aberto não basta. Conferido no tablet pelos grupos do processo antes e depois de um reinício.
**Alternativas.** (a) pedir ao usuário que feche e abra o app; (b) o app detectar que nasceu sem o acesso e se reiniciar sozinho ao voltar da tela do Android, com um botão de reinício como reserva.
**Decisão.** (b). Provado na bancada em 11/12: instalação do zero, concessão, processo novo em menos de 1 segundo e biblioteca lida de primeira. No app, o estado do nascimento é lido na classe de aplicação.
**Racional.** A D12 pede zero configuração. Um passo manual escondido no primeiro uso é o tipo de coisa que falha num palco.
**Relações.** detalha D19 (como a chave única passa a valer) · herda D12 (zero configuração)
**Responsável.** Alan. **Status.** Vigente.

## D29 — 10/12/2026 · Onda por Canvas, compensada pela latência que o Android informa

**Contexto.** O T3 desenhou duas ondas em três bandas a 120 Hz: 117,9 quadros por segundo medidos, nenhum acima do prazo, lisas no olho do Alan. Com a onda atrasada em 150 ms e em 200 ms ele não viu nem ouviu diferença; o Android informou entre 170 e 205 ms de latência na saída durante as sessões.
**Alternativas.** (a) OpenGL; (b) Canvas do Android. Para o atraso: (c) valor fixo; (d) controle para o DJ ajustar; (e) o valor que o Android informa, lido da saída de áudio.
**Decisão.** (b) e (e). O desenhista fica atrás de uma interface, e OpenGL é ponto de extensão sem implementação.
**Racional.** Canvas dá conta com folga e é o caminho mais simples. Um controle de compensação contraria a D12 e o Alan não distingue 50 ms de diferença. A latência informada varia com o buffer, então um número fixo erraria.
**Relações.** detalha D24 (a onda desenhada com o mesmo atraso da saída) · detalha D17 (cores e zoom do mock) · herda D12
**Responsável.** Alan. **Status.** Vigente.

## D30 — 11/12/2026 · Grid: correção fixa só em mp3; faixa sem grid fica sem sync, sinalizada

**Contexto.** A pergunta era se as batidas do grid do Serato caem nos bumbos do áudio decodificado pelo Android. A medição automática do T2 foi inconclusiva. No T3, com o valor real do grid lido no pendrive e o olho do Alan: um m4a cravou no valor do Serato (0,12 para 0,1212 s) e um mp3 cravou 30 ms antes (0,18 para 0,2131 s). O Mixxx documenta correção de 26 ms em 44,1 kHz e 24 ms em 48 kHz para mp3 com decodificadores dessa família, o tamanho de um quadro de mp3. Os dez mp3 do lote do T2 foram codificados pela mesma ferramenta e têm o mesmo cabeçalho. Uma faixa do pendrive tem a marca de grid vazia, embora o banco traga BPM.
**Alternativas.** (a) nenhuma correção, e o DJ ajusta no jog; (b) correção fixa por formato; (c) correção medida faixa a faixa.
**Decisão.** (b): m4a sem correção, mp3 com correção fixa, de valor a confirmar na etapa 5 com mais faixas e de ouvido, com dois decks em sync. O caso de 48 kHz é conferido quando existir o conversor. Quem define se a faixa tem sync e marcas de batida é o grid, e a faixa sem grid aparece sinalizada.
**Racional.** Duas faixas em sync com erros opostos somariam um desvio audível. A correção fixa é barata e o valor fica num lugar só. Faixa sem grid é defeito da análise do Serato: o DJ refaz no computador, e o app só precisa avisar.
**Relações.** detalha D18 (leitura do grid) · detalha D21 (o decodificador do Android) · detalha D10 (LB-06, faixa sem análise)
**Responsável.** Alan. **Status.** Vigente. Limite: um m4a e um mp3 medidos no olho, com passo de 10 ms.

## D31 — 10/12/2026 · Instruções do Codinho: pasta fora do Git, de-para na entrega, auditoria no retorno

**Contexto.** A etapa 3B trouxe duas novidades: instrução que referencia outras instruções (uma mãe e quatro filhas) e volume de código novo que o Alan não revisa linha a linha. O ciclo de mostrar a instrução no chat, esperar aprovação e só então gravar custava uma ida e volta por rodada.
**Alternativas.** (a) instrução colada no chat do Codinho, como antes; (b) instruções gravadas no repositório e versionadas; (c) instruções gravadas no repositório, fora do versionamento.
**Decisão.** (c). Pasta `instrucoes/` na raiz, no `.gitignore`. O Claude grava direto e entrega no chat um de-para contra os princípios e contra o plano; o Alan aprova e manda uma linha ao Codinho. As instruções são apagadas no fechamento da rodada. No retorno, código novo é auditado pelo Claude por de-para; código alterado vem com diff e com o relatório do Codinho por arquivo (o que era, o que virou, por quê).
**Racional.** A instrução é efêmera e o resultado dela é o código. O de-para deixa os dois conferirem o trabalho um do outro numa página. A visibilidade sobre desvios vale mais do que a leitura integral.
**Relações.** detalha D13 (ambiente e papéis) · relacionada D15
**Responsável.** Alan. **Status.** Vigente. Em aberto, para decidir antes da etapa 6 junto com o Orca: cada subagente no seu branch, o coordenador junta e abre um PR, e o merge vira o commit humano.

## D32 — 09/12/2026 · Tempo de carga da faixa aceito; acelerar vai para o roadmap

**Contexto.** Decodificar uma faixa de 6 minutos levou de 2 a 14 segundos nas sessões, e a análise da onda mais 2. A variação não foi explicada: o mesmo arquivo levou 6 e 14 segundos em momentos diferentes. Uma faixa de 12 minutos passa de 130 MB na memória do lado Kotlin.
**Alternativas.** (a) aceitar e seguir; (b) investigar e otimizar agora; (c) tocar enquanto o resto decodifica.
**Decisão.** (a). Acelerar a carga entra no roadmap. Para o contrato: o áudio decodificado mora em memória nativa, e a causa da variação é investigada quando a carga for trabalhada.
**Racional.** Nas palavras do Alan: ele tem cerca de 6 minutos para escolher e sincronizar a próxima faixa, e faixa acima de 8 minutos é rara na biblioteca dele.
**Relações.** detalha D21 (faixa inteira na memória) · herda D11 (data fixa, com corte de escopo)
**Responsável.** Alan. **Status.** Vigente.

## D33 — 11/12/2026 · Grafo do código versionado desde a bancada

**Contexto.** O plano previa ligar o grafo junto com o esqueleto do app. A bancada trouxe o primeiro código de verdade, incluindo os leitores do Serato e o decodificador, que vão migrar para o app, e a etapa 6 terá agentes trabalhando em paralelo.
**Alternativas.** (a) esperar o esqueleto do app; (b) ligar agora, sobre o código de teste.
**Decisão.** (b). O grafo é só de código, gerado localmente e sem chamada de API, e entra no mesmo commit do código que o motivou. O escopo fica em `.graphifyignore`. No fechamento de cada rodada rodam `graphify extract . --code-only --force` e `graphify cluster-only . --no-label` antes do `git add`. Entram no Git `GRAPH_REPORT.md`, `graph.json` e `graph.html`.
**Racional.** O coordenador e os subagentes consultam o grafo para saber o que já existe e o que uma mudança afeta, sem reler o repositório inteiro. Ligar antes do contrato deixa o hábito pronto quando o app nascer.
**Relações.** detalha D13 (ambiente) · detalha D31 (o que o agente consulta) · revisa D15 (o grafo entra antes do esqueleto, e não junto)
**Responsável.** Alan. **Status.** Vigente.

## D34 — 11/12/2026 · Contrato de dados 1.0 aceito

**Contexto.** A etapa 4 pedia o documento que os agentes consultam: o que cada módulo recebe e devolve e o que cada função do escopo faz em cada situação. A versão 0.1 trouxe sete perguntas ao Alan.
**Alternativas.** Para o sync: o desenho que eu tinha proposto, com a luz apagando ao mexer no pitch, ou o padrão do mercado. Para o conversor de taxa: r8brain-free-src (MIT) ou o conversor do Oboe (Apache 2.0).
**Decisão.** `docs/CONTRATO.md` 1.0 vale como fonte para as instruções. Sete módulos com fronteira imposta pelo compilador; só o controle decide, só o motor toca, só a biblioteca conhece o Serato. Sync igual ao Simple Sync do Serato, na configuração do Alan (encaixe no grid ligado, sync desfeito ao carregar faixa), com o desligar num toque na tela, porque o Shift está fora. Key lock ligado ao carregar. Auto loop parte de 4 batidas e lembra o último tamanho. Faders e knobs partem de valores seguros e assumem ao serem mexidos. Pitch da faixa nova segue a posição física do fader. LB-07 (Liberar pendrive) e a lista Todas as faixas entram no MVP, que passa a 33 funções. Conversor de taxa: r8brain-free-src, com o do Oboe de reserva.
**Racional.** Nas palavras do Alan sobre o sync: implementar o padrão do mercado, sem inventar um jeito novo de fazer. O r8brain foi feito para conversão fora do tempo real, que é o caso da carga; o tempo no tablet ainda não foi medido.
**Relações.** consequência de D15 (o contrato sai do mock e dos testes) · revisa D10 (o MVP ganha LB-07 e a lista Todas as faixas; DK-03 detalhado) · detalha D26, D27, D28, D29, D30 e D32 (entram no contrato)
**Responsável.** Alan. **Status.** Vigente.

## D35 — 11/12/2026 · Um branch por agente e um PR só; o merge é o commit humano

**Contexto.** Na bancada os agentes trabalharam sem commit, soltos na pasta, porque a regra era que agente não commita. Não houve diff por agente, e quatro builds na mesma pasta se quebraram. A D31 deixou o fluxo novo em aberto.
**Alternativas.** (a) manter tudo solto na `main`, sem commit de agente; (b) cada subagente no seu branch e na sua pasta de trabalho, o coordenador junta num branch de integração e abre um PR.
**Decisão.** (b). Agente pode commitar no próprio branch. Nenhum agente commita na `main`, faz merge na `main` ou força push. O coordenador faz push só do branch de integração e abre o PR. O Alan revisa, com o diff do PR e a auditoria por de-para do Claude, e faz o merge.
**Racional.** O que a regra antiga protegia era a `main`, e ela continua protegida. O PR dá diff por trilha, histórico e revisão num lugar só, e as pastas de trabalho separadas resolvem o conflito de build.
**Relações.** revisa D31 (fecha o ponto em aberto) · revisa D08 (o trabalho deixa de ser direto na `main` quando há agentes; a `main` segue como linha única) · detalha D13
**Responsável.** Alan. **Status.** Vigente.

## D36 — 11/12/2026 · App inteiro numa rodada só

**Contexto.** O plano previa esqueleto, depois uma primeira faixa de ponta a ponta com um agente, depois quatro trilhas em paralelo e por fim a integração, com um portão em cada passo. Com o contrato aceito, o Alan quis encurtar.
**Alternativas.** (a) seguir as etapas 5, 6 e 7 em sequência, com validação no tablet entre elas; (b) uma rodada só: o coordenador faz o esqueleto, abre as trilhas em paralelo, junta e entrega o app inteiro para um teste de verdade.
**Decisão.** (b). O primeiro teste no tablet já é com duas faixas do começo ao fim, na controladora. O que der errado volta como correção.
**Racional.** Nas palavras do Alan: o app é só para ele, a primeira versão pode dar errado, e o contrato foi feito para permitir essa velocidade. O risco assumido é achar na integração um defeito de contrato que a primeira faixa teria mostrado mais cedo, com retrabalho em mais de um módulo.
**Relações.** revisa D15 (itens da primeira faixa e do desenvolvimento em paralelo passam a uma rodada) · herda D11 (data fixa) · depende de D34 e D35
**Responsável.** Alan. **Status.** Vigente.

## D37 — 11/12/2026 · O BPM da tela nunca mostra o jog

**Contexto.** No primeiro teste no tablet o número de BPM subia e descia enquanto o Alan girava o jog, e de vez em quando oscilava 0,1 sozinho, com os decks em sync. O contrato 1.0 mandava mostrar o BPM original vezes o andamento efetivo, que inclui o empurrão. Um único passo avulso do jog dá 0,083% por 60 ms, ou 0,107 BPM em 128.
**Alternativas.** (a) manter o visor com o empurrão e baixar a força do jog; (b) tirar o empurrão do visor e deixar o jog como está.
**Decisão.** (b). O BPM atual é o BPM original vezes o andamento do pitch ou do sync. O empurrão continua no andamento efetivo, que é o que o motor e a onda usam. Sensibilidade e teto do jog ficam como estão.
**Racional.** Nas palavras do Alan, o número mexendo bagunça a cabeça de quem toca, e a força do empurrão está boa: mais fraco viraria a coisa mais chata do mundo. A pesquisa confirmou que o empurrão do jog é uma aceleração temporária que volta ao soltar, e nenhuma fonte manda o visor acompanhar. O erro era do contrato.
**Relações.** revisa D34 (seção 3.3 do contrato, que passa à versão 1.1)
**Responsável.** Alan. **Status.** Vigente.

## D38 — 11/12/2026 · Carregar faixa desliga o sync dos dois decks

**Contexto.** Depois de uma mixagem com sync, o Alan carregou a faixa seguinte no deck que tinha saído. O app desligava só o sync do deck que recebia a faixa. O outro ficava com o sync aceso, só dava para desligar pela tela, e mexer no pitch do deck novo arrastava o andamento da faixa que estava tocando para a pista. O contrato 1.0 deixava dois pontos do sync para conferir no Serato.
**Alternativas.** (a) manter: a carga desliga só o sync do próprio deck; (b) a carga concluída desliga o sync dos dois decks, e o deck que segue tocando mantém o andamento.
**Decisão.** (b). A faixa nova entra com o pitch na posição física do fader. O outro deck fica exatamente no andamento em que estava, sem salto, e o fader dele segue relativo a partir dali, até a próxima faixa carregada nele. Carga que falha ou é cancelada deixa tudo como estava.
**Racional.** O fluxo vira um ciclo que nunca quebra: carregou, apertou SYNC no deck novo, emparelhou, sem ir à tela. O estado do BPM da faixa que está tocando nunca muda por causa de uma carga. A página de sync do Serato sustenta o resto: pitch relativo depois do sync desligado, e pitch absoluto do fader ao recarregar a faixa. Fader físico fora de posição é arrumação do DJ.
**Relações.** revisa D34 (seção 5.1 do contrato, versão 1.1; fecha os dois pontos em aberto do sync)
**Responsável.** Alan. **Status.** Vigente.

## D39 — 11/12/2026 · O PR só entra na `main` depois de tocar no tablet

**Contexto.** A D35 punha o merge do PR antes do teste no tablet. Na auditoria do PR da rodada única o código estava dentro das fronteiras, mas nada nativo tinha rodado em lugar nenhum.
**Alternativas.** (a) merge depois da auditoria e correções por um segundo PR; (b) instalar do branch, testar, corrigir no mesmo branch e só então dar o merge.
**Decisão.** (b). O Claude compila e instala o APK a partir do branch do PR. As correções entram no mesmo branch, com um commit por item, e o merge acontece com o app já testado.
**Racional.** A `main` recebe um app que já tocou, o PR é um só, e a papelada documenta entrega provada. Custo nenhum: o APK sai do branch do mesmo jeito.
**Relações.** revisa D35 (ordem entre o merge e o teste)
**Responsável.** Alan. **Status.** Vigente.
