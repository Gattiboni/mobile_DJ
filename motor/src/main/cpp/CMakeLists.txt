# Motor de áudio nativo do mobile_DJ (CONTRATO.md §4.3). Gera libmotor.so.
#
# Bibliotecas de terceiros: só por FetchContent, presas a commit exato, nos mesmos commits do T5 da
# bancada (spikes/bancada/app/src/main/cpp/t5/CMakeLists.txt). Nada de código de terceiros no
# repositório, nenhum remendo no código delas. A Bungee não entra (D26).
cmake_minimum_required(VERSION 3.24)
project(motor LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

include(FetchContent)

# --- Signalsmith Linear (MIT), tag 0.6.4: a dependência que a Signalsmith Stretch 1.4.0 declara.
# Declarada antes da Stretch para valer o commit fixado aqui (no FetchContent a primeira declaração vence).
FetchContent_Declare(signalsmith-linear
    GIT_REPOSITORY https://github.com/Signalsmith-Audio/linear.git
    GIT_TAG de55e6a50ffcf6f8f43f649692d94691c7025151  # 0.6.4
    EXCLUDE_FROM_ALL
)

# --- Signalsmith Stretch (MIT), tag 1.4.0. Só cabeçalhos.
FetchContent_Declare(signalsmith-stretch
    GIT_REPOSITORY https://github.com/Signalsmith-Audio/signalsmith-stretch.git
    GIT_TAG a670068d9aeb64913331d5cc29337b19a457a7df  # 1.4.0
    EXCLUDE_FROM_ALL
)

FetchContent_MakeAvailable(signalsmith-linear signalsmith-stretch)

add_library(motor SHARED
    deck.cpp
    esticador_signalsmith.cpp
    mixer.cpp
    motor.cpp
    motor_jni.cpp
    saida.cpp
)
# -O2 também no build de depuração, como na bancada: a linha de áudio tem prazo de 20 ms.
target_compile_options(motor PRIVATE -Wall -Wextra -O2)
target_link_libraries(motor PRIVATE signalsmith-stretch aaudio log)
