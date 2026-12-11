package dev.gattiboni.mobiledj.app

import android.app.Application
import android.os.Environment

/**
 * Classe de aplicação (§4.6). Lê no nascimento do processo se o acesso a todos os arquivos já existia:
 * o Android só deixa o processo ler o pendrive se o acesso existia quando ele nasceu (D28).
 *
 * Guarda as peças que vivem o processo inteiro ([Juncao]), para a tela poder ser recriada sem fechar
 * o áudio nem perder as faixas.
 */
class AppMobileDj : Application() {

    /** Acesso a todos os arquivos no nascimento do processo. */
    var nasceuComAcesso: Boolean = false
        private set

    /** Evita tentar o reinício automático mais de uma vez por processo (fica o botão de reserva). */
    var reinicioTentado: Boolean = false

    val juncao: Juncao by lazy { Juncao(this) }

    override fun onCreate() {
        super.onCreate()
        nasceuComAcesso = Environment.isExternalStorageManager()
    }

    /** Acesso concedido agora, mas o processo nasceu sem ele: só um processo novo lê o pendrive. */
    fun precisaReiniciar(): Boolean = Environment.isExternalStorageManager() && !nasceuComAcesso

    /** Acesso que vale para este processo. */
    fun acessoValendo(): Boolean = Environment.isExternalStorageManager() && nasceuComAcesso
}
