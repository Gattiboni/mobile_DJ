package dev.gattiboni.mobiledj.tela

import android.content.Context
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.widget.OverScroller
import kotlin.math.abs

/**
 * Rolagem vertical por arrasto, com arremesso, para as listas desenhadas em Canvas (tabela e crates).
 * Distingue toque de arrasto pelo limiar do sistema: [evento] devolve true no fim de um toque.
 * A view chama [computar] no `computeScroll` e desenha com [rolagem].
 */
class Rolador(context: Context, private val vista: View) {

    var rolagem = 0f
        private set

    /** Rolagem máxima (conteúdo menos a janela), atualizada pela view. */
    var maximo = 0f
        set(v) {
            field = v.coerceAtLeast(0f)
            if (rolagem > field) rolagem = field
        }

    private val scroller = OverScroller(context)
    private val config = ViewConfiguration.get(context)
    private val limiar = config.scaledTouchSlop
    private val vMin = config.scaledMinimumFlingVelocity
    private val vMax = config.scaledMaximumFlingVelocity
    private var velocidade: VelocityTracker? = null
    private var yInicio = 0f
    private var yUltimo = 0f
    private var arrastando = false

    /** y do toque (no sistema da view), válido quando [evento] devolve true. */
    var yToque = 0f
        private set
    var xToque = 0f
        private set

    fun evento(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                scroller.forceFinished(true)
                velocidade?.clear()
                if (velocidade == null) velocidade = VelocityTracker.obtain()
                velocidade?.addMovement(e)
                yInicio = e.y; yUltimo = e.y; arrastando = false
            }
            MotionEvent.ACTION_MOVE -> {
                velocidade?.addMovement(e)
                if (!arrastando && abs(e.y - yInicio) > limiar) {
                    arrastando = true
                    vista.parent?.requestDisallowInterceptTouchEvent(true)
                }
                if (arrastando) {
                    rolagem = (rolagem + (yUltimo - e.y)).coerceIn(0f, maximo)
                    vista.invalidate()
                }
                yUltimo = e.y
            }
            MotionEvent.ACTION_UP -> {
                velocidade?.addMovement(e)
                if (arrastando) {
                    val v = velocidade
                    if (v != null) {
                        v.computeCurrentVelocity(1000, vMax.toFloat())
                        val vy = v.yVelocity
                        if (abs(vy) > vMin) {
                            scroller.fling(0, rolagem.toInt(), 0, (-vy).toInt(), 0, 0, 0, maximo.toInt())
                            vista.postInvalidateOnAnimation()
                        }
                    }
                    arrastando = false
                    return false
                }
                yToque = e.y; xToque = e.x
                return true
            }
            MotionEvent.ACTION_CANCEL -> arrastando = false
        }
        return false
    }

    /** Avança o arremesso; true se ainda está andando (a view pede outro desenho). */
    fun computar(): Boolean {
        if (scroller.computeScrollOffset()) {
            rolagem = scroller.currY.toFloat().coerceIn(0f, maximo)
            return true
        }
        return false
    }

    /** Vai direto para a rolagem dada, parando o arremesso. */
    fun irPara(r: Float) {
        scroller.forceFinished(true)
        rolagem = r.coerceIn(0f, maximo)
    }
}
