package org.natak.nucleus.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** One web dashboard theme (nucleusd/web/cli.css :root / [data-theme]). */
data class Palette(
  val bg: Color, // --bg-primary
  val card: Color, // --bg-card
  val deep: Color, // --bg-deep
  val border: Color, // --border-color
  val text: Color, // --text-primary
  val textDim: Color, // --text-secondary
  val ok: Color, // --ok
  val off: Color, // --off
  val warn: Color, // --warn
  val accent: Color, // --accent
  val onAccent: Color, // --on-accent
  val light: Boolean = false,
)

/** web: THEMES (app.js) — same names, same order, colours from cli.css. */
val THEMES: Map<String, Palette> =
  linkedMapOf(
    "classic" to
      Palette(
        Color(0xFF0C0C0C), Color(0xFF111111), Color(0xFF060606), Color(0xFF222222),
        Color(0xFFC8C8C8), Color(0xFF6A6A6A), Color(0xFF00FF88), Color(0xFFFF4444),
        Color(0xFFFFAA00), Color(0xFF00FF88), Color(0xFF05120B),
      ),
    "htop" to
      Palette(
        Color(0xFF000000), Color(0xFF000000), Color(0xFF000000), Color(0xFF1C1C1C),
        Color(0xFFCDCDCD), Color(0xFF8A8A8A), Color(0xFF5FD75F), Color(0xFFFF5F5F),
        Color(0xFFFFD75F), Color(0xFF5FD7D7), Color(0xFF000000),
      ),
    "day" to
      Palette(
        Color(0xFFFFFFFF), Color(0xFFF0F0F0), Color(0xFFECECEC), Color(0xFFC8C8C8),
        Color(0xFF111111), Color(0xFF454545), Color(0xFF005A26), Color(0xFFA0000A),
        Color(0xFF704600), Color(0xFF0040A8), Color(0xFFFFFFFF), light = true,
      ),
    "dark" to
      Palette(
        Color(0xFF121212), Color(0xFF1E1E1E), Color(0xFF0C0C0C), Color(0xFF333333),
        Color(0xFFDEDEDE), Color(0xFFB0B0B0), Color(0xFF81C995), Color(0xFFF49C94),
        Color(0xFFFDD663), Color(0xFF8AB4F8), Color(0xFF121212),
      ),
    "night" to
      Palette(
        Color(0xFF000000), Color(0xFF140000), Color(0xFF000000), Color(0xFF3A0000),
        Color(0xFFFF3A20), Color(0xFFE8261A), Color(0xFFFF3A20), Color(0xFFFF6A30),
        Color(0xFFFF8C3A), Color(0xFFFF3A20), Color(0xFF000000),
      ),
  )

/**
 * Current palette. Snapshot state, so every composable reading a colour
 * recomposes when the theme changes (web: setTheme -> [data-theme]).
 */
object NucleusColors {
  var themeName by mutableStateOf("classic")
    private set

  val palette: Palette
    get() = THEMES[themeName] ?: THEMES.getValue("classic")

  fun setTheme(name: String) {
    themeName = if (name in THEMES) name else "classic"
  }

  val bg get() = palette.bg
  val card get() = palette.card
  val deep get() = palette.deep
  val border get() = palette.border
  val text get() = palette.text
  val textDim get() = palette.textDim
  val ok get() = palette.ok
  val off get() = palette.off
  val warn get() = palette.warn
  val accent get() = palette.accent
  val onAccent get() = palette.onAccent
}
