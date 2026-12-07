package org.natak.nucleus.ui.pages

import kotlinx.serialization.json.JsonElement
import org.natak.nucleus.data.Prefs
import org.natak.nucleus.net.ApiResult
import org.natak.nucleus.net.detail
import org.natak.nucleus.net.get
import org.natak.nucleus.net.isNull
import org.natak.nucleus.net.jobj
import org.natak.nucleus.net.js
import org.natak.nucleus.net.num
import org.natak.nucleus.net.str
import org.natak.nucleus.net.truthy
import org.natak.nucleus.ui.shell.Shell

// Reticulum/LXMF actions (web: app.js rnsSend … rnsRequestPath, rnsPathStr).

const val RNS = "/api/v1/messaging/rns"

/** web: RNS_ANNOUNCE_RADIOS — [API key, rnsd interface short_name, UI label]. */
val RNS_ANNOUNCE_RADIOS =
  listOf(Triple("rnode", "RNode LoRa", "RNODE"), Triple("modem73", "MODEM73 Soundmodem", "MODEM73"))

/** web: rnsPathStr(pr, peer) — one-line path state. */
fun rnsPathStr(pr: ApiResult?, peer: String): String {
  val path = if (pr != null && pr.ok && pr.d["path"].truthy) pr.d["path"] else null
  if (path["known"].truthy) {
    val hops = if (!path["hops"].isNull) "${path["hops"].js}h" else "?h"
    return "${rnsIface(path["interface"].str)} $hops" + (if (path["updated"].truthy) " ${ago(path["updated"])}" else "")
  }
  val seen = St.RNS_PATH_SEEN[peer]
  return if (seen != null) "no path · req ${ago(seen.toDouble())} ago" else "no path"
}

suspend fun rnsPath(s: Shell, peer: String): ApiResult = s.api.get("$RNS/contacts/${enc(peer)}/path")

/** Per-contact ● test (web: l && l.direction === "in" && l.ts > (read[hash] || 0)). */
fun rnsUnread(prefs: Prefs, latest: JsonElement?, hash: String): Boolean {
  val l = latest[hash]
  return l.truthy && l["direction"].str == "in" && (l["ts"].num ?: 0.0) > (prefs.rnsReadMap()[hash] ?: 0.0)
}

/** web: rnsSend(S, peer, text) */
suspend fun rnsSend(s: Shell, peer: String, text0: String?) {
  val text = (text0 ?: St.RNS_DRAFT).trim()
  if (text.isEmpty()) return s.msg("type a message first", false)
  val r = s.api.send("POST", "$RNS/messages", jobj("dest" to peer, "text" to text))
  if (!r.ok) return s.msg("send failed: " + r.d.detail(), false)
  St.RNS_DRAFT = ""
  s.reload()
  s.msg("sent")
}

/** web: rnsAnnounce(S) */
suspend fun rnsAnnounce(s: Shell) {
  val r = s.api.send("POST", "$RNS/announce", jobj())
  if (!r.ok) return s.msg("announce failed: " + r.d.detail(), false)
  s.msg("announced")
}

/** web: rnsAnnounceOn(S, iface, label) */
suspend fun rnsAnnounceOn(s: Shell, iface: String, label: String) {
  val r = s.api.send("POST", "$RNS/announce/" + enc(iface), jobj())
  if (!r.ok) return s.msg("$label announce failed: " + r.d.detail(), false)
  s.msg("announced over $label")
}

/** web: rnsRequestPath(S, peer) — emits ONE path request. */
suspend fun rnsRequestPath(s: Shell, peer: String) {
  val r = s.api.send("POST", "$RNS/contacts/${enc(peer)}/path", jobj())
  if (!r.ok) return s.msg("path request failed: " + r.d.detail(), false)
  St.RNS_PATH_SEEN[peer] = System.currentTimeMillis() / 1000
  val p = r.d["path"]
  val m =
    if (p["known"].truthy) "path known (" + (if (!p["hops"].isNull) p["hops"].js + " hops" else "—") + ")"
    else "path requested — waiting for a response"
  s.reload()
  s.msg(m)
}

/** web: rnsSetMyName(S, cur) */
suspend fun rnsSetMyName(s: Shell, cur: String) {
  val name = s.prompt("This node's name (chat + Reticulum announces). Blank = hostname:", cur) ?: return
  val r = s.api.send("PUT", "/api/v1/messaging/name", jobj("name" to name.trim()))
  if (!r.ok) return s.msg("rename failed: " + r.d.detail(), false)
  s.reload()
  s.msg("name set to ${r.d["name"].js} — announce to publish it" + (if (r.d["live"].truthy) "" else " (daemon not running)"))
}