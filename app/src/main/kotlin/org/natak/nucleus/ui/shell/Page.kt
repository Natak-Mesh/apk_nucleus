package org.natak.nucleus.ui.shell

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Job
import org.natak.nucleus.data.Prefs
import org.natak.nucleus.net.NodeApi
import org.natak.nucleus.net.VoiceLink

/**
 * One dashboard page, mirroring an entry of `const PAGES` in V3_OS
 * nucleusd/web/app.js: title, help key (manual page, optionally "#<section>"),
 * dynamic refresh interval (ms), stickBottom (chat logs), onEnter/onLeave
 * (open/close WebSockets) and a build() that returns the item model.
 */
class PageDef(
  val key: String,
  val title: String,
  val help: String,
  val dynamic: Long? = null,
  val stickBottom: Boolean = false,
  val onEnter: ((Shell) -> Unit)? = null,
  val onLeave: ((Shell) -> Unit)? = null,
  /** App-only: the app went to / came back from the background on this page. */
  val onPause: ((Shell) -> Unit)? = null,
  val onResume: ((Shell) -> Unit)? = null,
  val build: suspend (PageCtx) -> List<Item>,
)

/** What a page's build() gets: the API, local storage, nav params, the shell. */
class PageCtx(val api: NodeApi, val prefs: Prefs, val params: Any?, val shell: Shell)

/** An action run from a row (web: onEnter(S) / action.onRun(S)). */
typealias Action = suspend (Shell) -> Unit

/**
 * Shell helpers handed to page actions (web: cli.js `S`, plus the browser
 * built-ins the actions use: confirm(), prompt(), window.open, downloads).
 */
interface Shell {
  val api: NodeApi
  val prefs: Prefs

  /** web: S.msg(text, ok) — the status line under the page title. */
  fun msg(text: String, ok: Boolean = true)

  /** Current status line (web reads #shell-msg back in joinPeer). */
  val msgNow: Msg?

  /** web: S.reload() — rebuild the current page (refused while editing). */
  suspend fun reload()

  /** web: S.go(pageKey, params) */
  fun go(key: String, params: Any? = null)

  /** web: S.back() */
  fun back()

  /** web: confirm(text) */
  suspend fun confirm(text: String): Boolean

  /** web: prompt(text, initial) — null when cancelled. */
  suspend fun prompt(text: String, initial: String): String?

  /** web: window.open(url) / <a href> — opens the phone's browser. */
  fun openUrl(url: String)

  /** web: <a download> — saves into the phone's Downloads; returns where. */
  suspend fun saveDownload(name: String, bytes: ByteArray): String

  /** Background work that outlives the page (web: setTimeout / un-awaited promises). */
  fun launch(block: suspend () -> Unit): Job
}

/** Optional inline button at a row's right end (web: it.action {label, cls, onRun}). */
class RowAction(val label: String, val sw: Sw? = null, val onRun: Action)

/** ON/OFF switch variant of a row action (web: sw-on / sw-off / sw-unknown). */
enum class Sw { On, Off, Unknown }

/**
 * Item types the shell renders (web: nav / button / fselect / fnum / ftext /
 * content / compose). Field values are snapshot state so an edit shows at once
 * without rebuilding the page (web: it.value = v; render()).
 */
sealed interface Item {
  /** Selectable row that opens another page (or runs onEnter, e.g. to pass params). */
  class Nav(
    val label: String,
    val to: String? = null,
    val params: Any? = null,
    val onEnter: Action? = null,
    val action: RowAction? = null,
  ) : Item

  /** Selectable row that runs an action. */
  class Button(val label: String, val action: RowAction? = null, val onEnter: Action?) : Item

  /** web: fselect — pick one of `options`. */
  class Select(
    val label: String,
    val options: List<String>,
    value: String,
    val onChange: (String) -> Unit,
  ) : Item {
    var value by mutableStateOf(value)
  }

  /** web: fnum — integer within min..max. */
  class Num(
    val label: String,
    value: Int?,
    val min: Int? = null,
    val max: Int? = null,
    val onChange: (Int) -> Unit,
  ) : Item {
    var value by mutableStateOf(value)
  }

  /** web: ftext — free text (max length, placeholder). */
  class Text(
    val label: String,
    value: String,
    val max: Int? = null,
    val placeholder: String? = null,
    val onChange: (String) -> Unit,
  ) : Item {
    var value by mutableStateOf(value)
  }

  /** Static, non-selectable content (web: raw html). */
  class Content(val blocks: List<Block>) : Item

  /** web: compose — message box + Send pinned under the page. */
  class Compose(
    val value: String,
    val max: Int? = null,
    val placeholder: String = "",
    val sendLabel: String = "Send",
    val onChange: (String) -> Unit,
    val onSubmit: suspend (Shell, String) -> Unit,
  ) : Item

  /**
   * App-only: the soft-PTT handset (web: voice.html — hold-to-talk can't be
   * expressed as tap rows). Renders live from the link's state (HandsetView.kt).
   */
  class Handset(val link: VoiceLink) : Item
}
