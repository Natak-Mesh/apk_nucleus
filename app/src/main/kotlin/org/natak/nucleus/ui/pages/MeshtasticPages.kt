package org.natak.nucleus.ui.pages

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.natak.nucleus.data.mcHasUnread
import org.natak.nucleus.net.get
import org.natak.nucleus.net.isNull
import org.natak.nucleus.net.js
import org.natak.nucleus.net.str
import org.natak.nucleus.net.truthy
import org.natak.nucleus.ui.shell.Block
import org.natak.nucleus.ui.shell.C
import org.natak.nucleus.ui.shell.Item
import org.natak.nucleus.ui.shell.PageCtx
import org.natak.nucleus.ui.shell.cell
import org.natak.nucleus.ui.shell.content

/** web: PAGES.meshtastic — a menu of sub-pages. */
suspend fun buildMeshtastic(ctx: PageCtx): List<Item> = coroutineScope {
  val sR = async { ctx.api.get("$MB/status") }
  val nR = async { mcHasUnread(ctx.api) }
  val sd = sR.await().d
  val mcNew = nR.await()
  val line = "radio: ${if (sd["radio_detected"].truthy) "detected" else "not detected"} · " +
    "bridge: ${if (sd["service_active"].truthy) "running" else "stopped"}" +
    (if (sd["bridge_enabled"].truthy) " (enabled)" else " (disabled)")
  listOf(
    content { spans(listOf(org.natak.nucleus.ui.shell.t(line))) },
    Item.Nav("${if (mcNew) "● " else ""}CHATS", "mc_chats"),
    Item.Nav("NODES", "mc_nodes"),
    Item.Nav("POSITIONS", "mc_positions"),
    Item.Nav("RADIO CONFIGURATION", "mt_radio"),
    Item.Nav("SET CHANNEL", "mt_channel"),
    Item.Nav("PRESENCE HEARTBEAT", "mt_heartbeat"),
    Item.Nav("CoT TX RATE LIMIT", "mt_txrate"),
  )
}

/** web: PAGES.mt_channel */
@Suppress("UNUSED_PARAMETER")
suspend fun buildMtChannel(ctx: PageCtx): List<Item> = listOf(
  Item.Nav("SHARE CHANNEL", "mt_ch_share"),
  Item.Nav("APPLY CHANNEL URL", "mt_ch_apply"),
  Item.Nav("JOIN PEER CHANNEL", "mt_ch_join"),
)

/** web: PAGES.mt_ch_share — channel URL + QR. */
suspend fun buildMtChShare(ctx: PageCtx): List<Item> {
  if (St.M == null) {
    val d = ctx.api.get("$MB/config").d
    if (d["config"].truthy) meshFillFrom(d["config"]!!)
  }
  val m = St.M
  if (m == null || m.channelUrl.isEmpty()) {
    return listOf(content { hint("No channel URL yet — read config first.") })
  }
  val qr = runCatching { ctx.api.getText("$MB/config/qr") }.getOrNull()?.takeIf { it.first }?.second ?: ""
  return listOf(content {
    pre(m.channelUrl)
    if (qr.isNotEmpty()) add(Block.Qr(qr))
  })
}

/** web: PAGES.mt_ch_apply */
@Suppress("UNUSED_PARAMETER")
suspend fun buildMtChApply(ctx: PageCtx): List<Item> = listOf(
  Item.Text("Paste channel URL here", St.MCHURL, placeholder = "select to paste a channel URL") { v -> St.MCHURL = v },
  Item.Button("» Apply channel URL") { meshImportUrl(it) },
  content { hint("Radio reboots after apply.") },
)

/** web: peerItems() — comparison table + one Join row per differing peer. */
private fun peerItems(): List<Item> {
  val pe = St.PEERS ?: return emptyList()
  if (pe.peers.isEmpty()) return emptyList()
  val l = pe.local
  fun v(e: kotlinx.serialization.json.JsonElement?) = if (e.isNull || e.js.isEmpty()) "—" else e.js
  fun same(p: kotlinx.serialization.json.JsonElement, k: String) = p[k].js == l[k].js && p[k].isNull == l[k].isNull
  val joins = mutableListOf<Item>()
  val rows = pe.peers.map { p ->
    if (!p["reachable"].truthy) {
      return@map listOf(cell(p["ip"].js), cell("unreachable / no Meshtastic config", C.Warn, colspan = 6))
    }
    val keys = listOf("channel_name", "psk_fingerprint", "region", "modem_preset", "frequency_slot")
    val match = keys.all { same(p, it) }
    if (!match && p["has_channel_url"].truthy) {
      val ip = p["ip"].str ?: ""
      joins += Item.Button("» Join $ip (${v(p["channel_name"])} · ${v(p["modem_preset"])} · key ${v(p["psk_fingerprint"])})") {
        joinPeer(it, ip)
      }
    }
    listOf(cell(p["ip"].js)) + keys.map { k -> cell(v(p[k]), if (same(p, k)) C.Ok else C.Off) } +
      cell(if (match) "match" else "differs", if (match) C.Ok else C.Off)
  }
  return listOf(content { table(listOf("Nucleus IP", "Channel", "Key", "Region", "Preset", "Slot", "Match"), rows) }) + joins
}

/** web: PAGES.mt_ch_join */
@Suppress("UNUSED_PARAMETER")
suspend fun buildMtChJoin(ctx: PageCtx): List<Item> = listOf(
  Item.Button("» Query Nucleus peers for channels") { loadPeers(it) },
  content {
    hint("Copies a peer's channel identity (name, key, region, preset, slot) to this radio. " +
      "Role, TX power and hop limit are untouched. Radio reboots after joining.")
  },
) + peerItems()