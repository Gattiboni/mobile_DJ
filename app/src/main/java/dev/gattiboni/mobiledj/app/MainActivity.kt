package dev.gattiboni.mobiledj.app

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import android.widget.Toast
import dev.gattiboni.mobiledj.tela.TelaPrincipal

/**
 * A única tela do app (TL-01). Liga a [TelaPrincipal] ao controle e cuida do ciclo de vida (§4.6):
 * na frente, liga dispositivos e tique; fora da frente, o controle para os decks e fecha a saída.
 *
 * Reinício (D28): se o processo nasceu sem o acesso a todos os arquivos e ele foi concedido depois,
 * o app se reinicia sozinho ao voltar para a frente, uma vez por processo.
 */
class MainActivity : Activity() {

    private val ui = Handler(Looper.getMainLooper())
    private lateinit var tela: TelaPrincipal
    private val app: AppMobileDj get() = application as AppMobileDj

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val juncao = app.juncao
        tela = TelaPrincipal(this, juncao.portaMotor, juncao.controle)
        setContentView(tela)
    }

    override fun onStart() {
        super.onStart()
        if (app.precisaReiniciar() && !app.reinicioTentado) {
            app.reinicioTentado = true
            Toast.makeText(this, "Acesso concedido: reiniciando o mobile_DJ para ler o pendrive", Toast.LENGTH_SHORT).show()
            ui.postDelayed({ reiniciarProcesso() }, ESPERA_REINICIO_MS)
            return
        }
        app.juncao.ligarTela { tela.mostrar(it) }
        app.juncao.naFrente()
    }

    override fun onStop() {
        app.juncao.foraDaFrente()
        app.juncao.desligarTela()
        super.onStop()
    }

    /**
     * Põe esta tela numa tarefa nova e encerra o processo; o Android cria um processo novo, que já nasce
     * com o acesso. Copiado da bancada (MainActivity.reiniciarProcesso), provado no tablet em 11/12.
     */
    private fun reiniciarProcesso() {
        startActivity(Intent.makeRestartActivityTask(ComponentName(this, MainActivity::class.java)))
        finishAffinity()
        Runtime.getRuntime().exit(0)
    }

    private companion object {
        const val ESPERA_REINICIO_MS = 600L
    }
}
