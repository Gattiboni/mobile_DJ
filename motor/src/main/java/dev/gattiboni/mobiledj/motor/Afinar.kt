package dev.gattiboni.mobiledj.motor

import kotlin.math.pow

/*
 * Valores [A afinar] do motor, num lugar só (CONTRATO.md §4.3, "Valores do mixer").
 * Fecham de ouvido e na mão no tablet. Os que a parte nativa usa vão para ela em [configNativa],
 * na criação do Motor; os outros são usados pelas conversões de nível (Conversoes.kt).
 *
 * Partida pedida pelo contrato:
 *  - TRIM: no meio sem ganho, no máximo 12 dB acima, no mínimo silêncio;
 *  - HI, MID, LOW: no meio sem alteração, no máximo 6 dB acima, no mínimo corte total da banda;
 *  - FILTER: no meio desligado; à esquerda passa-baixa até perto de 100 Hz; à direita passa-alta
 *    até perto de 10 kHz;
 *  - fader de canal: de silêncio a volume cheio;
 *  - crossfader: curva suave, sem queda de volume no meio;
 *  - master: limitador simples.
 */
internal object Afinar {
    // --- TRIM
    /** Ganho no máximo do knob, em dB. */
    const val TRIM_MAX_DB = 12.0

    /** Abaixo do meio, ganho = (2 * nível) ^ expoente: no meio 1, no zero silêncio. */
    const val TRIM_EXPOENTE_ABAIXO = 2.0

    // --- Equalização (HI, MID, LOW)
    /** Ganho da banda no máximo do knob, em dB. */
    const val EQ_MAX_DB = 6.0

    /** Abaixo do meio, ganho = (2 * nível) ^ expoente; no zero, corte total da banda. */
    const val EQ_EXPOENTE_ABAIXO = 2.0

    /** Divisão entre grave e médio, Hz. A mesma da onda (§3.2), para o que se vê ser o que se corta. */
    const val EQ_CORTE_GRAVE_HZ = 200.0

    /** Divisão entre médio e agudo, Hz. */
    const val EQ_CORTE_AGUDO_HZ = 2_000.0

    // --- FILTER
    /** Meia largura da zona desligada em volta do meio (0,5 ± isto). */
    const val FILTRO_ZONA_MORTA = 0.02

    /** Passa-baixa: frequência com o knob todo à esquerda e logo ao sair da zona morta. */
    const val FILTRO_PB_MIN_HZ = 100.0
    const val FILTRO_PB_MAX_HZ = 20_000.0

    /** Passa-alta: frequência logo ao sair da zona morta e com o knob todo à direita. */
    const val FILTRO_PA_MIN_HZ = 20.0
    const val FILTRO_PA_MAX_HZ = 10_000.0

    /** Ressonância (Q) do filtro, 12 dB por oitava. 0,707 seria sem pico. */
    const val FILTRO_Q = 0.9

    // --- Fader de canal
    /** ganho = nível ^ expoente. 2 deixa o meio em cerca de -12 dB. */
    const val FADER_EXPOENTE = 2.0

    // --- Crossfader
    /**
     * Até este ponto, contado da ponta do canal, ele fica em volume cheio; dali até a outra ponta
     * cai em curva de cosseno. Com 0,5, os dois canais estão cheios no meio (sem queda).
     */
    const val CROSSFADER_PLATO = 0.5

    // --- Master
    /** Limiar do limitador do master (e do fone), em dB abaixo do fundo de escala. */
    const val LIMITADOR_LIMIAR_DB = -1.0

    /** Tempo de volta do ganho do limitador, em segundos. O ataque é imediato. */
    const val LIMITADOR_SOLTURA_S = 0.1

    // --- Transições sem estalo
    /** Rampa de play e pausa, e mistura do pulo e da troca de key lock, em segundos. */
    const val RAMPA_S = 0.005

    /** Mistura na emenda do loop, em segundos. */
    const val EMENDA_LOOP_S = 0.005

    // --- Medidor de nível (escada de luz)
    /** Pico abaixo disto vira nível 0; o fundo de escala vira 1. */
    const val NIVEL_PISO_DB = -48.0

    /** Queda do medidor depois de um pico, em dB por segundo. */
    const val NIVEL_QUEDA_DB_POR_S = 24.0

    /**
     * Os ajustes da parte nativa, na ordem que ajustes.h espera. Mudar a ordem aqui exige mudar lá.
     */
    fun configNativa(): DoubleArray = doubleArrayOf(
        EQ_CORTE_GRAVE_HZ,
        EQ_CORTE_AGUDO_HZ,
        FILTRO_Q,
        10.0.pow(LIMITADOR_LIMIAR_DB / 20.0),
        LIMITADOR_SOLTURA_S,
        RAMPA_S,
        EMENDA_LOOP_S,
        NIVEL_QUEDA_DB_POR_S,
    )

    /** Tamanho de [configNativa]; igual a Ajustes::TAMANHO no C++. */
    const val TAMANHO_CONFIG_NATIVA = 8
}
