package org.natak.nucleus.ui.shell

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.natak.nucleus.ui.theme.NucleusColors

/**
 * web: <div class="qr">${svg}</div>. The node's QR SVG (GET
 * /api/v1/meshtastic/config/qr) is one <path> of "Mx,yHx2Vy2Hxz" squares in a
 * viewBox, so it is drawn directly — no SVG library.
 */
@Composable
internal fun QrView(svg: String) {
  val vb = Regex("""viewBox="([\d.]+) ([\d.]+) ([\d.]+) ([\d.]+)"""").find(svg)?.groupValues
  val total = vb?.get(3)?.toFloatOrNull() ?: return
  val rects =
    Regex("""M([\d.]+),([\d.]+)H([\d.]+)V([\d.]+)""")
      .findAll(svg)
      .map { m ->
        val (x, y, x2, y2) = m.destructured
        floatArrayOf(x.toFloat(), y.toFloat(), x2.toFloat(), y2.toFloat())
      }
      .toList()
  val night = NucleusColors.themeName == "night"
  Column(modifier = Modifier.padding(vertical = 8.dp).background(Color.White).padding(8.dp)) {
    Canvas(Modifier.size(200.dp)) {
      val k = size.width / total
      for (r in rects) {
        drawRect(Color.Black, Offset(r[0] * k, r[1] * k), Size((r[2] - r[0]) * k, (r[3] - r[1]) * k))
      }
      // web: [data-theme="night"] .qr { filter: brightness(.45) }
      if (night) drawRect(Color.Black.copy(alpha = 0.55f))
    }
  }
}