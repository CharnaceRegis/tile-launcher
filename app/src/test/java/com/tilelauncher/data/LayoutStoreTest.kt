package com.tilelauncher.data

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Test

class LayoutStoreTest {

    // Pas de tuile APP ici : son ComponentName est une classe Android, bouchonnée en test unitaire.
    @Test
    fun tilesOfRemovedKindsAreIgnored() {
        val saved = """
            [
              {"id": 1, "kind": "FOLDER", "size": "MEDIUM", "live": true, "title": "jeux"},
              {"id": 2, "kind": "WEATHER", "size": "WIDE", "live": true},
              {"id": 3, "kind": "WIDGET", "size": "LARGE", "live": false, "widget": 12},
              {"id": 4, "kind": "ME", "size": "WIDE", "live": true},
              {"id": 5, "kind": "SHORTCUT", "size": "SMALL", "live": true, "scPkg": "p", "scId": "s", "scUser": 0}
            ]
        """
        assertEquals(
            listOf(
                Tile(id = 1, kind = TileKind.FOLDER, size = TileSize.MEDIUM, title = "jeux"),
                Tile(id = 3, kind = TileKind.WIDGET, size = TileSize.LARGE, widgetId = 12),
                Tile(id = 5, kind = TileKind.SHORTCUT, size = TileSize.SMALL, shortcut = ShortcutRef("p", "s", 0)),
            ),
            LayoutStore.decode(JSONArray(saved)),
        )
    }
}
