package org.natak.nucleus.ui.shell

import androidx.lifecycle.viewModelScope
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.natak.nucleus.net.arr
import org.natak.nucleus.net.bool
import org.natak.nucleus.net.get
import org.natak.nucleus.net.str

// ShellViewModel: page build + dynamic refresh + status header (web: cli.js
// build/startTimer, app.js refreshHeaderOnce/refreshHeader).

/**
 * Fetch the current page's item model. A refresh never overlaps a build and
 * never rebuilds under an open field editor (web: cli.js build()).
 */
internal fun ShellViewModel.build(isRefresh: Boolean) {
  if (isRefresh && buildJob?.isActive == true) return
  if (isRefresh && _ui.value.editing != null) return
  buildJob?.cancel()
  buildJob = viewModelScope.launch { runBuild() }
}

/** web: S.reload() — rebuild now and wait for it (refused mid-edit). */
internal suspend fun ShellViewModel.reloadNow() {
  if (_ui.value.editing != null) return
  buildJob?.cancel()
  val job = viewModelScope.launch { runBuild() }
  buildJob = job
  job.join()
}

private suspend fun ShellViewModel.runBuild() {
  val page = _ui.value.page
  val ctx = PageCtx(api, prefs, params, this)
  try {
    val items = page.build(ctx)
    // web: render() recreates #shell-msg empty on every rebuild, so a rebuild
    // clears the status line (actions that want it kept set it afterwards).
    _ui.update {
      if (it.page.key == page.key && it.editing == null)
        it.copy(items = items, loading = false, error = null, msg = null)
      else it
    }
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    _ui.update {
      if (it.page.key == page.key)
        it.copy(items = emptyList(), loading = false, error = "page error: ${e.message}")
      else it
    }
  }
}

/** Auto-refresh for `dynamic` pages, only while the app is visible. */
internal fun ShellViewModel.startTimer() {
  stopTimer()
  if (!visible) return
  val ms = _ui.value.page.dynamic ?: return
  pageTimer =
    viewModelScope.launch {
      while (true) {
        delay(ms)
        build(isRefresh = true)
      }
    }
}

internal fun ShellViewModel.stopTimer() {
  pageTimer?.cancel()
  pageTimer = null
}

/** Header loop: hostname once per node, live values every 5 s. */
internal fun ShellViewModel.startHeader() {
  headerTimer?.cancel()
  headerTimer =
    viewModelScope.launch {
      while (true) {
        // Retried until it succeeds (the app can start before Wi-Fi is bound).
        if (_ui.value.header.node == "—") refreshHostname()
        refreshHeader()
        delay(5000)
      }
    }
}

private suspend fun ShellViewModel.refreshHostname() {
  try {
    val cfg = api.get("/api/v1/config").d
    val name = cfg["_derived"]["hostname"].str ?: cfg["node"]["hostname"].str
    if (!name.isNullOrEmpty()) _ui.update { it.copy(header = it.header.copy(node = name)) }
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    // stays "—"
  }
}

private suspend fun ShellViewModel.refreshHeader() {
  try {
    val st = api.get("/api/v1/status").d
    val addr0 = st["interfaces"]["wlan1"]["addrs"].arr.firstOrNull().str
    val ip = if (addr0.isNullOrEmpty()) "—" else addr0.substringBefore("/")
    val meshSvc = st["services"]["nucleus-mesh"].str ?: "unknown"
    // Distinct nodes, not Babel links (one node over several radios = 1).
    val n = st["neighbour_nodes"].arr.size
    val (text, cls) =
      when {
        // Deliberately switched off: "RF OFF", not "DOWN" (which reads as a fault).
        st["radios"]["mesh"]["on"].bool == false -> "RF OFF" to Cls.Warn
        meshSvc != "active" -> "DOWN" to Cls.Down
        n > 0 -> (if (n == 1) "$n node" else "$n nodes") to Cls.Up
        else -> "0 nodes" to Cls.Warn
      }
    _ui.update { it.copy(header = it.header.copy(ip = ip, mesh = text, meshCls = cls)) }
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    // header stays as-is on transient errors
  }
}
