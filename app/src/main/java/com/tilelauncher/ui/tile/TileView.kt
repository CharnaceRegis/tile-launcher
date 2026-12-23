package com.tilelauncher.ui.tile

import android.graphics.Rect
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.toSize
import com.tilelauncher.data.AppEntry
import com.tilelauncher.data.GradientStyle
import com.tilelauncher.data.IconLoader
import com.tilelauncher.data.LauncherSettings
import com.tilelauncher.data.StartItem
import com.tilelauncher.data.TileSize
import com.tilelauncher.data.folderGrid
import com.tilelauncher.data.folderRowColumns
import com.tilelauncher.ui.theme.ImageTextShadow
import com.tilelauncher.ui.theme.LocalMetro
import com.tilelauncher.ui.theme.OnTile
import com.tilelauncher.ui.theme.SemiLight
import com.tilelauncher.ui.theme.accentInk
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

private const val MAX_TILT_DEGREES = 10f

/**
 * Transformation par tuile : mode édition, tourniquet au lancement (rotationY autour de [pivotFractionX])
 * ou retournement d'une tuile du dock.
 */
data class TileTransform(
    val rotationY: Float = 0f,
    val alpha: Float = 1f,
    val scale: Float = 1f,
    val pivotFractionX: Float = 0.5f,
)

/** Start background showing through tiles. */
sealed interface Backdrop {
    /** Photo. [shift] is read at draw time so scrolling redraws without recomposing. */
    class Image(val image: ImageBitmap, val shift: () -> Float) : Backdrop

    /** Dégradé fixé à l'écran, de taille [screen] ; [seed] tire la forme des nuées ou de la vague. */
    class Gradient(val from: Color, val to: Color, val style: GradientStyle, val screen: Size, seed: Int) : Backdrop {
        /** Nuées et vague sont peintes une fois : empiler les dégradés radiaux dans chaque tuile saccade. */
        val painted: ImageBitmap? = when (style) {
            GradientStyle.CLOUDS -> paintClouds(from, to, screen, cloudLayout(seed))
            GradientStyle.WAVE -> paintWave(from, to, screen, waveShape(seed), horizontal = false)
            GradientStyle.WAVE_HORIZONTAL -> paintWave(from, to, screen, waveShape(seed), horizontal = true)
            GradientStyle.VERTICAL, GradientStyle.HORIZONTAL -> null
        }
    }
}

/** Encre sur ce fond : noire sur un dégradé clair d'un bout à l'autre, blanche sinon (photo comprise). */
val Backdrop.ink: Color
    get() = if (this is Backdrop.Gradient && accentInk(from) == Color.Black && accentInk(to) == Color.Black) Color.Black else OnTile

/** Encre d'un carré à l'accent : derrière un fond, l'accent ne se voit pas. */
fun squareInk(accent: Color, backdrop: Backdrop?): Color = backdrop?.ink ?: accentInk(accent)

/** L'ombre ne sert qu'à un texte blanc posé sur un fond. */
fun inkShadow(backdrop: Backdrop?): Shadow? = ImageTextShadow.takeIf { backdrop?.ink == OnTile }

/**
 * Le fond vu à travers les carrés d'un écran de taille [screen] : dégradé, sinon photo, sinon rien.
 * [scroll] ne sert qu'à la parallaxe de la photo.
 */
@Composable
fun rememberBackdrop(background: ImageBitmap?, settings: LauncherSettings, screen: Size, scroll: () -> Int): Backdrop? =
    remember(background, settings, screen) {
        when {
            // Le dégradé est fixé à l'écran : les tuiles en montrent chacune leur portion.
            settings.gradient -> Backdrop.Gradient(
                Color(settings.gradientFrom), Color(settings.gradientTo), settings.gradientStyle,
                screen, settings.gradientSeed,
            )
            else -> background?.let { img ->
                val extra = (img.height - screen.height).coerceAtLeast(0f)
                Backdrop.Image(img) { if (settings.parallax) (scroll() * 0.25f).coerceAtMost(extra) else 0f }
            }
        }
    }

/** Un carré hors tuile (liste des applis) qui montre le même fond qu'elles. */
@Composable
fun Modifier.backdropSquare(color: Color, backdrop: Backdrop?): Modifier {
    var position by remember { mutableStateOf<Offset?>(null) }
    return onGloballyPositioned { position = it.positionInWindow() }
        .drawBehind { drawTileBackground(color, backdrop, if (backdrop == null) null else position) }
}

// Tuiles factices de l'aperçu, en cases d'une grille de 6 colonnes : x, y, largeur, hauteur.
private val PREVIEW_TILES = listOf(
    intArrayOf(0, 1, 2, 2), intArrayOf(2, 1, 4, 2), intArrayOf(0, 3, 3, 3), intArrayOf(3, 3, 3, 3),
    intArrayOf(0, 6, 4, 2), intArrayOf(4, 6, 2, 2), intArrayOf(0, 8, 2, 2), intArrayOf(2, 8, 2, 2),
    intArrayOf(4, 8, 2, 2), intArrayOf(0, 10, 6, 2),
)

/** Miniature de l'accueil : le dégradé des réglages vu à travers des tuiles factices, aux proportions de l'écran. */
@Composable
fun BackdropPreview(settings: LauncherSettings, description: String, modifier: Modifier = Modifier) {
    val window = LocalWindowInfo.current.containerSize
    var screen by remember { mutableStateOf(Size.Zero) }
    val backdrop = if (screen == Size.Zero) null else rememberBackdrop(null, settings, screen) { 0 }
    Canvas(
        modifier
            .aspectRatio(window.width.toFloat() / window.height.coerceAtLeast(1), matchHeightConstraintsFirst = true)
            .border(2.dp, LocalMetro.current.subtle)
            .onSizeChanged { screen = it.toSize() }
            .semantics { contentDescription = description },
    ) {
        if (backdrop == null) return@Canvas
        val cell = size.width / 6
        val gap = 1.dp.toPx()
        for ((x, y, w, h) in PREVIEW_TILES) {
            val left = x * cell + gap
            val top = y * cell + gap
            inset(left, top, size.width - (x + w) * cell + gap, size.height - (y + h) * cell + gap) {
                drawTileBackground(Color.Black, backdrop, Offset(left, top))
            }
        }
    }
}

/** Tache d'une nuée : centre en fractions de l'écran, rayon en fraction de sa largeur. */
data class Cloud(val x: Float, val y: Float, val radius: Float, val isEnd: Boolean)

private const val CLOUD_COUNT = 5

/** Une tache par bande horizontale, pour qu'un tirage ne les entasse pas toutes au même endroit. */
internal fun cloudLayout(seed: Int): List<Cloud> {
    val random = Random(seed)
    return List(CLOUD_COUNT) { i ->
        Cloud(
            x = random.nextFloat(),
            y = (i + random.nextFloat()) / CLOUD_COUNT,
            radius = 0.45f + 0.35f * random.nextFloat(),
            isEnd = i % 2 == 0,
        )
    }
}

/** Extrémités du dégradé dans le repère d'une tuile placée en [pos] dans la fenêtre. */
internal fun gradientSpan(pos: Offset, extent: Float, vertical: Boolean): Pair<Offset, Offset> {
    val start = Offset(-pos.x, -pos.y)
    return start to if (vertical) start + Offset(0f, extent) else start + Offset(extent, 0f)
}

/**
 * The shell shared by every tile: background (accent or backdrop), press tilt,
 * edit-mode transform, and tap handling. Long presses are left to the grid, which owns drag.
 */
@Composable
fun TileFrame(
    width: Dp,
    height: Dp,
    color: Color,
    backdrop: Backdrop?,
    transform: TileTransform,
    tiltEnabled: Boolean,
    onTap: (sourceBounds: Rect?) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    var press by remember { mutableStateOf<Offset?>(null) }
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    // La position est un état lu au dessin : une tuile déplacée sans être recomposée (balayage, défilement)
    // redessine ainsi sa portion du fond. Sans fond, personne ne la lit.
    var position by remember { mutableStateOf<Offset?>(null) }
    val currentOnTap by rememberUpdatedState(onTap)
    val currentTilt by rememberUpdatedState(tiltEnabled)

    val tiltSpring = spring<Float>(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium)
    val p = press
    val w = coords[0]?.size?.width ?: 0
    val h = coords[0]?.size?.height ?: 0
    // Normalised press position in -1..1 from the tile's centre.
    val nx = if (p != null && w > 0) p.x / w * 2 - 1 else 0f
    val ny = if (p != null && h > 0) p.y / h * 2 - 1 else 0f
    val tiltX by animateFloatAsState(-ny * MAX_TILT_DEGREES, tiltSpring, label = "tiltX")
    val tiltY by animateFloatAsState(nx * MAX_TILT_DEGREES, tiltSpring, label = "tiltY")
    val pressScale by animateFloatAsState(if (p != null) 0.97f else 1f, tiltSpring, label = "pressScale")

    Box(
        modifier
            .size(width, height)
            .onGloballyPositioned {
                coords[0] = it
                position = it.positionInWindow()
            }
            .graphicsLayer {
                rotationX = tiltX
                rotationY = tiltY + transform.rotationY
                scaleX = pressScale * transform.scale
                scaleY = pressScale * transform.scale
                alpha = transform.alpha
                transformOrigin = TransformOrigin(transform.pivotFractionX, 0.5f)
                cameraDistance = 12 * density
                clip = true
            }
            .drawBehind { drawTileBackground(color, backdrop, if (backdrop == null) null else position) }
            // A tap is a release before the long-press timeout. Moves are never consumed, so the
            // grid's long-press drag (and scrolling) keep working; detectTapGestures would swallow them.
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    if (currentTilt) press = down.position
                    val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation() }
                    press = null
                    if (up != null) {
                        up.consume()
                        val r = coords[0]?.takeIf { it.isAttached }?.boundsInWindow()
                        currentOnTap(r?.let { Rect(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt()) })
                    }
                }
            },
    ) {
        val shadow = inkShadow(backdrop)
        if (shadow == null) {
            content()
        } else {
            CompositionLocalProvider(LocalTextStyle provides LocalTextStyle.current.copy(shadow = shadow)) { content() }
        }
    }
}

private fun DrawScope.drawTileBackground(color: Color, backdrop: Backdrop?, pos: Offset?) {
    if (backdrop == null || pos == null) {
        drawRect(color)
        return
    }
    if (backdrop is Backdrop.Gradient) {
        drawGradient(backdrop, pos)
        return
    }
    backdrop as Backdrop.Image
    val img = backdrop.image
    val shift = backdrop.shift()
    val w = size.width.toInt().coerceIn(1, img.width)
    val h = size.height.toInt().coerceIn(1, img.height)
    val sx = pos.x.toInt().coerceIn(0, img.width - w)
    val sy = (pos.y + shift).toInt().coerceIn(0, img.height - h)
    drawImage(img, IntOffset(sx, sy), IntSize(w, h), dstSize = IntSize(size.width.toInt(), size.height.toInt()))
    drawRect(Color.Black, alpha = 0.15f)
}

private fun DrawScope.drawGradient(gradient: Backdrop.Gradient, pos: Offset) {
    val painted = gradient.painted
    if (painted != null) {
        clipRect {
            translate(-pos.x, -pos.y) {
                drawImage(painted, dstSize = IntSize(gradient.screen.width.toInt(), gradient.screen.height.toInt()))
            }
        }
        return
    }
    val vertical = gradient.style == GradientStyle.VERTICAL
    val (start, end) = gradientSpan(pos, if (vertical) gradient.screen.height else gradient.screen.width, vertical)
    drawRect(Brush.linearGradient(listOf(gradient.from, gradient.to), start, end))
}

// Les taches sont floues : une image réduite, agrandie au dessin, ne se voit pas.
private const val CLOUD_SCALE = 8

private fun paintScreen(screen: Size, scale: Int, paint: DrawScope.() -> Unit): ImageBitmap {
    val image = ImageBitmap(
        (screen.width.toInt() / scale).coerceAtLeast(1),
        (screen.height.toInt() / scale).coerceAtLeast(1),
    )
    val size = Size(image.width.toFloat(), image.height.toFloat())
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), size, paint)
    return image
}

private fun paintClouds(from: Color, to: Color, screen: Size, clouds: List<Cloud>): ImageBitmap =
    paintScreen(screen, CLOUD_SCALE) {
        drawRect(from)
        for (cloud in clouds) {
            val color = if (cloud.isEnd) to else from
            val center = Offset(cloud.x * size.width, cloud.y * size.height)
            drawRect(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center, cloud.radius * size.width))
        }
    }

// La frontière est fondue : une image réduite suffit, et se peint en quelques centaines de bandes.
private const val WAVE_SCALE = 6
/** Demi-largeur du fondu, en fraction de l'écran dans le sens du dégradé. */
private const val WAVE_SOFTNESS = 0.14f

data class Wave(val phase: Float, val periods: Float, val amplitude: Float)

internal fun waveShape(seed: Int): Wave {
    val random = Random(seed)
    return Wave(
        phase = random.nextFloat(),
        periods = 0.75f + random.nextFloat(),
        amplitude = 0.07f + 0.09f * random.nextFloat(),
    )
}

/** Position de la frontière le long de la vague : [t] et le résultat sont des fractions de l'écran. */
internal fun waveEdge(wave: Wave, t: Float): Float =
    0.5f + wave.amplitude * sin(2 * PI.toFloat() * (wave.periods * t + wave.phase))

/** La couleur de départ en haut (à gauche si [horizontal]), fondue dans celle d'arrivée le long de la vague. */
private fun paintWave(from: Color, to: Color, screen: Size, wave: Wave, horizontal: Boolean): ImageBitmap =
    paintScreen(screen, WAVE_SCALE) {
        val lines = (if (horizontal) size.height else size.width).toInt()
        val span = if (horizontal) size.width else size.height
        // De haut en bas, la période tient dans la largeur : à amplitude égale, la vague ferait des pics.
        val shape = if (horizontal) wave else wave.copy(amplitude = wave.amplitude * 0.6f)
        for (line in 0 until lines) {
            val edge = waveEdge(shape, (line + 0.5f) / lines)
            val start = (edge - WAVE_SOFTNESS) * span
            val end = (edge + WAVE_SOFTNESS) * span
            val brush = if (horizontal) {
                Brush.linearGradient(listOf(from, to), Offset(start, 0f), Offset(end, 0f))
            } else {
                Brush.linearGradient(listOf(from, to), Offset(0f, start), Offset(0f, end))
            }
            drawRect(
                brush,
                topLeft = if (horizontal) Offset(0f, line.toFloat()) else Offset(line.toFloat(), 0f),
                size = if (horizontal) Size(size.width, 1f) else Size(1f, size.height),
            )
        }
    }

// --- Tile contents ---

private const val RETRY_ICON_MS = 5_000L

@Composable
fun rememberTileIcon(app: AppEntry, iconLoader: IconLoader): IconLoader.TileIcon? {
    val version by iconLoader.version.collectAsState()
    val icon by produceState(iconLoader.cached(app), app.key, version) {
        value = iconLoader.load(app)
        // Lecture ratée : un second essai, le temps que le téléphone finisse par exemple de démarrer.
        if (value?.missing == true) {
            delay(RETRY_ICON_MS)
            value = iconLoader.load(app)
        }
    }
    return icon
}

/** Seuls les glyphes monochromes prennent l'encre ; une icône en couleurs reste telle quelle. */
fun IconLoader.TileIcon.tintedWith(ink: Color): ColorFilter? = if (tint == null) null else ColorFilter.tint(ink)

@Composable
fun BoxScope.TileLabel(text: String, fontSize: TextUnit, ink: Color = OnTile) {
    Text(
        text = text,
        color = ink,
        fontSize = fontSize,
        fontWeight = SemiLight,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.align(Alignment.BottomStart).padding(start = 8.dp, end = 8.dp, bottom = 5.dp),
    )
}

/** Tuile plate ([TileSize.flat]) : icône à gauche, nom à côté, centrés en hauteur. */
@Composable
fun BoxScope.FlatTileFace(icon: ImageBitmap?, iconFraction: Float, label: String, height: Dp, fontSize: TextUnit, tint: ColorFilter? = null, ink: Color = OnTile) {
    Row(
        Modifier.align(Alignment.CenterStart).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        icon?.let { Image(it, null, Modifier.size(height * iconFraction), colorFilter = tint) }
        Text(text = label, color = ink, fontSize = fontSize, fontWeight = SemiLight, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Icon front of an app tile. */
@Composable
fun BoxScope.AppTileFront(icon: IconLoader.TileIcon?, size: TileSize, width: Dp, height: Dp, ink: Color = OnTile) {
    val shortSide = min(width.value, height.value)
    val fraction = when {
        size.compact -> if (icon?.glyph == true) 0.72f else 0.6f
        icon?.glyph == true -> 0.5f
        else -> 0.4f
    }
    icon?.let { Image(it.bitmap, null, Modifier.align(Alignment.Center).size((shortSide * fraction).dp), colorFilter = it.tintedWith(ink)) }
}

/** Folder tile: miniature tiles of what's inside. [labelHeight] : place à laisser au nom en bas. */
@Composable
fun BoxScope.FolderTileContent(children: List<StartItem.App>, size: TileSize, iconLoader: IconLoader, ink: Color = OnTile, labelHeight: Dp = 0.dp) {
    if (size.w >= 2 && size.h >= 2) {
        val (columns, rows) = folderGrid(size, children.size)
        val gap = 4.dp
        BoxWithConstraints(
            Modifier.fillMaxSize().padding(start = 8.dp, top = 8.dp, end = 8.dp, bottom = max(8.dp, labelHeight)),
            contentAlignment = Alignment.Center,
        ) {
            val cell = min((maxWidth - gap * (columns - 1)) / columns, (maxHeight - gap * (rows - 1)) / rows)
            // La taille vient de la grille entière, mais les lignes vides ne sont pas dessinées : le reste se centre.
            val filled = ((children.size + columns - 1) / columns).coerceAtMost(rows)
            FolderMinis(children, columns, filled, gap, Modifier.width(cell * columns + gap * (columns - 1)), iconLoader, ink)
        }
        return
    }
    if (!size.compact) {
        // Une seule ligne : une miniature par case de la grille, centrée dans sa case.
        val columns = folderRowColumns(size.w, children.size)
        Row(Modifier.fillMaxSize().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (i in 0 until columns) {
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    FolderMini(children.getOrNull(i), Modifier.aspectRatio(1f), iconLoader, ink)
                }
            }
        }
        return
    }
    // Une tuile d'une case de large n'a pas de nom, ses miniatures descendent jusqu'en bas (2 par case).
    val modifier = Modifier.align(Alignment.TopStart).fillMaxWidth().padding(4.dp)
    FolderMinis(children, 2, 2 * size.h, 2.dp, modifier, iconLoader, ink)
}

@Composable
private fun FolderMinis(children: List<StartItem.App>, columns: Int, rows: Int, gap: Dp, modifier: Modifier, iconLoader: IconLoader, ink: Color) {
    Column(
        modifier,
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        for (r in 0 until rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                for (c in 0 until columns) {
                    FolderMini(children.getOrNull(r * columns + c), Modifier.weight(1f).aspectRatio(1f), iconLoader, ink)
                }
            }
        }
    }
}

/** Une miniature de dossier ; [child] absent, la place reste vide. */
@Composable
private fun FolderMini(child: StartItem.App?, modifier: Modifier, iconLoader: IconLoader, ink: Color) {
    Box(modifier.background(if (child != null) Color.Black.copy(alpha = 0.22f) else Color.Transparent)) {
        if (child != null) {
            rememberTileIcon(child.app, iconLoader)?.let {
                Image(it.bitmap, null, Modifier.align(Alignment.Center).fillMaxSize(if (it.glyph) 0.75f else 0.6f), colorFilter = it.tintedWith(ink))
            }
        }
    }
}
