# Código de terceiros do app

Nada disto está no repositório. O CMake de cada módulo baixa cada peça por `FetchContent`, presa ao commit exato, na pasta de build. Nenhuma linha do código delas é alterada. Padrão da bancada (D25; `spikes/bancada/app/src/main/cpp/t5/THIRD_PARTY.md`).

| Nome | Módulo | Endereço | Versão | Commit | Licença | Entra no APK? |
|---|---|---|---|---|---|---|
| Signalsmith Stretch | `:motor` | https://github.com/Signalsmith-Audio/signalsmith-stretch | tag `1.4.0` | `a670068d9aeb64913331d5cc29337b19a457a7df` | MIT | Sim, só cabeçalhos |
| Signalsmith Linear | `:motor` (dependência declarada pela Stretch 1.4.0) | https://github.com/Signalsmith-Audio/linear | tag `0.6.4` | `de55e6a50ffcf6f8f43f649692d94691c7025151` | MIT | Sim, só cabeçalhos |
| r8brain-free-src | `:faixa` | https://github.com/avaneev/r8brain-free-src | a preencher na junção | a preencher na junção | MIT | Sim |
