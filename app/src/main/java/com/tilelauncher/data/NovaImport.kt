package com.tilelauncher.data

import org.json.JSONObject

/** What the Nova import keeps from a backup, before it becomes tiles. */
sealed interface NovaItem {
    val col: Int
    val row: Int

    /** [component] is a flattened ComponentName; a folder child keeps col/row at -1. */
    data class App(val component: String, override val col: Int = -1, override val row: Int = -1) : NovaItem
    data class Folder(val title: String?, override val col: Int, override val row: Int, val apps: List<App>) : NovaItem
}

/**
 * Lit l'export « home » de Nova Launcher. Fonction pure, sans classe Android, pour être testée en unit.
 * Le fichier vient du sélecteur : tout ce qui sort du format attendu est ignoré, pas deviné.
 */
object NovaImport {

    /** Les éléments sortent dans l'ordre de lecture de Nova (ligne puis colonne), pas dans celui du fichier. */
    fun parse(json: String): List<NovaItem> {
        val root = JSONObject(json)
        require(root.optString("kind") == "home") { "Not a Nova home layout" }
        val items = root.getJSONArray("items")
        // En subgrid, Nova compte en demi-cases : x et y sont doublés.
        val step = if (root.optBoolean("subgrid")) 2 else 1
        val rows = root.optInt("rows").coerceAtLeast(0)
        return (0 until items.length()).mapNotNull { i ->
            val item = items.optJSONObject(i) ?: return@mapNotNull null
            val placement = item.optJSONObject("placement") ?: return@mapNotNull null
            if (placement.optString("kind") != "desktop") return@mapNotNull null
            val x = placement.optInt("x", -1)
            val y = placement.optInt("y", -1)
            val page = placement.optInt("page", 0)
            if (x < 0 || y < 0 || page < 0) return@mapNotNull null
            // Les pages s'empilent vers le bas ; en Long, car page et rows viennent du fichier.
            val row = page.toLong() * rows + y / step
            if (row >= TilePlacement.MAX_ROWS) return@mapNotNull null
            item(item.optJSONObject("content"), x / step, row.toInt())
        }.sortedWith(compareBy({ it.row }, { it.col }))
    }

    /** Le dock Nova, case par case : composants aplatis, null pour une case vide ou non reprise. */
    fun parseDock(json: String): List<String?> {
        val items = JSONObject(json).optJSONArray("items") ?: return DockOps.empty()
        return DockOps.fromColumns((0 until items.length()).mapNotNull { i ->
            val item = items.optJSONObject(i) ?: return@mapNotNull null
            val placement = item.optJSONObject("placement") ?: return@mapNotNull null
            if (placement.optString("kind") != "dock") return@mapNotNull null
            val content = item.optJSONObject("content")?.takeIf { it.optString("kind") == "app" } ?: return@mapNotNull null
            val app = app(content.optJSONObject("app")) ?: return@mapNotNull null
            placement.optInt("column", -1) to app.component
        })
    }

    private fun item(content: JSONObject?, col: Int, row: Int): NovaItem? = when (content?.optString("kind")) {
        "app" -> app(content.optJSONObject("app"))?.copy(col = col, row = row)
        "folder" -> {
            val apps = content.optJSONArray("apps")
            NovaItem.Folder(
                // Sur Android, optString d'un null JSON vaut "null" : le test unit (org.json réel) ne le voit pas.
                title = if (content.isNull("title")) null else content.optString("title").takeIf { it.isNotBlank() },
                col = col,
                row = row,
                apps = (0 until (apps?.length() ?: 0)).mapNotNull { app(apps!!.optJSONObject(it)) },
            )
        }
        else -> null
    }

    /** Seul le profil personnel est importé : le profil pro n'a pas de correspondance garantie. */
    private fun app(o: JSONObject?): NovaItem.App? {
        if (o == null || o.optString("profile") != "personal") return null
        return o.optString("component").takeIf { it.isNotEmpty() }?.let { NovaItem.App(it) }
    }
}
