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
 * Le tourniquet WP : les éléments pivotent autour du bord gauche de l'écran, décalés ligne par
 * ligne depuis le haut, l'élément touché partant en dernier. [flyIn] le rejoue à l'envers au
 * retour sur le launcher. Une seule instance, partagée par Start et la liste d'applis.
 */
@Stable
class Turnstile {

    enum class Mode { IDLE, OUT, IN }

    var mode by mutableStateOf(Mode.IDLE)
        private set
    private var origin: Any? = null
    private val elapsed = Animatable(0f)

    val isIdle: Boolean get() = mode == Mode.IDLE

    /**
     * Transformation d'un élément. [screenRow] est sa ligne comptée depuis le haut de l'écran,
     * [pivotFractionX] place le pivot sur le bord gauche de l'écran.
     */
    fun transform(key: Any, screenRow: Int, rightHalf: Boolean, pivotFractionX: Float): TileTransform {
        if (mode == Mode.IDLE) return NONE
        val local = TurnstileTiming.progress(elapsed.value, screenRow, rightHalf, isOrigin = key == origin)
        return when (mode) {
            Mode.OUT -> {
                val e = FastOutLinearInEasing.transform(local)
                TileTransform(rotationY = 85f * e, alpha = if (local >= 1f) 0f else 1f - e * e, pivotFractionX = pivotFractionX)
            }
            Mode.IN -> {
                val e = LinearOutSlowInEasing.transform(local)
                TileTransform(rotationY = -85f * (1f - e), alpha = if (local <= 0f) 0f else e, pivotFractionX = pivotFractionX)
            }
            Mode.IDLE -> NONE
        }
    }

    /** Joue la sortie et appelle [onLaunch] en cours de route, pour que la fenêtre de l'appli grandisse pendant que les derniers éléments partent. */
    suspend fun out(origin: Any, onLaunch: () -> Unit) {
        this.origin = origin
        val total = TurnstileTiming.OUT_MS
        elapsed.snapTo(0f)
        mode = Mode.OUT
        // Lancement accroché à l'avancement, pas à un delay : l'animation suit l'échelle d'animation d'Android, un delay non.
        var launched = false
        elapsed.animateTo(total, tween(total.toInt(), easing = LinearEasing)) {
            if (!launched && value >= total * TurnstileTiming.LAUNCH_AT) {
                launched = true
                onLaunch()
            }
        }
    }

    /** Masque tout pour que le prochain [flyIn] parte de rien (appelé quand le launcher est caché). */
    suspend fun prepareFlyIn() {
        origin = null
        elapsed.snapTo(0f)
        mode = Mode.IN
    }

    suspend fun flyIn() {
        if (mode != Mode.IN) prepareFlyIn()
        val total = TurnstileTiming.IN_MS
        elapsed.snapTo(0f)
        elapsed.animateTo(total, tween(total.toInt(), easing = LinearEasing))
        mode = Mode.IDLE
    }

    suspend fun reset() {
        elapsed.snapTo(0f)
        mode = Mode.IDLE
    }

    private companion object {
        val NONE = TileTransform()
    }
}

/** Le minutage du tourniquet, sans Compose, pour être testé en unit. */
internal object TurnstileTiming {
    const val ITEM_MS = 200f
    const val ROW_STAGGER_MS = 15f
    const val COLUMN_STAGGER_MS = 10f
    const val ORIGIN_EXTRA_MS = 35f
    const val MAX_ROWS = 8
    /** Fraction de la sortie après laquelle l'appli est lancée. */
    const val LAUNCH_AT = 0.55f

    private const val MAX_DELAY = MAX_ROWS * ROW_STAGGER_MS + COLUMN_STAGGER_MS
    const val OUT_MS = MAX_DELAY + ORIGIN_EXTRA_MS + ITEM_MS
    const val IN_MS = MAX_DELAY + ITEM_MS

    /** Avancement 0..1 d'un élément à [elapsedMs] : l'origine attend que tous les autres soient partis. */
    fun progress(elapsedMs: Float, screenRow: Int, rightHalf: Boolean, isOrigin: Boolean): Float {
        val start = if (isOrigin) MAX_DELAY + ORIGIN_EXTRA_MS
        else screenRow.coerceIn(0, MAX_ROWS) * ROW_STAGGER_MS + if (rightHalf) COLUMN_STAGGER_MS else 0f
        return ((elapsedMs - start) / ITEM_MS).coerceIn(0f, 1f)
    }
}
