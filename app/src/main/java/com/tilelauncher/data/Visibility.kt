package com.tilelauncher.data

/**
 * Quelles tuiles Start montre. Fonctions pures : [present] dit si l'application ou le raccourci
 * d'une tuile est installé. Une tuile cachée reste dans la disposition enregistrée.
 */
fun hiddenIds(tiles: List<Tile>, present: (Tile) -> Boolean): Set<Long> {
    // Les applis absentes d'un dossier ne comptent pas non plus pour sa taille.
    val absentChildren = tiles.filter { it.parentId != null && !present(it) }.mapTo(HashSet()) { it.id }
    val filledFolders = tiles.filter { it.parentId != null && it.id !in absentChildren }.mapTo(HashSet()) { it.parentId }
    val top = LayoutOps.topLevel(tiles).filterNot { t ->
        when (t.kind) {
            TileKind.APP -> present(t)
            TileKind.FOLDER -> t.id in filledFolders
            TileKind.WIDGET -> t.widgetId != null
            TileKind.SHORTCUT -> t.shortcut != null && present(t)
        }
    }
    return top.mapTo(HashSet()) { it.id } + absentChildren
}

/** La disposition telle que l'accueil la montre : places réglées, petits dossiers agrandis. */
fun shown(tiles: List<Tile>, hidden: Set<Long>): List<Tile> =
    LayoutOps.sizeFolders(TilePlacement.settle(tiles, hidden), hidden)
