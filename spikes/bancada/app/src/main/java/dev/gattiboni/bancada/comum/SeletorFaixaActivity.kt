package dev.gattiboni.bancada.comum

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Environment
import android.os.storage.StorageManager
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.window.OnBackInvokedDispatcher
import java.io.File

/**
 * Seletor de faixa: navegação de pastas nos volumes removíveis, mostrando pastas e arquivos mp3 e m4a.
 * Sem leitura de biblioteca. Devolve o caminho absoluto escolhido.
 *
 * Uso: `startActivityForResult(SeletorFaixaActivity.intent(this), PEDIDO)` e, em onActivityResult,
 * `SeletorFaixaActivity.caminho(data)`. Precisa do acesso a todos os arquivos (a tela inicial pede).
 */
class SeletorFaixaActivity : Activity() {

    private class Item(val rotulo: String, val arquivo: File?, val ehPasta: Boolean) {
        override fun toString() = rotulo
    }

    private lateinit var titulo: TextView
    private lateinit var lista: ListView
    private var atual: File? = null  // null = lista de volumes
    private var raizes: List<Pair<String, File>> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            setPadding(24, 24, 24, 24)
        }
        val barra = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        barra.addView(Button(this).apply {
            text = "Voltar"
            isAllCaps = false
            setOnClickListener { subir() }
        })
        barra.addView(Button(this).apply {
            text = "Cancelar"
            isAllCaps = false
            setOnClickListener { setResult(RESULT_CANCELED); finish() }
        })
        titulo = TextView(this).apply { textSize = 16f; setPadding(16, 0, 0, 0) }
        barra.addView(titulo)
        raiz.addView(barra)
        lista = ListView(this)
        lista.setOnItemClickListener { _, _, pos, _ ->
            val item = lista.adapter.getItem(pos) as Item
            val f = item.arquivo ?: return@setOnItemClickListener
            if (item.ehPasta) mostrar(f) else {
                setResult(RESULT_OK, Intent().putExtra(EXTRA_CAMINHO, f.absolutePath))
                finish()
            }
        }
        raiz.addView(lista, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(raiz)

        // Voltar do sistema sobe uma pasta; na lista de volumes, cancela.
        onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) { subir() }

        raizes = volumesRemoviveis(this)
        if (raizes.size == 1) mostrar(raizes[0].second) else mostrar(null)
    }


    private fun subir() {
        val a = atual ?: run { setResult(RESULT_CANCELED); finish(); return }
        val ehRaiz = raizes.any { it.second == a }
        mostrar(if (ehRaiz) null else a.parentFile)  // da raiz de um volume volta à lista de volumes
    }

    private fun mostrar(pasta: File?) {
        atual = pasta
        val itens = mutableListOf<Item>()
        if (pasta == null) {
            titulo.text = if (raizes.isEmpty()) "Nenhum pendrive montado" else "Escolha o volume"
            raizes.forEach { (nome, dir) -> itens += Item("[$nome]  ${dir.absolutePath}", dir, true) }
            if (!Environment.isExternalStorageManager()) {
                titulo.text = "Sem acesso a todos os arquivos: conceda na tela inicial"
            }
        } else {
            titulo.text = pasta.absolutePath
            val filhos = pasta.listFiles()?.filter { !it.name.startsWith(".") } ?: emptyList()
            filhos.filter { it.isDirectory }.sortedBy { it.name.lowercase() }
                .forEach { itens += Item("[pasta]  ${it.name}", it, true) }
            filhos.filter { it.isFile && ehFaixa(it.name) }.sortedBy { it.name.lowercase() }
                .forEach { itens += Item(it.name, it, false) }
            if (itens.isEmpty()) itens += Item("(vazio ou sem acesso)", null, false)
        }
        lista.adapter = object : ArrayAdapter<Item>(this, android.R.layout.simple_list_item_1, itens) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getView(position, convertView, parent) as TextView
                v.setTextColor(if (getItem(position)?.ehPasta == true) Color.rgb(255, 193, 69) else Color.WHITE)
                return v
            }
        }
    }

    companion object {
        const val EXTRA_CAMINHO = "dev.gattiboni.bancada.comum.CAMINHO"

        fun intent(context: Context) = Intent(context, SeletorFaixaActivity::class.java)

        /** Caminho escolhido, ou null se cancelado. */
        fun caminho(data: Intent?): String? = data?.getStringExtra(EXTRA_CAMINHO)

        fun ehFaixa(nome: String): Boolean {
            val n = nome.lowercase()
            return n.endsWith(".mp3") || n.endsWith(".m4a")
        }

        /** Volumes removíveis montados: (descrição, pasta raiz). Também usado por quem precisa achar o pendrive. */
        fun volumesRemoviveis(context: Context): List<Pair<String, File>> {
            val sm = context.getSystemService(StorageManager::class.java)
            return sm.storageVolumes
                .filter { it.isRemovable && it.state == Environment.MEDIA_MOUNTED }
                .mapNotNull { v -> v.directory?.let { (v.getDescription(context) ?: v.uuid ?: "USB") to it } }
        }
    }
}
