package org.natak.nucleus.ui.pages

import org.natak.nucleus.net.arr
import org.natak.nucleus.net.detail
import org.natak.nucleus.net.get
import org.natak.nucleus.net.jobj
import org.natak.nucleus.net.js
import org.natak.nucleus.net.str
import org.natak.nucleus.net.truthy
import org.natak.nucleus.ui.shell.Block
import org.natak.nucleus.ui.shell.C
import org.natak.nucleus.ui.shell.Item
import org.natak.nucleus.ui.shell.PageCtx
import org.natak.nucleus.ui.shell.Shell
import org.natak.nucleus.ui.shell.b
import org.natak.nucleus.ui.shell.content
import org.natak.nucleus.ui.shell.link
import org.natak.nucleus.ui.shell.t
import org.natak.nucleus.ui.shell.tx

/** web: tsUp(S) */
suspend fun tsUp(s: Shell) {
  s.msg("connecting…")
  val r = s.api.send("POST", "/api/v1/tailscale/up", jobj())
  if (!r.ok) return s.msg("connect failed: " + r.d.detail(), false)
  r.d["auth_url"].str?.takeIf { it.isNotEmpty() }?.let {
    St.TS_AUTH_URL = it
    return s.msg("open the login URL to authenticate", false)
  }
  St.TS_AUTH_URL = null
  s.reload()
  s.msg("connected")
}

/** web: tsUpKey(S) */
suspend fun tsUpKey(s: Shell) {
  val key = St.TS_AUTHKEY.trim()
  if (key.isEmpty()) return s.msg("paste an auth key first (or use Connect for browser login)", false)
  s.msg("joining tailnet…")
  val r = s.api.send("POST", "/api/v1/tailscale/up", jobj("authkey" to key))
  if (!r.ok) return s.msg("join failed: " + r.d.detail(), false)
  St.TS_AUTHKEY = ""
  r.d["auth_url"].str?.takeIf { it.isNotEmpty() }?.let {
    St.TS_AUTH_URL = it
    return s.msg("open the login URL to authenticate", false)
  }
  St.TS_AUTH_URL = null
  s.reload()
  s.msg("connected")
}

/** web: tsDown(S) */
suspend fun tsDown(s: Shell) {
  s.msg("disconnecting…")
  val r = s.api.send("POST", "/api/v1/tailscale/down")
  if (!r.ok) return s.msg("disconnect failed: " + r.d.detail(), false)
  s.reload()
  s.msg("disconnected")
}

/** web: tsLogout(S) */
suspend fun tsLogout(s: Shell) {
  if (!s.confirm("Log out of the current tailnet? You'll need an auth key or browser login to reconnect.")) return
  val r = s.api.send("POST", "/api/v1/tailscale/logout")
  if (!r.ok) return s.msg("logout failed: " + r.d.detail(), false)
  St.TS_ACCT = null
  s.reload()
  s.msg("logged out")
}

/** web: tsSwitch(S) */
suspend fun tsSwitch(s: Shell) {
  val acct = St.TS_ACCT ?: return s.msg("pick a tailnet first", false)
  val id = St.TS_ACCT_IDS[acct] ?: return s.msg("unknown profile", false)
  s.msg("switching…")
  val r = s.api.send("POST", "/api/v1/tailscale/switch", jobj("account" to id))
  if (!r.ok) return s.msg("switch failed: " + r.d.detail(), false)
  s.reload()
  s.msg("switched to $acct")
}

/** web: PAGES.tailscale */
suspend fun buildTailscale(ctx: PageCtx): List<Item> {
  val r = ctx.api.get("/api/v1/tailscale/status")
  val sd = r.d
  val items = mutableListOf<Item>()
  if (!r.ok || !sd["installed"].truthy) {
    items += content { off("tailscale is not installed on this node") }
    return items
  }
  val running = sd["running"].truthy
  val loggedIn = sd["logged_in"].truthy
  val state = if (running) "connected" else if (loggedIn) "disconnected" else "logged out"
  val cls = if (running) C.Ok else if (loggedIn) C.Warn else C.Off
  items += content {
    spans(tx("status ", t(state, cls)))
    if (running) {
      spans(tx("tailnet ", b(sd["tailnet"].str?.ifEmpty { null } ?: "—")),
        tx("ip ", b(sd["self_ip"].str?.ifEmpty { null } ?: "—")),
        tx("peers ", b(sd["peers"].js)))
    }
    // web: #ts-auth slot — login URL (tap opens the phone's browser).
    add(Block.Dyn { St.TS_AUTH_URL?.let { u -> listOf(Block.Spans(listOf(tx("login: ", link(u, u))))) } ?: emptyList() })
  }
  if (running) items += Item.Button("» Disconnect") { tsDown(it) }
  else items += Item.Button(if (loggedIn) "» Connect" else "» Connect (browser login)") { tsUp(it) }

  items += Item.Text("Auth key (optional)", St.TS_AUTHKEY) { v -> St.TS_AUTHKEY = v }
  items += Item.Button("» Join with auth key") { tsUpKey(it) }
  if (loggedIn) items += Item.Button("» Log out") { tsLogout(it) }

  val accts = ctx.api.get("/api/v1/tailscale/accounts").d["accounts"].arr
  if (accts.size > 1) {
    val ids = LinkedHashMap<String, String>()
    val opts = accts.map { a ->
      val label = "${a["tailnet"].str?.ifEmpty { null } ?: "?"} — ${a["account"].js}" + (if (a["active"].truthy) " *" else "")
      ids[label] = a["id"].js
      label
    }
    St.TS_ACCT_IDS = ids
    val active = accts.indexOfFirst { it["active"].truthy }.let { if (it < 0) 0 else it }
    if (St.TS_ACCT == null || St.TS_ACCT !in ids) St.TS_ACCT = opts[active]
    items += content { title("Switch tailnet") }
    items += Item.Select("Tailnet", opts, St.TS_ACCT!!) { v -> St.TS_ACCT = v }
    items += Item.Button("» Switch") { tsSwitch(it) }
  }
  return items
}