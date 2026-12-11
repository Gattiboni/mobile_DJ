package dev.gattiboni.mobiledj.midi

/*
 * Pontos de extensão do `:midi` (CONTRATO.md, marcação [Extensão]). Previstos e SEM implementação.
 */

/**
 * **[Extensão]** Fonte dos bytes da controladora. Hoje a única é a do android.media.midi,
 * embutida em [MidiSb3]. A leitura em código nativo (AMidi, perto da linha de áudio) entraria como
 * outra implementação, entregando os mesmos bytes ao [InterpretadorSb3]. Não implementada.
 */
interface FonteBytesMidi {
    fun abrir(aoReceber: (buf: ByteArray, inicio: Int, qtd: Int) -> Unit)
    fun fechar()
}

/**
 * **[Extensão]** Pedido de posição de todos os controles (§5.3): na etapa 5 testa-se se a SB3
 * responde. Se responder, o app pede na abertura e as posições chegam como mensagens comuns, pelo
 * mesmo [InterpretadorSb3]. Só notas e controles podem sair para a SB3: um pedido que exija SysEx
 * fica fora sem decisão nova. Não implementado.
 */
interface PedidoPosicao {
    /** Mensagens que pedem a posição; vazio enquanto não se sabe se a SB3 responde. */
    fun mensagens(): List<MensagemMidi>
}
