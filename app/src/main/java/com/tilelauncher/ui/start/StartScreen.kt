package com.tilelauncher.ui.start

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.graphics.Rect
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import com.tilelauncher.R
import com.tilelauncher.data.AppEntry
import com.tilelauncher.data.AppKey
import com.tilelauncher.data.GRID_COLUMNS
import com.tilelauncher.data.IconLoader
import com.tilelauncher.data.LauncherSettings
import com.tilelauncher.data.LayoutOps
import com.tilelauncher.data.ShortcutRef
import com.tilelauncher.data.StartItem
import com.tilelauncher.data.Tile
import com.tilelauncher.data.TilePlacement
import com.tilelauncher.data.TileSize
import com.tilelauncher.data.packTiles
import com.tilelauncher.ui.theme.LocalMetro
import com.tilelauncher.ui.theme.inkOn
import com.tilelauncher.ui.tile.AppTileFront
import com.tilelauncher.ui.tile.Backdrop
import com.tilelauncher.ui.tile.FlatTileFace
import com.tilelauncher.ui.tile.FolderTileContent
import com.tilelauncher.ui.tile.ShortcutMenuActions
import com.tilelauncher.ui.tile.ShortcutMenuItems
import com.tilelauncher.ui.tile.TileFrame
import com.tilelauncher.ui.tile.TileLabel
import com.tilelauncher.ui.tile.TileTransform
import com.tilelauncher.ui.tile.rememberBackdrop
import com.tilelauncher.ui.tile.squareInk
import com.tilelauncher.ui.tile.rememberTileIcon
import com.tilelauncher.ui.tile.tintedWith
import com.tilelauncher.widgets.WidgetView
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

private val ScreenMargin = 12.dp
private val TileGap = 6.dp
private val PanelPadding = 12.dp
private val PanelTitle = 44.dp
private const val SCRIM_ALPHA = 0.7f
private val LabelSize = 11.sp
private val DockPadding = 10.dp
private val DockBlur = 20.dp

/** Durée d'affichage de « undo » après un rangement. */
private const val UNDO_MS = 8000L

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
    /** [color] en ARGB, null pour la couleur par défaut. */
    fun setColor(tileId: Long, color: Int?)
    fun changeIcon(key: AppKey)
    fun resetIcon(key: AppKey)
    fun openAppList()
    fun unpinFromDock(key: AppKey)
    fun moveInDock(from: Int, to: Int)
    fun openSettings()
    fun addWidget()
    fun launchShortcut(ref: ShortcutRef, bounds: Rect?)
    fun tidy()
    fun undoTidy()
    fun forgetTidy()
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
    canUndoTidy: Boolean,
    /** Les cases du dock, `null` = case vide. */
    dockApps: List<AppEntry?>,
    /** Partagé avec la liste d'applis ; l'activité le rejoue au retour. */
    turnstile: Turnstile,
    /** Joue la sortie en tourniquet (sauf animations coupées) et lance [launch] en cours de route. */
    launchAnimated: (origin: Any, launch: () -> Unit) -> Unit,
    actions: StartActions,
    controller: StartController,
) {
    val metro = LocalMetro.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val gridCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var renameId by remember { mutableStateOf<Long?>(null) }
    var moreMenuOpen by remember { mutableStateOf(false) }
    var sizeMenuOpen by remember { mutableStateOf(false) }
    var styleMenuOpen by remember { mutableStateOf(false) }
    val gridLayer = rememberGraphicsLayer()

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
            is StartItem.App -> launchAnimated(item.tile.id) { actions.launch(item.app, bounds) }
            is StartItem.Folder -> controller.openFolderId = item.tile.id
            is StartItem.Shortcut -> launchAnimated(item.tile.id) { actions.launchShortcut(item.ref, bounds) }
            is StartItem.Widget -> Unit
        }
    }

    // Haut de la bande du dock, qui ne défile pas : le geste vers le bas y ouvre la liste même grille défilée.
    val dockTop = remember { floatArrayOf(Float.MAX_VALUE) }
    fun idle() = controller.editingId == null && controller.dragId == null && controller.openFolderId == null
    BoxWithConstraints(
        Modifier.fillMaxSize().listSwipe(
            down = { at -> (scrollState.value == 0 || at.y >= dockTop[0]) && idle() },
            // Vers le haut, depuis le dock seulement : ailleurs le geste fait défiler les tuiles.
            up = { at -> at.y >= dockTop[0] && idle() },
            onSwipe = actions::openAppList,
        ),
    ) {
        val widthPx = constraints.maxWidth.toFloat()
        val viewportPx = constraints.maxHeight.toFloat()
        val marginPx = with(density) { ScreenMargin.toPx() }
        val gapPx = with(density) { TileGap.toPx() }
        val cellPx = (widthPx - 2 * marginPx - (GRID_COLUMNS - 1) * gapPx) / GRID_COLUMNS
        val openFolder = items.firstOrNull { it.tile.id == controller.openFolderId } as? StartItem.Folder
        // Un dossier ouvert qui se dissout se referme : sinon Retour serait avalé, et l'id resservirait au prochain groupe.
        LaunchedEffect(openFolder == null) { if (openFolder == null) controller.openFolderId = null }
        val geometry = remember(tiles, cellPx) { computeGeometry(tiles, cellPx, gapPx) }
        controller.bind(geometry, items, actions, haptics)
        // Pendant le glissement, les tuiles s'écartent déjà comme au lâcher. Affichage seulement : le geste vise
        // toujours les places d'origine ([geometry]).
        val parted = controller.parted
        val shownRects = remember(geometry, parted) {
            if (parted == null) geometry.rects
            else computeGeometry(TilePlacement.place(tiles, parted.id, parted.col, parted.row), cellPx, gapPx).rects
        }
        LaunchedEffect(controller) {
            snapshotFlow { Triple(controller.landing, controller.folderCandidateId, controller.restingAt) }.collectLatest {
                delay(PART_DELAY_MS)
                controller.part()
            }
        }

        val backdrop = rememberBackdrop(background, settings, Size(widthPx, viewportPx)) { scrollState.value }

        // Grouping needs a long rest over the target, so tiles merely crossed by the drag don't merge.
        // Compté en temps réel : une animation serait instantanée quand le système coupe les animations.
        LaunchedEffect(controller.folderCandidateId) {
            val candidate = controller.folderCandidateId ?: return@LaunchedEffect
            val start = withFrameNanos { it }
            while (controller.groupProgress < 1f) {
                val heldMs = withFrameNanos { it - start } / 1_000_000f
                controller.groupProgress = (heldMs / GROUP_HOLD_MS).coerceAtMost(1f)
            }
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
        // Le dock couvre le bas de l'écran : la grille garde une marge de sa hauteur pour que la dernière rangée passe au-dessus.
        val dockCell = with(density) { ((widthPx - 2 * marginPx - (DOCK_CELLS - 1) * gapPx) / DOCK_CELLS).toDp() }
        val dockBand = dockCell + DockPadding * 2
        val chromePx = with(density) { (24.dp + dockBand).toPx() }
        val gridHeightPx = maxOf(geometry.height, viewportPx - topInset - bottomInset - chromePx).coerceAtMost(MAX_GRID_PX)

        Column(
            Modifier
                .fillMaxSize()
                // Copie de ce qui défile, redessinée floutée sous le dock.
                .drawWithContent {
                    gridLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(gridLayer)
                }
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
                items.filter { it.tile.id in geometry.rects }.forEach { item ->
                    key(item.tile.id) {
                        val rect = shownRects.getValue(item.tile.id)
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
                        val turn = if (turnstile.isIdle) TileTransform() else turnstile.transform(item.tile.id)
                        Box(
                            Modifier
                                .offset { position.value }
                                .zIndex(if (isDragged) 2f else if (selected) 1f else 0f),
                        ) {
                            StartTile(
                                item = item,
                                widthDp = with(density) { rect.width.toDp() },
                                heightDp = with(density) { rect.height.toDp() },
                                transform = turn.copy(alpha = turn.alpha * editAlpha, scale = turn.scale * editScale),
                                env = env,
                                backdrop = backdrop,
                                editing = editing,
                                labelSize = LabelSize,
                                onTap = { bounds -> onTileTap(item, bounds) },
                            )
                        }
                    }
                }

                // Case d'arrivée ; sans objet une fois le groupe prêt, qui prend la place de la cible.
                controller.landing?.takeIf { controller.folderTargetId == null }?.let { cell ->
                    fun span(units: Int) = with(density) { (units * cellPx + (units - 1) * gapPx).toDp() }
                    Box(
                        Modifier
                            .offset { Offset(cell.col * geometry.step, cell.row * geometry.step).round() }
                            .zIndex(1.5f)
                            .size(span(cell.size.w), span(cell.size.h))
                            .border(2.dp, metro.foreground),
                    )
                }
                // Au-dessus de la tuile glissée, qui couvre presque toute la cible.
                controller.folderCandidateId?.let(geometry.rects::get)?.let { rect ->
                    val half = with(density) { (GroupRingSize / 2).toPx() }
                    GroupRing(
                        progress = { controller.groupProgress },
                        Modifier.offset { (rect.center - Offset(half, half)).round() }.zIndex(3f),
                    )
                }

                // Edit-mode corner buttons on the selected tile.
                val selected = items.firstOrNull { it.tile.id == controller.editingId }
                val selectedRect = selected?.let { geometry.rects[it.tile.id] }
                if (selected != null && selectedRect != null && controller.dragId == null) {
                    val half = with(density) { (EditButtonSize / 2).toPx() }
                    val maxX = widthPx - 2 * marginPx + marginPx - 2 * half
                    fun at(x: Float, y: Float) = IntOffset((x - half).coerceIn(-marginPx, maxX).toInt(), (y - half).toInt())

                    EditButton(
                        EditGlyph.UNPIN,
                        onClick = {
                            controller.editingId = null
                            actions.unpin(selected.tile.id)
                        },
                        Modifier.offset { at(selectedRect.right, selectedRect.top) }.zIndex(3f),
                    )
                    Box(Modifier.offset { at(selectedRect.right, selectedRect.bottom) }.zIndex(3f)) {
                        EditButton(EditGlyph.RESIZE, onClick = { sizeMenuOpen = true })
                        SizePicker(
                            expanded = sizeMenuOpen,
                            current = selected.tile.size,
                            // Un dossier de si peu d'applis reviendrait aussitôt en 2x2 : le 1x1 n'est pas proposé.
                            sizes = if (selected is StartItem.Folder && selected.children.size <= LayoutOps.SMALL_FOLDER_APPS) {
                                selected.tile.kind.sizes - TileSize.SMALL
                            } else {
                                selected.tile.kind.sizes
                            },
                            onPick = {
                                sizeMenuOpen = false
                                actions.resize(selected.tile.id, it)
                            },
                            onDismiss = { sizeMenuOpen = false },
                        )
                    }
                    // Un widget dessine lui-même son fond.
                    if (selected !is StartItem.Widget) {
                        Box(Modifier.offset { at(selectedRect.left, selectedRect.top) }.zIndex(3f)) {
                            EditButton(EditGlyph.STYLE, onClick = { styleMenuOpen = true })
                            TileStylePicker(selected, styleMenuOpen, env.iconLoader, actions, onDismiss = { styleMenuOpen = false })
                        }
                    }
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
                                    DropdownMenuItem(text = { Text(stringResource(R.string.rename)) }, onClick = {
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
                            DropdownMenuItem(text = { Text(stringResource(R.string.add_widget)) }, onClick = {
                                controller.menuAt = null
                                actions.addWidget()
                            })
                            DropdownMenuItem(text = { Text(stringResource(R.string.tidy_tiles)) }, onClick = {
                                controller.menuAt = null
                                actions.tidy()
                            })
                            DropdownMenuItem(text = { Text(stringResource(R.string.launcher_settings)) }, onClick = {
                                controller.menuAt = null
                                actions.openSettings()
                            })
                        }
                    }
                }
            }
            Spacer(Modifier.height(dockBand))
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }

        // Keeps status bar icons readable over tiles scrolled beneath them.
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(metro.background),
        )

        // Dossier, menu ou tuile en édition : ils gardent tout l'écran.
        val dockVisible = controller.openFolderId == null && controller.menuAt == null &&
            controller.editingId == null && controller.dragId == null
        if (dockVisible) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .onGloballyPositioned { dockTop[0] = it.positionInParent().y },
            ) {
                DockBackdrop(gridLayer, viewportPx, Modifier.matchParentSize())
                Column {
                    Dock(
                        apps = dockApps,
                        cell = dockCell,
                        gap = TileGap,
                        env = env,
                        backdrop = backdrop,
                        turnstile = turnstile,
                        launchAnimated = launchAnimated,
                        onLaunch = actions::launch,
                        onUnpin = actions::unpinFromDock,
                        onMove = actions::moveInDock,
                        onOpenAppList = actions::openAppList,
                        modifier = Modifier.padding(horizontal = ScreenMargin, vertical = DockPadding),
                    )
                    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                }
            }
        }

        openFolder?.let { folder ->
            FolderOverlay(
                folder, cellPx, gapPx, marginPx, env, backdrop, controller, actions, turnstile, launchAnimated,
                anchor = {
                    val rect = geometry.rects[folder.tile.id]
                    val top = gridCoords[0]?.takeIf { it.isAttached }?.localToWindow(Offset.Zero)?.y
                    if (rect == null || top == null) 0f..0f else top + rect.top - gapPx..top + rect.bottom + gapPx
                },
                onRename = { renameId = folder.tile.id },
            )
        }

        if (canUndoTidy) {
            LaunchedEffect(Unit) {
                delay(UNDO_MS)
                actions.forgetTidy()
            }
            UndoBar(stringResource(R.string.tiles_tidied), actions::undoTidy, Modifier.align(Alignment.BottomCenter))
        }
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
    val color = item.tile.fill()
    val shownBackdrop = backdrop.takeIf { item.tile.color == null }
    val ink = item.tile.ink(shownBackdrop)
    val size = item.tile.size
    when (item) {
        is StartItem.App -> {
            val icon = rememberTileIcon(item.app, env.iconLoader)
            TileFrame(widthDp, heightDp, color, shownBackdrop, transform, !editing, onTap) {
                AppFace(icon, item.app.label, size, widthDp, heightDp, labelSize, ink)
            }
        }
        is StartItem.Folder -> {
            TileFrame(widthDp, heightDp, color, shownBackdrop, transform, !editing, onTap) {
                // Plat : les miniatures prennent la hauteur, le nom n'a plus de place.
                val title = item.tile.title?.takeIf { !size.compact && !size.flat }
                val labelHeight = if (title == null) 0.dp else with(LocalDensity.current) { labelSize.toDp() } * 1.4f + 5.dp
                FolderTileContent(item.children, size, env.iconLoader, ink, labelHeight)
                if (title != null) TileLabel(title, labelSize, ink)
            }
        }
        is StartItem.Shortcut -> {
            val icon by produceState<ImageBitmap?>(null, item.ref) {
                value = withContext(Dispatchers.IO) { env.shortcutIcon(item.ref) }
            }
            TileFrame(widthDp, heightDp, color, shownBackdrop, transform, !editing, onTap) {
                if (size.flat) {
                    FlatTileFace(icon, 0.5f, item.label, heightDp, labelSize, ink = ink)
                } else {
                    val shortSide = minOf(widthDp.value, heightDp.value)
                    icon?.let { Image(it, null, Modifier.align(Alignment.Center).size((shortSide * if (size.compact) 0.6f else 0.42f).dp)) }
                    if (!size.compact) TileLabel(item.label, labelSize, ink)
                }
            }
        }
        is StartItem.Widget -> {
            TileFrame(widthDp, heightDp, Color.Transparent, null, transform, false, onTap) {
                item.tile.widgetId?.let { WidgetView(env.widgetHost, env.widgetManager, it, widthDp, heightDp) }
            }
        }
    }
}

/** Fond de la tuile : sa couleur choisie, sinon l'accent. */
@Composable
private fun Tile.fill(): Color = color?.let(::Color) ?: LocalMetro.current.accent

@Composable
private fun Tile.ink(backdrop: Backdrop?): Color = color?.let { inkOn(Color(it)) } ?: squareInk(LocalMetro.current.accent, backdrop)

/** Face d'une tuile d'application : nom sous l'icône, à côté sur une tuile plate, absent sur une case de large. */
@Composable
private fun BoxScope.AppFace(icon: IconLoader.TileIcon?, label: String, size: TileSize, width: Dp, height: Dp, labelSize: TextUnit, ink: Color) {
    if (size.flat) {
        FlatTileFace(icon?.bitmap, if (icon?.glyph == true) 0.6f else 0.5f, label, height, labelSize, icon?.tintedWith(ink), ink)
        return
    }
    AppTileFront(icon, size, width, height, ink)
    if (!size.compact) TileLabel(label, labelSize, ink)
}

/**
 * Fond du dock : la grille qui défile dessous, floutée. [viewportPx] place la copie : le dock est calé en bas de l'écran.
 * ponytail: sous API 31 (pas de RenderEffect), une bande sombre translucide remplace le flou.
 */
@Composable
private fun DockBackdrop(grid: GraphicsLayer, viewportPx: Float, modifier: Modifier) {
    val metro = LocalMetro.current
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        Box(modifier.background(metro.background.copy(alpha = 0.85f)))
        return
    }
    Box(
        modifier
            .graphicsLayer {
                val r = DockBlur.toPx()
                renderEffect = BlurEffect(r, r, TileMode.Clamp)
                clip = true
            }
            .drawBehind {
                drawRect(metro.background)
                translate(top = size.height - viewportPx) { drawLayer(grid) }
                drawRect(metro.background, alpha = 0.35f)
            },
    )
}

/**
 * An open folder: a full-width band over the Start screen, which stays put behind a scrim.
 * [anchor] is the folder tile's vertical extent in the window.
 */
@Composable
private fun FolderOverlay(
    folder: StartItem.Folder,
    cellPx: Float,
    gapPx: Float,
    marginPx: Float,
    env: TileEnv,
    backdrop: Backdrop?,
    controller: StartController,
    actions: StartActions,
    turnstile: Turnstile,
    launchAnimated: (origin: Any, launch: () -> Unit) -> Unit,
    anchor: () -> ClosedFloatingPointRange<Float>,
    onRename: () -> Unit,
) {
    val metro = LocalMetro.current
    val density = LocalDensity.current
    val topInset = WindowInsets.statusBars.getTop(density)
    val bottomInset = WindowInsets.navigationBars.getBottom(density)
    // Les enfants sont rangés en flux, sur la même grille que l'accueil.
    // Toujours en 2x2, trois par ligne. La taille enregistrée des enfants ne sert pas ici : elle
    // leur revient à la sortie du dossier.
    val childSize = TileSize.MEDIUM
    val geometry = remember(folder.children, cellPx) {
        val packing = packTiles(folder.children.map { childSize })
        computeGeometry(folder.children.mapIndexed { i, child -> child.tile.copy(size = childSize, col = packing.placements[i].col, row = packing.placements[i].row) }, cellPx, gapPx)
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(metro.background.copy(alpha = SCRIM_ALPHA))
            .pointerInput(Unit) { detectTapGestures(onTap = { controller.openFolderId = null }) },
    ) {
        Column(
            Modifier
                // Sous la tuile du dossier, sinon au-dessus, sinon calé dans l'écran.
                .layout { measurable, constraints ->
                    val bottom = constraints.maxHeight - bottomInset
                    val band = measurable.measure(constraints.copy(minHeight = 0, maxHeight = (bottom - topInset).coerceAtLeast(0)))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        val tile = anchor()
                        val below = tile.endInclusive.roundToInt()
                        val above = tile.start.roundToInt() - band.height
                        val lowest = (bottom - band.height).coerceAtLeast(topInset)
                        band.place(0, if (below > lowest && above >= topInset) above else below.coerceIn(topInset, lowest))
                    }
                }
                .fillMaxWidth()
                .background(metro.chrome)
                // Un appui entre les tuiles ne doit pas fermer le dossier.
                .pointerInput(Unit) { detectTapGestures { } }
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenMargin, vertical = PanelPadding),
        ) {
            // Sans nom, pas de titre : on nomme alors le dossier par son menu (appui long).
            folder.tile.title?.let { title ->
                Text(
                    title,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Light,
                    modifier = Modifier.height(PanelTitle).pointerInput(Unit) { detectTapGestures(onTap = { onRename() }) },
                )
            }
            Box(Modifier.fillMaxWidth().height(with(density) { geometry.height.toDp() })) {
                folder.children.forEach { child ->
                    val rect = geometry.rects.getValue(child.tile.id)
                    val turn = if (turnstile.isIdle) TileTransform() else turnstile.transform(child.tile.id)
                    key(child.tile.id) {
                        val w = with(density) { rect.width.toDp() }
                        val h = with(density) { rect.height.toDp() }
                        Box(
                            Modifier
                                .offset { rect.topLeft.round() }
                                .pointerInput(Unit) {
                                    detectDragGesturesAfterLongPress(onDragStart = { controller.openChildMenu(child.tile.id) }) { change, _ -> change.consume() }
                                },
                        ) {
                            val icon = rememberTileIcon(child.app, env.iconLoader)
                            var styleOpen by remember { mutableStateOf(false) }
                            TileFrame(w, h, child.tile.fill(), backdrop.takeIf { child.tile.color == null }, turn, true, { bounds -> launchAnimated(child.tile.id) { actions.launch(child.app, bounds) } }) {
                                AppFace(icon, child.app.label, childSize, w, h, LabelSize, child.tile.ink(backdrop))
                            }
                            DropdownMenu(expanded = controller.childMenuId == child.tile.id, onDismissRequest = { controller.childMenuId = null }) {
                                DropdownMenuItem(text = { Text(stringResource(R.string.customize)) }, onClick = {
                                    controller.childMenuId = null
                                    styleOpen = true
                                })
                                DropdownMenuItem(text = { Text(stringResource(R.string.remove_from_folder)) }, onClick = {
                                    controller.childMenuId = null
                                    actions.removeFromFolder(child.tile.id)
                                })
                                DropdownMenuItem(text = { Text(stringResource(R.string.unpin)) }, onClick = {
                                    controller.childMenuId = null
                                    actions.unpin(child.tile.id)
                                })
                            }
                            TileStylePicker(child, styleOpen, env.iconLoader, actions, onDismiss = { styleOpen = false })
                        }
                    }
                }
            }
        }
    }
}

/** [StylePicker] branché sur une tuile ; seule une appli peut changer d'icône. */
@Composable
private fun TileStylePicker(item: StartItem, expanded: Boolean, iconLoader: IconLoader, actions: StartActions, onDismiss: () -> Unit) {
    val app = (item as? StartItem.App)?.app
    val customIcon = app != null && rememberTileIcon(app, iconLoader)?.custom == true
    StylePicker(
        expanded = expanded,
        current = item.tile.color,
        onPick = {
            onDismiss()
            actions.setColor(item.tile.id, it)
        },
        onChangeIcon = app?.let {
            {
                onDismiss()
                actions.changeIcon(it.key)
            }
        },
        onResetIcon = app?.takeIf { customIcon }?.let {
            {
                onDismiss()
                actions.resetIcon(it.key)
            }
        },
        onDismiss = onDismiss,
    )
}
