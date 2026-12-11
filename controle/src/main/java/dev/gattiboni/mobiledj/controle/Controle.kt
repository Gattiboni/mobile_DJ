package dev.gattiboni.mobiledj.controle

import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue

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

    private val nucleo = Nucleo(motor, carga, biblioteca, sistema, relogioNs)
    private val trava = Any()
    private val fila = LinkedBlockingQueue<Evento>()
    private val ouvintes = CopyOnWriteArrayList<OuvinteRetrato>()

    @Volatile
    private var linha: Thread? = null

    @Volatile
    private var encerrado = false

    /** Último retrato publicado. */
    @Volatile
    var retrato: Retrato = Retrato()
        private set

    init {
        retrato = nucleo.montar(0)
    }

    /** Enfileira o evento para a linha de controle. */
    override fun enviar(evento: Evento) {
        if (!encerrado) fila.offer(evento)
    }

    /** Trata um evento na linha de quem chama, inteiro. Para testes e para a própria fila. */
    fun tratar(evento: Evento) {
        synchronized(trava) {
            if (encerrado) return
            nucleo.tratar(evento)
            publicarSeMudou()
        }
    }

    fun assinar(ouvinte: OuvinteRetrato) {
        ouvintes.add(ouvinte)
    }

    /** Liga a linha de controle. */
    fun iniciar() {
        synchronized(trava) {
            if (encerrado || linha != null) return
            val t = Thread({ rodar() }, "controle")
            t.isDaemon = true
            linha = t
            t.start()
        }
    }

    /** Para a linha de controle; eventos depois disso são ignorados. */
    fun encerrar() {
        encerrado = true
        fila.clear()
        linha?.interrupt()
        linha = null
    }

    private fun rodar() {
        while (!encerrado) {
            val e = try {
                fila.take()
            } catch (_: InterruptedException) {
                return
            }
            try {
                tratar(e)
            } catch (ex: RuntimeException) {
                // Um defeito numa regra não pode derrubar a linha de controle no meio do set.
                synchronized(trava) {
                    nucleo.avisar("Erro interno: ${ex.javaClass.simpleName}")
                    publicarSeMudou()
                }
            }
        }
    }

    /** Retrato novo só quando algo mudou. */
    private fun publicarSeMudou() {
        val atual = retrato
        val novo = nucleo.montar(atual.versao)
        if (novo == atual) return
        val publicado = novo.copy(versao = atual.versao + 1)
        retrato = publicado
        for (o in ouvintes) o.novoRetrato(publicado)
    }
}
