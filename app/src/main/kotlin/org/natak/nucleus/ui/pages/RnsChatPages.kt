package org.natak.nucleus.ui.pages

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.natak.nucleus.net.arr
import org.natak.nucleus.net.get
import org.natak.nucleus.net.js
import org.natak.nucleus.net.num
import org.natak.nucleus.net.str
import org.natak.nucleus.net.truthy
import org.natak.nucleus.ui.shell.C
import org.natak.nucleus.ui.shell.Item
import org.natak.nucleus.ui.shell.PageCtx
import org.natak.nucleus.ui.shell.RowAction
import org.natak.nucleus.ui.shell.b
import org.natak.nucleus.ui.shell.cell
import org.natak.nucleus.ui.shell.content
import org.natak.nucleus.ui.shell.t

/** web: PAGES.rns_chat — one DM conversation; opening it marks it read. */
suspend fun buildRnsChat(ctx: PageCtx): List<Item> = coroutineScope {
  val p = ctx.params as? RnsPeer
  val items = mutableListOf<Item>()
  if (p == null) {
    items += content { warn("no peer selected") }
    return@coroutineScope items
  }
  val peer = p.hash
  val rR = async { ctx.api.get("$RNS/messages?peer=" + enc(peer)) }
  val prR = async { ctx.api.get("$RNS/contacts/${enc(peer)}/path") }
  val r = rR.await()
  val pr = prR.await()
  if (r.ok) r.d["messages"].arr.forEach { St.rnsUpsert(it) }
  val list = synchronized(St) { St.RNS_CACHE[peer]?.toList() ?: emptyList() }
  if (list.isNotEmpty()) ctx.prefs.rnsMarkRead(peer, list.last()["ts"].num ?: 0.0)
  val host = p.host?.ifEmpty { null }
  items +=
    content {
      if (!r.ok) warn("messaging service unavailable")
      else if (list.isEmpty()) off("no messages yet")
      else
        table(listOf("When", "From", "Message", "State"), list.takeLast(100).map { m ->
          val mine = m["direction"].str == "out"
          listOf(cell(ago(m["ts"])), cell(if (mine) "me" else (host ?: "peer"), if (mine) C.Ok else C.Plain),
            cell(m["text"].js), cell(m["state"].str ?: ""))
        })
    }
  if (list.isNotEmpty()) items += Item.Button("» Clear chat log") { rnsClearChat(it, peer, p.host) }
  items +=
    Item.Nav(
      "${host ?: peer.take(10)}  ·  ${rnsPathStr(pr, peer)}  ·  contact »",
      to = "rns_contact",
      params = RnsPeer(peer),
      action = RowAction("req path") { rnsRequestPath(it, peer) },
    )
  items +=
    Item.Compose(St.RNS_DRAFT, max = 200, placeholder = "Type a message", sendLabel = "Send",
      onChange = { v -> St.RNS_DRAFT = v }, onSubmit = { s, text -> rnsSend(s, peer, text) })
  items
}

/** web: PAGES.rns_contact — one saved contact + admin actions. */
suspend fun buildRnsContact(ctx: PageCtx): List<Item> = coroutineScope {
  val peer = (ctx.params as? RnsPeer)?.hash ?: ""
  val items = mutableListOf<Item>()
  val crR = async { ctx.api.get("$RNS/contacts") }
  val prR = async { ctx.api.get("$RNS/contacts/${enc(peer)}/path") }
  val cr = crR.await()
  val pr = prR.await()
  val c = (if (cr.ok) cr.d["contacts"].arr else emptyList()).find { it["lxmf_hash"].str == peer }
  if (c == null) {
    items += content { off("contact not found (removed?)") }
    return@coroutineScope items
  }
  val who = rnsName(c)
  val hasKey = c["pubkey"].truthy
  items +=
    content {
      title(who)
      kvTx("address", b(c["lxmf_hash"].js))
      kv("nickname", c["name"].str?.ifEmpty { null } ?: "—")
      kv("announced name", c["announced_name"].str?.ifEmpty { null } ?: "—")
      kvTx("key", t(if (hasKey) "known" else "not yet — req path", if (hasKey) C.Ok else C.Warn))
      kv("path", rnsPathStr(pr, peer))
      kv("added via", (c["source"].str?.ifEmpty { null } ?: "—") +
        (if (c["added"].truthy) ", " + ago(c["added"]) + " ago" else ""))
      kv("last heard", if (c["last_seen"].truthy) ago(c["last_seen"]) + " ago" else "never")
    }
  items += Item.Button("» Message") { it.go("rns_chat", RnsPeer(peer, who)) }
  items += Item.Button("» Rename (nickname)") { rnsRename(it, peer, c["name"].str ?: "") }
  items += Item.Button("» Request path") { rnsRequestPath(it, peer) }
  items += Item.Button("» Remove contact") { rnsRemove(it, peer, who) }
  items
}