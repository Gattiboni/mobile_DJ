// T5 · ponte JNI de dev.gattiboni.bancada.t5.MotorT5 para o motor nativo.
#include <jni.h>

#include <algorithm>
#include <new>

#include "motor.h"
#include "saida_usb.h"

using t5::motor;

extern "C" {

JNIEXPORT jstring JNICALL
Java_dev_gattiboni_bancada_t5_MotorT5_nIniciar(JNIEnv *env, jclass) {
    char msg[256];
    const bool ok = motor().iniciar(msg, sizeof msg);
    (void)ok;  // msg começa com "ERRO" se falhou
    return env->NewStringUTF(msg);
}

JNIEXPORT jstring JNICALL
Java_dev_gattiboni_bancada_t5_MotorT5_nAbrir(JNIEnv *env, jclass, jint dispositivo) {
    char msg[768];
    bancada_saida_abrir(dispositivo, &t5::Motor::preencher, &motor(), msg, sizeof msg);
    return env->NewStringUTF(msg);
}

JNIEXPORT void JNICALL
Java_dev_gattiboni_bancada_t5_MotorT5_nFechar(JNIEnv *, jclass) {
    bancada_saida_fechar();
}

JNIEXPORT jlong JNICALL
Java_dev_gattiboni_bancada_t5_MotorT5_nCarregar(JNIEnv *env, jclass, jint deck, jshortArray pcm, jint canais) {
    if (deck < 0 || deck > 1 || canais <= 0) return -1;
    const jsize n = env->GetArrayLength(pcm);
    // Cópia direta do array Java para a memória nativa (sem cópia intermediária da JNI).
    auto *copia = new (std::nothrow) int16_t[n > 0 ? n : 1];
    if (copia == nullptr) return -2;
    env->GetShortArrayRegion(pcm, 0, n, reinterpret_cast<jshort *>(copia));
    const int64_t r = motor().instalar(deck, copia, n / canais, canais);  // o motor passa a ser o dono
    return r;
}

JNIEXPORT void JNICALL
Java_dev_gattiboni_bancada_t5_MotorT5_nDescarregarTudo(JNIEnv *, jclass) {
    motor().descarregar_tudo();
}

JNIEXPORT void JNICALL
Java_dev_gattiboni_bancada_t5_MotorT5_nTocar(JNIEnv *, jclass, jint deck, jboolean tocar) {
    if (deck >= 0 && deck <= 1) motor().tocar(deck, tocar);
}

JNIEXPORT void JNICALL
Java_dev_gattiboni_bancada_t5_MotorT5_nInicio(JNIEnv *, jclass, jint deck) {
    if (deck >= 0 && deck <= 1) motor().inicio(deck);
}

JNIEXPORT jboolean JNICALL
Java_dev_gattiboni_bancada_t5_MotorT5_nModo(JNIEnv *, jclass, jint deck, jint modo) {
    return deck >= 0 && deck <= 1 && motor().modo(deck, modo);
}

JNIEXPORT void JNICALL
Java_dev_gattiboni_bancada_t5_MotorT5_nAndamento(JNIEnv *, jclass, jint deck, jdouble andamento) {
    if (deck >= 0 && deck <= 1) motor().andamento(deck, andamento);
}

JNIEXPORT void JNICALL
Java_dev_gattiboni_bancada_t5_MotorT5_nSomar(JNIEnv *, jclass, jboolean somar) {
    motor().somar(somar);
}

JNIEXPORT jlong JNICALL
Java_dev_gattiboni_bancada_t5_MotorT5_nMemoria(JNIEnv *, jclass) {
    return motor().memoria_bytes();
}

// Estado do deck: [0] posição (quadros), [1] tocando (0/1), [2] tempo acumulado no deck (ns).
JNIEXPORT void JNICALL
Java_dev_gattiboni_bancada_t5_MotorT5_nDeck(JNIEnv *env, jclass, jint deck, jlongArray saida) {
    if (deck < 0 || deck > 1) return;
    t5::Deck &d = motor().deck(deck);
    jlong v[3] = {d.posicao.load(), d.tocando.load() ? 1 : 0, d.soma_ns.load()};
    env->SetLongArrayRegion(saida, 0, 3, v);
}

// Latência declarada pela biblioteca em uso no deck, em quadros; -1 no desligado ou sem dado.
JNIEXPORT jdouble JNICALL
Java_dev_gattiboni_bancada_t5_MotorT5_nLatencia(JNIEnv *, jclass, jint deck) {
    if (deck < 0 || deck > 1) return -1.0;
    return motor().deck(deck).latencia.load();
}

// Contadores da medição: [0] chamadas, [1] soma ns, [2] soma quadros, [3] último pedaço, [4] máximo ns.
JNIEXPORT void JNICALL
Java_dev_gattiboni_bancada_t5_MotorT5_nContadores(JNIEnv *env, jclass, jlongArray saida) {
    t5::Medicao &m = motor().medicao();
    jlong v[5] = {m.chamadas.load(), m.soma_ns.load(), m.soma_quadros.load(), m.ultimo_quadros.load(),
                  m.max_ns.load()};
    env->SetLongArrayRegion(saida, 0, 5, v);
}

// Zera o máximo exato e devolve o anterior.
JNIEXPORT jlong JNICALL
Java_dev_gattiboni_bancada_t5_MotorT5_nZerarMaximo(JNIEnv *, jclass) {
    return motor().medicao().max_ns.exchange(0);
}

// Copia o histograma acumulado (HIST_CAIXAS caixas); devolve a largura da caixa em ns.
JNIEXPORT jlong JNICALL
Java_dev_gattiboni_bancada_t5_MotorT5_nHistograma(JNIEnv *env, jclass, jintArray saida) {
    t5::Medicao &m = motor().medicao();
    const jsize n = std::min<jsize>(env->GetArrayLength(saida), t5::HIST_CAIXAS);
    jint *dst = env->GetIntArrayElements(saida, nullptr);
    for (jsize i = 0; i < n; ++i) dst[i] = static_cast<jint>(m.hist[i].load(std::memory_order_relaxed));
    env->ReleaseIntArrayElements(saida, dst, 0);
    return t5::HIST_LARGURA_NS;
}

JNIEXPORT jint JNICALL
Java_dev_gattiboni_bancada_t5_MotorT5_nCaixas(JNIEnv *, jclass) {
    return t5::HIST_CAIXAS;
}

}  // extern "C"
