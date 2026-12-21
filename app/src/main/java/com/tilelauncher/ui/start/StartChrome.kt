package com.tilelauncher.ui.start

import com.tilelauncher.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tilelauncher.data.TileSize
import com.tilelauncher.ui.theme.LocalMetro

val EditButtonSize = 34.dp
val GroupRingSize = 72.dp

enum class EditGlyph { UNPIN, RESIZE, MORE }

/** The round buttons WP shows on a tile's corners in edit mode. */
@Composable
fun EditButton(glyph: EditGlyph, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val metro = LocalMetro.current
    val ink = metro.background
    Box(
        modifier
            .size(EditButtonSize)
            .clip(CircleShape)
            .background(metro.foreground)
            .border(2.dp, ink, CircleShape)
            .clickable(onClick = onClick),
    ) {
        Canvas(Modifier.fillMaxSize().padding(9.dp)) {
            val stroke = 2.dp.toPx()
            when (glyph) {
                EditGlyph.UNPIN -> drawUnpin(ink, stroke)
                EditGlyph.RESIZE -> drawDiagonalArrow(ink, stroke)
                EditGlyph.MORE -> {
                    val r = stroke * 0.9f
                    listOf(0.15f, 0.5f, 0.85f).forEach { drawCircle(ink, r, Offset(size.width * it, size.height / 2)) }
                }
            }
        }
    }
}

private fun DrawScope.drawUnpin(ink: Color, stroke: Float) {
    val w = size.width
    val h = size.height
    // Push-pin: head, collar, needle; then a slash through it.
    drawRoundRect(ink, Offset(w * 0.32f, 0f), Size(w * 0.36f, h * 0.38f), CornerRadius(stroke))
    drawLine(ink, Offset(w * 0.18f, h * 0.45f), Offset(w * 0.82f, h * 0.45f), stroke, StrokeCap.Round)
    drawLine(ink, Offset(w * 0.5f, h * 0.45f), Offset(w * 0.5f, h), stroke, StrokeCap.Round)
    drawLine(ink, Offset(0f, h), Offset(w, 0f), stroke, StrokeCap.Round)
}

private fun DrawScope.drawDiagonalArrow(ink: Color, stroke: Float) {
    val from = Offset(size.width * 0.1f, size.height * 0.1f)
    val to = Offset(size.width * 0.9f, size.height * 0.9f)
    drawLine(ink, from, to, stroke, StrokeCap.Round)
    val head = size.width * 0.4f
    drawLine(ink, to, Offset(to.x - head, to.y), stroke, StrokeCap.Round)
    drawLine(ink, to, Offset(to.x, to.y - head), stroke, StrokeCap.Round)
}

/**
 * Toutes les tailles du type de tuile d'un coup, chacune dessinée en points (un point par case),
 * l'actuelle en couleur d'accent : une ligne par hauteur, colonnes alignées sur la largeur.
 * Le menu déroulant se replace seul pour rester entier à l'écran et se ferme sur un appui ailleurs.
 */
@Composable
fun SizePicker(expanded: Boolean, current: TileSize, sizes: List<TileSize>, onPick: (TileSize) -> Unit, onDismiss: () -> Unit) {
    val metro = LocalMetro.current
    val pitch = 10.dp
    val dot = 6.dp
    // Même largeur pour chaque choix : les dessins de même largeur tombent l'un sous l'autre.
    val slot = maxOf(48.dp, pitch * sizes.maxOf { it.w } + 16.dp)
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, shape = RectangleShape, containerColor = metro.chrome) {
        sizes.groupBy { it.h }.values.forEach { row ->
            Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                row.forEach { size ->
                    val ink = if (size == current) metro.accent else metro.foreground
                    val sizeLabel = stringResource(R.string.tile_size, size.w, size.h)
                    Box(
                        Modifier
                            .clickable { onPick(size) }
                            .semantics { contentDescription = sizeLabel }
                            .width(slot)
                            .heightIn(min = 48.dp)
                            .padding(8.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Canvas(Modifier.size(pitch * size.w, pitch * size.h)) {
                            val step = pitch.toPx()
                            val r = dot.toPx() / 2
                            for (x in 0 until size.w) for (y in 0 until size.h) {
                                drawCircle(ink, r, Offset(step * x + step / 2, step * y + step / 2))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The circled right-arrow under the tiles that opens the app list. */
@Composable
fun AllAppsArrow(onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val color = LocalMetro.current.foreground
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .border(2.dp, color, CircleShape)
            .clickable(onClick = onClick),
    ) {
        Canvas(Modifier.fillMaxSize().padding(13.dp)) {
            val stroke = 2.dp.toPx()
            val midY = this.size.height / 2
            drawLine(color, Offset(0f, midY), Offset(this.size.width, midY), stroke, StrokeCap.Square)
            drawLine(color, Offset(this.size.width, midY), Offset(this.size.width - midY, 0f), stroke, StrokeCap.Square)
            drawLine(color, Offset(this.size.width, midY), Offset(this.size.width - midY, this.size.height), stroke, StrokeCap.Square)
        }
    }
}

/** Anneau qui se remplit pendant le maintien ; plein, lâcher la tuile crée le groupe. */
@Composable
fun GroupRing(progress: () -> Float, modifier: Modifier = Modifier) {
    val metro = LocalMetro.current
    Canvas(modifier.size(GroupRingSize)) {
        val stroke = 6.dp.toPx()
        val arc = Size(size.width - stroke * 2, size.height - stroke * 2)
        drawCircle(metro.background.copy(alpha = 0.6f))
        drawArc(metro.foreground, -90f, 360f * progress(), false, Offset(stroke, stroke), arc, style = Stroke(stroke))
    }
}

/** Bandeau en bas de Start, le temps de revenir sur un rangement. */
@Composable
fun UndoBar(message: String, onUndo: () -> Unit, modifier: Modifier = Modifier) {
    val metro = LocalMetro.current
    Row(
        modifier
            .fillMaxWidth()
            .background(metro.chrome)
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(message, Modifier.weight(1f), color = metro.foreground)
        TextButton(onClick = onUndo) { Text(stringResource(R.string.undo)) }
    }
}

@Composable
fun RenameDialog(initial: String, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.name_folder)) },
        text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true) },
        confirmButton = { TextButton(onClick = { onDone(text) }) { Text(stringResource(R.string.done)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        shape = RectangleShape,
    )
}
