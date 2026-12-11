package dev.gattiboni.mobiledj.controle

/*
 * Os valores [A afinar] do controle (CONTRATO.md, marcação [A afinar]): só fecham de ouvido ou na
 * mão, no tablet. Ficam aqui, num lugar só, com nome. Nenhum outro arquivo do módulo tem número
 * desses escrito.
 */
object Afinar {
    /**
     * JG-01: quanto o andamento sobe por passo/segundo de giro do jog (deck tocando).
     * A SB3 manda cerca de 800 passos por volta; uma volta por segundo dá +4%.
     */
    const val JOG_SENSIBILIDADE: Double = 0.00005

    /** JG-01: teto do empurrão, em fator de andamento (0,08 = 8%), para cima e para baixo. */
    const val JOG_TETO: Double = 0.08

    /**
     * JG-01: janela em que os passos do jog contam para medir a velocidade. Sem passo nesse tempo,
     * o empurrão volta a zero ("parou de girar").
     */
    const val JOG_JANELA_NS: Long = 60_000_000L

    /** JG-02: quadros andados por passo do jog com o deck pausado (110 ≈ 2,5 ms; uma volta ≈ 2 s). */
    const val BUSCA_QUADROS_POR_PASSO: Long = 110L

    /** §3.5: meio período do PLAY piscando (aceso, depois apagado) com faixa carregada e pausada. */
    const val PLAY_PISCA_MEIO_PERIODO_NS: Long = 500_000_000L

    /** MX-10: teto de leituras do nível dos canais por segundo (o contrato diz: no máximo 30). */
    const val NIVEL_LEITURAS_POR_SEGUNDO: Int = 30
}
