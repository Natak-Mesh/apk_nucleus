package org.natak.nucleus.ui.shell

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.natak.nucleus.NucleusApp
import org.natak.nucleus.ui.pages.Pages

/** Header value colour class (web: #hdr .v / .up / .down / .warn). */
enum class Cls { Plain, Up, Down, Warn }

data class Header(
  val node: String = "—",
  val ip: String = "—",
  val mesh: String = "—",
  val meshCls: Cls = Cls.Plain,
)

/** Help panel content: null while loading (web: "loading help…"). */
sealed interface HelpText {
  data class Markdown(val md: String) : HelpText

  data object NotInstalled : HelpText
}

/** Status line under the page title (web: S.msg(text, ok)). */
data class Msg(val text: String, val ok: Boolean)

data class ShellState(
  val page: PageDef,
  val items: List<Item> = emptyList(),
  val loading: Boolean = true,
  val error: String? = null,
  val helpOpen: Boolean = false,
  val help: HelpText? = null,
  val msg: Msg? = null,
  val header: Header = Header(),
  val canGoBack: Boolean = false,
)

/**
 * The dashboard shell (web: nucleusd/web/cli.js): page stack, page build +
 * dynamic refresh, the 5 s status header, the ? help panel and the status
 * message line. Split over ShellViewModel*.kt files.
 */
class ShellViewModel(app: Application) : AndroidViewModel(app) {
  internal val nucleus = app as NucleusApp
  internal val api = nucleus.api
  internal val prefs = nucleus.prefs

  internal val _ui = MutableStateFlow(ShellState(page = Pages["home"]!!))
  val ui: StateFlow<ShellState> = _ui

  internal val stack = ArrayDeque<String>()
  internal var params: Any? = null
  internal val helpCache = mutableMapOf<String, HelpText>()

  internal var visible = false
  internal var buildJob: Job? = null
  internal var pageTimer: Job? = null
  internal var headerTimer: Job? = null

  init {
    // A different node (new Wi-Fi gateway): re-read hostname and rebuild.
    viewModelScope.launch {
      nucleus.link.state
        .map { it.gateway }
        .distinctUntilChanged()
        .drop(1)
        .collect {
          helpCache.clear()
          _ui.update { it.copy(header = Header()) }
          if (visible) {
            startHeader()
            build(isRefresh = false)
          }
        }
    }
  }

  // ── Lifecycle (only poll the node while the app is on screen) ──
  fun resume() {
    visible = true
    startHeader()
    build(isRefresh = false)
    startTimer()
  }

  fun pause() {
    visible = false
    headerTimer?.cancel()
    stopTimer()
  }

  // ── Navigation (web: go / back) ─────────────────────────────────
  fun go(key: String, params: Any? = null, push: Boolean = true) {
    val page = Pages[key] ?: return
    val cur = _ui.value.page.key
    if (push && key != cur) stack.addLast(cur)
    this.params = params
    _ui.update {
      it.copy(
        page = page,
        items = emptyList(),
        loading = true,
        error = null,
        helpOpen = false,
        help = null,
        msg = null,
        canGoBack = stack.isNotEmpty(),
      )
    }
    stopTimer()
    build(isRefresh = false)
    startTimer()
  }

  /** System Back: close help first, then pop the page stack. */
  fun back() {
    if (_ui.value.helpOpen) {
      _ui.update { it.copy(helpOpen = false, canGoBack = stack.isNotEmpty()) }
      return
    }
    go(stack.removeLastOrNull() ?: "home", push = false)
  }

  fun msg(text: String, ok: Boolean = true) {
    _ui.update { it.copy(msg = if (text.isEmpty()) null else Msg(text, ok)) }
  }
}
