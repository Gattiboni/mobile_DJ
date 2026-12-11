# T5 · key lock com dois decks. Gera libt5.so, ligada a "comum" (saída USB nativa).
#
# Bibliotecas de terceiros: só por FetchContent, presas a commit exato (ver THIRD_PARTY.md).
# Nada de código de terceiros dentro do repositório, nenhum remendo no código delas.
include(FetchContent)

# As bibliotecas estáticas de terceiros entram numa .so: precisam de código independente de posição.
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

# --- Bungee (MPL-2.0), tag v2.4.43. Traz Eigen, PFFFT e cxxopts como submódulos presos ao commit dele.
# Biblioteca estática (entra dentro da libt5.so); o executável de linha de comando dela não é construído
# (EXCLUDE_FROM_ALL: só o que a libt5 liga é compilado).
set(BUNGEE_BUILD_SHARED_LIBRARY OFF CACHE BOOL "" FORCE)
FetchContent_Declare(bungee
    GIT_REPOSITORY https://github.com/bungee-audio-stretch/bungee.git
    GIT_TAG f52feafedd8e7423982daba1a9a48f7ddfd76f85  # v2.4.43
    GIT_SUBMODULES_RECURSE ON
    EXCLUDE_FROM_ALL
)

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

FetchContent_MakeAvailable(bungee signalsmith-linear signalsmith-stretch)

# Mesmo padrão de compilação do módulo comum (-O2), inclusive no build de depuração:
# os números do teste têm de valer para código otimizado. Vale também para a Bungee e para a PFFFT
# (a FFT que a Bungee usa); só as opções de compilação, sem tocar no código delas.
target_compile_options(bungee_library PRIVATE -O2)
target_compile_options(pffft PRIVATE -O2)

add_library(t5 SHARED
    motor.cpp
    esticador_bungee.cpp
    esticador_signalsmith.cpp
    t5_jni.cpp
)
target_compile_options(t5 PRIVATE -Wall -Wextra -O2)
# Cabeçalho público da Bungee (bungee/Bungee.h, bungee/Stream.h).
target_include_directories(t5 PRIVATE ${bungee_SOURCE_DIR})
target_link_libraries(t5 PRIVATE comum bungee_library signalsmith-stretch log)
