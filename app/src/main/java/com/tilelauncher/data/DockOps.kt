package com.tilelauncher.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Règles du dock : [SLOTS] cases à position fixe, une case vide vaut null.
 * Générique pour être testé en unit : [AppKey] dépend de ComponentName, absent hors Android.
 */
object DockOps {

    const val SLOTS = 5

    fun <T> empty(): List<T?> = List(SLOTS) { null }

    /**
     * Première case libre selon [isFree] ; déjà présent, le dock ne change pas. Dock plein : null.
     * [isFree] permet de reprendre une case affichée vide (appli désinstallée) sans effacer les autres.
     */
    fun <T> pin(dock: List<T?>, item: T, isFree: (Int) -> Boolean = { dock[it] == null }): List<T?>? {
        if (item in dock) return dock
        val free = dock.indices.firstOrNull(isFree) ?: return null
        return dock.toMutableList().also { it[free] = item }
    }

    /** Vide la case de [item] sans décaler les autres. */
    fun <T> unpin(dock: List<T?>, item: T): List<T?> = dock.map { if (it == item) null else it }

    /** Échange les cases [from] et [to] : les autres applis ne bougent pas. Hors limites, rien ne change. */
    fun <T> move(dock: List<T?>, from: Int, to: Int): List<T?> {
        if (from !in dock.indices || to !in dock.indices) return dock
        return dock.toMutableList().also { it[from] = dock[to]; it[to] = dock[from] }
    }

    /** Range des éléments par colonne ; une colonne hors limites ou déjà prise est ignorée. */
    fun <T> fromColumns(items: List<Pair<Int, T>>): List<T?> {
        val out = MutableList<T?>(SLOTS) { null }
        items.forEach { (col, item) -> if (col in out.indices && out[col] == null && item !in out) out[col] = item }
        return out
    }

    fun <T> encode(dock: List<T?>, write: (T) -> JSONObject): JSONArray =
        JSONArray().apply { dock.forEach { put(it?.let(write) ?: JSONObject.NULL) } }

    /**
     * Lit un dock d'un fichier non sûr : une entrée illisible devient une case vide, le reste est gardé.
     * Au-delà de [SLOTS] (dock enregistré plus large), une appli reprend la première case libre, sinon elle est laissée.
     */
    fun <T> decode(array: JSONArray, read: (JSONObject) -> T?): List<T?> {
        val out = MutableList<T?>(SLOTS) { null }
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i)?.let { runCatching { read(it) }.getOrNull() } ?: continue
            if (item in out) continue
            val slot = if (i < SLOTS) i else out.indexOf(null)
            if (slot >= 0) out[slot] = item
        }
        return out
    }
}
