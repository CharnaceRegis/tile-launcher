package com.tilelauncher.ui.applist

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tilelauncher.ui.theme.LocalMetro
import com.tilelauncher.ui.tile.squareInk
import kotlin.math.roundToInt

private val ThumbTouchWidth = 48.dp
private val ThumbHeight = 64.dp
private val BubbleSize = 88.dp

/** Position du curseur (0 en haut, 1 en bas) pour un haut de curseur à [thumbTop] pixels. */
fun scrollFraction(thumbTop: Float, travel: Float): Float =
    if (travel <= 0f) 0f else (thumbTop / travel).coerceIn(0f, 1f)

/** Ligne visée par le curseur : le bas de course atteint la dernière des [count] lignes. */
fun scrollIndex(fraction: Float, count: Int): Int =
    (fraction * (count - 1)).roundToInt().coerceAtLeast(0)

/**
 * Première ligne à afficher quand le curseur est glissé à [fraction], [hidden] lignes ne tenant
 * pas à l'écran. Inverse de la position au repos : le curseur ne saute pas quand on le lâche.
 */
fun dragIndex(fraction: Float, hidden: Int): Int = scrollIndex(fraction, hidden + 1)

/** Lignes qui ne tiennent pas à l'écran, les lignes coupées comprises. */
private fun LazyListState.hiddenItems(): Int {
    val info = layoutInfo
    val whole = info.visibleItemsInfo.count {
        it.offset >= info.viewportStartOffset && it.offset + it.size <= info.viewportEndOffset
    }
    return (info.totalItemsCount - whole).coerceAtLeast(0)
}

/**
 * Ajoute à la liste un ascenseur sur le bord droit, avec la lettre en cours pendant le
 * glissement. Le geste est lu par le parent, en passe initiale : seul un appui sur le
 * curseur est pris, le reste de la colonne de droite reste aux lignes.
 */
@Composable
fun FastScrollBox(
    listState: LazyListState,
    count: Int,
    letterAt: (Int) -> Char,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val metro = LocalMetro.current
    val navBottom = WindowInsets.navigationBars.getBottom(density)
    val currentCount by rememberUpdatedState(count)
    var dragged by remember { mutableStateOf<Float?>(null) }
    val scrollable by remember(listState) {
        derivedStateOf { listState.canScrollForward || listState.canScrollBackward }
    }
    val resting by remember(listState) {
        derivedStateOf {
            if (!listState.canScrollForward) 1f
            else scrollFraction(listState.firstVisibleItemIndex.toFloat(), listState.hiddenItems().toFloat())
        }
    }

    BoxWithConstraints(modifier) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val thumbHeight = with(density) { ThumbHeight.toPx() }
        val touchWidth = with(density) { ThumbTouchWidth.toPx() }
        val travel = (height - navBottom - thumbHeight).coerceAtLeast(0f)
        fun thumbTop() = (dragged ?: resting) * travel

        Box(
            Modifier.pointerInput(listState, width, travel) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val top = thumbTop()
                    val onThumb = down.position.x >= width - touchWidth &&
                        down.position.y in top..(top + thumbHeight)
                    if (!scrollable || currentCount == 0 || !onThumb) return@awaitEachGesture
                    down.consume()
                    val grab = down.position.y - top
                    dragged = scrollFraction(top, travel)
                    val hidden = listState.hiddenItems()
                    try {
                        while (true) {
                            val change = awaitPointerEvent(PointerEventPass.Initial)
                                .changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            if (!change.pressed) break
                            val fraction = scrollFraction(change.position.y - grab, travel)
                            dragged = fraction
                            listState.requestScrollToItem(dragIndex(fraction, hidden))
                        }
                    } finally {
                        dragged = null
                    }
                }
            },
        ) {
            content()
            if (scrollable && count > 0) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset { IntOffset(0, thumbTop().roundToInt()) }
                        .width(ThumbTouchWidth)
                        .height(ThumbHeight),
                ) {
                    Box(
                        Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 4.dp)
                            .width(if (dragged == null) 6.dp else 10.dp)
                            .height(ThumbHeight)
                            .background(metro.accent),
                    )
                }
            }
            val fraction = dragged
            if (fraction != null && count > 0) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset {
                            // À gauche du pouce, à la hauteur du curseur, sans sortir de l'écran.
                            val y = thumbTop() + (thumbHeight - BubbleSize.toPx()) / 2
                            IntOffset(0, y.coerceIn(0f, (height - BubbleSize.toPx()).coerceAtLeast(0f)).roundToInt())
                        }
                        .padding(end = 72.dp)
                        .size(BubbleSize)
                        .background(metro.accent),
                ) {
                    Text(
                        text = letterAt(scrollIndex(fraction, count)).toString(),
                        color = squareInk(metro.accent, null),
                        fontSize = 52.sp,
                    )
                }
            }
        }
    }
}
