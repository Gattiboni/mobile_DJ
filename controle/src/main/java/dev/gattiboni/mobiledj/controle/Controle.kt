package dev.gattiboni.mobiledj.controle

/*
 * Fachada pública do controle. As assinaturas desta classe são congeladas na fase A (o `:app`,
 * a `:tela` e o `:midi` dependem delas); o corpo é da trilha controle.
 */

/** Onde a tela e o MIDI mandam eventos. Pode ser chamada de qualquer linha. */
fun interface EntradaControle {
    fun enviar(evento: Evento)
}

/** Recebe cada retrato novo. Chamado na linha de controle: quem precisa de outra linha repassa. */
fun interface OuvinteRetrato {
    fun novoRetrato(retrato: Retrato)
}

/**
 * O único módulo que decide (§2, regra 1). Uma linha só, em fila: [enviar] enfileira, e cada evento
 * é tratado inteiro, em ordem de chegada, antes do próximo.
 *
 * @param relogioNs relógio monotônico, em ns (System::nanoTime no app; falso nos testes).
 */
class Controle(
    private val motor: PortaMotor,
    private val carga: PortaCarga,
    private val biblioteca: PortaBiblioteca,
    private val sistema: PortaSistema,
    private val relogioNs: () -> Long = System::nanoTime,
) : EntradaControle {

    /** Último retrato publicado. */
    @Volatile
    var retrato: Retrato = Retrato()
        private set

    /** Enfileira o evento para a linha de controle. */
    override fun enviar(evento: Evento) {
        // casca: corpo da trilha controle
    }

    /** Trata um evento na linha de quem chama, inteiro. Para testes e para a própria fila. */
    fun tratar(evento: Evento) {
        // casca: corpo da trilha controle
    }

    fun assinar(ouvinte: OuvinteRetrato) {
        // casca: corpo da trilha controle
    }

    /** Liga a linha de controle. */
    fun iniciar() {
        // casca: corpo da trilha controle
    }

    /** Para a linha de controle; eventos depois disso são ignorados. */
    fun encerrar() {
        // casca: corpo da trilha controle
    }
}
