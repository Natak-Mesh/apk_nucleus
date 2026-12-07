package org.natak.nucleus.ui.pages

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.natak.nucleus.data.mcHasUnread
import org.natak.nucleus.data.rnsHasUnread
import org.natak.nucleus.net.bool
import org.natak.nucleus.net.get
import org.natak.nucleus.net.str
import org.natak.nucleus.ui.shell.Item
import org.natak.nucleus.ui.shell.PageCtx

/** web: PAGES.home — the main menu. */
suspend fun buildHome(ctx: PageCtx): List<Item> = coroutineScope {
  val stReq = async { ctx.api.get("/api/v1/status") }
  val takReq = async { ctx.api.get("/api/v1/tak/status") }
  val mcReq = async { mcHasUnread(ctx.api) }
  val rnsReq = async { rnsHasUnread(ctx.api, ctx.prefs) }
  val st = stReq.await()
  val tak = takReq.await()
  val mcNew = mcReq.await()
  val rnsNew = rnsReq.await()

  val items =
    mutableListOf<Item>(
      Item.Nav("MESH CONNECTIONS", "monitor"),
      Item.Nav("VOICE (PTT)", "voice"),
      Item.Nav("${if (mcNew) "● " else ""}MESHTASTIC", "meshtastic"),
      Item.Nav("RADIOS AND INTERFACES", "radios"),
      Item.Nav("${if (rnsNew) "● " else ""}RETICULUM", "reticulum"),
      Item.Nav("TAILSCALE (VPN)", "tailscale"),
      Item.Nav("RADIO CONFIGURATION", "config"),
    )
  // HaLow is a plug-in USB radio: only when present (live status).
  if (st.ok && st.d["radios"]["halow"]["present"].bool == true) {
    items += Item.Nav("HALOW", "halow")
  }
  // TAK Server is optional: only when installed.
  if (tak.ok && tak.d["installed"].bool == true) {
    val label = if (tak.d["variant"].str == "opentakserver") "OPENTAKSERVER" else "TAK SERVER"
    items += Item.Nav(label, "tak")
  }
  items += Item.Nav("SYSTEM UPDATE", "update")
  items += Item.Nav("NODE SETTINGS", "node")
  items
}
