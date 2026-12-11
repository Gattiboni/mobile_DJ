# T5 · código de terceiros

Nada disto está no repositório. O CMake de `cpp/t5/` baixa cada peça por `FetchContent`, presa ao commit
exato, na pasta de build (`app/.cxx/...`). Nenhuma linha do código delas é alterada; o CMake do T5 só
escolhe opções de compilação (biblioteca estática, `-O2`, código independente de posição).
Conferido em 09/12/2026 nos repositórios.

## Diretas (D22)

| Nome | Endereço | Versão | Commit | Licença |
|---|---|---|---|---|
| Bungee (edição Basic) | https://github.com/bungee-audio-stretch/bungee | tag `v2.4.43` (última marcada) | `f52feafedd8e7423982daba1a9a48f7ddfd76f85` | MPL-2.0 |
| Signalsmith Stretch | https://github.com/Signalsmith-Audio/signalsmith-stretch | tag `1.4.0` (última marcada) | `a670068d9aeb64913331d5cc29337b19a457a7df` | MIT |

## Indiretas (declaradas pelas próprias bibliotecas)

| Nome | Quem declara | Endereço | Versão | Commit | Licença | Entra no APK? |
|---|---|---|---|---|---|---|
| Eigen | Bungee (submódulo `submodules/eigen`) | https://github.com/eigenteam/eigen-git-mirror | o commit do submódulo | `c29c800126982c561e8d0b9255dc65474cd98de3` | MPL-2.0 (alguns arquivos BSD, Apache-2.0 ou MINPACK, ver nota) | Sim, só cabeçalhos (`Eigen/Core`) |
| PFFFT (fork da Bungee) | Bungee (submódulo `submodules/pffft`) | https://github.com/bungee-audio-stretch/pffft | `v1.0.0` | `02fe7715a5bf8bfd914681c53429600f94e0f536` | Licença FFTPACKv5 (UCAR), estilo BSD de 3 cláusulas | Sim (`libpffft.a`, estática) |
| cxxopts | Bungee (submódulo `submodules/cxxopts`) | https://github.com/jarro2783/cxxopts | `v3.2.1` | `4bf61f08697b110d9e3991864650a405b3dd515d` | MIT | Não: só o executável de linha de comando da Bungee usa, e ele não é compilado (`EXCLUDE_FROM_ALL`) |
| Signalsmith Linear | Signalsmith Stretch 1.4.0 (`FetchContent` no CMake dela, tag `0.6.4`) | https://github.com/Signalsmith-Audio/linear | `0.6.4` | `de55e6a50ffcf6f8f43f649692d94691c7025151` | MIT | Sim, só cabeçalhos |

Os commits dos submódulos da Bungee vêm do próprio commit `f52feaf` (o `FetchContent` busca os
submódulos recursivamente nesse estado). A Signalsmith Linear é declarada no CMake do T5 antes da
Stretch, com o commit da tag `0.6.4` que a Stretch 1.4.0 pede: no `FetchContent` a primeira declaração
vence, e assim a versão fica presa a commit e não a tag móvel. Nenhuma opção da Linear foi ligada
(sem IPP, PFFFT, XSimd ou CMSIS-DSP): usa a FFT própria dela.

## Notas de licença

- **Eigen.** `COPYING.README`: "Eigen is primarily MPL2 licensed"; arquivos com código de terceiros sob
  BSD ou licenças compatíveis com MPL2 (`COPYING.BSD`, `COPYING.APACHE`, `COPYING.MINPACK`). A Bungee
  inclui só `Eigen/Core`. O código MINPACK está em `unsupported/` (otimização não linear), que a Bungee
  não inclui. O único arquivo que cita LGPL (`IncompleteLUT.h`) traz a nota de que o autor relicenciou
  para MPL2, e também não é incluído pela Bungee.
- **PFFFT.** O cabeçalho de `pffft.c` traz a licença FFTPACKv5 da UCAR: redistribuição em código e binário
  com aviso de copyright, lista de condições e isenção; sem uso do nome da UCAR/NCAR para endosso. É uma
  licença BSD de 3 cláusulas no conteúdo, mas não é o texto BSD padrão: fica sinalizado.
- **MPL-2.0 (Bungee, Eigen).** Vale por arquivo: se um dia o app for distribuído, os arquivos MPL usados
  (sem alteração, como aqui) precisam ter o código-fonte disponível; o resto do app não é afetado.
