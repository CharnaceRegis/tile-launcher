package com.tilelauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tilelauncher.ui.theme.LocalMetro
import com.tilelauncher.ui.theme.accentInk

/** Bouton rectangulaire à bordure ; [filled] le remplit avec l'accent. */
@Composable
fun MetroButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, filled: Boolean = false) {
    val metro = LocalMetro.current
    Box(
        modifier
            .then(if (filled) Modifier.background(metro.accent) else Modifier)
            .border(2.dp, if (filled) metro.accent else metro.foreground)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        Text(text, fontSize = 17.sp, color = if (filled) accentInk(metro.accent) else metro.foreground)
    }
}
