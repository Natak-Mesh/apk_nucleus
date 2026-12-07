package org.natak.nucleus.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

/** Material 3 dark scheme built from the web dashboard's classic colours. */
private val ClassicScheme =
  darkColorScheme(
    primary = NucleusColors.accent,
    onPrimary = NucleusColors.onAccent,
    secondary = NucleusColors.accent,
    onSecondary = NucleusColors.onAccent,
    tertiary = NucleusColors.warn,
    background = NucleusColors.bg,
    onBackground = NucleusColors.text,
    surface = NucleusColors.bg,
    onSurface = NucleusColors.text,
    surfaceVariant = NucleusColors.card,
    onSurfaceVariant = NucleusColors.textDim,
    surfaceContainerLowest = NucleusColors.deep,
    surfaceContainerLow = NucleusColors.card,
    surfaceContainer = NucleusColors.card,
    surfaceContainerHigh = NucleusColors.card,
    surfaceContainerHighest = NucleusColors.card,
    outline = NucleusColors.border,
    outlineVariant = NucleusColors.border,
    error = NucleusColors.off,
  )

@Composable
fun NucleusTheme(content: @Composable () -> Unit) {
  MaterialTheme(colorScheme = ClassicScheme, typography = Typography, content = content)
}
