package com.tilelauncher.ui.start

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.graphics.Rect
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import com.tilelauncher.data.AppEntry
import com.tilelauncher.data.GRID_COLUMNS
import com.tilelauncher.data.IconLoader
import com.tilelauncher.data.LauncherSettings
import com.tilelauncher.data.StartItem
import com.tilelauncher.data.ShortcutRef
import com.tilelauncher.data.TileSize
import com.tilelauncher.ui.tile.ShortcutMenuActions
import com.tilelauncher.ui.tile.ShortcutMenuItems
import androidx.compose.foundation.Image
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.tilelauncher.ui.theme.LocalMetro
import com.tilelauncher.ui.tile.AppTileFront
import com.tilelauncher.ui.tile.Backdrop
import com.tilelauncher.ui.tile.FolderTileContent
import com.tilelauncher.ui.tile.TileFrame
import com.tilelauncher.ui.tile.TileLabel
import com.tilelauncher.ui.tile.TileTransform
import com.tilelauncher.ui.tile.rememberTileIcon
import com.tilelauncher.widgets.WidgetView
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.isActive

private val ScreenMargin = 12.dp
private val TileGap = 6.dp
private val PanelPadding = 12.dp
private val PanelTitle = 44.dp
private val LabelSize = 11.sp

// ponytail: Compose refuse une hauteur au-delà d'environ 262 000 px. Une grille plus haute est coupée ici
// (plus de 1 000 lignes sur un téléphone) ; passer à une liste paresseuse si ce cas devient réel.
private const val MAX_GRID_PX = 200_000f

interface StartActions {
    fun launch(app: AppEntry, bounds: Rect?)
    fun unpin(tileId: Long)
    fun resize(tileId: Long, size: TileSize)
    fun place(tileId: Long, col: Int, row: Int)
    fun dropOnto(draggedId: Long, targetId: Long)
    fun removeFromFolder(childId: Long)
    fun rename(tileId: Long, title: String)
    fun openAppList()
    fun openSettings()
    fun addWidget()
    fun launchShortcut(ref: ShortcutRef, bounds: Rect?)
}

/** Long-lived helpers tiles need, bundled to keep signatures short. */
class TileEnv(
    val iconLoader: IconLoader,
    val widgetHost: AppWidgetHost,
    val widgetManager: AppWidgetManager,
    val shortcutIcon: (ShortcutRef) -> ImageBitmap?,
    val shortcutMenu: ShortcutMenuActions,
)

@Composable
fun StartScreen(
    items: List<StartItem>,
    settings: LauncherSettings,
    background: ImageBitmap?,
    scrollState: ScrollState,
    env: TileEnv,
    lifecycleEvents: SharedFlow<Lifecycle.Event>,
    actions: StartActions,
) {
    val metro = LocalMetro.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val controller = remember { StartController() }
    val gridCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var renameId by remember { mutableStateOf<Long?>(null) }
    var moreMenuOpen by remember { mutableStateOf(false) }

    BackHandler(enabled = controller.editingId != null || controller.openFolderId != null) { controller.exitEdit() }

    LaunchedEffect(Unit) {
        lifecycleEvents.collect { if (it == Lifecycle.Event.ON_STOP) controller.exitEdit() }
    }
    // The saved layout caught up with the drop; forget the local copy.
    LaunchedEffect(items) {
        controller.droppedTiles = null
    }

    val tiles = controller.droppedTiles ?: items.map { it.tile }

    fun onTileTap(item: StartItem, bounds: Rect?) {
        if (controller.editingId != null) {
            controller.editingId = item.tile.id
            return
        }
        when (item) {
            is StartItem.App -> actions.launch(item.app, bounds)
            is StartItem.Folder -> controller.openFolderId = if (controller.openFolderId == item.tile.id) null else item.tile.id
            is StartItem.Shortcut -> actions.launchShortcut(item.ref, bounds)
            is StartItem.Widget -> Unit
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val widthPx = constraints.maxWidth.toFloat()
        val viewportPx = constraints.maxHeight.toFloat()
        val marginPx = with(density) { ScreenMargin.toPx() }
        val gapPx = with(density) { TileGap.toPx() }
        val cellPx = (widthPx - 2 * marginPx - (GRID_COLUMNS - 1) * gapPx) / GRID_COLUMNS
        val openFolder = items.firstOrNull { it.tile.id == controller.openFolderId } as? StartItem.Folder
        val geometry = remember(tiles, openFolder?.children?.map { it.tile }, cellPx) {
            computeGeometry(
                tiles = tiles,
                cell = cellPx,
                gap = gapPx,
                margin = marginPx,
                openFolder = openFolder,
                panelPadding = with(density) { PanelPadding.toPx() },
                panelTitle = with(density) { PanelTitle.toPx() },
            )
        }
        controller.bind(geometry, items, actions, haptics)

        val backdrop = remember(background, settings.parallax, viewportPx) {
            background?.let { img ->
                val extra = (img.height - viewportPx).coerceAtLeast(0f)
                Backdrop(img) { if (settings.parallax) (scrollState.value * 0.25f).coerceAtMost(extra) else 0f }
            }
        }

        // Grouping needs a short rest over the target, so tiles merely crossed by the drag don't merge.
        LaunchedEffect(controller.folderCandidateId) {
            val candidate = controller.folderCandidateId ?: return@LaunchedEffect
            delay(450)
            controller.armFolder(candidate)
        }

        // Auto-scroll while dragging near the top or bottom edge.
        LaunchedEffect(controller.dragId != null) {
            if (controller.dragId == null) return@LaunchedEffect
            val edge = with(density) { 96.dp.toPx() }
            while (isActive && controller.dragId != null) {
                withFrameNanos { }
                val coords = gridCoords[0]?.takeIf { it.isAttached } ?: continue
                val y = coords.localToWindow(controller.finger).y
                val speed = when {
                    y < edge -> -(edge - y) / edge * 28f
                    y > viewportPx - edge -> (y - (viewportPx - edge)) / edge * 28f
                    else -> 0f
                }
                if (speed != 0f) controller.scrolledBy(scrollState.scrollBy(speed))
            }
        }

        val topInset = with(density) { WindowInsets.statusBars.getTop(this).toFloat() }
        val bottomInset = with(density) { WindowInsets.navigationBars.getBottom(this).toFloat() }
        val chromePx = with(density) { (24 + 80).dp.toPx() }
        val gridHeightPx = maxOf(geometry.height, viewportPx - topInset - bottomInset - chromePx).coerceAtMost(MAX_GRID_PX)

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scrollState, enabled = controller.dragId == null)
                .padding(horizontal = ScreenMargin),
        ) {
            Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
            Spacer(Modifier.height(24.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(with(density) { gridHeightPx.toDp() })
                    .onGloballyPositioned { gridCoords[0] = it }
                    .pointerInput(Unit) { detectTapGestures(onTap = { controller.tapEmpty() }) }
                    .pointerInput(Unit) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = controller::dragStart,
                            onDrag = { change, amount ->
                                change.consume()
                                controller.dragBy(amount)
                            },
                            onDragEnd = controller::dragEnd,
                            onDragCancel = controller::dragCancel,
                        )
                    },
            ) {
                openFolder?.let { folder ->
                    FolderPanel(folder, geometry, LabelSize, env, backdrop, controller, actions, onRename = { renameId = folder.tile.id })
                }

                items.filter { it.tile.id in geometry.rects }.forEach { item ->
                    key(item.tile.id) {
                        val rect = geometry.rects.getValue(item.tile.id)
                        val isDragged = controller.dragId == item.tile.id
                        val target = rect.topLeft.round()
                        val position = remember { Animatable(target, IntOffset.VectorConverter) }
                        LaunchedEffect(isDragged) {
                            if (isDragged) snapshotFlow { controller.dragTopLeft }.collect { position.snapTo(it.round()) }
                        }
                        LaunchedEffect(target, isDragged) {
                            if (!isDragged) position.animateTo(target, spring(stiffness = Spring.StiffnessMediumLow))
                        }

                        val editing = controller.editingId != null
                        val selected = controller.editingId == item.tile.id
                        val folderTarget = controller.folderTargetId == item.tile.id
                        val editScale by animateFloatAsState(
                            when {
                                folderTarget -> 1.08f
                                isDragged -> 1.04f
                                editing && !selected -> 0.9f
                                else -> 1f
                            },
                            label = "editScale",
                        )
                        val editAlpha by animateFloatAsState(if (editing && !selected && !folderTarget) 0.6f else 1f, label = "editAlpha")
                        Box(
                            Modifier
                                .offset { position.value }
                                .zIndex(if (isDragged) 2f else if (selected) 1f else 0f),
                        ) {
                            StartTile(
                                item = item,
                                widthDp = with(density) { rect.width.toDp() },
                                heightDp = with(density) { rect.height.toDp() },
                                transform = TileTransform(alpha = editAlpha, scale = editScale),
                                env = env,
                                backdrop = backdrop,
                                editing = editing,
                                labelSize = LabelSize,
                                onTap = { bounds -> onTileTap(item, bounds) },
                            )
                        }
                    }
                }

                // Edit-mode corner buttons on the selected tile.
                val selected = items.firstOrNull { it.tile.id == controller.editingId }
                val selectedRect = selected?.let { geometry.rects[it.tile.id] }
                if (selected != null && selectedRect != null && controller.dragId == null) {
                    val half = with(density) { (EditButtonSize / 2).toPx() }
                    val maxX = widthPx - 2 * marginPx + marginPx - 2 * half
                    fun at(x: Float, y: Float) = IntOffset((x - half).coerceIn(-marginPx, maxX).toInt(), (y - half).toInt())
                    val sizes = selected.tile.kind.sizes
                    val nextSize = sizes[(sizes.indexOf(selected.tile.size) + 1).mod(sizes.size)]
                    val grows = nextSize.w * nextSize.h > selected.tile.size.w * selected.tile.size.h

                    EditButton(
                        EditGlyph.UNPIN,
                        onClick = {
                            controller.editingId = null
                            actions.unpin(selected.tile.id)
                        },
                        Modifier.offset { at(selectedRect.right, selectedRect.top) }.zIndex(3f),
                    )
                    EditButton(
                        if (grows) EditGlyph.GROW else EditGlyph.SHRINK,
                        onClick = { actions.resize(selected.tile.id, nextSize) },
                        Modifier.offset { at(selectedRect.right, selectedRect.bottom) }.zIndex(3f),
                    )
                    // Une appli sans raccourci n'a rien à mettre dans ce menu : pas de bouton.
                    val hasMore by produceState(false, selected) {
                        value = selected is StartItem.Folder || (selected is StartItem.App && env.shortcutMenu.load(selected.app).isNotEmpty())
                    }
                    if (hasMore) {
                        Box(Modifier.offset { at(selectedRect.left, selectedRect.bottom) }.zIndex(3f)) {
                            EditButton(EditGlyph.MORE, onClick = { moreMenuOpen = true })
                            DropdownMenu(expanded = moreMenuOpen, onDismissRequest = { moreMenuOpen = false }) {
                                if (selected is StartItem.App) {
                                    ShortcutMenuItems(selected.app, env.shortcutMenu, onDone = { moreMenuOpen = false })
                                }
                                if (selected is StartItem.Folder) {
                                    DropdownMenuItem(text = { Text("rename") }, onClick = {
                                        moreMenuOpen = false
                                        renameId = selected.tile.id
                                    })
                                }
                            }
                        }
                    }
                }

                // Long press on empty space.
                controller.menuAt?.let { at ->
                    Box(Modifier.offset { at.round() }.size(1.dp)) {
                        DropdownMenu(expanded = true, onDismissRequest = { controller.menuAt = null }) {
                            DropdownMenuItem(text = { Text("add widget") }, onClick = {
                                controller.menuAt = null
                                actions.addWidget()
                            })
                            DropdownMenuItem(text = { Text("launcher settings") }, onClick = {
                                controller.menuAt = null
                                actions.openSettings()
                            })
                        }
                    }
                }
            }
            AllAppsArrow(actions::openAppList, Modifier.align(Alignment.End).padding(top = 20.dp, bottom = 16.dp))
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }

        // Keeps status bar icons readable over tiles scrolled beneath them.
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(metro.background),
        )
    }

    renameId?.let { id ->
        val current = (items.firstOrNull { it.tile.id == id } as? StartItem.Folder)?.tile?.title.orEmpty()
        RenameDialog(
            initial = current,
            onDone = {
                actions.rename(id, it)
                renameId = null
            },
            onDismiss = { renameId = null },
        )
    }
}

@Composable
private fun StartTile(
    item: StartItem,
    widthDp: Dp,
    heightDp: Dp,
    transform: TileTransform,
    env: TileEnv,
    backdrop: Backdrop?,
    editing: Boolean,
    labelSize: TextUnit,
    onTap: (Rect?) -> Unit,
) {
    val accent = LocalMetro.current.accent
    val size = item.tile.size
    when (item) {
        is StartItem.App -> {
            val icon = rememberTileIcon(item.app, env.iconLoader)
            TileFrame(widthDp, heightDp, accent, backdrop, transform, !editing, onTap) {
                AppTileFront(icon, size, widthDp, heightDp)
                if (size != TileSize.SMALL) TileLabel(item.app.label, labelSize)
            }
        }
        is StartItem.Folder -> {
            TileFrame(widthDp, heightDp, accent, backdrop, transform, !editing, onTap) {
                FolderTileContent(item.children, size, env.iconLoader)
                if (size != TileSize.SMALL) TileLabel(item.tile.title ?: "folder", labelSize)
            }
        }
        is StartItem.Shortcut -> {
            val icon by produceState<ImageBitmap?>(null, item.ref) {
                value = withContext(Dispatchers.IO) { env.shortcutIcon(item.ref) }
            }
            TileFrame(widthDp, heightDp, accent, backdrop, transform, !editing, onTap) {
                val shortSide = minOf(widthDp.value, heightDp.value)
                icon?.let { Image(it, null, Modifier.align(Alignment.Center).size((shortSide * if (size == TileSize.SMALL) 0.6f else 0.42f).dp)) }
                if (size != TileSize.SMALL) TileLabel(item.label, labelSize)
            }
        }
        is StartItem.Widget -> {
            TileFrame(widthDp, heightDp, Color.Transparent, null, transform, false, onTap) {
                item.tile.widgetId?.let { WidgetView(env.widgetHost, env.widgetManager, it, widthDp, heightDp) }
            }
        }
    }
}

/** An open folder: a full-width band below the folder's row holding its tiles. */
@Composable
private fun FolderPanel(
    folder: StartItem.Folder,
    geometry: GridGeometry,
    labelSize: TextUnit,
    env: TileEnv,
    backdrop: Backdrop?,
    controller: StartController,
    actions: StartActions,
    onRename: () -> Unit,
) {
    val metro = LocalMetro.current
    val density = LocalDensity.current
    val panel = geometry.panel ?: return
    Box(
        Modifier
            .offset { panel.topLeft.round() }
            .size(with(density) { panel.width.toDp() }, with(density) { panel.height.toDp() })
            .background(metro.chrome),
    )
    Text(
        folder.tile.title ?: "folder",
        fontSize = 24.sp,
        fontWeight = FontWeight.Light,
        modifier = Modifier
            .offset { IntOffset(0, (panel.top + with(density) { PanelPadding.toPx() }).toInt()) }
            .pointerInput(Unit) { detectTapGestures(onTap = { onRename() }) },
    )
    folder.children.filter { it.tile.id in geometry.childRects }.forEach { child ->
        val rect = geometry.childRects.getValue(child.tile.id)
        key(child.tile.id) {
            val w = with(density) { rect.width.toDp() }
            val h = with(density) { rect.height.toDp() }
            Box(Modifier.offset { rect.topLeft.round() }) {
                val icon = rememberTileIcon(child.app, env.iconLoader)
                TileFrame(w, h, metro.accent, backdrop, TileTransform(), true, { bounds -> actions.launch(child.app, bounds) }) {
                    AppTileFront(icon, child.tile.size, w, h)
                    if (child.tile.size != TileSize.SMALL) TileLabel(child.app.label, labelSize)
                }
                DropdownMenu(expanded = controller.childMenuId == child.tile.id, onDismissRequest = { controller.childMenuId = null }) {
                    DropdownMenuItem(text = { Text("remove from folder") }, onClick = {
                        controller.childMenuId = null
                        actions.removeFromFolder(child.tile.id)
                    })
                    DropdownMenuItem(text = { Text("unpin") }, onClick = {
                        controller.childMenuId = null
                        actions.unpin(child.tile.id)
                    })
                }
            }
        }
    }
}
