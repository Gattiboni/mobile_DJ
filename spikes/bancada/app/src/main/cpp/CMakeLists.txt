# CMake da bancada (orquestrador). Cada pasta gera a sua biblioteca compartilhada.
#  - comum/: libcomum.so, a saída USB nativa e os preenchimentos simples. Uma instância só no processo.
#  - t5/:    do subagente do T5; liga contra "comum" para plugar o preenchimento nativo.
cmake_minimum_required(VERSION 3.22)
project(bancada LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_subdirectory(comum)
add_subdirectory(t5)
