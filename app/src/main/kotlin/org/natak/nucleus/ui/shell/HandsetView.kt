package org.natak.nucleus.ui.shell

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.natak.nucleus.net.VoiceLink
import org.natak.nucleus.ui.theme.NucleusColors

/**
 * The soft-PTT handset (web: nucleusd/web/voice.html): link status, TALK
 * (press & hold), transport + channel picks, who is talking.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HandsetView(link: VoiceLink) {
  val s by link.state.collectAsStateWithLifecycle()
  val ctx = LocalContext.current
  // The mic permission is asked on the first TALK press (web: getUserMedia prompt).
  val askMic =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
      link.banner(if (ok) "Microphone allowed: press & hold TALK" else "Microphone permission denied")
    }
  val hasMic = {
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
  }
  // Never leave the mic open if the view goes away mid-press.
  DisposableEffect(link) { onDispose { link.pttUp() } }

  Column(modifier = Modifier.fillMaxWidth()) {
    // web: #hdr — node · headset · link
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      Kv("node", s.nodeId ?: "—", NucleusColors.text)
      Kv(
        "headset",
        when (s.hardware) {
          null -> "—"
          true -> "attached"
          false -> "phone only"
        },
        if (s.hardware == true) NucleusColors.ok else NucleusColors.text,
      )
      Kv("link", if (s.linkUp) "up" else "down", if (s.linkUp) NucleusColors.ok else NucleusColors.off)
    }
    s.wrongPtt?.let {
      WarnBox("⚠ Unsupported PTT device: $it — this model cannot hold-to-talk. Plug in a supported PTT.")
    }
    s.banner?.let { WarnBox(it) }

    PttButton(
      enabled = s.linkUp,
      talking = s.talking,
      onDown = { if (hasMic()) link.pttDown() else askMic.launch(Manifest.permission.RECORD_AUDIO) },
      onUp = { link.pttUp() },
    )
    Text(
      "Press & hold to talk",
      style = MaterialTheme.typography.bodySmall,
      color = NucleusColors.textDim,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
    )

    SectionTitle("Transport")
    Pick("IP Mesh (streaming)", s.transport == "ip", s.linkUp && !s.talking) { link.setTransport("ip") }
    Pick("LoRa (streaming)", s.transport == "stream", s.linkUp && !s.talking && s.streamOk) {
      link.setTransport("stream")
    }

    SectionTitle("Channel")
    val chs = s.channels
    when {
      chs == null -> Hint(if (s.linkUp) "Loading channels…" else "Connecting…")
      chs.isEmpty() -> Hint("No channels")
      else -> chs.forEach { (n, label) -> Pick("$n: $label", n == s.channel, s.linkUp) { link.selectChannel(n) } }
    }

    SectionTitle("Receiving")
    if (s.talkers.isEmpty()) {
      Hint("No one talking")
    } else {
      FlowRow(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        s.talkers.forEach {
          Text(
            it,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = NucleusColors.onAccent,
            modifier =
              Modifier.background(NucleusColors.ok, RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }
    }
  }
}

/** web: .ptt-btn — round, press & hold; red while talking. */
@Composable
private fun PttButton(enabled: Boolean, talking: Boolean, onDown: () -> Unit, onUp: () -> Unit) {
  val down by rememberUpdatedState(onDown)
  val up by rememberUpdatedState(onUp)
  Box(modifier = Modifier.fillMaxWidth().padding(top = 20.dp), contentAlignment = Alignment.Center) {
    Box(
      modifier =
        Modifier.size(200.dp)
          .scale(if (talking) 0.97f else 1f)
          .alpha(if (enabled) 1f else 0.4f)
          .background(if (talking) NucleusColors.off else NucleusColors.card, CircleShape)
          .border(4.dp, if (talking) NucleusColors.text else NucleusColors.border, CircleShape)
          .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            // Hold = talk until the finger lifts (web: touchstart / touchend).
            // Every move is consumed so the page list can't take it as a scroll.
            awaitEachGesture {
              awaitFirstDown().consume()
              down()
              try {
                do {
                  val ev = awaitPointerEvent()
                  ev.changes.forEach { it.consume() }
                } while (ev.changes.any { it.pressed })
              } finally {
                up()
              }
            }
          },
      contentAlignment = Alignment.Center,
    ) {
      Text(
        if (talking) "TALKING" else "TALK",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = NucleusColors.text,
      )
    }
  }
}

@Composable
private fun Kv(k: String, v: String, color: Color) {
  Column {
    Text(k, style = MaterialTheme.typography.labelSmall, color = NucleusColors.textDim)
    Text(v, style = MaterialTheme.typography.bodyMedium, color = color, maxLines = 1)
  }
}

/** web: .warn-box */
@Composable
private fun WarnBox(text: String) {
  Text(
    text,
    style = MaterialTheme.typography.bodyMedium,
    color = NucleusColors.text,
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 4.dp)
        .border(1.dp, NucleusColors.warn, RoundedCornerShape(6.dp))
        .padding(horizontal = 12.dp, vertical = 8.dp),
  )
}

/** web: .page-title */
@Composable
private fun SectionTitle(text: String) {
  Text(
    text.uppercase(),
    style = MaterialTheme.typography.labelMedium,
    color = NucleusColors.textDim,
    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
  )
}

@Composable
private fun Hint(text: String) {
  Text(
    text,
    style = MaterialTheme.typography.bodySmall,
    color = NucleusColors.textDim,
    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
  )
}

/** web: .pick / .pick.active — tappable rows for transport + channel. */
@Composable
private fun Pick(label: String, active: Boolean, enabled: Boolean, onClick: () -> Unit) {
  val fg = if (active) NucleusColors.onAccent else NucleusColors.text
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = 48.dp)
        .alpha(if (enabled || active) 1f else 0.4f)
        .background(if (active) NucleusColors.accent else Color.Transparent)
        .clickable(enabled = enabled && !active, onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(if (active) ">" else "", color = fg, modifier = Modifier.width(18.dp))
    Text(label, style = MaterialTheme.typography.bodyLarge, color = fg)
  }
  HorizontalDivider(color = NucleusColors.border)
}
