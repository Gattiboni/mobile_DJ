// Ponte JNI do motor: dev.gattiboni.mobiledj.motor.Nativo (interno ao módulo) e Motor.versaoNativa.
//
// A validação e as conversões de nível são do Kotlin (Validacao.kt, Conversoes.kt): aqui os
// valores já chegam conferidos. Nenhuma destas funções roda na linha de áudio.
#include <jni.h>

#include <cstdint>

#include "motor.h"

using motor::Motor;

namespace {

// Versão da ponte nativa (sobe quando a interface com o Kotlin muda).
constexpr jint VERSAO_NATIVA = 1;

jfieldID g_quadro = nullptr;
jfieldID g_instante = nullptr;
jfieldID g_andamento = nullptr;
jfieldID g_tocando = nullptr;

inline int16_t *pcm(jlong p) { return reinterpret_cast<int16_t *>(static_cast<intptr_t>(p)); }

}  // namespace

extern "C" JNIEXPORT jint JNI_OnLoad(JavaVM *vm, void *) {
    JNIEnv *env = nullptr;
    if (vm->GetEnv(reinterpret_cast<void **>(&env), JNI_VERSION_1_6) != JNI_OK) return JNI_ERR;
    jclass c = env->FindClass("dev/gattiboni/mobiledj/motor/PosicaoDeck");
    if (c == nullptr) return JNI_ERR;
    g_quadro = env->GetFieldID(c, "quadro", "D");
    g_instante = env->GetFieldID(c, "instanteNs", "J");
    g_andamento = env->GetFieldID(c, "andamento", "D");
    g_tocando = env->GetFieldID(c, "tocando", "Z");
    env->DeleteLocalRef(c);
    if (!g_quadro || !g_instante || !g_andamento || !g_tocando) return JNI_ERR;
    return JNI_VERSION_1_6;
}

extern "C" JNIEXPORT jint JNICALL
Java_dev_gattiboni_mobiledj_motor_Motor_versaoNativa(JNIEnv *, jclass) {
    return VERSAO_NATIVA;
}

#define NATIVO(nome) Java_dev_gattiboni_mobiledj_motor_Nativo_##nome

extern "C" {

JNIEXPORT jboolean JNICALL NATIVO(iniciar)(JNIEnv *env, jclass, jdoubleArray ajustes) {
    const jsize n = env->GetArrayLength(ajustes);
    if (n != motor::Ajustes::TAMANHO) return JNI_FALSE;
    double v[motor::Ajustes::TAMANHO] = {};
    env->GetDoubleArrayRegion(ajustes, 0, n, v);
    motor::Ajustes a;
    if (!a.de_vetor(v, n)) return JNI_FALSE;
    return motor::motor().iniciar(a) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL NATIVO(abrirSaida)(JNIEnv *, jclass, jint dispositivo) {
    return motor::motor().abrir_saida(dispositivo) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL NATIVO(fecharSaida)(JNIEnv *, jclass) { motor::motor().fechar_saida(); }

// ---- Memória das faixas.

JNIEXPORT jlong JNICALL NATIVO(alocar)(JNIEnv *, jclass, jlong quadros) {
    return static_cast<jlong>(reinterpret_cast<intptr_t>(Motor::alocar_audio(quadros)));
}

JNIEXPORT void JNICALL NATIVO(liberar)(JNIEnv *, jclass, jlong p) { Motor::liberar_audio(pcm(p)); }

JNIEXPORT void JNICALL NATIVO(escrever)(JNIEnv *env, jclass, jlong p, jlong quadro_inicial, jshortArray dados,
                                        jint quadros) {
    // Copia direto do vetor Java para a memória da faixa, sem cópia intermediária.
    env->GetShortArrayRegion(dados, 0, quadros * motor::CANAIS_FAIXA,
                             reinterpret_cast<jshort *>(pcm(p) + quadro_inicial * motor::CANAIS_FAIXA));
}

JNIEXPORT jobject JNICALL NATIVO(buffer)(JNIEnv *env, jclass, jlong p, jlong bytes) {
    return env->NewDirectByteBuffer(pcm(p), bytes);
}

// ---- Decks.

JNIEXPORT void JNICALL NATIVO(instalar)(JNIEnv *, jclass, jint deck, jlong p, jlong quadros) {
    motor::motor().instalar(deck, pcm(p), quadros);
}

JNIEXPORT void JNICALL NATIVO(tirar)(JNIEnv *, jclass, jint deck) { motor::motor().tirar(deck); }

JNIEXPORT void JNICALL NATIVO(tocar)(JNIEnv *, jclass, jint deck, jboolean tocando) {
    motor::motor().deck(deck).tocar(tocando == JNI_TRUE);
}

JNIEXPORT void JNICALL NATIVO(irPara)(JNIEnv *, jclass, jint deck, jlong quadro) {
    motor::motor().deck(deck).ir_para(quadro);
}

JNIEXPORT void JNICALL NATIVO(andamento)(JNIEnv *, jclass, jint deck, jdouble fator) {
    motor::motor().deck(deck).andamento(fator);
}

JNIEXPORT void JNICALL NATIVO(keyLock)(JNIEnv *, jclass, jint deck, jboolean ligado) {
    motor::motor().deck(deck).key_lock(ligado == JNI_TRUE);
}

JNIEXPORT void JNICALL NATIVO(loop)(JNIEnv *, jclass, jint deck, jboolean ligado, jlong inicio, jlong fim) {
    motor::motor().deck(deck).loop(ligado == JNI_TRUE, inicio, fim);
}

// ---- Mixer.

JNIEXPORT void JNICALL NATIVO(mixerCanal)(JNIEnv *, jclass, jint canal, jfloat trim, jfloat hi, jfloat mid,
                                          jfloat low, jint filtro_tipo, jfloat filtro_hz, jfloat fader) {
    motor::motor().mixer().canal(canal, trim, hi, mid, low, filtro_tipo, filtro_hz, fader);
}

JNIEXPORT void JNICALL NATIVO(crossfader)(JNIEnv *, jclass, jfloat ganho_1, jfloat ganho_2) {
    motor::motor().mixer().crossfader(ganho_1, ganho_2);
}

JNIEXPORT void JNICALL NATIVO(fone)(JNIEnv *, jclass, jboolean p1, jboolean p2, jboolean master) {
    motor::motor().mixer().fone(p1 == JNI_TRUE, p2 == JNI_TRUE, master == JNI_TRUE);
}

// ---- Leituras.

JNIEXPORT void JNICALL NATIVO(lerPosicao)(JNIEnv *env, jclass, jint deck, jobject destino) {
    motor::Posicao p;
    motor::motor().ler_posicao(deck, p);
    env->SetDoubleField(destino, g_quadro, p.quadro);
    env->SetLongField(destino, g_instante, p.instante_ns);
    env->SetDoubleField(destino, g_andamento, p.andamento);
    env->SetBooleanField(destino, g_tocando, p.tocando ? JNI_TRUE : JNI_FALSE);
}

JNIEXPORT jlong JNICALL NATIVO(latenciaSaidaNs)(JNIEnv *, jclass) { return motor::motor().latencia_ns(); }

JNIEXPORT jfloat JNICALL NATIVO(pico)(JNIEnv *, jclass, jint canal) { return motor::motor().mixer().pico(canal); }

JNIEXPORT jlong JNICALL NATIVO(falhas)(JNIEnv *, jclass) { return motor::motor().falhas(); }

JNIEXPORT jboolean JNICALL NATIVO(fimDeFaixa)(JNIEnv *, jclass, jint deck) {
    return motor::motor().deck(deck).fim_de_faixa() ? JNI_TRUE : JNI_FALSE;
}

}  // extern "C"
