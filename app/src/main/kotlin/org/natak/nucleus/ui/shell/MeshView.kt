package org.natak.nucleus.ui.shell

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.natak.nucleus.ui.theme.NucleusColors

// Drawing for the app-only monitor view (data model + thresholds in MeshModel.kt).

/** Peers (one card each: a row per radio link, next-hop routes nested under it), unmatched, lost. */
@Composable
internal fun MeshViewBlock(v: MeshState) {
  val small = MaterialTheme.typography.bodySmall
  Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    for (p in v.peers) PeerCard(p)
    if (v.unmatched.isNotEmpty()) {
      SubHead("Unmatched routes")
      for (u in v.unmatched) {
        Text(
          annotated(tx(b(u.node), "  ${u.via} · ${u.radio} · cost ${u.cost} · seen —"), NucleusColors.warn),
          style = small,
        )
      }
    }
    if (v.lost.isNotEmpty()) {
      SubHead("Lost")
      for (l in v.lost) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(l.node, style = small, color = NucleusColors.textDim)
          Text("lost ${l.ago}", style = small, color = NucleusColors.warn)
        }
      }
    }
  }
}

@Composable
private fun SubHead(s: String) {
  Text(
    s.uppercase(),
    style = MaterialTheme.typography.labelSmall,
    color = NucleusColors.textDim,
    modifier = Modifier.padding(top = 6.dp),
  )
}

@Composable
private fun PeerCard(p: MeshPeer) {
  val small = MaterialTheme.typography.bodySmall
  Column(
    Modifier.fillMaxWidth()
      .background(NucleusColors.card)
      .border(1.dp, NucleusColors.border)
      .padding(horizontal = 10.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        p.node,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Bold,
        color = NucleusColors.text,
        modifier = Modifier.weight(1f),
      )
      Text(p.route, style = small, color = color(p.routeCls), textAlign = TextAlign.End)
    }
    for (l in p.links) {
      LinkRow(l)
      l.routes.forEachIndexed { i, r -> RouteRow(r, last = i == l.routes.lastIndex) }
    }
  }
}

/** radio · link bar + % · signal bars + dBm · seen · ● in use */
@Composable
private fun LinkRow(l: MeshLink) {
  val small = MaterialTheme.typography.bodySmall
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(l.radio, style = small, color = NucleusColors.textDim, modifier = Modifier.width(40.dp))
    PctBar(l.linkPct, Modifier.width(44.dp).height(8.dp))
    Text(
      l.linkPct?.let { "$it%" } ?: "—",
      style = small,
      color = color(linkCls(l.linkPct)),
      modifier = Modifier.width(34.dp),
    )
    Bars(signalLevel(l.signalDbm), Modifier.size(16.dp, 12.dp))
    Text(l.signalDbm?.let { "$it dBm" } ?: "—", style = small, color = NucleusColors.text, modifier = Modifier.width(56.dp))
    Text(l.seen, style = small, color = NucleusColors.text, modifier = Modifier.weight(1f))
    if (l.inUse) Text("● in use", style = small, color = NucleusColors.ok)
  }
}

@Composable
private fun RouteRow(r: MeshRoute, last: Boolean) {
  val small = MaterialTheme.typography.bodySmall
  Row(Modifier.padding(start = 16.dp)) {
    Text(
      if (last) "└─ " else "├─ ",
      style = small.copy(fontFamily = FontFamily.Monospace),
      color = NucleusColors.textDim,
    )
    Text(annotated(tx(b(r.node), "  cost ${r.cost} · seen ${r.seen}"), NucleusColors.text), style = small)
  }
}

/** Horizontal fill bar for 0..100 (empty track when unknown). */
@Composable
private fun PctBar(pct: Int?, modifier: Modifier) {
  val track = NucleusColors.border
  val fill = color(linkCls(pct))
  Canvas(modifier) {
    drawRect(track)
    if (pct != null) drawRect(fill, size = Size(size.width * pct.coerceIn(0, 100) / 100f, size.height))
  }
}

/** Four rising bars, the first [level] filled (0 = unknown, all empty). */
@Composable
private fun Bars(level: Int, modifier: Modifier) {
  val on = color(levelCls(level))
  val off = NucleusColors.border
  Canvas(modifier) {
    val n = 4
    val gap = 1.dp.toPx()
    val w = (size.width - gap * (n - 1)) / n
    for (i in 0 until n) {
      val h = size.height * (i + 1) / n
      drawRect(if (i < level) on else off, topLeft = Offset(i * (w + gap), size.height - h), size = Size(w, h))
    }
  }
}

/** web: Meshtastic Nodes table (Node, Heard, SNR, Hops) with a heard dot and SNR bars. */
@Composable
internal fun LoraViewBlock(nodes: List<LoraNode>) {
  val small = MaterialTheme.typography.bodySmall
  val dim = NucleusColors.textDim
  Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      Text("Node", style = small, color = dim, modifier = Modifier.weight(1f).padding(start = 14.dp))
      Text("Heard", style = small, color = dim, modifier = Modifier.width(44.dp))
      Text("SNR", style = small, color = dim, modifier = Modifier.width(72.dp))
      Text("Hops", style = small, color = dim, modifier = Modifier.width(36.dp))
    }
    HorizontalDivider(color = NucleusColors.border)
    for (n in nodes) {
      val heard = if (n.recent) NucleusColors.ok else NucleusColors.warn
      Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Canvas(Modifier.size(8.dp)) { drawCircle(heard) }
        Text(n.name, style = small, color = NucleusColors.text, modifier = Modifier.weight(1f))
        Text(n.heard, style = small, color = heard, modifier = Modifier.width(44.dp))
        Row(
          Modifier.width(72.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Bars(snrLevel(n.snr), Modifier.size(16.dp, 12.dp))
          Text(n.snrText, style = small, color = NucleusColors.text)
        }
        Text(n.hops, style = small, color = NucleusColors.text, modifier = Modifier.width(36.dp))
      }
      HorizontalDivider(color = NucleusColors.border)
    }
  }
}

