/*
 * Copyright 2026 Morphe Wear Contributors.
 * Standalone Wear OS app for Morphe (GPL-3.0).
 */

package app.morphe.wear.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.MaterialTheme

private val MorpheWearColors = Colors(
    primary = Color(0xFF7AA2F7),
    primaryVariant = Color(0xFF3D59A1),
    secondary = Color(0xFF9ECE6A),
    secondaryVariant = Color(0xFF73DACA),
    background = Color.Black,
    surface = Color(0xFF1A1E2E),
    error = Color(0xFFF7768E),
    onPrimary = Color(0xFF0F1320),
    onSecondary = Color(0xFF0F1320),
    onBackground = Color(0xFFE6ECFF),
    onSurface = Color(0xFFE6ECFF),
    onSurfaceVariant = Color(0xFFA9B1D6),
    onError = Color(0xFF0F1320)
)

@Composable
fun MorpheWearTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colors = MorpheWearColors,
        content = content
    )
}
