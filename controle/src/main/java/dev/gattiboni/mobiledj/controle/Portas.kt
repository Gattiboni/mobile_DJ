package dev.gattiboni.mobiledj.controle

import dev.gattiboni.mobiledj.biblioteca.FaixaBiblioteca
import dev.gattiboni.mobiledj.biblioteca.Volume

/*
 * Portas que o controle usa sem conhecer quem cumpre (CONTRATO.md §4.2, §4.3, §4.4).
 * Congeladas no fim da fase A. Quem liga cada porta é o `:app`.
 *
 * Linhas: o controle chama as portas da linha de controle. Os resultados assíncronos (carga,
 * leitura da biblioteca) voltam como eventos na fila do controle.
 */

/** Posição de um deck medida pelo motor. Objeto mutável e reaproveitado: nenhuma alocação por leitura. */
class PosicaoMedida {
    /** Posição do deck, em quadros, no instante em que o pedaço foi entregue à saída. */
    @JvmField var quadro: Double = 0.0

    /** Instante da medição (System.nanoTime / CLOCK_MONOTONIC). 0 se ainda não houve medição. */
    @JvmField var instanteNs: Long = 0

    /** Andamento efetivo no instante da medição, para a tela interpolar. */
    @JvmField var andamento: Double = 1.0

    /** O deck estava avançando (tocando, em prévia de cue). */
    @JvmField var tocando: Boolean = false
}

/**
 * Porta só de leitura da posição, para a tela (§4.4). O `:controle` define, o `:motor` cumpre,
 * o `:app` liga. Pode ser chamada da linha da tela, a cada quadro, sem travar o áudio.
 */
interface LeitorPosicao {
    fun lerPosicao(deck: Deck, destino: PosicaoMedida)

    /** Latência da saída informada pelo Android, em nanossegundos; 0 sem saída aberta. */
    fun latenciaSaidaNs(): Long
}

/**
 * Comandos e leituras do motor (§4.3). Cada comando vale a partir do pedaço seguinte.
 * Níveis do mixer de 0 a 1, como no estado; o motor converte em ganho.
 */
interface PortaMotor : LeitorPosicao {
    /** Abre a saída de 4 canais no dispositivo (id do AudioDeviceInfo). false se não abriu. */
    fun abrirSaida(dispositivo: Int): Boolean
    fun fecharSaida()

    /** Instala a faixa no deck, parada no quadro 0. O motor vira dono do áudio (ver [AudioDaFaixa]). */
    fun instalar(deck: Deck, faixa: FaixaCarregada)

    /** Tira a faixa do deck. A memória é liberada depois que o áudio largou dela. */
    fun tirar(deck: Deck)

    fun tocar(deck: Deck, tocando: Boolean)
    fun irPara(deck: Deck, quadro: Long)
    fun andamento(deck: Deck, fator: Double)
    fun keyLock(deck: Deck, ligado: Boolean)

    /** Loop entre [inicio] e [fim] (quadros, fim exclusivo). Ligado fora do trecho, o deck segue até entrar nele. */
    fun loop(deck: Deck, ligado: Boolean, inicio: Long, fim: Long)

    fun mixerCanal(canal: Deck, estado: EstadoCanal)
    fun crossfader(nivel: Float)

    /** Fone: pré-escuta do canal 1, do canal 2, e master no fone. */
    fun fone(preEscuta1: Boolean, preEscuta2: Boolean, master: Boolean)

    // --- Leituras, sem travar o áudio.

    /** Nível do canal depois da equalização e antes do fader, de 0 a 1 (para a escada de luz). */
    fun nivel(canal: Deck): Float

    /** Falhas de áudio acumuladas desde a abertura do app. */
    fun falhas(): Long

    /** O deck chegou ao último quadro e parou ali. Volta a false com [irPara] ou [instalar]. */
    fun fimDeFaixa(deck: Deck): Boolean
}

/**
 * Carga de faixa (§4.2). Roda na linha de carga e responde com [CargaProgrediu] e [CargaTerminou],
 * que trazem o mesmo [pedido]. Resposta de pedido velho é do controle descartar (e liberar o áudio).
 */
interface PortaCarga {
    fun carregar(deck: Deck, pedido: Long, caminhoAbsoluto: String, faixa: FaixaBiblioteca)

    /** Cancela a carga do deck. Nada fica na memória; pode não haver [CargaTerminou] depois. */
    fun cancelar(deck: Deck)
}

/** Leitura da biblioteca, na linha de carga. Responde com [BibliotecaTerminou]. */
interface PortaBiblioteca {
    fun ler(volume: Volume)
}

/** O que só o Android faz, a pedido do controle. */
interface PortaSistema {
    /** LB-01 sem acesso: abre a tela do Android do acesso a todos os arquivos. */
    fun abrirTelaAcesso()

    /** LB-07: abre a tela do Android onde se desmonta o pendrive. */
    fun abrirTelaDesmontar()
}
