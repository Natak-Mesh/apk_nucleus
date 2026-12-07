package org.natak.nucleus.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Classic palette of the V3_OS web dashboard (nucleusd/web/cli.css :root).
 * The other web themes (htop, day, dark, night) come with the node page.
 */
object NucleusColors {
  val bg = Color(0xFF0C0C0C) // --bg-primary
  val card = Color(0xFF111111) // --bg-card
  val deep = Color(0xFF060606) // --bg-deep
  val border = Color(0xFF222222) // --border-color
  val text = Color(0xFFC8C8C8) // --text-primary
  val textDim = Color(0xFF6A6A6A) // --text-secondary
  val ok = Color(0xFF00FF88) // --ok
  val off = Color(0xFFFF4444) // --off
  val warn = Color(0xFFFFAA00) // --warn
  val accent = Color(0xFF00FF88) // --accent
  val onAccent = Color(0xFF05120B) // --on-accent
}
