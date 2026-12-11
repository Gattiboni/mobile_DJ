// Parte nativa do `:faixa` (CONTRATO.md §4.2, D32):
//  - memória de trabalho da carga (o PCM decodificado na taxa do arquivo), fora do heap do Kotlin,
//    alocada e liberada explicitamente para o cancelar não deixar nada para trás;
//  - cópia para o áudio final (44.100 Hz, estéreo, 16 bits), com mono virando estéreo;
//  - conversão de taxa pelo r8brain-free-src (MIT), quando o arquivo vem em outra taxa.
// Nada aqui roda na linha de áudio: é tudo da linha de carga.
#include <jni.h>

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstdlib>
#include <cstring>
#include <memory>
#include <new>
#include <vector>

#include "CDSPResampler.h"

namespace {

constexpr double kTaxaSaida = 44100.0;
constexpr int kBloco = 8192;              // quadros de entrada por chamada ao r8brain
constexpr int kBlocosEntreAvisos = 16;    // cerca de 3 s de áudio entre um aviso de progresso e outro

inline int16_t saturar(double v) {
    const long r = std::lround(v);
    return static_cast<int16_t>(std::clamp<long>(r, -32768, 32767));
}

// Pergunta ao Kotlin se continua; também informa o progresso (0 a 1). false: cancelado ou erro do Java.
struct Aviso {
    JNIEnv* env;
    jobject alvo;
    jmethodID metodo;

    bool continuar(float fracao) const {
        const jboolean r = env->CallBooleanMethod(alvo, metodo, static_cast<jfloat>(fracao));
        if (env->ExceptionCheck()) return false;
        return r == JNI_TRUE;
    }
};

}  // namespace

extern "C" {

// Aloca [bytes] de memória nativa e devolve um ByteBuffer direto sobre ela; nulo se não couber.
JNIEXPORT jobject JNICALL
Java_dev_gattiboni_mobiledj_faixa_Nativo_alocar(JNIEnv* env, jclass, jlong bytes) {
    if (bytes <= 0) return nullptr;
    void* p = std::malloc(static_cast<size_t>(bytes));
    if (p == nullptr) return nullptr;
    jobject b = env->NewDirectByteBuffer(p, bytes);
    if (b == nullptr) std::free(p);
    return b;
}

// Aumenta (ou diminui) a memória de [buffer]. Devolve um ByteBuffer novo (o antigo deixa de valer) ou
// nulo se não couber; no nulo, o antigo continua valendo e continua sendo de quem chamou.
JNIEXPORT jobject JNICALL
Java_dev_gattiboni_mobiledj_faixa_Nativo_realocar(JNIEnv* env, jclass, jobject buffer, jlong bytes) {
    if (bytes <= 0) return nullptr;
    void* velho = env->GetDirectBufferAddress(buffer);
    const jlong capVelha = env->GetDirectBufferCapacity(buffer);
    if (velho == nullptr || capVelha < 0) return nullptr;
    // malloc + cópia em vez de realloc: assim, em qualquer falha, o antigo segue intacto.
    void* p = std::malloc(static_cast<size_t>(bytes));
    if (p == nullptr) return nullptr;
    jobject b = env->NewDirectByteBuffer(p, bytes);
    if (b == nullptr) {
        std::free(p);
        return nullptr;
    }
    std::memcpy(p, velho, static_cast<size_t>(std::min(capVelha, bytes)));
    std::free(velho);
    return b;
}

JNIEXPORT void JNICALL
Java_dev_gattiboni_mobiledj_faixa_Nativo_liberar(JNIEnv* env, jclass, jobject buffer) {
    if (buffer == nullptr) return;
    std::free(env->GetDirectBufferAddress(buffer));
}

// Copia [quadros] quadros de [entrada] (16 bits, [canais] intercalados) para [saida] (16 bits, estéreo).
// Mono vira os dois lados iguais; mais de dois canais, ficam os dois primeiros.
JNIEXPORT jboolean JNICALL
Java_dev_gattiboni_mobiledj_faixa_Nativo_copiarEstereo(JNIEnv* env, jclass, jobject entrada, jlong quadros,
                                                        jint canais, jobject saida) {
    auto* in = static_cast<const int16_t*>(env->GetDirectBufferAddress(entrada));
    auto* out = static_cast<int16_t*>(env->GetDirectBufferAddress(saida));
    if (in == nullptr || out == nullptr || canais < 1 || quadros < 0) return JNI_FALSE;
    if (env->GetDirectBufferCapacity(entrada) < quadros * canais * 2 ||
        env->GetDirectBufferCapacity(saida) < quadros * 4) return JNI_FALSE;
    if (canais == 2) {
        std::memcpy(out, in, static_cast<size_t>(quadros) * 4);
        return JNI_TRUE;
    }
    for (jlong q = 0; q < quadros; ++q) {
        const int16_t l = in[q * canais];
        const int16_t r = canais == 1 ? l : in[q * canais + 1];
        out[q * 2] = l;
        out[q * 2 + 1] = r;
    }
    return JNI_TRUE;
}

// Converte [quadrosEntrada] quadros a [taxaEntrada] Hz para exatamente [quadrosSaida] quadros a 44.100 Hz,
// estéreo. Um r8brain por canal (CDSPResampler16, fase linear: não desloca o tempo; o atraso inicial do
// filtro é tirado pelo próprio r8brain). O fim é completado com silêncio até dar [quadrosSaida].
// [aviso].continuar(fração) é chamado de tempos em tempos; se devolver false, para e devolve false.
JNIEXPORT jboolean JNICALL
Java_dev_gattiboni_mobiledj_faixa_Nativo_converter(JNIEnv* env, jclass, jobject entrada, jlong quadrosEntrada,
                                                    jint canais, jint taxaEntrada, jobject saida,
                                                    jlong quadrosSaida, jobject aviso) {
    auto* in = static_cast<const int16_t*>(env->GetDirectBufferAddress(entrada));
    auto* out = static_cast<int16_t*>(env->GetDirectBufferAddress(saida));
    if (in == nullptr || out == nullptr || canais < 1 || taxaEntrada <= 0 || quadrosEntrada < 0 || quadrosSaida < 0)
        return JNI_FALSE;
    if (env->GetDirectBufferCapacity(entrada) < quadrosEntrada * canais * 2 ||
        env->GetDirectBufferCapacity(saida) < quadrosSaida * 4) return JNI_FALSE;

    jclass cls = env->GetObjectClass(aviso);
    jmethodID metodo = env->GetMethodID(cls, "continuar", "(F)Z");
    env->DeleteLocalRef(cls);
    if (metodo == nullptr) return JNI_FALSE;
    const Aviso av{env, aviso, metodo};

    const int passadas = canais == 1 ? 1 : 2;  // mono: uma passada escreve os dois lados
    const double total = static_cast<double>(quadrosSaida) * passadas;
    std::vector<double> bloco;
    try {
        bloco.resize(kBloco);
    } catch (const std::bad_alloc&) {
        return JNI_FALSE;
    }

    for (int ch = 0; ch < passadas; ++ch) {
        std::unique_ptr<r8b::CDSPResampler16> rs;
        try {
            rs = std::make_unique<r8b::CDSPResampler16>(static_cast<double>(taxaEntrada), kTaxaSaida, kBloco);
        } catch (const std::bad_alloc&) {
            return JNI_FALSE;
        }
        jlong lidos = 0;
        jlong escritos = 0;
        int blocos = 0;
        while (escritos < quadrosSaida) {
            int n = kBloco;
            if (lidos < quadrosEntrada) {
                n = static_cast<int>(std::min<jlong>(kBloco, quadrosEntrada - lidos));
                const int16_t* p = in + lidos * canais + ch;
                for (int i = 0; i < n; ++i) bloco[i] = p[static_cast<jlong>(i) * canais];
            } else {
                std::fill(bloco.begin(), bloco.end(), 0.0);
            }
            lidos += n;
            double* op = nullptr;
            int k = rs->process(bloco.data(), n, op);
            k = static_cast<int>(std::min<jlong>(k, quadrosSaida - escritos));
            int16_t* o = out + escritos * 2;
            if (passadas == 1) {
                for (int i = 0; i < k; ++i) { const int16_t v = saturar(op[i]); o[i * 2] = v; o[i * 2 + 1] = v; }
            } else {
                for (int i = 0; i < k; ++i) o[i * 2 + ch] = saturar(op[i]);
            }
            escritos += k;
            if (++blocos % kBlocosEntreAvisos == 0) {
                const double feito = static_cast<double>(ch) * quadrosSaida + escritos;
                if (!av.continuar(total > 0 ? static_cast<float>(feito / total) : 1.0f)) return JNI_FALSE;
            }
        }
    }
    return av.continuar(1.0f) ? JNI_TRUE : JNI_FALSE;
}

}  // extern "C"
