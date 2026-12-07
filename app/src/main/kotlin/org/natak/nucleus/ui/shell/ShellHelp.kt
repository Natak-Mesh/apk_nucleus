package org.natak.nucleus.ui.shell

import android.net.Uri
import androidx.lifecycle.viewModelScope
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.natak.nucleus.net.get
import org.natak.nucleus.net.str

/**
 * ? help panel (web: cli.js toggleHelp/loadHelp). A page's `help` names a
 * manual page, optionally "#<section>"; GET /api/v1/manual/{page}[?section=]
 * returns {markdown}. Cached per help key.
 */
fun ShellViewModel.toggleHelp() {
  val s = _ui.value
  if (s.helpOpen) {
    _ui.update { it.copy(helpOpen = false, canGoBack = stack.isNotEmpty()) }
    return
  }
  val key = s.page.help
  if (key.isEmpty()) {
    msg("no help for this page", ok = false)
    return
  }
  _ui.update { it.copy(helpOpen = true, help = helpCache[key], canGoBack = true) }
  if (helpCache[key] != null) return
  viewModelScope.launch {
    val page = key.substringBefore("#")
    val section = key.substringAfter("#", "")
    var url = "/api/v1/manual/" + Uri.encode(page)
    if (section.isNotEmpty()) url += "?section=" + Uri.encode(section)
    val h =
      try {
        val r = api.get(url)
        if (r.ok) HelpText.Markdown(r.d["markdown"].str ?: "") else HelpText.NotInstalled
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        return@launch // network blip: leave uncached so the next toggle retries
      }
    helpCache[key] = h
    _ui.update { if (it.helpOpen && it.page.help == key) it.copy(help = h) else it }
  }
}
