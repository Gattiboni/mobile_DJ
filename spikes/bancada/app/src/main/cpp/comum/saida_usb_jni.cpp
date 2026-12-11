// Ponte JNI de dev.gattiboni.bancada.comum.SaidaUsb para a saída nativa e os preenchimentos simples.
#include <jni.h>

#include "preenchimentos.h"
#include "saida_usb.h"

namespace {

jstring abrir(JNIEnv *env, jint dispositivo, bancada_preencher_fn fn) {
    char msg[768];
    bancada_saida_abrir(dispositivo, fn, nullptr, msg, sizeof msg);
    return env->NewStringUTF(msg);
}

}  // namespace

extern "C" {

JNIEXPORT jstring JNICALL
Java_dev_gattiboni_bancada_comum_SaidaUsb_nAbrirPcm(JNIEnv *env, jclass, jint dispositivo, jshortArray pcm,
                                                    jint canais) {
    bancada_saida_fechar();
    const jsize n = env->GetArrayLength(pcm);
    jshort *dados = env->GetShortArrayElements(pcm, nullptr);
    const int r = bancada_pcm_carregar(reinterpret_cast<const int16_t *>(dados), n / canais, canais);
    env->ReleaseShortArrayElements(pcm, dados, JNI_ABORT);
    if (r != 0) return env->NewStringUTF(r == 2 ? "ERRO: sem memoria para o PCM" : "ERRO: PCM invalido");
    return abrir(env, dispositivo, bancada_pcm_preencher);
}

JNIEXPORT jstring JNICALL
Java_dev_gattiboni_bancada_comum_SaidaUsb_nAbrirTom(JNIEnv *env, jclass, jint dispositivo, jfloat freqMaster,
                                                    jfloat ampMaster, jfloat freqFone, jfloat ampFone) {
    bancada_saida_fechar();
    bancada_tom_configurar(freqMaster, ampMaster, freqFone, ampFone);
    return abrir(env, dispositivo, bancada_tom_preencher);
}

JNIEXPORT void JNICALL
Java_dev_gattiboni_bancada_comum_SaidaUsb_nTom(JNIEnv *, jclass, jfloat freqMaster, jfloat ampMaster,
                                               jfloat freqFone, jfloat ampFone) {
    bancada_tom_configurar(freqMaster, ampMaster, freqFone, ampFone);
}

JNIEXPORT void JNICALL
Java_dev_gattiboni_bancada_comum_SaidaUsb_nFechar(JNIEnv *, jclass) {
    bancada_saida_fechar();
    bancada_pcm_descarregar();
}

JNIEXPORT jboolean JNICALL
Java_dev_gattiboni_bancada_comum_SaidaUsb_nAberta(JNIEnv *, jclass) {
    return bancada_saida_aberta() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_dev_gattiboni_bancada_comum_SaidaUsb_nPcmTocar(JNIEnv *, jclass, jboolean tocar) {
    bancada_pcm_tocar(tocar ? 1 : 0);
}

JNIEXPORT void JNICALL
Java_dev_gattiboni_bancada_comum_SaidaUsb_nPcmPosicionar(JNIEnv *, jclass, jlong quadro) {
    bancada_pcm_posicionar(quadro);
}

JNIEXPORT jlong JNICALL
Java_dev_gattiboni_bancada_comum_SaidaUsb_nPcmPosicao(JNIEnv *, jclass) {
    return bancada_pcm_posicao();
}

JNIEXPORT jint JNICALL
Java_dev_gattiboni_bancada_comum_SaidaUsb_nFalhas(JNIEnv *, jclass) {
    return bancada_saida_falhas();
}

JNIEXPORT jint JNICALL
Java_dev_gattiboni_bancada_comum_SaidaUsb_nPedaco(JNIEnv *, jclass) {
    return bancada_saida_pedaco();
}

JNIEXPORT jlong JNICALL
Java_dev_gattiboni_bancada_comum_SaidaUsb_nQuadrosEntregues(JNIEnv *, jclass) {
    return bancada_saida_quadros_entregues();
}

JNIEXPORT jdouble JNICALL
Java_dev_gattiboni_bancada_comum_SaidaUsb_nLatenciaMs(JNIEnv *, jclass) {
    return bancada_saida_latencia_ms();
}

JNIEXPORT jint JNICALL
Java_dev_gattiboni_bancada_comum_SaidaUsb_nErro(JNIEnv *, jclass) {
    return bancada_saida_erro();
}

JNIEXPORT jboolean JNICALL
Java_dev_gattiboni_bancada_comum_SaidaUsb_nCarimbo(JNIEnv *env, jclass, jlongArray saida) {
    int64_t quadro = 0, tempo = 0;
    if (bancada_saida_carimbo(&quadro, &tempo) != 0) return JNI_FALSE;
    const jlong v[2] = {quadro, tempo};
    env->SetLongArrayRegion(saida, 0, 2, v);
    return JNI_TRUE;
}

}  // extern "C"
