package com.tilelauncher.data

/**
 * Colonnes et lignes des miniatures d'un dossier d'au moins 2x2 : la grille la moins dense (donc aux
 * icônes les plus grandes) qui contient [count] applis. Au-delà de la plus dense, le reste est masqué.
 */
fun folderGrid(size: TileSize, count: Int): Pair<Int, Int> {
    val grids = (2..4).map { size.w * it / 2 to size.h * it / 2 }
    return grids.firstOrNull { (columns, rows) -> columns * rows >= count } ?: grids.last()
}

/** Colonnes d'un dossier d'une ligne de [width] cases : une par case, davantage quand les applis débordent. */
fun folderRowColumns(width: Int, count: Int): Int = count.coerceIn(width, (width * 3 + 1) / 2)
