package com.tilelauncher.data

import android.content.ComponentName
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Le dock, à part du fichier de tuiles : celui-ci est un tableau JSON que les anciennes versions relisent tel quel. */
class DockStore(context: Context) {

    private val prefs = context.getSharedPreferences("dock", Context.MODE_PRIVATE)

    fun load(): List<AppKey?> =
        prefs.getString(KEY, null)?.let { runCatching { decode(JSONArray(it)) }.getOrNull() } ?: DockOps.empty()

    fun save(dock: List<AppKey?>) {
        prefs.edit().putString(KEY, encode(dock).toString()).apply()
    }

    companion object {
        private const val KEY = "dock"

        fun encode(dock: List<AppKey?>): JSONArray = DockOps.encode(dock) {
            JSONObject().put("component", it.component.flattenToString()).put("user", it.userSerial)
        }

        fun decode(array: JSONArray): List<AppKey?> = DockOps.decode(array) { o ->
            ComponentName.unflattenFromString(o.optString("component"))?.let { AppKey(it, o.optLong("user")) }
        }
    }
}
