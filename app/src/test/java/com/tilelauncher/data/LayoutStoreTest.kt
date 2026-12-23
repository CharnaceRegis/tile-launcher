package com.tilelauncher.data

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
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

    private fun widget(id: Long, size: String, extra: String = "") =
        """{"id": $id, "kind": "WIDGET", "size": "$size", "widget": 1$extra}"""

    private fun restore(tiles: List<String>) = LayoutStore.restore(JSONArray(tiles.joinToString(",", "[", "]")))

    @Test
    fun layoutWithoutPositionsIsPackedInTheSameOrder() {
        val out = restore(listOf(widget(7, "MEDIUM"), widget(3, "WIDE"), widget(5, "WIDE"), widget(1, "MEDIUM")))
        assertEquals(
            listOf(Triple(7L, 0, 0), Triple(3L, 2, 0), Triple(5L, 0, 2), Triple(1L, 4, 2)),
            out.map { Triple(it.id, it.col, it.row) },
        )
    }

    @Test
    fun positionsSurviveSavingAndLoading() {
        val tiles = listOf(
            Tile(id = 1, kind = TileKind.WIDGET, size = TileSize.WIDE, widgetId = 4, col = 2, row = 3),
            Tile(id = 2, kind = TileKind.SHORTCUT, size = TileSize.SMALL, shortcut = ShortcutRef("p", "s", 0), col = 5, row = 0),
        )
        assertEquals(tiles, LayoutStore.restore(JSONArray(LayoutStore.encode(tiles).toString())))
    }

    @Test
    fun everyFreeSizeSurvivesSavingAndLoading() {
        // Les 12 tailles du sélecteur : 1 à 6 cases de large, 1 ou 2 de haut.
        val sizes = TileKind.SHORTCUT.sizes
        assertEquals((1..2).flatMap { h -> (1..6).map { w -> w to h } }, sizes.map { it.w to it.h })
        val tiles = sizes.mapIndexed { i, size ->
            Tile(id = i + 1L, kind = TileKind.SHORTCUT, size = size, shortcut = ShortcutRef("p", "s$i", 0), col = 0, row = 2 * i)
        }
        assertEquals(tiles, LayoutStore.restore(JSONArray(LayoutStore.encode(tiles).toString())))
    }

    @Test
    fun hostileFileGivesAValidLayout() {
        val bottom = TilePlacement.MAX_ROWS - 2
        val out = restore(
            listOf(
                widget(1, "MEDIUM", """, "col": -5, "row": 0"""),
                widget(2, "MEDIUM", """, "col": 0, "row": 2147483647"""),
                widget(3, "SMALL", """, "col": 0, "row": $bottom"""), // taille interdite aux widgets
                widget(3, "WIDE", """, "col": 0, "row": 0"""), // id en double
                widget(4, "MEDIUM", """, "col": 1, "row": $bottom"""), // sur la 3
                widget(5, "MEDIUM", """, "parent": 1"""), // la 1 n'est pas un dossier
                widget(Long.MAX_VALUE, "MEDIUM"), // épuiserait les id suivants
            ),
        )
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), out.map { it.id })
        assertTrue(out.all { it.parentId == null && it.size in it.kind.sizes })
        assertTrue(out.all { it.placed && it.col + it.size.w <= GRID_COLUMNS && it.row + it.size.h <= TilePlacement.MAX_ROWS })
        for (a in out) for (b in out) if (a.id < b.id) assertFalse(TilePlacement.overlaps(a, b))
    }

    @Test
    fun tooManyTilesAreRefused() {
        val tiles = List(LayoutOps.MAX_TILES + 1) { widget(it + 1L, "MEDIUM") }
        assertEquals(LayoutOps.MAX_TILES, restore(tiles.dropLast(1)).size)
        assertThrows(IllegalArgumentException::class.java) { restore(tiles) }
    }

    @Test
    fun colorSurvivesSavingAndIsNullWhenAbsent() {
        val tiles = listOf(
            Tile(id = 1, kind = TileKind.FOLDER, color = 0xFFA4C400.toInt()),
            Tile(id = 2, kind = TileKind.FOLDER),
        )
        val saved = LayoutStore.encode(tiles).toString()
        assertEquals(tiles, LayoutStore.decode(JSONArray(saved)))
        assertFalse(JSONArray(saved).getJSONObject(1).has("color"))
    }

    @Test
    fun transparentColorIsReadOpaque() {
        val out = LayoutStore.decode(JSONArray("""[{"id": 1, "kind": "FOLDER", "size": "MEDIUM", "color": 255}]"""))
        assertEquals(0xFF0000FF.toInt(), out.single().color)
    }
}
