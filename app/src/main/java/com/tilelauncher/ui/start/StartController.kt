package com.tilelauncher.ui.start

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.tilelauncher.data.StartItem
import com.tilelauncher.data.Tile
import com.tilelauncher.data.TileKind
import com.tilelauncher.data.TilePlacement
import kotlin.math.min

/** Maintien au-dessus d'une tuile avant de pouvoir former un groupe : en dessous, lâcher la pousse. */
const val GROUP_HOLD_MS = 3000L

/** Arrêt du doigt avant que les tuiles s'écartent : sans lui, viser le milieu d'une tuile la ferait fuir en passant par son bord. */
const val PART_DELAY_MS = 200L

/** Part de la tuile visée, de chaque côté, qui écarte au lieu de grouper ; plus mince une fois l'anneau lancé, pour un doigt qui tremble. */
private const val EDGE = 0.25f
private const val EDGE_WHILE_HOLDING = 0.15f

/** Where everything on the Start grid sits, in grid-local pixels. */
class GridGeometry(
    val rects: Map<Long, Rect>,
    val height: Float,
    val step: Float,
)

fun computeGeometry(tiles: List<Tile>, cell: Float, gap: Float): GridGeometry {
    val step = cell + gap
    fun span(units: Int) = units * cell + (units - 1) * gap

    val rects = tiles.associate { t ->
        t.id to Rect(Offset(t.col * step, t.row * step), Size(span(t.size.w), span(t.size.h)))
    }
    val rows = tiles.maxOfOrNull { it.row + it.size.h } ?: 0
    return GridGeometry(rects, if (rows == 0) 0f else span(rows), step)
}

/**
 * Edit mode, drag-to-place, drop-to-folder and the long-press menus. Pointer callbacks
 * come from a single gesture detector on the grid, so state here is the source of truth.
 */
@Stable
class StartController {
    var editingId by mutableStateOf<Long?>(null)
    var openFolderId by mutableStateOf<Long?>(null)
    var dragId by mutableStateOf<Long?>(null)
        private set
    var dragTopLeft by mutableStateOf(Offset.Zero)
        private set
    /** Tile the dragged tile is hovering over the centre of; becomes [folderTargetId] after [GROUP_HOLD_MS]. */
    var folderCandidateId by mutableStateOf<Long?>(null)
        private set
    var folderTargetId by mutableStateOf<Long?>(null)
        private set
    /** Remplissage de l'anneau pendant le maintien sur [folderCandidateId], de 0 à 1. */
    var groupProgress by mutableFloatStateOf(0f)
    /** La tuile glissée, sur la case où elle se poserait ; null tant que le doigt n'a pas vraiment bougé. */
    var landing by mutableStateOf<Tile?>(null)
        private set
    /** La case [landing] une fois les tuiles écartées pour elle. Tant qu'elle reste visée, le trou reste ouvert et aucun groupe ne démarre. */
    var parted by mutableStateOf<Tile?>(null)
        private set
    /** Position du doigt, mise à jour par pas d'un dixième de case : tant qu'elle ne change pas, le doigt est arrêté. */
    var restingAt by mutableStateOf(Offset.Zero)
        private set
    /** Top-level tiles as just dropped, shown until the saved layout catches up. */
    var droppedTiles by mutableStateOf<List<Tile>?>(null)
    /** Long press on empty space: where to show the Start menu. */
    var menuAt by mutableStateOf<Offset?>(null)
    /** Long press on a tile inside an open folder. */
    var childMenuId by mutableStateOf<Long?>(null)

    var finger = Offset.Zero
        private set
    private var grab = Offset.Zero
    private var dragOrigin = Offset.Zero
    /** Faux tant que le doigt n'a pas vraiment bougé : un simple appui long ne doit jamais déplacer la tuile. */
    private var moved = false

    private var geometry: GridGeometry? = null
    private var items: List<StartItem> = emptyList()
    private var actions: StartActions? = null
    private var haptics: HapticFeedback? = null

    fun bind(geometry: GridGeometry, items: List<StartItem>, actions: StartActions, haptics: HapticFeedback) {
        this.geometry = geometry
        this.items = items
        this.actions = actions
        this.haptics = haptics
    }

    fun exitEdit() {
        editingId = null
        openFolderId = null
    }

    fun tapEmpty() {
        editingId = null
    }

    fun openChildMenu(id: Long) {
        childMenuId = id
        buzz()
    }

    fun dragStart(at: Offset) {
        val g = geometry ?: return
        val hit = items.firstOrNull { g.rects[it.tile.id]?.contains(at) == true }
        if (hit == null) {
            if (editingId == null) {
                menuAt = at
                buzz()
            }
            return
        }
        buzz()
        editingId = hit.tile.id
        val r = g.rects.getValue(hit.tile.id)
        finger = at
        grab = at - r.topLeft
        dragTopLeft = r.topLeft
        dragOrigin = at
        restingAt = at
        moved = false
        dragId = hit.tile.id
    }

    fun dragBy(amount: Offset) {
        if (dragId == null) return
        finger += amount
        dragTopLeft = finger - grab
        val step = geometry?.step ?: return
        if ((finger - dragOrigin).getDistance() > step / 2) moved = true
        if ((finger - restingAt).getDistance() > step / 10) restingAt = finger
        retarget()
    }

    /** The grid scrolled under a stationary finger. */
    fun scrolledBy(dy: Float) = dragBy(Offset(0f, dy))

    /** Le doigt s'est arrêté [PART_DELAY_MS] : ouvre la place, sauf au milieu d'une tuile à grouper, qui ne doit pas bouger. */
    fun part() {
        if (folderCandidateId == null) parted = landing
    }

    /** Called once the pointer has rested on [folderCandidateId] long enough to mean "make a folder". */
    fun armFolder(candidate: Long) {
        if (dragId == null || folderCandidateId != candidate) return
        folderTargetId = candidate
        buzz()
    }

    fun dragEnd() {
        val id = dragId ?: return
        val target = folderTargetId
        val cell = landing
        dragCancel()
        if (target != null) {
            editingId = null
            actions?.dropOnto(id, target)
            return
        }
        if (cell == null) return
        val before = items.map { it.tile }
        val after = TilePlacement.place(before, id, cell.col, cell.row)
        if (after == before) return
        droppedTiles = after
        actions?.place(id, cell.col, cell.row)
    }

    fun dragCancel() {
        dragId = null
        landing = null
        parted = null
        setCandidate(null)
    }

    private fun retarget() {
        val g = geometry ?: return
        val id = dragId ?: return
        val dragged = items.firstOrNull { it.tile.id == id } ?: return
        val own = g.rects[id] ?: return
        landing = if (moved) TilePlacement.nearest(dragged.tile, dragTopLeft.x / g.step, dragTopLeft.y / g.step, landing) else null
        if (parted != landing) parted = null
        val center = dragTopLeft + Offset(own.width / 2, own.height / 2)
        val hovered = items.firstOrNull { it.tile.id != id && g.rects[it.tile.id]?.contains(center) == true }
        if (hovered == null) {
            setCandidate(null)
            return
        }
        val hr = g.rects.getValue(hovered.tile.id)
        val inner = hr.deflate(min(hr.width, hr.height) * if (folderCandidateId == hovered.tile.id) EDGE_WHILE_HOLDING else EDGE)
        val canGroup = parted == null && dragged.tile.kind == TileKind.APP &&
            (hovered.tile.kind == TileKind.APP || hovered.tile.kind == TileKind.FOLDER)
        setCandidate(if (canGroup && center in inner) hovered.tile.id else null)
    }

    private fun setCandidate(id: Long?) {
        if (folderCandidateId == id) return
        folderCandidateId = id
        folderTargetId = null
        groupProgress = 0f
    }

    private fun buzz() = haptics?.performHapticFeedback(HapticFeedbackType.LongPress)
}
