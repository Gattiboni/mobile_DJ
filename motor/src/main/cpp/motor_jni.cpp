// Casca da fase A: só prova que o módulo compila código nativo. A trilha motor substitui.
#include <jni.h>

extern "C" JNIEXPORT jint JNICALL
Java_dev_gattiboni_mobiledj_motor_Motor_versaoNativa(JNIEnv *, jclass) {
    return 0;
}
