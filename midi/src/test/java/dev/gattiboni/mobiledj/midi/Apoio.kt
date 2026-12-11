package dev.gattiboni.mobiledj.midi

import dev.gattiboni.mobiledj.controle.Evento

/** Relógio falso para os testes: o instante só anda quando o teste manda. */
class RelogioFalso(var agora: Long = 1_000L) : () -> Long {
    override fun invoke(): Long = agora
}

/** Bytes como inteiros, num pacote só. */
fun InterpretadorSb3.bytes(vararg b: Int): List<Evento> {
    val saida = ArrayList<Evento>()
    receber(ByteArray(b.size) { b[it].toByte() }, 0, b.size) { saida += it }
    return saida
}
