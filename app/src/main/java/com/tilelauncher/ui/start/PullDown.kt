package com.tilelauncher.ui.start

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** Vrai pour un geste qui peut ouvrir la liste ([eligible]), assez long vers le bas et nettement plus vertical qu'horizontal. */
fun isPullDown(dx: Float, dy: Float, threshold: Float, eligible: Boolean): Boolean =
    eligible && dy >= threshold && dy > 2 * abs(dx)

/** Vers le bas si [down], vers le haut si [up] : le même geste, dans un sens ou dans l'autre. */
fun isListSwipe(dx: Float, dy: Float, threshold: Float, down: Boolean, up: Boolean): Boolean =
    isPullDown(dx, dy, threshold, down) || isPullDown(dx, -dy, threshold, up)

/**
 * Appelle [onSwipe] au lever du doigt. [down] et [up] reçoivent le point de départ et disent quel sens
 * y ouvre la liste : seuls ces gestes sont consommés, les autres (défilement, appuis, pager) passent intacts.
 */
fun Modifier.listSwipe(down: (Offset) -> Boolean, up: (Offset) -> Boolean, onSwipe: () -> Unit): Modifier = pointerInput(Unit) {
    // Court : le geste doit se faire au pouce, téléphone tenu d'une main.
    val threshold = 40.dp.toPx()
    awaitEachGesture {
        val first = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val downEligible = down(first.position)
        val upEligible = up(first.position)
        var last = first.position
        var alone = true
        var reserved = false
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.size > 1) alone = false
            event.changes.firstOrNull { it.id == first.id }?.let { change ->
                last = change.position
                val moved = last - first.position
                // Consommé avant que le défilement démarre : sinon son élan, transmis au pager en fin
                // de geste, annule l'animation vers la liste.
                if (!reserved) {
                    // Après un appui long, le mouvement appartient au déplacement d'une tuile ou d'une appli.
                    val quick = change.uptimeMillis - first.uptimeMillis < viewConfiguration.longPressTimeoutMillis
                    reserved = alone && quick && isListSwipe(
                        moved.x, moved.y, viewConfiguration.touchSlop,
                        down = downEligible && down(first.position), up = upEligible && up(first.position),
                    )
                }
                if (reserved) change.consume()
            }
        } while (event.changes.any { it.pressed })
        val move = last - first.position
        if (reserved && alone && isListSwipe(move.x, move.y, threshold, downEligible, upEligible)) onSwipe()
    }
}
