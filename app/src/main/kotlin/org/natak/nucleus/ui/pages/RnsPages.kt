package org.natak.nucleus.ui.pages

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.natak.nucleus.net.arr
import org.natak.nucleus.net.get
import org.natak.nucleus.net.js
import org.natak.nucleus.net.num
import org.natak.nucleus.net.str
import org.natak.nucleus.net.truthy
import org.natak.nucleus.ui.shell.Item
import org.natak.nucleus.ui.shell.PageCtx
import org.natak.nucleus.ui.shell.RowAction
import org.natak.nucleus.ui.shell.b
import org.natak.nucleus.ui.shell.content

/** web: PAGES.rns_heard — LXMF announces heard on-air. */
suspend fun buildRnsHeard(ctx: PageCtx): List<Item> {
  val r = ctx.api.get("$RNS/heard")
  val heard = (if (r.ok) r.d["heard"].arr else emptyList()).sortedByDescending { it["last_heard"].num ?: 0.0 }
  val items = mutableListOf<Item>()
  items +=
    content {
      hint("LXMF announces heard on-air, newest first. " +
        "Not saved — cleared when the daemon restarts. Tap to add as a contact.")
      if (heard.isEmpty()) off("nothing heard yet")
    }
  heard.forEach { h ->
    val hash = h["lxmf_hash"].str ?: ""
    val who = (h["announced_name"].str ?: "").trim().ifEmpty { hash.take(10) }
    val key = if (h["pubkey"].truthy) "" else " · no key"
    val count = h["count"].takeIf { it.truthy }?.js ?: "1"
    items +=
      Item.Button(
        "+ $who  ·  ${hash.take(10)}$key  ·  $count×, ${ago(h["last_heard"])} ago",
        RowAction("ignore") { rnsHeardDelete(it, hash) },
      ) {
        rnsHeardAdd(it, hash, who)
      }
  }
  return items
}

/** web: PAGES.rns_add — add by address, or from Nucleus nodes on the mesh. */
suspend fun buildRnsAdd(ctx: PageCtx): List<Item> = coroutineScope {
  val st = ctx.api.get("$RNS/status")
  val items = mutableListOf<Item>()
  if (!(st.ok && st.d["enabled"].truthy)) {
    items += content { off("Reticulum messaging is disabled") }
    return@coroutineScope items
  }
  items +=
    content {
      title("By address")
      hint("Their lxmf.delivery address (32 hex) from Sideband, MeshChat, NomadNet or another node. " +
        "Saved with no key yet — ", b("req path"), " fetches it. Nothing is sent.")
    }
  items += Item.Text("Address", St.RNS_ADD_HASH, max = 64) { v -> St.RNS_ADD_HASH = v }
  items += Item.Text("Nickname", St.RNS_ADD_NAME, max = 40, placeholder = "optional") { v -> St.RNS_ADD_NAME = v }
  items += Item.Button("» Add contact") { rnsAddHash(it) }

  val rR = async { ctx.api.get("$RNS/contacts") }
  val mpR = async { ctx.api.get("$RNS/mesh-peers") }
  val r = rR.await()
  val mp = mpR.await()
  val known = (if (r.ok) r.d["contacts"].arr else emptyList()).mapNotNull { it["lxmf_hash"].str }.toSet()
  val addable =
    (if (mp.ok) mp.d["peers"].arr else emptyList()).filter { p ->
      p["card"].truthy && p["card"]["lxmf_hash"].str !in known
    }
  items +=
    content {
      title("On the WiFi mesh")
      if (addable.isEmpty()) off("no new nodes found on the mesh")
    }
  addable.forEach { p ->
    val card = p["card"]!!
    val who = card["name"].str?.ifEmpty { null } ?: card["id"].takeIf { it.truthy }?.js ?: p["ip"].js
    items += Item.Button("+ $who (${p["ip"].js})") { rnsAddMesh(it, card) }
  }
  items
}