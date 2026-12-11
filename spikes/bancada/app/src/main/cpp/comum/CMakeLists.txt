# Saída USB nativa do módulo comum. Outros alvos usam com:
#   target_link_libraries(<alvo> PRIVATE comum)
# e incluem "saida_usb.h" (o diretório já é público).
add_library(comum SHARED
    saida_usb.cpp
    preenchimentos.cpp
    saida_usb_jni.cpp
)
target_include_directories(comum PUBLIC ${CMAKE_CURRENT_SOURCE_DIR})
target_compile_options(comum PRIVATE -Wall -Wextra -O2)
target_link_libraries(comum PRIVATE aaudio log)
