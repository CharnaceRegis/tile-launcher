package com.tilelauncher

import com.tilelauncher.data.TileSize
import com.tilelauncher.data.folderGrid
import org.junit.Assert.assertEquals
import org.junit.Test

class FolderGridTest {
    @Test
    fun squareFolderShrinksIconsAsItFills() {
        assertEquals(2 to 2, folderGrid(TileSize.MEDIUM, 2))
        assertEquals(2 to 2, folderGrid(TileSize.MEDIUM, 4))
        assertEquals(3 to 3, folderGrid(TileSize.MEDIUM, 5))
        assertEquals(3 to 3, folderGrid(TileSize.MEDIUM, 9))
        assertEquals(4 to 4, folderGrid(TileSize.MEDIUM, 10))
        assertEquals(4 to 4, folderGrid(TileSize.MEDIUM, 40))
    }

    @Test
    fun widerFoldersKeepTheirShape() {
        assertEquals(4 to 2, folderGrid(TileSize.WIDE, 8))
        assertEquals(6 to 3, folderGrid(TileSize.WIDE, 9))
        assertEquals(3 to 2, folderGrid(TileSize.W3H2, 6))
    }
}
