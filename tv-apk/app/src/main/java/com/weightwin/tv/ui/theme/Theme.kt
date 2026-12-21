package com.weightwin.tv.ui.theme

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

val DarkBackground = Color(0xFF0A0A0F)
val GoldAccent = Color(0xFFF5C518)
val GreenAccent = Color(0xFF22E87A)

// BibimDeli brand palette
val BibimGreen = Color(0xFF0C5640)
val BibimOrange = Color(0xFFD64123)
val BibimBeige = Color(0xFFEFE2CF)

private val ColorScheme = darkColorScheme(
    primary = GoldAccent,
    secondary = GreenAccent,
    background = DarkBackground,
    surface = DarkBackground,
    onBackground = Color.White,
    onSurface = Color.White,
    onPrimary = Color.Black,
)

@Composable
fun WeightWinTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ColorScheme) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            content()
        }
    }
}
