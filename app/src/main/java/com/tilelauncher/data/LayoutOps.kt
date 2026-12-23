package com.tilelauncher.data

/**
 * Pure edits on the tile list. Top-level tiles sit at their own col/row; list order only
 * matters for a folder's children.
 */
object LayoutOps {

    /** Plafond commun à la lecture et à l'ajout : ce qui est enregistré doit rester relisible. */
    const val MAX_TILES = 500

    private const val MAX_ID = 1L shl 53

    /** Jusqu'à ce nombre d'applis, un dossier 1x1 s'affiche en 2x2. */
    const val SMALL_FOLDER_APPS = 2

    fun nextId(tiles: List<Tile>): Long = (tiles.maxOfOrNull { it.id } ?: 0) + 1

    fun topLevel(tiles: List<Tile>): List<Tile> = tiles.filter { it.parentId == null }

    fun pinApp(tiles: List<Tile>, key: AppKey): List<Tile> =
        if (tiles.any { it.app == key }) tiles
        else add(tiles, Tile(id = 0, kind = TileKind.APP, size = TileSize.MEDIUM, app = key))

    /** Adds a tile after the last one on Start. */
    fun add(tiles: List<Tile>, tile: Tile): List<Tile> =
        if (tiles.size >= MAX_TILES) tiles
        else tiles + TilePlacement.firstFree(tiles, tile.copy(id = nextId(tiles)))

    /** Removes a tile; removing a folder removes everything in it. */
    fun remove(tiles: List<Tile>, id: Long): List<Tile> =
        normalizeFolders(tiles.filterNot { it.id == id || it.parentId == id })

    /** Changes a top-level tile's size: shifted left if it would overflow, then pushing what it covers. */
    fun resize(tiles: List<Tile>, id: Long, size: TileSize, hidden: Set<Long> = emptySet()): List<Tile> {
        val tile = tiles.firstOrNull { it.id == id } ?: return tiles
        return TilePlacement.place(tiles.map { if (it.id == id) it.copy(size = size, grown = false) else it }, id, tile.col, tile.row, hidden)
    }

    /** Agrandit en 2x2 les dossiers 1x1 d'au plus [SMALL_FOLDER_APPS] applis, et rend leur 1x1 à ceux qui en ont plus. */
    fun sizeFolders(tiles: List<Tile>, hidden: Set<Long> = emptySet()): List<Tile> {
        val childCount = tiles.filter { it.parentId != null && it.id !in hidden }.groupingBy { it.parentId!! }.eachCount()
        return tiles.filter { it.kind == TileKind.FOLDER }.fold(tiles) { out, folder ->
            val few = (childCount[folder.id] ?: 0) <= SMALL_FOLDER_APPS
            when {
                few && folder.size == TileSize.SMALL ->
                    resize(out, folder.id, TileSize.MEDIUM, hidden).map { if (it.id == folder.id) it.copy(grown = true) else it }
                !few && folder.grown -> resize(out, folder.id, TileSize.SMALL, hidden)
                else -> out
            }
        }
    }

    fun rename(tiles: List<Tile>, id: Long, title: String): List<Tile> =
        tiles.map { if (it.id == id) it.copy(title = title.trim().ifEmpty { null }) else it }

    /** [color] en ARGB ; null rend la couleur d'accent. */
    fun setColor(tiles: List<Tile>, id: Long, color: Int?): List<Tile> =
        tiles.map { if (it.id == id) it.copy(color = color) else it }

    /**
     * Drops app tile [draggedId] onto [targetId]. Onto a folder it joins the folder; onto
     * another app tile the two become a new folder with the target's place and size.
     */
    fun dropOnto(tiles: List<Tile>, draggedId: Long, targetId: Long): List<Tile> {
        val dragged = tiles.firstOrNull { it.id == draggedId } ?: return tiles
        val target = tiles.firstOrNull { it.id == targetId } ?: return tiles
        if (dragged.kind != TileKind.APP || dragged.id == target.id) return tiles
        return when (target.kind) {
            TileKind.FOLDER -> {
                val rest = tiles.filterNot { it.id == draggedId }
                normalizeFolders(rest + dragged.unplaced().copy(parentId = target.id))
            }
            TileKind.APP -> {
                if (target.parentId != null || tiles.size >= MAX_TILES) return tiles
                val folder = Tile(id = nextId(tiles), kind = TileKind.FOLDER, size = target.size, col = target.col, row = target.row)
                val out = ArrayList<Tile>(tiles.size + 1)
                for (t in tiles) {
                    when (t.id) {
                        targetId -> out += folder
                        draggedId -> Unit
                        else -> out += t
                    }
                }
                out += target.unplaced().copy(parentId = folder.id)
                out += dragged.unplaced().copy(parentId = folder.id)
                normalizeFolders(out)
            }
            else -> tiles
        }
    }

    /** Moves a folder child back onto Start, after the last tile. */
    fun removeFromFolder(tiles: List<Tile>, childId: Long): List<Tile> {
        val child = tiles.firstOrNull { it.id == childId } ?: return tiles
        if (child.parentId == null) return tiles
        val rest = tiles.filterNot { it.id == childId }
        return normalizeFolders(rest + TilePlacement.firstFree(rest, child.copy(parentId = null)))
    }

    /** Empty folders disappear; a folder with one tile is replaced by that tile, at the folder's place and size. */
    fun normalizeFolders(tiles: List<Tile>): List<Tile> {
        val folderIds = tiles.filter { it.kind == TileKind.FOLDER }.mapTo(HashSet()) { it.id }
        val childCount = tiles.filter { it.parentId != null }.groupingBy { it.parentId!! }.eachCount()
        val out = ArrayList<Tile>(tiles.size)
        for (t in tiles) {
            when {
                t.kind == TileKind.FOLDER -> when (childCount[t.id] ?: 0) {
                    0 -> Unit
                    1 -> out += tiles.first { it.parentId == t.id }.copy(parentId = null, size = if (t.grown) TileSize.SMALL else t.size, col = t.col, row = t.row)
                    else -> out += t
                }
                t.parentId == null -> out += t
                t.parentId !in folderIds -> out += t.copy(parentId = null) // orphan
                (childCount[t.parentId] ?: 0) > 1 -> out += t
            }
        }
        return out
    }

    /**
     * Rend valide une disposition lue dans un fichier, qui n'est jamais fiable : sauvegarde restaurée,
     * import, ancienne version sans positions. Seule une tuile d'application peut être dans un dossier.
     */
    fun repair(tiles: List<Tile>): List<Tile> {
        val unique = tiles.filter { it.id in 1..MAX_ID }.distinctBy { it.id }
        val folderIds = unique.filter { it.kind == TileKind.FOLDER }.mapTo(HashSet()) { it.id }
        val sound = unique.map { t ->
            t.copy(
                size = if (t.size in t.kind.sizes) t.size else TileSize.MEDIUM,
                parentId = t.parentId?.takeIf { t.kind == TileKind.APP && it in folderIds },
            )
        }
        val settled = sizeFolders(TilePlacement.settle(normalizeFolders(sound)))
        // Une tuile posée tout en bas peut repousser les autres au-delà du plafond : tout est alors rangé.
        return if (settled.any { it.row + it.size.h > TilePlacement.MAX_ROWS }) TilePlacement.pack(settled) else settled
    }
}
