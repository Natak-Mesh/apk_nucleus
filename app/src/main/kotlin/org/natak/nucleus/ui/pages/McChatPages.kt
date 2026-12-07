package org.natak.nucleus.ui.pages

import kotlinx.serialization.json.JsonElement
import org.natak.nucleus.net.arr
import org.natak.nucleus.net.detail
import org.natak.nucleus.net.get
import org.natak.nucleus.net.isNull
import org.natak.nucleus.net.js
import org.natak.nucleus.net.str
import org.natak.nucleus.net.truthy
import org.natak.nucleus.ui.shell.C
import org.natak.nucleus.ui.shell.Cell
import org.natak.nucleus.ui.shell.Item
import org.natak.nucleus.ui.shell.PageCtx
import org.natak.nucleus.ui.shell.RowAction
import org.natak.nucleus.ui.shell.cell
import org.natak.nucleus.ui.shell.content
import org.natak.nucleus.ui.shell.t

/** Params for mc_react (web: { chat, m }). */
data class McReactParams(val chat: String, val m: JsonElement)

/** web: PAGES.mc_chats — channels then DMs, with unread counts. */
suspend fun buildMcChats(ctx: PageCtx): List<Item> {
  val r = ctx.api.get(MC)
  val items = mutableListOf<Item>(content { if (r.ok) mcStatusLine(r.d["status"]) else warn("unavailable") })
  (if (r.ok) r.d["chats"].arr else emptyList()).forEach { c ->
    val chat = c["chat"].str ?: ""
    val dm = !chat.startsWith("ch")
    val unread = if (c["unread"].truthy) "● ${c["unread"].js}  " else ""
    val whenS = if (c["last_ts"].truthy) "  · ${ago(c["last_ts"])}" else ""
    items += Item.Nav("$unread${if (dm) "@" else "#"}${c["title"].js}$whenS", "mc_chat", St.Chat(chat, c["title"].str))
  }
  return items
}

/** web: PAGES.mc_chat — one conversation (channel or DM). */
suspend fun buildMcChat(ctx: PageCtx): List<Item> {
  // The shell's Back keeps params here, but mirror the web's MC_CUR memory too.
  val p = (ctx.params as? St.Chat ?: St.MC_CUR ?: St.Chat("", null)).also { St.MC_CUR = it }
  val r = ctx.api.get("$MC/messages?chat=" + enc(p.chat))
  val msgs = if (r.ok) r.d["messages"].arr else emptyList()
  St.MC_LAST_CHAT = p.chat
  St.MC_LAST = msgs
  val dm = !p.chat.startsWith("ch")
  val byId = msgs.filter { !it["pkt_id"].isNull }.associateBy { it["pkt_id"].js }
  val items = mutableListOf<Item>()
  items += content {
    title("${if (dm) "@" else "#"}${p.title?.ifEmpty { null } ?: p.chat}")
    if (!r.ok) warn(r.d.detail("unavailable"))
    else if (msgs.isEmpty()) off("no messages yet")
    else {
      val head = listOf("When", "From", "Message") + (if (dm) listOf("State") else emptyList())
      table(head, msgs.map { m ->
        val re = if (m["reply_id"].truthy) byId[m["reply_id"].js] else null
        val lines = mutableListOf<List<org.natak.nucleus.ui.shell.Span>>()
        if (re != null) lines += listOf(t("↪ ${re["from"].js}: ${(re["text"].str ?: "").take(40)}", C.Off))
        lines += listOf(t(m["text"].js))
        val reacts = m["reactions"].arr.joinToString("  ") { "${it["emoji"].js} ${it["from"].js}" }
        if (reacts.isNotEmpty()) lines += listOf(t(reacts, C.Off))
        val mine = m["mine"].truthy
        val row = mutableListOf(cell(ago(m["ts"])), cell(m["from"].js, if (mine) C.Ok else C.Plain), Cell(lines))
        if (dm) row += cell(if (mine) m["state"].str ?: "" else "", if (m["state"].str == "failed") C.Warn else C.Plain)
        row
      })
    }
  }
  val rep = St.MC_REPLY
  if (rep != null && rep.chat == p.chat) {
    items += Item.Button("✕ replying to ${rep.from}: ${rep.text.take(30)}") {
      St.MC_REPLY = null
      it.reload()
    }
  }
  items += Item.Nav("» REPLY / REACT", "mc_pick")
  if (dm) items += Item.Nav("» NODE INFO", "mc_node", p.chat)
  items += Item.Compose(St.MC_DRAFT, max = 200, placeholder = "Type a message", sendLabel = "Send",
    onChange = { v -> St.MC_DRAFT = v }, onSubmit = { s, text -> mcSend(s, p.chat, text) })
  return items
}

/** web: PAGES.mc_pick — tap = reply to it, "react" = choose an emoji. */
suspend fun buildMcPick(ctx: PageCtx): List<Item> {
  val p = St.MC_CUR ?: St.Chat("", null)
  val msgs = (if (St.MC_LAST_CHAT == p.chat) St.MC_LAST else emptyList())
    .filter { !it["pkt_id"].isNull }.takeLast(30).reversed()
  val items = mutableListOf<Item>(content {
    hint("Enter = reply · react = add an emoji")
    if (msgs.isEmpty()) off("no messages")
  })
  msgs.forEach { m ->
    val text = m["text"].str ?: ""
    items += Item.Button("${m["from"].js}: ${text.take(60)}",
      RowAction("react") { it.go("mc_react", McReactParams(p.chat, m)) }) {
      St.MC_REPLY = St.Reply(p.chat, m["pkt_id"]!!, m["from"].js, text)
      it.back()
    }
  }
  return items
}

/** web: PAGES.mc_react */
suspend fun buildMcReact(ctx: PageCtx): List<Item> {
  val p = ctx.params as? McReactParams ?: return listOf(content { off("no message") })
  val items = mutableListOf<Item>(content {
    spans(listOf(t("${p.m["from"].js}: ${(p.m["text"].str ?: "").take(80)}")))
  })
  MC_EMOJI.forEach { e -> items += Item.Button(e) { mcReact(it, p.chat, p.m["pkt_id"], e) } }
  return items
}