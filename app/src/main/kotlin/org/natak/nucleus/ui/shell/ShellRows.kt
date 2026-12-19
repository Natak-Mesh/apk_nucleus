package org.natak.nucleus.ui.shell

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.natak.nucleus.ui.theme.NucleusColors

// One row per item type (web: cli.js render(), cli.css .row-*). Tap = ENTER.

@Composable
internal fun ItemRow(it: Item, vm: ShellViewModel) {
  when (it) {
    is Item.Content -> ContentView(it.blocks)
    is Item.Compose -> {} // pinned in the dock under the list
    is Item.Handset -> HandsetView(it.link)
    is Item.Nav ->
      RowBox(onClick = { vm.tapNav(it) }) {
        Text(it.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
          color = NucleusColors.text, modifier = Modifier.weight(1f))
        it.action?.let { a -> RowActionButton(a, vm) } ?: Text("›", color = NucleusColors.textDim)
      }
    is Item.Button ->
      RowBox(onClick = { vm.tapButton(it) }) {
        Text(it.label, style = MaterialTheme.typography.bodyLarge, color = NucleusColors.accent,
          modifier = Modifier.weight(1f))
        it.action?.let { a -> RowActionButton(a, vm) }
      }
    is Item.Select -> FieldRow(it.label, it.value, null) { vm.editField(it) }
    is Item.Num -> FieldRow(it.label, it.value?.toString() ?: "", null) { vm.editField(it) }
    is Item.Text -> FieldRow(it.label, it.value, it.placeholder) { vm.editField(it) }
  }
}

@Composable
private fun RowBox(onClick: () -> Unit, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = 52.dp)
        .clickable(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    content = content,
  )
  HorizontalDivider(color = NucleusColors.border)
}

/** web: fselect / fnum / ftext rows — indented label, value on the right. */
@Composable
private fun FieldRow(label: String, value: String, placeholder: String?, onClick: () -> Unit) {
  RowBox(onClick = onClick) {
    Text(label, style = MaterialTheme.typography.bodyLarge, color = NucleusColors.text,
      modifier = Modifier.weight(1f).padding(start = 22.dp))
    val empty = value.isEmpty()
    if (empty && placeholder != null) {
      // web: .val.placeholder — a bordered box so it reads as a paste target.
      Text(placeholder, style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic,
        color = NucleusColors.text,
        modifier = Modifier.widthIn(max = 220.dp).border(1.dp, NucleusColors.accent).padding(horizontal = 6.dp, vertical = 4.dp))
    } else {
      Text(if (empty) "—" else value, style = MaterialTheme.typography.bodyLarge, color = NucleusColors.text,
        textAlign = TextAlign.End, maxLines = 2, modifier = Modifier.widthIn(max = 220.dp))
    }
  }
}

/** web: .row-act (inline action) and its switch variants .sw-on/.sw-off/.sw-unknown. */
@Composable
private fun RowActionButton(a: RowAction, vm: ShellViewModel) {
  val (fill, fg, border) =
    when (a.sw) {
      Sw.On -> Triple(NucleusColors.ok, NucleusColors.onAccent, NucleusColors.ok)
      Sw.Off -> Triple(Color.Transparent, NucleusColors.off, NucleusColors.off)
      Sw.Unknown -> Triple(Color.Transparent, NucleusColors.warn, NucleusColors.warn)
      null -> Triple(Color.Transparent, NucleusColors.accent, NucleusColors.accent)
    }
  OutlinedButton(
    onClick = { vm.tapRowAction(a) },
    shape = RectangleShape,
    border = BorderStroke(1.dp, border),
    colors = ButtonDefaults.outlinedButtonColors(containerColor = fill, contentColor = fg),
    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
    modifier = Modifier.background(Color.Transparent),
  ) {
    Text(a.label.uppercase(), style = MaterialTheme.typography.labelLarge)
  }
}