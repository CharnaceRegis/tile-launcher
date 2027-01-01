package com.tilelauncher.data

import com.tilelauncher.data.TileSize.MEDIUM
import com.tilelauncher.data.TileSize.SMALL
import com.tilelauncher.data.TileSize.WIDE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TilePlacementTest {

    @Test
    fun mediumsFillTwoPerRow() {
        val p = packTiles(listOf(MEDIUM, MEDIUM, MEDIUM), columns = 4)
        assertEquals(listOf(Placement(0, 0, 2, 2), Placement(2, 0, 2, 2), Placement(0, 2, 2, 2)), p.placements)
        assertEquals(4, p.rows)
    }

    @Test
    fun fourSmallsShareOneMediumSlot() {
        val p = packTiles(listOf(MEDIUM, SMALL, SMALL, SMALL, SMALL), columns = 4)
        assertEquals(
            listOf(Placement(0, 0, 2, 2), Placement(2, 0, 1, 1), Placement(3, 0, 1, 1), Placement(2, 1, 1, 1), Placement(3, 1, 1, 1)),
            p.placements,
        )
        assertEquals(2, p.rows)
    }

    @Test
    fun wideDropsBelowPartialRow() {
        val p = packTiles(listOf(MEDIUM, WIDE), columns = 4)
        assertEquals(Placement(0, 2, 4, 2), p.placements[1])
    }

    @Test
    fun smallBackfillsHoleLeftByWide() {
        val p = packTiles(listOf(SMALL, WIDE, SMALL), columns = 4)
        assertEquals(Placement(0, 1, 4, 2), p.placements[1])
        assertEquals(Placement(1, 0, 1, 1), p.placements[2])
    }

    @Test
    fun sixColumnsFitThreeMediums() {
        val p = packTiles(listOf(MEDIUM, MEDIUM, MEDIUM), columns = 6)
        assertEquals(listOf(0, 2, 4), p.placements.map { it.col })
        assertEquals(2, p.rows)
    }

    private fun tile(id: Long, size: TileSize, col: Int = -1, row: Int = -1) =
        Tile(id = id, kind = TileKind.WIDGET, size = size, col = col, row = row)

    private fun List<Tile>.cell(id: Long) = first { it.id == id }.let { it.col to it.row }

    @Test
    fun placingOnATilePushesOnlyThatTile() {
        val tiles = listOf(tile(1, MEDIUM, 0, 0), tile(2, MEDIUM, 2, 0), tile(3, MEDIUM, 4, 0), tile(4, SMALL, 0, 4))
        val out = TilePlacement.place(tiles, id = 4, col = 2, row = 0)
        assertEquals(listOf(0 to 0, 2 to 1, 4 to 0, 2 to 0), listOf(1L, 2L, 3L, 4L).map { out.cell(it) })
    }

    @Test
    fun nearestCellStaysInsideTheGrid() {
        fun cell(col: Float, row: Float) = TilePlacement.nearest(tile(1, MEDIUM), col, row).let { it.col to it.row }
        assertEquals(1 to 3, cell(1.4f, 2.6f))
        assertEquals(0 to 0, cell(-0.8f, -3f))
        assertEquals("une tuile de 2 s'arrête en colonne 4", 4 to 1, cell(5.2f, 1f))
        assertEquals(TilePlacement.MAX_ROWS - 2, cell(0f, 1e9f).second)
    }

    /** Cases visées successives, chacune partant de la précédente comme pendant un glissement. */
    private fun aim(vararg at: Pair<Float, Float>): List<Pair<Int, Int>> {
        var previous: Tile? = null
        return at.map { (col, row) ->
            TilePlacement.nearest(tile(1, MEDIUM), col, row, previous).also { previous = it }.let { it.col to it.row }
        }
    }

    @Test
    fun tremblingAroundHalfACellKeepsTheAimedCell() {
        assertEquals(List(5) { 1 to 2 }, aim(1f to 2f, 1.6f to 2.6f, 1.4f to 2.4f, 1.6f to 2.6f, 1.4f to 2.4f))
        assertEquals("en revenant", List(3) { 2 to 3 }, aim(2f to 3f, 1.4f to 2.4f, 1.6f to 2.6f))
    }

    @Test
    fun goingPastTheMarginChangesTheAimedCell() {
        assertEquals(listOf(1 to 2, 2 to 2, 1 to 2), aim(1f to 2f, 1.7f to 2f, 1.3f to 2f))
        assertEquals(listOf(1 to 2, 1 to 3, 1 to 2), aim(1f to 2f, 1f to 2.7f, 1f to 2.3f))
    }

    @Test
    fun aimedCellStaysInsideTheGridWhateverThePreviousOne() {
        val outside = tile(1, MEDIUM, 5, TilePlacement.MAX_ROWS)
        val out = TilePlacement.nearest(tile(1, MEDIUM), 5f, TilePlacement.MAX_ROWS.toFloat(), outside)
        assertEquals(4 to TilePlacement.MAX_ROWS - 2, out.col to out.row)
        assertEquals(listOf(0 to 0, 0 to 0), aim(0f to 0f, -0.6f to -3f))
    }

    @Test
    fun tidyClosesHolesInReadingOrder() {
        // La liste n'est pas dans l'ordre de la grille, et la 5 est masquée.
        val tiles = listOf(tile(1, MEDIUM, 4, 7), tile(2, MEDIUM, 3, 0), tile(3, WIDE, 2, 4), tile(4, MEDIUM, 0, 4), tile(5, MEDIUM, 0, 0))
        val out = TilePlacement.tidy(tiles, hidden = setOf(5))
        // La 3, trop large pour la fin de la première ligne, descend ; la 1 bouche alors ce trou.
        assertEquals(listOf(0 to 0, 2 to 0, 0 to 2, 4 to 0), listOf(2L, 4L, 3L, 1L).map { out.cell(it) })
        assertEquals(5, out.size)
        assertFalse(out.first { it.id == 5L }.placed)
    }

    @Test
    fun randomMovesNeverOverlap() {
        val random = Random(2010)
        repeat(200) {
            var tiles = TilePlacement.settle(List(25) { i -> tile(i + 1L, TileSize.entries.random(random)) }, emptySet())
            repeat(20) {
                tiles = TilePlacement.place(tiles, random.nextLong(1, 26), random.nextInt(0, GRID_COLUMNS), random.nextInt(0, 20))
                assertEquals(25, tiles.size)
                assertTrue(tiles.all { it.placed && it.col + it.size.w <= GRID_COLUMNS })
                for (a in tiles) for (b in tiles) if (a.id < b.id) assertFalse("$a / $b", TilePlacement.overlaps(a, b))
            }
        }
    }

    @Test
    fun pushCascadesUntilAHoleAbsorbsIt() {
        val tiles = listOf(tile(1, MEDIUM, 0, 0), tile(2, MEDIUM, 0, 2), tile(3, MEDIUM, 0, 6), tile(4, MEDIUM, 4, 0))
        val out = TilePlacement.place(tiles, id = 4, col = 0, row = 0)
        assertEquals(listOf(0 to 2, 0 to 4, 0 to 6, 0 to 0), listOf(1L, 2L, 3L, 4L).map { out.cell(it) })
    }

    @Test
    fun newTileGoesLastWithoutFillingAHoleAbove() {
        // Trou en (2, 0), dernière tuile en (0, 2).
        val tiles = listOf(tile(1, MEDIUM, 0, 0), tile(2, MEDIUM, 4, 0), tile(3, MEDIUM, 0, 2))
        assertEquals(2 to 2, TilePlacement.firstFree(tiles, tile(4, MEDIUM)).let { it.col to it.row })
        // Trou à gauche de la dernière tuile, sur sa propre ligne : il reste vide aussi.
        assertEquals(0 to 2, TilePlacement.firstFree(listOf(tile(1, MEDIUM, 4, 0)), tile(2, MEDIUM)).let { it.col to it.row })
    }

    @Test
    fun hiddenTileKeepsItsPlaceWhileFree() {
        val tiles = listOf(tile(1, MEDIUM, 0, 0), tile(2, MEDIUM, 2, 0), tile(3, MEDIUM, 4, 0))
        val out = TilePlacement.place(tiles, id = 3, col = 4, row = 2, hidden = setOf(2))
        assertEquals(2 to 0, TilePlacement.settle(out).cell(2))
    }

    @Test
    fun hiddenTileWhosePlaceWasTakenReturnsAtTheEnd() {
        val tiles = listOf(tile(1, MEDIUM, 0, 0), tile(2, MEDIUM, 2, 0), tile(3, MEDIUM, 4, 0))
        val out = TilePlacement.place(tiles, id = 3, col = 2, row = 0, hidden = setOf(2))
        assertEquals("posée sans être gênée", 2 to 0, out.cell(3))
        assertEquals("toujours masquée : toujours sans place", out, TilePlacement.settle(out, hidden = setOf(2)))

        val back = TilePlacement.settle(out)
        assertEquals(listOf(0 to 0, 4 to 0, 2 to 0), listOf(1L, 2L, 3L).map { back.cell(it) })
    }

    @Test
    fun settleKeepsValidPlacesAndMovesTheOthersToTheEnd() {
        val tiles = listOf(
            tile(1, MEDIUM, 0, 2),
            tile(2, MEDIUM, 1, 3), // sur la 1
            tile(3, MEDIUM, 5, 0), // dépasse à droite
            tile(4, MEDIUM, 0, TilePlacement.MAX_ROWS),
        )
        assertEquals(listOf(0 to 2, 2 to 2, 4 to 2, 0 to 4), TilePlacement.settle(tiles).map { it.col to it.row })
    }
}
