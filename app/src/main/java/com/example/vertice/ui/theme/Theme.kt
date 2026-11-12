package com.example.vertice.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val VerticeColorScheme = darkColorScheme(
    primary = VerticeGold,
    onPrimary = VerticeBlack,
    primaryContainer = VerticeAccent,
    onPrimaryContainer = VerticeText,
    secondary = VerticeGold,
    onSecondary = VerticeBlack,
    background = VerticeBlack,
    onBackground = VerticeText,
    surface = VerticeCard,
    onSurface = VerticeText,
    onSurfaceVariant = VerticeSecondary,
    outline = VerticeBorder
)

@Composable
fun VERTICETheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = VerticeColorScheme, typography = Typography, content = content)
}
