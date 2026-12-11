package dev.gattiboni.bancada.t4

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Passa a árvore de [Mapa.montar] para o JSON do Android e grava o t4_mapa.json. */
object MapaJson {

    fun paraJson(v: Any?): Any = when (v) {
        null -> JSONObject.NULL
        is Map<*, *> -> JSONObject().also { o -> v.forEach { (k, x) -> o.put(k.toString(), paraJson(x)) } }
        is List<*> -> JSONArray().also { a -> v.forEach { a.put(paraJson(it)) } }
        is Double -> if (v.isNaN() || v.isInfinite()) JSONObject.NULL else Math.round(v * 1000) / 1000.0
        else -> v
    }

    fun gravar(pasta: File, arvore: Map<String, Any?>): File {
        val f = File(pasta, "t4_mapa.json")
        f.writeText((paraJson(arvore) as JSONObject).toString(2))
        return f
    }
}
