package org.natak.nucleus.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.natak.nucleus.ui.theme.NucleusColors

/** The dashboard shell: header, page title, help, status line, item list. */
@Composable
fun ShellScreen(vm: ShellViewModel = viewModel()) {
  val s by vm.ui.collectAsStateWithLifecycle()

  // Poll the node only while the app is on screen.
  LifecycleResumeEffect(vm) {
    vm.resume()
    onPauseOrDispose { vm.pause() }
  }
  // System Back = web BACK (closes help, then pops the page stack).
  BackHandler(enabled = s.canGoBack) { vm.back() }

  val listState = rememberLazyListState()
  StickBottom(s, listState)
  val compose = s.items.firstNotNullOfOrNull { it as? Item.Compose }

  Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
    HeaderBar(s.header, onHelp = vm::toggleHelp)
    Text(
      s.page.title,
      style = MaterialTheme.typography.titleLarge,
      color = NucleusColors.accent,
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
    )
    if (s.loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().weight(1f)) {
      if (s.helpOpen) item { HelpPanel(s.help) }
      s.msg?.let { m ->
        item {
          Text(
            m.text,
            color = if (m.ok) NucleusColors.ok else NucleusColors.off,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
          )
        }
      }
      s.error?.let { e ->
        item {
          Text(e, color = NucleusColors.off, modifier = Modifier.padding(16.dp))
        }
      }
      itemsIndexed(s.items) { _, item -> ItemRow(item, vm) }
    }
    if (compose != null) ComposeDock(s.page.key, compose, vm)
  }

  s.editing?.let { FieldEditor(it, vm) }
  s.dialog?.let { ShellDialog(it) }
}

/**
 * Log pages (web: stickBottom) keep the newest line in view: after a rebuild,
 * jump to the bottom if the list was parked there, or on page entry / send
 * (stickJump); otherwise leave the scroll where the operator put it. Also
 * re-pin when the list viewport shrinks (keyboard opening) while at the bottom.
 */
@Composable
private fun StickBottom(s: ShellState, listState: LazyListState) {
  if (!s.page.stickBottom) return
  var pinned by remember(s.page.key) { mutableStateOf(true) }
  var handledJump by remember(s.page.key) { mutableIntStateOf(-1) }
  LaunchedEffect(listState, s.page.key) {
    snapshotFlow { listState.isScrollInProgress to listState.canScrollForward }
      .collect { (scrolling, canFwd) -> if (scrolling) pinned = !canFwd }
  }
  LaunchedEffect(listState, s.page.key) {
    snapshotFlow { listState.layoutInfo.viewportSize.height }
      .collect {
        val total = listState.layoutInfo.totalItemsCount
        if (pinned && total > 0) listState.scrollToItem(total - 1)
      }
  }
  LaunchedEffect(s.items, s.stickJump) {
    val total = listState.layoutInfo.totalItemsCount
    if (s.items.isEmpty() || total == 0) return@LaunchedEffect
    if (handledJump != s.stickJump || pinned) {
      handledJump = s.stickJump
      listState.scrollToItem(total - 1)
      pinned = true
    }
  }
}

/** web: #hdr — node · ip · mesh · ? */
@Composable
private fun HeaderBar(h: Header, onHelp: () -> Unit) {
  Surface(color = NucleusColors.card) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      KV("node", h.node, NucleusColors.text, Modifier.weight(1.4f))
      KV("ip", h.ip, NucleusColors.text, Modifier.weight(1.1f))
      val meshColor =
        when (h.meshCls) {
          Cls.Up -> NucleusColors.ok
          Cls.Down -> NucleusColors.off
          Cls.Warn -> NucleusColors.warn
          Cls.Plain -> NucleusColors.text
        }
      KV("mesh", h.mesh, meshColor, Modifier.weight(1f))
      IconButton(onClick = onHelp) {
        Text("?", style = MaterialTheme.typography.titleLarge, color = NucleusColors.accent)
      }
    }
  }
}

@Composable
private fun KV(k: String, v: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
  Column(modifier = modifier) {
    Text(k, style = MaterialTheme.typography.labelSmall, color = NucleusColors.textDim)
    Text(v, style = MaterialTheme.typography.bodyMedium, color = color, maxLines = 1)
  }
}

@Composable
private fun HelpPanel(h: HelpText?) {
  Surface(
    color = NucleusColors.deep,
    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
    shape = MaterialTheme.shapes.small,
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      when (h) {
        null -> Text("loading help…", color = NucleusColors.off)
        HelpText.NotInstalled ->
          Text("help not installed for this page (run install.sh)", color = NucleusColors.off)
        is HelpText.Markdown -> MarkdownText(h.md)
      }
    }
  }
}


