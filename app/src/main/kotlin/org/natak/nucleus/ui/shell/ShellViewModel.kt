package org.natak.nucleus.ui.shell

import android.app.Application
import android.content.ContentValues
import android.content.Intent
import android.provider.MediaStore
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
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

/** Browser dialogs the actions use (web: confirm() / prompt()). */
sealed interface Dialog {
  class Confirm(val text: String, val result: CompletableDeferred<Boolean>) : Dialog

  class Prompt(val text: String, val initial: String, val result: CompletableDeferred<String?>) : Dialog
}

/** One back-stack entry. Params are kept so Back reopens the same chat/contact. */
data class StackEntry(val key: String, val params: Any?)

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
  /** Field row in edit mode (web: state.editing) — its editor dialog is open. */
  val editing: Item? = null,
  val dialog: Dialog? = null,
  /** Bumped to force a stickBottom page to its newest line (web: stickJump). */
  val stickJump: Int = 0,
)

/**
 * The dashboard shell (web: nucleusd/web/cli.js): page stack, page build +
 * dynamic refresh, the 5 s status header, the ? help panel and the status
 * message line. Split over ShellViewModel*.kt files.
 */
class ShellViewModel(app: Application) : AndroidViewModel(app), Shell {
  internal val nucleus = app as NucleusApp
  override val api = nucleus.api
  override val prefs = nucleus.prefs

  internal val _ui = MutableStateFlow(ShellState(page = Pages["home"]!!))
  val ui: StateFlow<ShellState> = _ui

  internal val stack = ArrayDeque<StackEntry>()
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
    // Coming back to the app must not wipe a form being edited (config,
    // radio settings): only rebuild a page that is empty or auto-refreshing.
    val s = _ui.value
    if (s.items.isEmpty() || s.page.dynamic != null) build(isRefresh = s.items.isNotEmpty())
    startTimer()
    runCatching { s.page.onResume?.invoke(this) }
  }

  fun pause() {
    visible = false
    headerTimer?.cancel()
    stopTimer()
    runCatching { _ui.value.page.onPause?.invoke(this) }
  }

  // ── Navigation (web: go / back) ─────────────────────────────────
  override fun go(key: String, params: Any?) = go(key, params, push = true)

  fun go(key: String, params: Any?, push: Boolean) {
    val page = Pages[key] ?: return
    val leaving = _ui.value.page
    // Tear down the page we're leaving (close sockets, etc.).
    runCatching { leaving.onLeave?.invoke(this) }
    if (push && key != leaving.key) stack.addLast(StackEntry(leaving.key, this.params))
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
        editing = null,
        canGoBack = stack.isNotEmpty(),
        stickJump = it.stickJump + 1,
      )
    }
    stopTimer()
    build(isRefresh = false)
    startTimer()
    // Spin up the page we're entering (open sockets, subscribe, etc.).
    runCatching { page.onEnter?.invoke(this) }
  }

  /** System Back: close help first, then pop the page stack. */
  override fun back() {
    if (_ui.value.helpOpen) {
      _ui.update { it.copy(helpOpen = false, canGoBack = stack.isNotEmpty()) }
      return
    }
    val prev = stack.removeLastOrNull() ?: StackEntry("home", null)
    go(prev.key, prev.params, push = false)
  }

  override fun msg(text: String, ok: Boolean) {
    _ui.update { it.copy(msg = if (text.isEmpty()) null else Msg(text, ok)) }
  }

  override val msgNow: Msg?
    get() = _ui.value.msg

  // ── Actions (web: activate / runRowAction / submitCompose) ──────
  /** Run a page action in the ViewModel scope: it outlives the page, like a browser promise. */
  override fun launch(block: suspend () -> Unit): Job =
    viewModelScope.launch {
      try {
        block()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        msg("error: ${e.message ?: e.javaClass.simpleName}", ok = false)
      }
    }

  fun tapNav(it: Item.Nav) {
    val a = it.onEnter
    if (a != null) launch { a(this) } else it.to?.let { to -> go(to, it.params) }
  }

  fun tapButton(it: Item.Button) {
    msg("")
    val a = it.onEnter ?: return
    launch { a(this) }
  }

  fun tapRowAction(a: RowAction) {
    msg("")
    launch { a.onRun(this) }
  }

  /** Field rows: open the editor (web: activate -> state.editing = true). */
  fun editField(it: Item) {
    _ui.update { s -> s.copy(editing = it) }
  }

  fun cancelEdit() {
    _ui.update { it.copy(editing = null) }
  }

  /** web: adjust()/commitEdit(): set the value, leave edit mode, fire onChange. */
  fun commitSelect(it: Item.Select, v: String) {
    it.value = v
    _ui.update { s -> s.copy(editing = null) }
    it.onChange(v)
  }

  fun commitNum(it: Item.Num, v: Int) {
    var x = v
    it.min?.let { m -> x = maxOf(m, x) }
    it.max?.let { m -> x = minOf(m, x) }
    it.value = x
    _ui.update { s -> s.copy(editing = null) }
    it.onChange(x)
  }

  fun commitText(it: Item.Text, v: String) {
    val x = it.max?.let { m -> v.take(m) } ?: v
    it.value = x
    _ui.update { s -> s.copy(editing = null) }
    it.onChange(x)
  }

  /** web: submitCompose — fire onSubmit with the trimmed text, jump to the newest line. */
  fun submitCompose(it: Item.Compose, raw: String) {
    val text = raw.trim()
    it.onChange("")
    _ui.update { s -> s.copy(stickJump = s.stickJump + 1) }
    if (text.isNotEmpty()) launch { it.onSubmit(this, text) }
  }

  // ── Browser built-ins used by actions ───────────────────────────
  override suspend fun confirm(text: String): Boolean {
    val d = CompletableDeferred<Boolean>()
    _ui.update { it.copy(dialog = Dialog.Confirm(text, d)) }
    return try {
      d.await()
    } finally {
      _ui.update { if (it.dialog is Dialog.Confirm) it.copy(dialog = null) else it }
    }
  }

  override suspend fun prompt(text: String, initial: String): String? {
    val d = CompletableDeferred<String?>()
    _ui.update { it.copy(dialog = Dialog.Prompt(text, initial, d)) }
    return try {
      d.await()
    } finally {
      _ui.update { if (it.dialog is Dialog.Prompt) it.copy(dialog = null) else it }
    }
  }

  override fun openUrl(url: String) {
    val i = Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
      nucleus.startActivity(i)
    } catch (e: Exception) {
      msg("no app can open $url", ok = false)
    }
  }

  override suspend fun saveDownload(name: String, bytes: ByteArray): String =
    withContext(Dispatchers.IO) {
      val values =
        ContentValues().apply {
          put(MediaStore.Downloads.DISPLAY_NAME, name)
          put(MediaStore.Downloads.MIME_TYPE, "application/x-pkcs12")
        }
      val cr = nucleus.contentResolver
      val uri =
        cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
          ?: throw IOException("could not create $name in Downloads")
      cr.openOutputStream(uri).use { out -> (out ?: throw IOException("could not write $name")).write(bytes) }
      "Download/$name"
    }

  override suspend fun reload() = reloadNow()
}
