package org.natak.nucleus.ui.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import org.natak.nucleus.ui.theme.NucleusColors

/**
 * Minimal markdown for the manual's Quick help, same subset as the web UI
 * (cli.js mdToHtml): paragraphs, "- " lists, "| a | b |" tables, ### subheads,
 * **bold**, `code`. Links keep their text only.
 */
private sealed interface MdBlock {
  data class Para(val text: String) : MdBlock

  data class Head(val text: String) : MdBlock

  data class Bullets(val items: List<String>) : MdBlock

  data class Table(val rows: List<List<String>>) : MdBlock
}

private fun parse(md: String): List<MdBlock> {
  val out = mutableListOf<MdBlock>()
  val para = mutableListOf<String>()
  var list: MutableList<String>? = null
  var table: MutableList<String>? = null
  fun flush() {
    if (para.isNotEmpty()) out += MdBlock.Para(para.joinToString(" "))
    list?.let { out += MdBlock.Bullets(it) }
    table?.let { t ->
      val rows = t.filterNot { Regex("""^\s*\|?\s*:?-+""").containsMatchIn(it) }
      out += MdBlock.Table(rows.map { r -> r.trim().removePrefix("|").removeSuffix("|").split("|").map { it.trim() } })
    }
    para.clear()
    list = null
    table = null
  }
  for (line in md.split("\n")) {
    if (line.isBlank()) {
      flush()
      continue
    }
    if (Regex("^#{3,} ").containsMatchIn(line)) {
      flush()
      out += MdBlock.Head(line.replace(Regex("^#+ "), ""))
      continue
    }
    if (Regex("""^\s*\|""").containsMatchIn(line)) {
      if (table == null) flush()
      (table ?: mutableListOf<String>().also { table = it }).add(line)
      continue
    }
    val li = Regex("""^\s*[-*] (.*)$""").find(line)
    if (li != null) {
      if (list == null) flush()
      (list ?: mutableListOf<String>().also { list = it }).add(li.groupValues[1])
      continue
    }
    val l = list
    if (l != null && Regex("""^\s+\S""").containsMatchIn(line)) {
      l[l.size - 1] = l.last() + " " + line.trim()
      continue
    }
    if (list != null || table != null) flush()
    para += line.trim()
  }
  flush()
  return out
}

/** **bold** and `code` spans; [text](url) -> text. */
private fun inline(t: String): AnnotatedString = buildAnnotatedString {
  val s = t.replace(Regex("""\[([^\]]+)\]\([^)]*\)"""), "$1")
  val token = Regex("""`([^`]+)`|\*\*([^*]+)\*\*""")
  var i = 0
  for (m in token.findAll(s)) {
    append(s.substring(i, m.range.first))
    if (m.groupValues[1].isNotEmpty()) {
      withStyle(SpanStyle(fontFamily = FontFamily.Monospace, color = NucleusColors.ok)) {
        append(m.groupValues[1])
      }
    } else {
      withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(m.groupValues[2]) }
    }
    i = m.range.last + 1
  }
  append(s.substring(i))
}

@Composable
fun MarkdownText(md: String, modifier: Modifier = Modifier) {
  val body = MaterialTheme.typography.bodyMedium
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
    for (b in parse(md)) {
      when (b) {
        is MdBlock.Para -> Text(inline(b.text), style = body)
        is MdBlock.Head -> Text(inline(b.text), style = body, fontWeight = FontWeight.Bold)
        is MdBlock.Bullets ->
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (li in b.items) {
              Row {
                Text("•", style = body, modifier = Modifier.width(16.dp))
                Text(inline(li), style = body)
              }
            }
          }
        is MdBlock.Table ->
          Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            b.rows.forEachIndexed { ri, cells ->
              Row {
                for (c in cells) {
                  Text(
                    inline(c),
                    style = body,
                    fontWeight = if (ri == 0) FontWeight.Bold else null,
                    modifier = Modifier.width(140.dp).padding(end = 8.dp, bottom = 4.dp),
                  )
                }
              }
            }
          }
      }
    }
  }
}
