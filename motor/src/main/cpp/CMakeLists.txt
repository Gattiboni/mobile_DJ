# Motor de áudio nativo (casca da fase A). A trilha motor completa.
cmake_minimum_required(VERSION 3.22)
project(motor LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_library(motor SHARED motor_jni.cpp)
target_compile_options(motor PRIVATE -Wall -Wextra -O2)
target_link_libraries(motor PRIVATE aaudio log)
