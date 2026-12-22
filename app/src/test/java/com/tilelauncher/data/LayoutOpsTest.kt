package com.tilelauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class LayoutOpsTest {

    // Tiles carry no AppKey here (ComponentName is an Android class); structure is all that matters.
    private fun app(id: Long, parent: Long? = null) =
        Tile(id = id, kind = TileKind.APP, app = null, parentId = parent)

    private fun folder(id: Long) = Tile(id = id, kind = TileKind.FOLDER)

    private fun List<Tile>.shape() = map { Triple(it.id, it.kind, it.parentId) }

    private fun smallFolder(apps: Int, grown: Boolean = false, size: TileSize = TileSize.SMALL) =
        listOf(folder(1).copy(size = size, col = 0, row = 0, grown = grown)) + (1..apps).map { app(1L + it, parent = 1) }

    @Test
    fun smallFolderWithFewAppsGrowsAndPushesNeighbours() {
        val neighbour = app(9).copy(size = TileSize.SMALL, col = 1, row = 0)
        val out = LayoutOps.sizeFolders(smallFolder(apps = 2) + neighbour)
        assertEquals(TileSize.MEDIUM, out.first().size)
        assertTrue(out.first().grown)
        assertFalse(TilePlacement.overlaps(out.first(), out.last()))
    }

    @Test
    fun hiddenAppsDoNotCountTowardsFolderSize() {
        val out = LayoutOps.sizeFolders(smallFolder(apps = 3), hidden = setOf(4L))
        assertEquals(TileSize.MEDIUM, out.first().size)
        assertTrue(out.first().grown)
    }

    @Test
    fun smallFolderWithMoreAppsStaysSmall() {
        val tiles = smallFolder(apps = 3)
        assertEquals(tiles, LayoutOps.sizeFolders(tiles))
    }

    @Test
    fun grownFolderGoesBackToSmallWithAThirdApp() {
        val out = LayoutOps.sizeFolders(smallFolder(apps = 3, grown = true, size = TileSize.MEDIUM))
        assertEquals(TileSize.SMALL, out.first().size)
        assertFalse(out.first().grown)
    }

    @Test
    fun folderSizedByHandIsLeftAlone() {
        val tiles = smallFolder(apps = 5, size = TileSize.MEDIUM)
        assertEquals(tiles, LayoutOps.sizeFolders(tiles))
    }

    @Test
    fun grownFolderDissolvesIntoASmallTile() {
        val out = LayoutOps.removeFromFolder(smallFolder(apps = 2, grown = true, size = TileSize.MEDIUM), childId = 2)
        assertEquals(TileSize.SMALL, out.first { it.id == 3L }.size)
    }

    @Test
    fun dropOntoAppCreatesFolderInTargetsPlace() {
        val tiles = listOf(app(1), app(2), app(3))
        val out = LayoutOps.dropOnto(tiles, draggedId = 3, targetId = 1)
        assertEquals(
            listOf(Triple(4L, TileKind.FOLDER, null), Triple(2L, TileKind.APP, null), Triple(1L, TileKind.APP, 4L), Triple(3L, TileKind.APP, 4L)),
            out.shape(),
        )
    }

    @Test
    fun dropOntoFolderJoinsIt() {
        val tiles = listOf(folder(1), app(2, parent = 1), app(3, parent = 1), app(4))
        val out = LayoutOps.dropOnto(tiles, draggedId = 4, targetId = 1)
        assertEquals(listOf(2L, 3L, 4L), out.filter { it.parentId == 1L }.map { it.id })
        assertEquals(listOf(1L), LayoutOps.topLevel(out).map { it.id })
    }

    @Test
    fun folderWithOneChildDissolvesIntoIt() {
        val tiles = listOf(app(9), folder(1), app(2, parent = 1), app(3, parent = 1))
        val out = LayoutOps.removeFromFolder(tiles, childId = 2)
        // 2 is added last, then the folder (now holding only 3) becomes 3.
        assertEquals(listOf(9L, 3L, 2L), out.map { it.id })
        out.forEach { assertNull(it.parentId) }
    }

    @Test
    fun removingFolderRemovesChildren() {
        val tiles = listOf(folder(1), app(2, parent = 1), app(3, parent = 1), app(4))
        assertEquals(listOf(4L), LayoutOps.remove(tiles, 1).map { it.id })
    }

    @Test
    fun removingATileLeavesItsHole() {
        val tiles = listOf(app(1).at(0, 0), app(2).at(2, 0), app(3).at(4, 0))
        assertEquals(listOf(0 to 0, 4 to 0), LayoutOps.remove(tiles, 2).map { it.col to it.row })
    }

    @Test
    fun orphanChildrenReturnToStart() {
        val tiles = listOf(app(1), app(2, parent = 99))
        assertEquals(listOf(null, null), LayoutOps.normalizeFolders(tiles).map { it.parentId })
    }

    @Test
    fun movingOrGroupingLeavesTheHole() {
        val tiles = listOf(app(1).at(0, 0), app(2).at(2, 0), app(3).at(4, 0), app(4).at(0, 2))
        val moved = TilePlacement.place(tiles, id = 2, col = 2, row = 6)
        assertEquals(listOf(0 to 0, 2 to 6, 4 to 0, 0 to 2), moved.map { it.col to it.row })

        val grouped = LayoutOps.topLevel(LayoutOps.dropOnto(tiles, draggedId = 2, targetId = 4))
        assertEquals(listOf(0 to 0, 4 to 0, 0 to 2), grouped.map { it.col to it.row })
    }

    @Test
    fun folderTakesTheTargetsPlaceAndSizeThenGivesThemBack() {
        val tiles = listOf(app(1).at(0, 0), app(2).copy(size = TileSize.WIDE).at(2, 4), app(3).at(4, 0))
        val grouped = LayoutOps.dropOnto(tiles, draggedId = 1, targetId = 2)
        val folder = grouped.single { it.kind == TileKind.FOLDER }
        assertEquals(Triple(TileSize.WIDE, 2, 4), Triple(folder.size, folder.col, folder.row))

        // 2 sort et va en fin de grille ; 1, resté seul, remplace le dossier.
        val out = LayoutOps.removeFromFolder(grouped, childId = 2)
        val last = out.single { it.id == 1L }
        assertEquals(Triple(TileSize.WIDE, 2, 4), Triple(last.size, last.col, last.row))
        assertEquals(0 to 6, out.single { it.id == 2L }.let { it.col to it.row })
    }

    @Test
    fun growingAtTheRightEdgeShiftsLeftThenPushesDown() {
        val tiles = listOf(app(1).at(0, 0), app(2).at(2, 0), app(3).at(4, 0))
        val out = LayoutOps.resize(tiles, id = 3, size = TileSize.WIDE)
        assertEquals(listOf(0 to 0, 2 to 2, 2 to 0), out.map { it.col to it.row })
    }

    @Test
    fun nothingIsAddedPastTheLimit() {
        val full = List(LayoutOps.MAX_TILES) { app(it + 1L) }
        assertEquals(full, LayoutOps.add(full, app(0)))
        assertEquals(full, LayoutOps.dropOnto(full, draggedId = 1, targetId = 2))
    }

    @Test
    fun repairUnnestsFoldersAndFreesChildrenOfOtherTiles() {
        // 2 vise une tuile qui n'est pas un dossier ; les dossiers 3 et 4 se contiennent l'un l'autre.
        val tiles = listOf(
            app(1), app(2, parent = 1),
            folder(3).copy(parentId = 4), folder(4).copy(parentId = 3),
            app(5, parent = 3), app(6, parent = 3), app(7, parent = 4), app(8, parent = 4),
        )
        val out = LayoutOps.repair(tiles)
        assertEquals(listOf(1L, 2L, 3L, 4L), LayoutOps.topLevel(out).map { it.id })
        assertEquals(listOf(5L, 6L, 7L, 8L), out.filter { it.parentId != null }.map { it.id })
    }

    @Test
    fun colorChangesOnlyTheTargetAndCanBeReset() {
        val tiles = listOf(folder(1), app(2, parent = 1), app(3, parent = 1), app(4))
        val colored = LayoutOps.setColor(tiles, id = 3, color = 0xFFA4C400.toInt())
        assertEquals(listOf(null, null, 0xFFA4C400.toInt(), null), colored.map { it.color })
        assertEquals(tiles, LayoutOps.setColor(colored, id = 3, color = null))
    }
}
