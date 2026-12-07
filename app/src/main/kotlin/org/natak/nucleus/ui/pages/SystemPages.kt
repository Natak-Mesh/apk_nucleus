package org.natak.nucleus.ui.pages

import kotlinx.coroutines.delay
import org.natak.nucleus.net.arr
import org.natak.nucleus.net.detail
import org.natak.nucleus.net.get
import org.natak.nucleus.net.int
import org.natak.nucleus.net.js
import org.natak.nucleus.net.num
import org.natak.nucleus.net.str
import org.natak.nucleus.net.truthy
import org.natak.nucleus.ui.shell.Block
import org.natak.nucleus.ui.shell.C
import org.natak.nucleus.ui.shell.Item
import org.natak.nucleus.ui.shell.PageCtx
import org.natak.nucleus.ui.shell.Shell
import org.natak.nucleus.ui.shell.b
import org.natak.nucleus.ui.shell.content
import org.natak.nucleus.ui.shell.t
import org.natak.nucleus.ui.shell.tx
import org.natak.nucleus.ui.theme.NucleusColors
import org.natak.nucleus.ui.theme.THEMES

/** web: startUpdate(S) — launch, then poll progress (API drops while nucleusd restarts). */
suspend fun startUpdate(s: Shell) {
  if (!s.confirm("Update this node? Pulls the latest code, reinstalls, and " +
      "restarts services. The web UI may briefly disconnect.")) return
  s.msg("starting update…")
  val r = s.api.send("POST", "/api/v1/update/start")
  if (!(r.ok && r.d["started"].truthy)) return s.msg("start failed: " + r.d.detail(), false)
  for (i in 0 until 300) { // up to ~10 min
    delay(2000)
    val p = try {
      s.api.get("/api/v1/update/progress").d
    } catch (e: Exception) {
      s.msg("update running… (web UI restarting)")
      continue
    }
    if (p["log"].truthy) St.UPD_LOG = p["log"].arr.map { it.js }
    if (p["status"].str == "finished") {
      val rc = p["rc"].int
      s.msg(p["message"].str?.ifEmpty { null } ?: "finished (rc ${p["rc"].js})", rc == 0 || rc == 1)
      return
    }
    s.msg("updating… (${(i + 1) * 2}s)")
  }
  s.msg("update still running — check again shortly", false)
}

/** web: PAGES.update */
suspend fun buildUpdate(ctx: PageCtx): List<Item> {
  val v = ctx.api.get("/api/v1/update/check").d
  val installed = v["installed"].str?.ifEmpty { null } ?: "?"
  var canUpdate = false
  val status: org.natak.nucleus.ui.shell.Span
  var note: List<Block> = emptyList()
  if (v["error"].truthy && !v["offline"].truthy) {
    status = t(v["error"].js, C.Off)
  } else if (v["offline"].truthy) {
    status = t("offline — cannot reach git remote", C.Warn)
  } else {
    val avail = v["available"].str?.ifEmpty { null } ?: "?"
    val behind = v["behind"].num
    status = when {
      v["install_pending"].truthy -> {
        canUpdate = true
        t("installed $installed ≠ repo ${v["checkout"].str?.ifEmpty { null } ?: "?"} — reinstall needed", C.Warn)
      }
      behind == 0.0 -> t("up to date", C.Ok)
      behind != null && behind > 0 -> {
        canUpdate = true
        val n = behind.toInt()
        t("update available ($n commit${if (n == 1) "" else "s"} behind)", C.Warn)
      }
      else -> t("local ahead / diverged", C.Warn)
    }
    note = listOf(Block.Spans(listOf(
      tx("installed ", b(installed), " (${v["local_head"].str?.ifEmpty { null } ?: "?"})"),
      tx(" → available ", b(avail), " (${v["remote_head"].str?.ifEmpty { null } ?: "?"})"),
    )))
  }
  if (v["dirty"].truthy) {
    note = note + Block.Line(listOf(t("working tree has uncommitted changes — update is blocked until they are resolved")), C.Off)
    canUpdate = false
  }
  val items = mutableListOf<Item>(Item.Content(listOf(Block.Spans(listOf(listOf(status)))) + note))
  if (canUpdate) items += Item.Button("» Update now (pulls, reinstalls, restarts)") { startUpdate(it) }
  items += Item.Button("» Refresh") { it.reload() }
  // web: <div id="upd-log"> filled while polling.
  items += Item.Content(listOf(Block.Dyn { St.UPD_LOG?.let { listOf(Block.Pre(it.joinToString("\n"))) } ?: emptyList() }))
  return items
}

/** web: powerOp(S, action) — reboot / poweroff; node drops, nothing to poll. */
suspend fun powerOp(s: Shell, action: String) {
  val off = action == "poweroff"
  val verb = if (off) "Power off" else "Reboot"
  if (!s.confirm("$verb this node now? It will go down immediately" +
      (if (off) " and needs physical access to restart." else "."))) return
  s.msg("${verb.lowercase()}…")
  val r = s.api.send("POST", "/api/v1/power/$action")
  if (r.ok && r.d["started"].truthy) s.msg(if (off) "powering off — node going down" else "rebooting — node going down")
  else s.msg("failed: " + r.d.detail(), false)
}

/** web: PAGES.node — display theme + power actions. */
suspend fun buildNode(ctx: PageCtx): List<Item> = listOf(
  content { title("Display") },
  Item.Select("Theme", THEMES.keys.toList(), ctx.prefs.theme()) { v ->
    ctx.prefs.setTheme(v)
    NucleusColors.setTheme(v)
  },
  content {
    hint("Classic: neon green terminal. htop: muted ANSI colours and the Terminus console font. " +
      "Day: dark on light for sunlight. Dark: low-glare grey. Night: red on black, turn brightness down. " +
      "Day/dark/night use the Atkinson Hyperlegible font. Saved in this browser only.")
  },
  content { title("Power") },
  content { warn("These actions take this node down immediately. A power off needs physical access to bring it back.") },
  Item.Button("» Reboot") { powerOp(it, "reboot") },
  Item.Button("» Power off") { powerOp(it, "poweroff") },
)