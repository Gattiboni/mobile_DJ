package dev.gattiboni.mobiledj.tela

import android.content.Context
import android.graphics.Canvas
import dev.gattiboni.mobiledj.controle.EstadoApp

/**
 * Faixa de estado do topo (TL-07, `.status` do mock): nome do app à esquerda, os três indicadores
 * (SB3, pendrive, falhas de áudio) e, à direita, o aviso curto da vez, que some sozinho.
 */
class FaixaEstadoView(context: Context) : VistaTela(context) {

    private val pMarca = Visual.pincel(Visual.TXT, negrito = true)
    private val pTexto = Visual.pincel(Visual.DIM)
    private val pAviso = Visual.pincel(Visual.MEDIO)
    private val pPonto = Visual.pincel(Visual.OK)
    private val pLinha = Visual.pincel(Visual.LINHA)

    private val textos = arrayOf("", "", "")
    private val cores = intArrayOf(Visual.OFF, Visual.OFF, Visual.OFF)
    private var aviso = ""
    private var ultimoAviso = Long.MIN_VALUE
    private var app: EstadoApp? = null

    private val apagar = Runnable { aviso = ""; invalidate() }

    init { setBackgroundColor(Visual.FUNDO_ESTADO) }

    override fun aoMudarEscala() {
        val t = 0.9f * cqw
        pMarca.textSize = t; pTexto.textSize = t; pAviso.textSize = t
        pMarca.letterSpacing = 0.04f
    }

    fun mostrar(app: EstadoApp) {
        val av = app.aviso
        if (av != null && av.id != ultimoAviso) {
            ultimoAviso = av.id
            aviso = av.texto
            removeCallbacks(apagar)
            postDelayed(apagar, Visual.DURACAO_AVISO_MS)
            invalidate()
        }
        val antes = this.app
        if (antes != null && antes.sb3Audio == app.sb3Audio && antes.sb3Midi == app.sb3Midi &&
            antes.volumeLido == app.volumeLido && antes.lendoVolume == app.lendoVolume &&
            antes.podeTirar == app.podeTirar && antes.falhasAudio == app.falhasAudio &&
            antes.registrosPulados == app.registrosPulados && antes.volumes == app.volumes &&
            antes.acessoArquivos == app.acessoArquivos
        ) return
        this.app = app
        Textos.sb3(app).let { textos[0] = it.first; cores[0] = it.second }
        Textos.pendrive(app).let { textos[1] = it.first; cores[1] = it.second }
        textos[2] = "Falhas de áudio: ${app.falhasAudio}"
        cores[2] = if (app.falhasAudio > 0) Visual.GRAVE else Visual.OK
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawRect(0f, h - 1f, w, h, pLinha)
        val base = h / 2f - (pTexto.descent() + pTexto.ascent()) / 2f
        val margem = 1.2f * cqw
        canvas.drawText(MARCA, margem, base, pMarca)

        // Indicadores no meio.
        val raio = 0.3f * cqw
        val vaoPonto = 0.45f * cqw
        val vao = 1.4f * cqw
        var total = 0f
        for (i in textos.indices) total += 2 * raio + vaoPonto + pTexto.measureText(textos[i])
        total += vao * (textos.size - 1)
        var x = (w - total) / 2f
        for (i in textos.indices) {
            pPonto.color = cores[i]
            canvas.drawCircle(x + raio, h / 2f, raio, pPonto)
            x += 2 * raio + vaoPonto
            canvas.drawText(textos[i], x, base, pTexto)
            x += pTexto.measureText(textos[i]) + vao
        }

        if (aviso.isNotEmpty()) {
            canvas.drawText(aviso, w - margem - pAviso.measureText(aviso), base, pAviso)
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        removeCallbacks(apagar)
    }

    private companion object {
        const val MARCA = "mobile_DJ"
    }
}

/** Textos da faixa de estado e do botão de pendrive. Montados só quando o retrato muda. */
internal object Textos {

    fun sb3(app: EstadoApp): Pair<String, Int> = when {
        app.sb3Audio && app.sb3Midi -> "DDJ-SB3 conectada" to Visual.OK
        app.sb3Audio -> "DDJ-SB3: só áudio, sem MIDI" to Visual.MEDIO
        app.sb3Midi -> "DDJ-SB3: só MIDI, sem áudio" to Visual.MEDIO
        else -> "DDJ-SB3 desconectada" to Visual.GRAVE
    }

    fun pendrive(app: EstadoApp): Pair<String, Int> {
        val lido = app.volumeLido
        val lendo = app.lendoVolume
        return when {
            app.podeTirar -> "Pode tirar o pendrive" to Visual.MEDIO
            lendo != null -> "Lendo o pendrive ${lendo.nome}" to Visual.MEDIO
            lido != null && app.registrosPulados > 0 ->
                "Pendrive ${lido.nome} lido · ${app.registrosPulados} registros pulados" to Visual.MEDIO
            lido != null -> "Pendrive ${lido.nome} lido" to Visual.OK
            !app.acessoArquivos -> "Sem acesso aos arquivos" to Visual.GRAVE
            else -> "Nenhum pendrive lido" to Visual.OFF
        }
    }
}
