package com.tilelauncher.data

import org.junit.Assert.assertEquals
import org.junit.Test

class VisibilityTest {

    // Pas d'AppKey en test unit (ComponentName est une classe Android) : la présence est donnée par id.
    private fun app(id: Long, parent: Long? = null) = Tile(id = id, kind = TileKind.APP, parentId = parent)

    private fun folder(id: Long) = Tile(id = id, kind = TileKind.FOLDER)

    private fun installed(vararg ids: Long): (Tile) -> Boolean = { it.id in ids }

    @Test
    fun absentAppIsHiddenAndPresentOneIsNot() {
        assertEquals(setOf(2L), hiddenIds(listOf(app(1), app(2)), installed(1)))
    }

    @Test
    fun folderWithoutAnyPresentChildIsHidden() {
        val tiles = listOf(folder(1), app(2, parent = 1), folder(3))
        assertEquals(setOf(1L, 2L, 3L), hiddenIds(tiles, installed()))
    }

    @Test
    fun folderWithOnePresentChildIsShown() {
        val tiles = listOf(folder(1), app(2, parent = 1), app(3, parent = 1))
        assertEquals(setOf(3L), hiddenIds(tiles, installed(2)))
    }

    @Test
    fun absentChildrenDoNotCountInFolderSize() {
        val tiles = listOf(folder(1).copy(size = TileSize.SMALL, col = 0, row = 0)) + (2L..5L).map { app(it, parent = 1) }
        val hidden = hiddenIds(tiles, installed(2, 3))
        assertEquals(setOf(4L, 5L), hidden)
        assertEquals(TileSize.MEDIUM, shown(tiles, hidden).first().size)
    }

    @Test
    fun widgetWithoutIdAndShortcutWithoutReferenceAreHidden() {
        val tiles = listOf(
            Tile(id = 1, kind = TileKind.WIDGET),
            Tile(id = 2, kind = TileKind.WIDGET, widgetId = 7),
            Tile(id = 3, kind = TileKind.SHORTCUT),
            Tile(id = 4, kind = TileKind.SHORTCUT, shortcut = ShortcutRef("com.example.web", "a", 0)),
            Tile(id = 5, kind = TileKind.SHORTCUT, shortcut = ShortcutRef("com.example.gone", "b", 0)),
        )
        val present: (Tile) -> Boolean = { it.shortcut?.packageName != "com.example.gone" }
        assertEquals(setOf(1L, 3L, 5L), hiddenIds(tiles, present))
    }
}
