package dev.gattiboni.mobiledj.motor

import java.nio.ByteBuffer

/*
 * Ponte para libmotor.so (motor_jni.cpp). Interna ao módulo: o resto do app só vê Motor.kt.
 * A biblioteca é carregada no primeiro uso deste objeto, e não antes: os testes de JVM, que não
 * podem carregar a .so, usam só Validacao, Conversoes e Afinar.
 *
 * Os valores chegam aqui já validados e convertidos.
 */
internal object Nativo {
    init {
        System.loadLibrary("motor")
    }

    /** Só garante que a biblioteca foi carregada. */
    fun carregar() {}

    @JvmStatic external fun iniciar(ajustes: DoubleArray): Boolean
    @JvmStatic external fun abrirSaida(dispositivo: Int): Boolean
    @JvmStatic external fun fecharSaida()

    @JvmStatic external fun alocar(quadros: Long): Long
    @JvmStatic external fun liberar(ponteiro: Long)
    @JvmStatic external fun escrever(ponteiro: Long, quadroInicial: Long, pcm: ShortArray, quadros: Int)
    @JvmStatic external fun buffer(ponteiro: Long, bytes: Long): ByteBuffer

    @JvmStatic external fun instalar(deck: Int, ponteiro: Long, quadros: Long)
    @JvmStatic external fun tirar(deck: Int)
    @JvmStatic external fun tocar(deck: Int, tocando: Boolean)
    @JvmStatic external fun irPara(deck: Int, quadro: Long)
    @JvmStatic external fun andamento(deck: Int, fator: Double)
    @JvmStatic external fun keyLock(deck: Int, ligado: Boolean)
    @JvmStatic external fun loop(deck: Int, ligado: Boolean, inicio: Long, fim: Long)

    @JvmStatic external fun mixerCanal(
        canal: Int, trim: Float, hi: Float, mid: Float, low: Float, filtroTipo: Int, filtroHz: Float, fader: Float,
    )
    @JvmStatic external fun crossfader(ganho1: Float, ganho2: Float)
    @JvmStatic external fun fone(preEscuta1: Boolean, preEscuta2: Boolean, master: Boolean)

    @JvmStatic external fun lerPosicao(deck: Int, destino: PosicaoDeck)
    @JvmStatic external fun latenciaSaidaNs(): Long
    @JvmStatic external fun pico(canal: Int): Float
    @JvmStatic external fun falhas(): Long
    @JvmStatic external fun fimDeFaixa(deck: Int): Boolean
}
