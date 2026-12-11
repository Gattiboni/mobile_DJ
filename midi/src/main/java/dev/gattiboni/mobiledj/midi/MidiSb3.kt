package dev.gattiboni.mobiledj.midi

import android.content.Context
import dev.gattiboni.mobiledj.controle.EntradaControle
import dev.gattiboni.mobiledj.controle.Luzes

/*
 * API pública do `:midi` (CONTRATO.md §4.5). Assinaturas congeladas na fase A: o `:app` usa.
 * O corpo é da trilha MIDI.
 */

/**
 * Fala com a SB3: acompanha a entrada e a saída dela como MIDI (manda [dev.gattiboni.mobiledj.controle.Sb3MidiMudou]),
 * transforma bytes em eventos e luzes desejadas em mensagens.
 */
class MidiSb3(private val context: Context, private val eventos: EntradaControle) {
    /** Começa a acompanhar a SB3 e conecta quando ela estiver presente. Reconecta sozinho. */
    fun ligar() {}

    /** Apaga todas as luzes e desconecta. */
    fun desligar() {}

    /** Luzes desejadas; manda só o que mudou. Pode ser chamada de qualquer linha. */
    fun acender(luzes: Luzes) {}
}
