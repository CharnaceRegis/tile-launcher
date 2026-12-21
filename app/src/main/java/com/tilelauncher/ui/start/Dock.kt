package com.tilelauncher.ui.start

import android.graphics.Rect
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.zIndex
import com.tilelauncher.R
import com.tilelauncher.data.AppEntry
import com.tilelauncher.data.AppKey
import com.tilelauncher.data.DockOps
import com.tilelauncher.data.TileSize
import com.tilelauncher.ui.theme.LocalMetro
import com.tilelauncher.ui.tile.AppTileFront
import com.tilelauncher.ui.tile.Backdrop
import com.tilelauncher.ui.tile.TileFrame
import com.tilelauncher.ui.tile.TileTransform
import com.tilelauncher.ui.tile.rememberTileIcon
import kotlin.math.roundToInt

/** 6 cases d'applis et la flèche : 7 cases égales. */
const val DOCK_CELLS = DockOps.SLOTS + 1

/** Clé du tourniquet pour une case du dock, distincte des ids de tuiles. */
private data class DockSlot(val index: Int)

/**
 * Le dock : [apps] a [DockOps.SLOTS] cases, `null` = case vide, invisible mais gardée.
 * Appui long : menu « retirer » ; appui long puis glissé : échange avec la case d'arrivée.
 */
@Composable
fun Dock(
    apps: List<AppEntry?>,
    cell: Dp,
    gap: Dp,
    env: TileEnv,
    backdrop: Backdrop?,
    turnstile: Turnstile,
    launchAnimated: (origin: Any, launch: () -> Unit) -> Unit,
    onLaunch: (AppEntry, Rect?) -> Unit,
    onUnpin: (AppKey) -> Unit,
    onMove: (from: Int, to: Int) -> Unit,
    onOpenAppList: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalMetro.current.accent
    val haptics = LocalHapticFeedback.current
    val slop = LocalViewConfiguration.current.touchSlop
    var dragFrom by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var menuFor by remember { mutableStateOf<Int?>(null) }
    val currentApps by rememberUpdatedState(apps)

    Row(modifier.fillMaxWidth()) {
        apps.forEachIndexed { i, app ->
            if (i > 0) Spacer(Modifier.size(gap))
            key(i) {
                Box(
                    Modifier
                        .size(cell)
                        .zIndex(if (dragFrom == i) 1f else 0f)
                        .offset { if (dragFrom == i) dragOffset.round() else IntOffset.Zero },
                ) {
                    if (app != null) {
                        val icon = rememberTileIcon(app, env.iconLoader)
                        val turn = if (turnstile.isIdle) TileTransform() else turnstile.transform(DockSlot(i))
                        TileFrame(
                            cell, cell, accent, backdrop, turn, dragFrom == null,
                            onTap = { bounds -> launchAnimated(DockSlot(i)) { onLaunch(app, bounds) } },
                            modifier = Modifier
                                .semantics { contentDescription = app.label }
                                .pointerInput(i) {
                                    val step = (cell + gap).toPx()
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            dragFrom = i
                                            dragOffset = Offset.Zero
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            dragOffset += amount
                                        },
                                        onDragEnd = {
                                            // Doigt resté sur place : c'était un appui long, pas un déplacement.
                                            if (dragOffset.getDistance() < slop) {
                                                menuFor = i
                                            } else {
                                                val to = (i + (dragOffset.x / step).roundToInt()).coerceIn(0, currentApps.lastIndex)
                                                onMove(i, to)
                                            }
                                            dragFrom = null
                                        },
                                        onDragCancel = { dragFrom = null },
                                    )
                                },
                        ) {
                            AppTileFront(icon, TileSize.SMALL, cell, cell)
                        }
                        DropdownMenu(expanded = menuFor == i, onDismissRequest = { menuFor = null }) {
                            DropdownMenuItem(text = { Text(stringResource(R.string.unpin_from_dock)) }, onClick = {
                                menuFor = null
                                onUnpin(app.key)
                            })
                        }
                    }
                }
            }
        }
        Spacer(Modifier.size(gap))
        Box(Modifier.size(cell), contentAlignment = Alignment.Center) {
            AllAppsArrow(onOpenAppList, size = minOf(cell, 44.dp))
        }
    }
}
