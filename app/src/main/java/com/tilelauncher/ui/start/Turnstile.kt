package com.tilelauncher.ui.start

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tilelauncher.ui.tile.TileTransform

/**
 * Le lancement WP : seul l'élément touché pivote sur son bord gauche et s'efface, les autres ne
 * bougent pas. [flyIn] le ramène au retour sur le launcher. Une seule instance, partagée par
 * Start et la liste d'applis.
 */
@Stable
class Turnstile {

    enum class Mode { IDLE, OUT, IN }

    var mode by mutableStateOf(Mode.IDLE)
        private set
    private var origin: Any? = null
    private val elapsed = Animatable(0f)

    val isIdle: Boolean get() = mode == Mode.IDLE

    fun transform(key: Any): TileTransform {
        if (mode == Mode.IDLE || key != origin) return NONE
        val local = (elapsed.value / ITEM_MS).coerceIn(0f, 1f)
        return when (mode) {
            Mode.OUT -> {
                val e = FastOutLinearInEasing.transform(local)
                TileTransform(rotationY = 85f * e, alpha = if (local >= 1f) 0f else 1f - e * e, pivotFractionX = 0f)
            }
            Mode.IN -> {
                val e = LinearOutSlowInEasing.transform(local)
                TileTransform(rotationY = -85f * (1f - e), alpha = if (local <= 0f) 0f else e, pivotFractionX = 0f)
            }
            Mode.IDLE -> NONE
        }
    }

    /** Joue la sortie et appelle [onLaunch] en cours de route, pour que la fenêtre de l'appli grandisse pendant que la tuile part. */
    suspend fun out(origin: Any, onLaunch: () -> Unit) {
        this.origin = origin
        elapsed.snapTo(0f)
        mode = Mode.OUT
        // Lancement accroché à l'avancement, pas à un delay : l'animation suit l'échelle d'animation d'Android, un delay non.
        var launched = false
        elapsed.animateTo(ITEM_MS, tween(ITEM_MS.toInt(), easing = LinearEasing)) {
            if (!launched && value >= ITEM_MS * LAUNCH_AT) {
                launched = true
                onLaunch()
            }
        }
    }

    /** Masque la tuile lancée pour que le prochain [flyIn] parte de rien (appelé quand le launcher est caché). Sans lancement, rien à rejouer. */
    suspend fun prepareFlyIn() {
        if (origin == null) return
        elapsed.snapTo(0f)
        mode = Mode.IN
    }

    suspend fun flyIn() {
        if (mode != Mode.IN) prepareFlyIn()
        elapsed.snapTo(0f)
        elapsed.animateTo(ITEM_MS, tween(ITEM_MS.toInt(), easing = LinearEasing))
        reset()
    }

    suspend fun reset() {
        origin = null
        elapsed.snapTo(0f)
        mode = Mode.IDLE
    }

    private companion object {
        val NONE = TileTransform()
        const val ITEM_MS = 200f
        /** Fraction de la sortie après laquelle l'appli est lancée. */
        const val LAUNCH_AT = 0.55f
    }
}
