# :motor — regras para quem minifica o app.
# A ponte nativa escreve nos campos de PosicaoDeck pelo nome (motor_jni.cpp, JNI_OnLoad).
-keep class dev.gattiboni.mobiledj.motor.PosicaoDeck { *; }
# Métodos nativos da ponte: os nomes JNI precisam ficar como estão.
-keepclasseswithmembernames class dev.gattiboni.mobiledj.motor.** { native <methods>; }
