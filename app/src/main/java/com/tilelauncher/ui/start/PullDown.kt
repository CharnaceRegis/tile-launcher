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

/**
 * Appelle [onPullDown] au lever du doigt. Ne consomme que les gestes vers le bas retenus par [ready],
 * qui reçoit le point de départ : les autres (défilement, appuis, pager) passent intacts.
 */
fun Modifier.pullDown(ready: (Offset) -> Boolean, onPullDown: () -> Unit): Modifier = pointerInput(Unit) {
    // Court : le geste doit se faire au pouce, téléphone tenu d'une main.
    val threshold = 40.dp.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val eligible = ready(down.position)
        var last = down.position
        var alone = true
        var reserved = false
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.size > 1) alone = false
            event.changes.firstOrNull { it.id == down.id }?.let { change ->
                last = change.position
                val moved = last - down.position
                // Consommé avant que le défilement démarre : sinon son élan, transmis au pager en fin
                // de geste, annule l'animation vers la liste.
                if (!reserved) {
                    // Après un appui long, le mouvement appartient au déplacement d'une tuile ou d'une appli.
                    val quick = change.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis
                    reserved = alone && quick && ready(down.position) &&
                        isPullDown(moved.x, moved.y, viewConfiguration.touchSlop, eligible)
                }
                if (reserved) change.consume()
            }
        } while (event.changes.any { it.pressed })
        val move = last - down.position
        if (reserved && alone && isPullDown(move.x, move.y, threshold, eligible)) onPullDown()
    }
}
