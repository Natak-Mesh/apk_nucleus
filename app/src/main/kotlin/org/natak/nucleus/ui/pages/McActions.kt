package org.natak.nucleus.ui.pages

import kotlinx.serialization.json.JsonElement
import org.natak.nucleus.net.bool
import org.natak.nucleus.net.detail
import org.natak.nucleus.net.num
import org.natak.nucleus.net.get
import org.natak.nucleus.net.jobj
import org.natak.nucleus.net.js
import org.natak.nucleus.net.str
import org.natak.nucleus.net.truthy
import org.natak.nucleus.ui.shell.ContentBuilder
import org.natak.nucleus.ui.shell.Shell

// Meshtastic client actions, relayed to cot-bridge (web: mcSend, mcReact, mcAction, mcFlag, mcStatusLine).

val MC_EMOJI = listOf("👍", "❤️", "😂", "😮", "😢", "✅")

/** web: mcSend(S, chat, text) */
suspend fun mcSend(s: Shell, chat: String, text: String) {
  val rep = St.MC_REPLY
  val replyId: JsonElement? = if (rep != null && rep.chat == chat) rep.pktId else null
  val r = s.api.send("POST", "$MC/messages", jobj("chat" to chat, "text" to text, "reply_id" to replyId))
  if (!r.ok) return s.msg("send failed: " + r.d.detail(), false)
  St.MC_DRAFT = ""
  St.MC_REPLY = null
  s.reload()
  s.msg("sent")
}

/** web: mcReact(S, chat, reply_id, emoji) */
suspend fun mcReact(s: Shell, chat: String, replyId: JsonElement?, emoji: String) {
  val r = s.api.send("POST", "$MC/react", jobj("chat" to chat, "reply_id" to replyId, "emoji" to emoji))
  if (!r.ok) return s.msg("react failed: " + r.d.detail(), false)
  s.back()
}

/** web: mcAction(S, id, action) — traceroute / request_position / request_telemetry. */
suspend fun mcAction(s: Shell, id: String, action: String) {
  val r = s.api.send("POST", "$MC/nodes/${enc(id)}/$action")
  val label = action.replaceFirst("_", " ")
  if (!r.ok) return s.msg("$label failed: " + r.d.detail(), false)
  s.reload()
  s.msg("$label sent — the reply updates this page")
}

/** web: mcFlag(S, id, kind, on) — favorite / ignored. */
suspend fun mcFlag(s: Shell, id: String, kind: String, on: Boolean) {
  val r = s.api.send("PUT", "$MC/nodes/${enc(id)}/$kind", jobj("on" to on))
  if (!r.ok) return s.msg("failed: " + r.d.detail(), false)
  s.reload()
}

/** web: mcStatusLine(s) — one-line status strip shared by the client pages. */
fun ContentBuilder.mcStatusLine(sd: JsonElement?) {
  if (!sd["bridge_running"].truthy) return warn("cot-bridge not running — radio unavailable")
  val parts = listOf(
    "${sd["my_name"].str?.ifEmpty { null } ?: "?"} ${sd["my_id"].str ?: ""}",
    "online ${sd["online"].js}",
    "ch util ${sd["channel_util"].num?.let { it.fixed(1) + "%" } ?: "—"}",
    "air tx ${sd["air_util_tx"].num?.let { it.fixed(1) + "%" } ?: "—"}",
  )
  spans(listOf(org.natak.nucleus.ui.shell.t(parts.joinToString(" · "))))
  if (sd["tx_enabled"].bool == false) warn("receive-only — sending is disabled")
}