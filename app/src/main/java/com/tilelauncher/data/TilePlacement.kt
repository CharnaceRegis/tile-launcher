package com.tilelauncher.data

import kotlin.math.abs
import kotlin.math.roundToInt

data class Placement(val col: Int, val row: Int, val w: Int, val h: Int)

class Packing(val placements: List<Placement>, val rows: Int)

/**
 * First-fit flow packing, like the WP Start screen: each tile, in order, takes the first
 * top-to-bottom, left-to-right slot it fits in. Used for folder contents and for layouts
 * that have no stored positions yet.
 */
fun packTiles(sizes: List<TileSize>, columns: Int = GRID_COLUMNS): Packing {
    val occupied = ArrayList<BooleanArray>()
    fun ensureRows(n: Int) {
        while (occupied.size < n) occupied.add(BooleanArray(columns))
    }
    fun fits(row: Int, col: Int, w: Int, h: Int): Boolean {
        ensureRows(row + h)
        for (r in row until row + h) for (c in col until col + w) if (occupied[r][c]) return false
        return true
    }

    var searchFrom = 0 // first row that may still have a free cell
    val placements = sizes.map { size ->
        val w = size.w.coerceAtMost(columns)
        val h = size.h
        var row = searchFrom
        var placed: Placement? = null
        while (placed == null) {
            for (col in 0..columns - w) {
                if (fits(row, col, w, h)) {
                    placed = Placement(col, row, w, h)
                    break
                }
            }
            if (placed == null) row++
        }
        for (r in placed.row until placed.row + h) for (c in placed.col until placed.col + w) occupied[r][c] = true
        while (searchFrom < occupied.size && occupied[searchFrom].all { it }) searchFrom++
        placed
    }
    val rows = placements.maxOfOrNull { it.row + it.h } ?: 0
    return Packing(placements, rows)
}

/**
 * Règles de placement des tuiles de Start. Fonctions pures : la disposition rendue ne contient
 * jamais deux tuiles qui se chevauchent, et les trous ne sont jamais comblés.
 *
 * Les tuiles `hidden` (application absente) ne poussent personne. Si une autre prend leur place,
 * elles la perdent, et [settle] leur en donne une en fin de grille à leur retour.
 */
object TilePlacement {

    /** Plafond de ligne pour une position venue d'un fichier. */
    const val MAX_ROWS = 1000

    fun overlaps(a: Tile, b: Tile): Boolean =
        a.placed && b.placed &&
            a.col < b.col + b.size.w && b.col < a.col + a.size.w &&
            a.row < b.row + b.size.h && b.row < a.row + a.size.h

    /** Dépassement de la mi-case, en cases, avant de quitter la case visée : un doigt qui tremble ne la change pas. */
    private const val STICKINESS = 0.15f

    /**
     * La case la plus proche d'une position en cases, la tuile tenant entière dans la grille.
     * [previous], la case visée juste avant, est gardée tant que la position s'en éloigne peu.
     */
    fun nearest(tile: Tile, col: Float, row: Float, previous: Tile? = null): Tile {
        fun cell(at: Float, before: Int?) =
            if (before != null && abs(at - before) <= 0.5f + STICKINESS) before else at.roundToInt()
        return tile.at(
            cell(col, previous?.col).coerceIn(0, GRID_COLUMNS - tile.size.w),
            cell(row, previous?.row).coerceIn(0, MAX_ROWS - tile.size.h),
        )
    }

    /** Pose la tuile [id] sur une case, ramenée dans la grille, puis descend les seules tuiles gênées, en cascade. */
    fun place(tiles: List<Tile>, id: Long, col: Int, row: Int, hidden: Set<Long> = emptySet()): List<Tile> {
        val tile = tiles.firstOrNull { it.id == id && it.parentId == null } ?: return tiles
        val fixed = arrayListOf(nearest(tile, col.toFloat(), row.toFloat()))
        // De haut en bas : une tuile descendue ne peut gêner que des tuiles pas encore traitées.
        tiles.filter { it.parentId == null && it.placed && it.id != id && it.id !in hidden }
            .sortedWith(readingOrder)
            .forEach { t ->
                var moved = t
                while (fixed.any { overlaps(it, moved) }) moved = moved.at(moved.col, moved.row + 1)
                fixed += moved
            }
        val byId = fixed.associateBy { it.id }
        return tiles.map { t ->
            byId[t.id] ?: if (t.id in hidden && fixed.any { overlaps(it, t) }) t.unplaced() else t
        }
    }

    /** Première place libre après la dernière tuile : un trou situé plus haut est voulu, il reste vide. */
    fun firstFree(tiles: List<Tile>, tile: Tile): Tile {
        val others = tiles.filter { it.parentId == null && it.placed }
        val last = others.maxWithOrNull(readingOrder) ?: return tile.at(0, 0)
        var row = last.row
        while (true) {
            val fromCol = if (row < last.row + last.size.h) last.col + last.size.w else 0
            for (col in fromCol..GRID_COLUMNS - tile.size.w) {
                val candidate = tile.at(col, row)
                if (others.none { overlaps(it, candidate) }) return candidate
            }
            row++
        }
    }

    /**
     * Donne une place aux tuiles qui n'en ont pas de valable : absente, hors grille ou déjà prise
     * par une tuile précédente. Sans aucune place valable, toute la grille est rangée dans l'ordre.
     */
    fun settle(tiles: List<Tile>, hidden: Set<Long> = emptySet()): List<Tile> {
        val kept = ArrayList<Tile>()
        val checked = tiles.map { t ->
            when {
                t.parentId != null -> t.unplaced()
                inGrid(t) && kept.none { overlaps(it, t) } -> t.also { kept += it }
                else -> t.unplaced()
            }
        }
        if (kept.isEmpty()) return pack(checked, hidden)
        return checked.map { t ->
            if (t.parentId != null || t.placed || t.id in hidden) t
            else firstFree(kept, t).also { kept += it }
        }
    }

    /** Range toutes les tuiles visibles dans l'ordre de la liste, sans trou évitable. */
    fun pack(tiles: List<Tile>, hidden: Set<Long> = emptySet()): List<Tile> {
        val visible = tiles.filter { it.parentId == null && it.id !in hidden }
        val placements = packTiles(visible.map { it.size }).placements
        val byId = visible.zip(placements) { t, p -> t.at(p.col, p.row) }.associateBy { it.id }
        return tiles.map { byId[it.id] ?: it.unplaced() }
    }

    /** « Ranger » : supprime les trous en suivant l'ordre de lecture de la grille. */
    fun tidy(tiles: List<Tile>, hidden: Set<Long> = emptySet()): List<Tile> = pack(tiles.sortedWith(readingOrder), hidden)

    private val readingOrder = compareBy<Tile>({ it.row }, { it.col })

    private fun inGrid(t: Tile) =
        t.placed && t.col <= GRID_COLUMNS - t.size.w && t.row <= MAX_ROWS - t.size.h
}
