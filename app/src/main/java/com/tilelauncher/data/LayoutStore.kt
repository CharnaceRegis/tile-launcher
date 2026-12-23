package com.tilelauncher.data

import android.content.ComponentName
import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Persists the Start screen tile list as a small JSON file. Returns null from [load] on first run. */
class LayoutStore(context: Context) {

    private val file = AtomicFile(File(context.filesDir, "start_layout.json"))
    private val unreadable = File(context.filesDir, "start_layout.unreadable.json")

    fun load(): List<Tile>? {
        if (!file.baseFile.exists()) return null
        return runCatching { restore(JSONArray(file.readFully().decodeToString())) }
            // Une disposition faite à la main ne se reconstruit pas : en garder une copie avant qu'elle soit remplacée.
            .onFailure { runCatching { file.baseFile.copyTo(unreadable, overwrite = true) } }
            .getOrNull()
    }

    fun save(tiles: List<Tile>) {
        val out = file.startWrite()
        try {
            out.write(encode(tiles).toString().encodeToByteArray())
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            throw e
        }
    }

    companion object {
        private const val OPAQUE = 0xFF shl 24

        fun encode(tiles: List<Tile>): JSONArray {
            val array = JSONArray()
            tiles.forEach { t ->
                array.put(
                    JSONObject()
                        .put("id", t.id)
                        .put("kind", t.kind.name)
                        .put("size", t.size.name)
                        .apply {
                            t.app?.let { put("component", it.component.flattenToString()).put("user", it.userSerial) }
                            t.parentId?.let { put("parent", it) }
                            if (t.placed) put("col", t.col).put("row", t.row)
                            t.title?.let { put("title", it) }
                            t.color?.let { put("color", it) }
                            if (t.grown) put("grown", true)
                            t.widgetId?.let { put("widget", it) }
                            t.shortcut?.let { put("scPkg", it.packageName).put("scId", it.id).put("scUser", it.userSerial) }
                        }
                )
            }
            return array
        }

        /** Reads a layout from an untrusted file; throws if it isn't one. */
        fun restore(array: JSONArray): List<Tile> {
            require(array.length() <= LayoutOps.MAX_TILES) { "Too many tiles" }
            return LayoutOps.repair(decode(array))
        }

        fun decode(array: JSONArray): List<Tile> = (0 until array.length()).mapNotNull { i ->
            val o = array.getJSONObject(i)
            val kind = runCatching { TileKind.valueOf(o.optString("kind", "APP")) }.getOrNull() ?: return@mapNotNull null
            val app = o.optString("component").takeIf { it.isNotEmpty() }
                ?.let { ComponentName.unflattenFromString(it) }
                ?.let { AppKey(it, o.optLong("user")) }
            if (kind == TileKind.APP && app == null) return@mapNotNull null
            val shortcut = if (o.has("scPkg")) ShortcutRef(o.getString("scPkg"), o.getString("scId"), o.optLong("scUser")) else null
            if (kind == TileKind.SHORTCUT && shortcut == null) return@mapNotNull null
            Tile(
                id = o.getLong("id"),
                kind = kind,
                size = runCatching { TileSize.valueOf(o.getString("size")) }.getOrDefault(TileSize.MEDIUM),
                app = app,
                parentId = if (o.has("parent")) o.getLong("parent") else null,
                title = if (o.has("title")) o.getString("title") else null,
                widgetId = if (o.has("widget")) o.getInt("widget") else null,
                shortcut = shortcut,
                col = o.optInt("col", -1),
                row = o.optInt("row", -1),
                // Toujours opaque : un fichier importé ne doit pas pouvoir rendre une tuile invisible.
                color = if (o.has("color")) o.getInt("color") or OPAQUE else null,
                grown = o.optBoolean("grown"),
            )
        }
    }
}
