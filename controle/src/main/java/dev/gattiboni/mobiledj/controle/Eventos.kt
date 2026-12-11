package dev.gattiboni.mobiledj.controle

import dev.gattiboni.mobiledj.biblioteca.BibliotecaLida
import dev.gattiboni.mobiledj.biblioteca.Coluna
import dev.gattiboni.mobiledj.biblioteca.Volume

/*
 * Eventos que entram no controle (CONTRATO.md §3.4). Congelado no fim da fase A.
 * Todo evento traz a origem e o instante (System.nanoTime, relógio monotônico).
 * Níveis de 0 a 1 já convertidos da mensagem MIDI.
 */

enum class Origem { SB3, TELA, SISTEMA }

sealed interface Evento {
    val origem: Origem
    val instanteNs: Long
}

// ---------------------------------------------------------------- Deck

data class PlayApertado(val deck: Deck, override val origem: Origem, override val instanteNs: Long) : Evento
data class CueApertado(val deck: Deck, override val origem: Origem, override val instanteNs: Long) : Evento
data class CueSolto(val deck: Deck, override val origem: Origem, override val instanteNs: Long) : Evento
data class SyncApertado(val deck: Deck, override val origem: Origem, override val instanteNs: Long) : Evento

/** Toque no indicador de sync na tela: desliga o sync (DK-03, "Desligar"). */
data class SyncDesligarTocado(val deck: Deck, override val origem: Origem, override val instanteNs: Long) : Evento

data class KeyLockApertado(val deck: Deck, override val origem: Origem, override val instanteNs: Long) : Evento
data class AutoLoopApertado(val deck: Deck, override val origem: Origem, override val instanteNs: Long) : Evento

/** 1/2X. */
data class LoopMetadeApertado(val deck: Deck, override val origem: Origem, override val instanteNs: Long) : Evento

/** 2X. */
data class LoopDobroApertado(val deck: Deck, override val origem: Origem, override val instanteNs: Long) : Evento

/** LOAD na SB3, ou "Carregar A" / "Carregar B" na tela (origem diz qual). */
data class LoadApertado(val deck: Deck, override val origem: Origem, override val instanteNs: Long) : Evento

/** Fader TEMPO. [nivel] de 0 a 1; 0,5 é pitch zero. O sentido (qual ponta é +8%) é do `:midi`. */
data class PitchMudou(val deck: Deck, val nivel: Float, override val origem: Origem, override val instanteNs: Long) : Evento

/** Jog: passos com sinal (positivo = para a frente). Topo e borda são o mesmo evento. */
data class JogGirou(val deck: Deck, val passos: Int, override val origem: Origem, override val instanteNs: Long) : Evento

/** Toque na visão geral: [fracao] da faixa, de 0 a 1 (TL-03). */
data class VisaoGeralTocada(val deck: Deck, val fracao: Float, override val origem: Origem, override val instanteNs: Long) : Evento

// ---------------------------------------------------------------- Mixer

data class CanalMudou(
    val canal: Deck,
    val controle: ControleCanal,
    val nivel: Float,
    override val origem: Origem,
    override val instanteNs: Long,
) : Evento

data class CrossfaderMudou(val nivel: Float, override val origem: Origem, override val instanteNs: Long) : Evento
data class CueFoneApertado(val canal: Deck, override val origem: Origem, override val instanteNs: Long) : Evento
data class MasterCueApertado(override val origem: Origem, override val instanteNs: Long) : Evento

// ---------------------------------------------------------------- Biblioteca

/** BROWSE: passos com sinal (positivo = para baixo na lista). */
data class BrowseGirou(val passos: Int, override val origem: Origem, override val instanteNs: Long) : Evento

/** Linha tocada: índice em [EstadoApp.linhas]. */
data class LinhaTocada(val indice: Int, override val origem: Origem, override val instanteNs: Long) : Evento
data class CabecalhoTocado(val coluna: Coluna, override val origem: Origem, override val instanteNs: Long) : Evento

/** Crate tocado: índice em [EstadoApp.crates], ou [TODAS_AS_FAIXAS]. */
data class CrateTocado(val indice: Int, override val origem: Origem, override val instanteNs: Long) : Evento

/** Botão de pendrive (LB-01). */
data class BotaoPendriveTocado(override val origem: Origem, override val instanteNs: Long) : Evento

/** Volume escolhido na lista (LB-01). */
data class PendriveEscolhido(val volume: Volume, override val origem: Origem, override val instanteNs: Long) : Evento

/** Botão "Liberar pendrive" (LB-07). */
data class LiberarPendriveTocado(override val origem: Origem, override val instanteNs: Long) : Evento

// ---------------------------------------------------------------- Sistema

/** SB3 como saída de áudio entrou ([dispositivo] = id do AudioDeviceInfo) ou saiu (nulo). */
data class Sb3AudioMudou(val dispositivo: Int?, override val origem: Origem, override val instanteNs: Long) : Evento

data class Sb3MidiMudou(val presente: Boolean, override val origem: Origem, override val instanteNs: Long) : Evento

/** Volumes montados agora (entrou ou saiu algum). Lista completa, não a diferença. */
data class VolumesMudaram(val volumes: List<VolumeEncontrado>, override val origem: Origem, override val instanteNs: Long) : Evento

data class AcessoArquivosMudou(val concedido: Boolean, override val origem: Origem, override val instanteNs: Long) : Evento

/** Progresso da carga pedida com [pedido] (ver [PortaCarga]). */
data class CargaProgrediu(
    val deck: Deck,
    val pedido: Long,
    val progresso: Float,
    override val origem: Origem,
    override val instanteNs: Long,
) : Evento

/** Carga terminou: [faixa] carregada, ou [erro] com o motivo. Exatamente um dos dois. */
data class CargaTerminou(
    val deck: Deck,
    val pedido: Long,
    val faixa: FaixaCarregada?,
    val erro: String?,
    override val origem: Origem,
    override val instanteNs: Long,
) : Evento

/** Leitura da biblioteca terminou: [biblioteca], ou [erro]. */
data class BibliotecaTerminou(
    val volume: Volume,
    val biblioteca: BibliotecaLida?,
    val erro: String?,
    override val origem: Origem,
    override val instanteNs: Long,
) : Evento

/**
 * Tique periódico, cerca de 30 por segundo, mandado pelo `:app`. Nele o controle lê do motor o
 * nível dos canais (MX-10), as falhas de áudio e o fim de faixa, e cuida do que depende do tempo
 * (empurrão do jog que volta a zero, PLAY piscando).
 */
data class Tique(override val origem: Origem, override val instanteNs: Long) : Evento

/** App saiu da frente (false) ou voltou (true). Saindo, o controle pausa os decks e fecha a saída (§4.6). */
data class PrimeiroPlanoMudou(val naFrente: Boolean, override val origem: Origem, override val instanteNs: Long) : Evento
