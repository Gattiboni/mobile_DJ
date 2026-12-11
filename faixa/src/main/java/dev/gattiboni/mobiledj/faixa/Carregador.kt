package dev.gattiboni.mobiledj.faixa

import dev.gattiboni.mobiledj.biblioteca.FaixaBiblioteca
import dev.gattiboni.mobiledj.biblioteca.FonteBiblioteca
import dev.gattiboni.mobiledj.biblioteca.Formato
import dev.gattiboni.mobiledj.motor.AudioNativo
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/*
 * API pública do `:faixa` (CONTRATO.md §4.2). Assinaturas congeladas na fase A: o `:app` embrulha
 * o resultado na faixa carregada do controle. O corpo é da trilha biblioteca.
 */

/** Grid do deck: primeira batida em quadros (44.100 Hz), já com a correção do formato (D30), e BPM. */
data class GridCorrigido(val primeiraBatidaQuadros: Double, val bpm: Double)

/** Faixa pronta para tocar e desenhar (§3.2). */
class FaixaPronta(
    val audio: AudioNativo,
    /** Nulo sem grid. */
    val grid: GridCorrigido?,
    /** Colunas por segundo da onda detalhada (735). */
    val colunasPorSegundo: Int,
    val grave: FloatArray,
    val medio: FloatArray,
    val agudo: FloatArray,
    /** Visão geral: número fixo de colunas, de 0 a 1. */
    val visaoGeral: FloatArray,
    val dados: FaixaBiblioteca,
)

/** Respostas da carga, chamadas na linha de carga. Depois de [Carga.cancelar], nenhuma é chamada. */
interface OuvinteCarga {
    fun progresso(fracao: Float)
    fun terminou(faixa: FaixaPronta)
    fun falhou(motivo: String)
}

/** Carga em curso. */
fun interface Carga {
    /** Nada fica na memória. Pode ser chamada de qualquer linha, mais de uma vez. */
    fun cancelar()
}

/**
 * Carrega faixas numa linha própria: decodificar (D21), converter para 44.100 Hz, copiar para memória
 * nativa, analisar a onda, ler o grid e aplicar a correção (§4.2, nesta ordem).
 *
 * Cada [carregar] abre uma linha nova ("carga-faixa"); duas cargas (uma por deck) podem correr juntas.
 * Sem estado além da [fonte]: uma instância serve ao app inteiro.
 *
 * [Extensão] tocar enquanto o resto decodifica (§4.2): entraria em [TarefaCarga.run], entregando ao motor
 * um [AudioNativo] parcial logo depois dos primeiros segundos decodificados. Não implementado.
 */
class CarregadorFaixa(private val fonte: FonteBiblioteca) {
    /** Começa a carga e volta na hora. O [ouvinte] é chamado na linha da carga. */
    fun carregar(caminhoAbsoluto: String, faixa: FaixaBiblioteca, ouvinte: OuvinteCarga): Carga {
        val tarefa = TarefaCarga(fonte, caminhoAbsoluto, faixa, ouvinte)
        Thread(tarefa, "carga-faixa").apply { isDaemon = true }.start()
        return tarefa
    }
}

/**
 * Uma carga. Dona de toda a memória que aloca até entregar a faixa: em falha ou cancelamento, libera tudo
 * na própria linha de carga, na volta seguinte do laço em curso (no pior caso, um bloco de decodificação
 * ou de conversão, alguns milissegundos). Depois de [Carga.cancelar] nenhum aviso sai: aviso e cancelamento
 * passam pela mesma trava, então ou o aviso saiu antes, ou não sai mais. Por isso o ouvinte não deve
 * ficar esperando outra linha que possa estar chamando [Carga.cancelar] (basta repassar e voltar).
 */
internal class TarefaCarga(
    private val fonte: FonteBiblioteca,
    private val caminho: String,
    private val faixa: FaixaBiblioteca,
    private val ouvinte: OuvinteCarga,
) : Runnable, Carga {

    private val trava = Any()
    @Volatile private var cancelada = false
    private var entregue = false

    override fun cancelar() {
        synchronized(trava) { if (!entregue) cancelada = true }
    }

    private val avisador = Avisador { p -> avisar { ouvinte.progresso(p) } }

    private fun progresso(etapa: Etapa, fracao: Float) = avisador.avisar(etapa.total(fracao))

    private inline fun avisar(bloco: () -> Unit) {
        synchronized(trava) { if (!cancelada) bloco() }
    }

    private fun verificar() {
        if (cancelada) throw CargaCancelada()
    }

    override fun run() {
        var temporario: ByteBuffer? = null
        var audio: AudioNativo? = null
        try {
            progresso(Etapa.DECODIFICAR, 0f)
            if (!File(caminho).isFile) throw FalhaCarga("arquivo não encontrado")

            // 1. Decodificar pelo Android, para memória nativa temporária, na taxa do arquivo.
            val dec = Decodificador.decodificar(caminho, { cancelada }) { progresso(Etapa.DECODIFICAR, it) }
            temporario = dec.buffer
            verificar()
            if (dec.quadros <= 0L) throw FalhaCarga("arquivo sem áudio")

            // 2 e 3. Converter para 44.100 Hz (ou só copiar), já no áudio final em memória nativa do motor.
            val quadros = Conversao.quadrosSaida(dec.quadros, dec.taxa)
            audio = AudioNativo.alocar(quadros) ?: throw FalhaCarga(MOTIVO_SEM_MEMORIA)
            val destino = audio.buffer()
            val ok = if (dec.taxa == TAXA_APP) {
                Nativo.copiarEstereo(dec.buffer, dec.quadros, dec.canais, destino)
            } else {
                Nativo.converter(dec.buffer, dec.quadros, dec.canais, dec.taxa, destino, quadros) { f ->
                    progresso(Etapa.CONVERTER, f)
                    !cancelada
                }
            }
            verificar()
            if (!ok) throw FalhaCarga("falha na conversão de ${dec.taxa} Hz")
            progresso(Etapa.CONVERTER, 1f)
            Nativo.liberar(dec.buffer)
            temporario = null

            // 4. Analisar a onda, lendo o áudio final em blocos.
            val onda = analisar(destino, quadros)

            // 5. Ler o grid e aplicar a correção do formato.
            val grid = CorrecaoGrid.corrigir(fonte.lerGrid(File(caminho)), Formato.doCaminho(caminho))
            progresso(Etapa.GRID, 1f)

            val dados = if (faixa.duracaoS == null) faixa.copy(duracaoS = quadros.toDouble() / TAXA_APP) else faixa
            val pronta = FaixaPronta(audio, grid, onda.colunasPorSegundo, onda.grave, onda.medio, onda.agudo, onda.visaoGeral, dados)
            synchronized(trava) {
                if (!cancelada) {
                    entregue = true // daqui em diante o áudio é de quem recebeu
                    ouvinte.terminou(pronta)
                }
            }
        } catch (_: CargaCancelada) {
            // ninguém é avisado
        } catch (e: FalhaCarga) {
            avisar { ouvinte.falhou(e.motivo) }
        } catch (_: OutOfMemoryError) {
            avisar { ouvinte.falhou(MOTIVO_SEM_MEMORIA) }
        } catch (e: Throwable) {
            // Inclui erro de ligação da parte nativa: o ouvinte sempre fica sabendo.
            avisar { ouvinte.falhou("não decodifica (${e.javaClass.simpleName}: ${e.message})") }
        } finally {
            temporario?.let { Nativo.liberar(it) }
            if (!entregue) audio?.liberar()
        }
    }

    private fun analisar(audio: ByteBuffer, quadros: Long): OndaAnalisada {
        val leitura = audio.duplicate().order(ByteOrder.nativeOrder()).asShortBuffer()
        val analisador = AnalisadorOnda(quadros, 2, TAXA_APP)
        val bloco = ShortArray(QUADROS_POR_BLOCO_ONDA * 2)
        var feitos = 0L
        while (feitos < quadros) {
            verificar()
            val n = minOf(QUADROS_POR_BLOCO_ONDA.toLong(), quadros - feitos).toInt()
            leitura.position((feitos * 2).toInt())
            leitura.get(bloco, 0, n * 2)
            analisador.alimentar(bloco, n)
            feitos += n
            progresso(Etapa.ONDA, analisador.fracao)
        }
        return analisador.terminar()
    }

    private companion object {
        /** Cerca de 1,5 s de áudio por bloco: cancelar responde rápido e a cópia fica pequena. */
        const val QUADROS_POR_BLOCO_ONDA = 65536
    }
}
