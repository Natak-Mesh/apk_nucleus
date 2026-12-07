package org.natak.nucleus.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

/** Material 3 scheme built from one web dashboard theme palette. */
private fun scheme(p: Palette): ColorScheme {
  val base = if (p.light) lightColorScheme() else darkColorScheme()
  return base.copy(
    primary = p.accent,
    onPrimary = p.onAccent,
    secondary = p.accent,
    onSecondary = p.onAccent,
    tertiary = p.warn,
    background = p.bg,
    onBackground = p.text,
    surface = p.bg,
    onSurface = p.text,
    surfaceVariant = p.card,
    onSurfaceVariant = p.textDim,
    surfaceContainerLowest = p.deep,
    surfaceContainerLow = p.card,
    surfaceContainer = p.card,
    surfaceContainerHigh = p.card,
    surfaceContainerHighest = p.card,
    outline = p.border,
    outlineVariant = p.border,
    error = p.off,
  )
}

@Composable
fun NucleusTheme(content: @Composable () -> Unit) {
  MaterialTheme(colorScheme = scheme(NucleusColors.palette), typography = Typography, content = content)
}
