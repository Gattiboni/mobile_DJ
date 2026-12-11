# Código de terceiros do app

Nada disto está no repositório. O CMake de cada módulo baixa cada peça por `FetchContent`, presa ao commit exato, na pasta de build. Nenhuma linha do código delas é alterada. Padrão da bancada (D25; `spikes/bancada/app/src/main/cpp/t5/THIRD_PARTY.md`).

| Nome | Módulo | Endereço | Versão | Commit | Licença | Entra no APK? |
|---|---|---|---|---|---|---|
| Signalsmith Stretch | `:motor` | https://github.com/Signalsmith-Audio/signalsmith-stretch | tag `1.4.0` | `a670068d9aeb64913331d5cc29337b19a457a7df` | MIT | Sim, só cabeçalhos |
| Signalsmith Linear | `:motor` (dependência declarada pela Stretch 1.4.0) | https://github.com/Signalsmith-Audio/linear | tag `0.6.4` | `de55e6a50ffcf6f8f43f649692d94691c7025151` | MIT | Sim, só cabeçalhos |
| r8brain-free-src | `:faixa` | https://github.com/avaneev/r8brain-free-src | `7.7` | `9ca64dacf35ef633d7648cfaa8e82fd0ca8e41d6` | MIT (Copyright 2013-2026 Aleksey Vaneev) | Sim, só cabeçalhos; FFT própria (Ooura) |

A Bungee da bancada não entra no app (D26). Nenhuma opção da Signalsmith Linear foi ligada: usa a FFT própria.
