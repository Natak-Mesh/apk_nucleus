package org.natak.nucleus.ui.shell

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.natak.nucleus.ui.theme.NucleusColors

/**
 * web: .content table. Column widths follow content length (like an
 * auto-layout html table); text wraps inside a cell.
 */
@Composable
internal fun TableView(t: Block.Table) {
  val small = MaterialTheme.typography.bodySmall
  val cols = maxOf(t.head?.size ?: 0, t.rows.maxOfOrNull { r -> r.sumOf { it.colspan } } ?: 0)
  if (cols == 0) return
  val weights = FloatArray(cols) { 1f }
  t.head?.forEachIndexed { i, h -> weights[i] = maxOf(weights[i], h.length.toFloat()) }
  for (r in t.rows) {
    var c = 0
    for (cl in r) {
      if (cl.colspan == 1 && c < cols) {
        val len = cl.lines.maxOfOrNull { l -> l.sumOf { it.text.length } } ?: 0
        weights[c] = maxOf(weights[c], len.toFloat())
      }
      c += cl.colspan
    }
  }
  for (i in weights.indices) weights[i] = weights[i].coerceIn(3f, 28f)
  Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
    t.head?.let { h ->
      Row(Modifier.fillMaxWidth()) {
        h.forEachIndexed { i, s ->
          Text(
            s,
            style = small,
            color = if (t.boldHead) NucleusColors.text else NucleusColors.textDim,
            fontWeight = if (t.boldHead) FontWeight.Bold else null,
            modifier = Modifier.weight(weights[i]).padding(horizontal = 4.dp, vertical = 6.dp),
          )
        }
      }
      HorizontalDivider(color = NucleusColors.border)
    }
    for (r in t.rows) {
      Row(Modifier.fillMaxWidth()) {
        var c = 0
        for (cl in r) {
          var w = 0f
          for (k in c until minOf(cols, c + cl.colspan)) w += weights[k]
          c += cl.colspan
          Column(Modifier.weight(maxOf(w, 1f)).padding(horizontal = 4.dp, vertical = 6.dp)) {
            for (line in cl.lines) Text(annotated(line, color(cl.cls)), style = small)
          }
        }
        // Pad short rows so columns stay aligned.
        if (c < cols) {
          var w = 0f
          for (k in c until cols) w += weights[k]
          Column(Modifier.weight(w)) {}
        }
      }
      HorizontalDivider(color = NucleusColors.border)
    }
  }
}