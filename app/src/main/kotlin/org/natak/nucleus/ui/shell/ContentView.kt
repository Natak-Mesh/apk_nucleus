package org.natak.nucleus.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import org.natak.nucleus.ui.theme.NucleusColors

// Rendering of content blocks (cli.css .content, .kv, .hint, pre, .rf-alert).

internal fun color(c: C, base: Color = NucleusColors.text): Color =
  when (c) {
    C.Plain -> base
    C.Ok -> NucleusColors.ok
    C.Off -> NucleusColors.off
    C.Warn -> NucleusColors.warn
    C.Dim -> NucleusColors.textDim
  }

internal fun annotated(txt: Txt, base: Color): AnnotatedString = buildAnnotatedString {
  for (s in txt) {
    val style = SpanStyle(color = color(s.cls, base), fontWeight = if (s.bold) FontWeight.Bold else null)
    if (s.url != null) {
      val ls = TextLinkStyles(style.copy(textDecoration = TextDecoration.Underline, color = NucleusColors.accent))
      withLink(LinkAnnotation.Url(s.url, ls)) { append(s.text) }
    } else {
      withStyle(style) { append(s.text) }
    }
  }
}

@Composable
fun ContentView(blocks: List<Block>) {
  SelectionContainer {
    Column(
      modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 12.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      for (blk in blocks) BlockView(blk)
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlockView(blk: Block) {
  val body = MaterialTheme.typography.bodyMedium
  val small = MaterialTheme.typography.bodySmall
  when (blk) {
    is Block.Title ->
      Text(
        blk.text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = NucleusColors.textDim,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
      )
    is Block.Hint ->
      Text(annotated(blk.txt, NucleusColors.textDim), style = small, modifier = Modifier.padding(vertical = 2.dp))
    is Block.Line ->
      Text(annotated(blk.txt, color(blk.cls)), style = body, modifier = Modifier.padding(vertical = 2.dp))
    is Block.Alert ->
      Text(
        annotated(blk.txt, NucleusColors.warn),
        style = body,
        modifier =
          Modifier.fillMaxWidth()
            .padding(vertical = 6.dp)
            .background(NucleusColors.card)
            .border(1.dp, NucleusColors.warn)
            .padding(horizontal = 10.dp, vertical = 8.dp),
      )
    is Block.KV ->
      Row(modifier = Modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(blk.k, style = body, color = NucleusColors.textDim, modifier = Modifier.widthIn(min = 120.dp, max = 160.dp))
        Text(annotated(blk.v, color(blk.cls)), style = body)
      }
    is Block.Spans ->
      FlowRow(modifier = Modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (p in blk.parts) Text(annotated(p, NucleusColors.text), style = body)
      }
    is Block.Table -> TableView(blk)
    is Block.Pre ->
      Text(
        blk.text,
        style = small.copy(fontFamily = FontFamily.Monospace),
        color = NucleusColors.text,
        modifier =
          Modifier.fillMaxWidth()
            .padding(vertical = 4.dp)
            .background(NucleusColors.deep)
            .border(1.dp, NucleusColors.border)
            .padding(10.dp),
      )
    is Block.Qr -> QrView(blk.svg)
    is Block.Details -> {
      val open = blk.open()
      Text(
        (if (open) "▾ " else "▸ ") + blk.summary,
        style = body,
        color = NucleusColors.text,
        modifier = Modifier.fillMaxWidth().clickable { blk.onToggle(!open) }.padding(vertical = 8.dp),
      )
      if (open) for (i in blk.inner) BlockView(i)
    }
    is Block.Section ->
      Text(
        blk.text.uppercase(),
        style = body,
        fontWeight = FontWeight.Bold,
        color = NucleusColors.text,
        modifier = Modifier.fillMaxWidth().background(NucleusColors.card).padding(12.dp),
      )
    is Block.Dyn -> for (i in blk.render()) BlockView(i)
    is Block.Mesh -> MeshViewBlock(blk.view)
    is Block.Lora -> LoraViewBlock(blk.nodes)
  }
}