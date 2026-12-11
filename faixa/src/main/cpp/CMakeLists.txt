# Parte nativa do `:faixa`: memória de trabalho da carga e conversão de taxa para 44.100 Hz.
cmake_minimum_required(VERSION 3.22)
project(faixa LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

include(FetchContent)

# --- r8brain-free-src (MIT), Aleksey Vaneev. Versão 7.7, presa a commit (D25, D34).
# Só cabeçalhos (não traz CMakeLists: o FetchContent só baixa). FFT própria (Ooura), sem dependência.
FetchContent_Declare(r8brain
    GIT_REPOSITORY https://github.com/avaneev/r8brain-free-src.git
    GIT_TAG 9ca64dacf35ef633d7648cfaa8e82fd0ca8e41d6  # 7.7
    EXCLUDE_FROM_ALL
)
FetchContent_MakeAvailable(r8brain)

add_library(faixa SHARED faixa_jni.cpp)
target_include_directories(faixa SYSTEM PRIVATE ${r8brain_SOURCE_DIR})
target_compile_options(faixa PRIVATE -Wall -Wextra -O2)
target_link_libraries(faixa PRIVATE log)
