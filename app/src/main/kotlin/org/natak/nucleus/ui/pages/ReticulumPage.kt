package org.natak.nucleus.ui.pages

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.natak.nucleus.net.arr
import org.natak.nucleus.net.get
import org.natak.nucleus.net.isNull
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
import org.natak.nucleus.ui.shell.tx

/** Params for rns_chat / rns_contact (web: { hash, host }). */
data class RnsPeer(val hash: String, val host: String? = null)

/** web: PAGES.reticulum — me (rename/announce) + saved contacts + links. */
suspend fun buildReticulum(ctx: PageCtx): List<Item> = coroutineScope {
  val items = mutableListOf<Item>()
  val rsR = async { ctx.api.get("/api/v1/reticulum/status") }
  val msR = async { ctx.api.get("$RNS/status") }
  val rs = rsR.await()
  val ms = msR.await()
  val rnsdUp = rs.ok && rs.d["running"].truthy
  val m = if (ms.ok) ms.d else null
  if (!rnsdUp) items += content { warn("rnsd is not running — messages can't be sent") }
  if (!m["enabled"].truthy) {
    items += content {
      off("Reticulum messaging is disabled")
      hint("Enable messaging.rns.enabled in the config, then apply.")
    }
    items += Item.Nav("» NODE STATUS & INTERFACES", "rns_node")
    return@coroutineScope items
  }

  // ── me ──
  val me = m["name"].str?.ifEmpty { null } ?: "—"
  items += Item.Button("me: $me  ·  rename", RowAction("announce") { rnsAnnounce(it) }) { rnsSetMyName(it, me) }
  items += content {
    val addr = m["address"].str
    hint(*(if (!addr.isNullOrEmpty()) arrayOf<Any>("address ", b(addr)) else arrayOf<Any>("address not ready — lane starting")),
      " · announce ${m["announce_mode"].str?.ifEmpty { null } ?: "auto"}")
  }
  val cfgIfaces = if (rnsdUp) rs.d["interfaces"].arr.mapNotNull { it["short_name"].str } else emptyList()
  for ((key, name, label) in RNS_ANNOUNCE_RADIOS) {
    if (name in cfgIfaces) items += Item.Button("» ANNOUNCE OVER $label") { rnsAnnounceOn(it, key, label) }
  }

  // ── contacts ──
  val crR = async { ctx.api.get("$RNS/contacts") }
  val lrR = async { ctx.api.get("$RNS/latest") }
  val cr = crR.await()
  val lr = lrR.await()
  val latest = if (lr.ok) lr.d["latest"] else null
  fun act(c: kotlinx.serialization.json.JsonElement): Double {
    val l = latest[c["lxmf_hash"].str ?: ""]
    return l["ts"].num?.takeIf { it != 0.0 } ?: c["last_seen"].num?.takeIf { it != 0.0 } ?: c["added"].num ?: 0.0
  }
  val contacts = (if (cr.ok) cr.d["contacts"].arr else emptyList()).sortedByDescending { act(it) }
  items += content {
    title("Contacts")
    if (contacts.isEmpty()) off("no contacts yet — use Add contact below")
  }
  // Path reads are parallel and emit no RNS traffic; only REQ PATH transmits.
  val paths = contacts.map { c -> async { ctx.api.get("$RNS/contacts/${enc(c["lxmf_hash"].str ?: "")}/path") } }.awaitAll()
  contacts.forEachIndexed { i, c ->
    val hash = c["lxmf_hash"].str ?: ""
    val who = rnsName(c)
    val unread = rnsUnread(ctx.prefs, latest, hash)
    val pstr = if (c["pubkey"].truthy) rnsPathStr(paths[i], hash) else "no key yet"
    items += Item.Nav(
      "${if (unread) "● " else ""}$who  ·  $pstr",
      to = "rns_chat",
      params = RnsPeer(hash, who),
      action = RowAction("req path") { rnsRequestPath(it, hash) },
    )
  }

  // ── elsewhere ──
  val hr = ctx.api.get("$RNS/heard")
  val hn = if (hr.ok) hr.d["heard"].arr.size else 0
  items += Item.Nav("» ADD CONTACT", "rns_add")
  items += Item.Nav("» NETWORK ($hn heard)", "rns_heard")
  items += Item.Nav("» NODE STATUS & INTERFACES", "rns_node")
  items
}

/** web: PAGES.rns_node — rnsd status + interfaces. */
suspend fun buildRnsNode(ctx: PageCtx): List<Item> {
  val r = ctx.api.get("/api/v1/reticulum/status")
  val sd = r.d
  val items = mutableListOf<Item>()
  if (!r.ok || !sd["running"].truthy) {
    items += content { off("rnsd is not running — no Reticulum status available") }
  } else {
    val tr = sd["transport"]
    val ifaces = sd["interfaces"].arr.filter { i ->
      !((i["short_name"].str?.ifEmpty { null } ?: i["name"].str ?: "").startsWith("Shared Instance")) &&
        !(i["name"].str ?: "").startsWith("NucleusCtlInterface[")
    }
    items += content {
      spans(tx("rnsd ", b("up", C.Ok)),
        tx("uptime ", b(if (!tr["uptime"].isNull) fmtDur(tr["uptime"].num) else "—")),
        tx("paths ", b(if (sd["path_count"].isNull) "undefined" else sd["path_count"].js)))
      title("Interfaces")
      if (ifaces.isEmpty()) off("no interfaces configured")
      else table(listOf("Interface", "Mode", "State", "RX", "TX", "Clients"), ifaces.map { i ->
        val up = i["up"].truthy
        listOf(cell(i["short_name"].str?.ifEmpty { null } ?: i["name"].js), cell(i["mode"].js),
          cell(if (up) "up" else "down", if (up) C.Ok else C.Warn),
          cell(fmtBytes(i["rxb"].num)), cell(fmtBytes(i["txb"].num)),
          cell(if (!i["clients"].isNull) i["clients"].js else "—"))
      })
    }
  }
  items += Item.Nav("» CONFIGURE RNODE (LoRa radio)", "rns_rnode")
  items += Item.Nav("» MODEM73 (soundmodem)", "rns_modem73")
  return items
}