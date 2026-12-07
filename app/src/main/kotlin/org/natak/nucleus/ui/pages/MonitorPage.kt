package org.natak.nucleus.ui.pages

import kotlinx.serialization.json.JsonElement
import org.natak.nucleus.net.arr
import org.natak.nucleus.net.bool
import org.natak.nucleus.net.get
import org.natak.nucleus.net.isNull
import org.natak.nucleus.net.js
import org.natak.nucleus.net.num
import org.natak.nucleus.net.str
import org.natak.nucleus.net.truthy
import org.natak.nucleus.ui.shell.Block
import org.natak.nucleus.ui.shell.C
import org.natak.nucleus.ui.shell.ContentBuilder
import org.natak.nucleus.ui.shell.Item
import org.natak.nucleus.ui.shell.PageCtx
import org.natak.nucleus.ui.shell.b
import org.natak.nucleus.ui.shell.cell
import org.natak.nucleus.ui.shell.content
import org.natak.nucleus.ui.shell.t

/** web: radioOffAlerts(radios) — status `radios` block -> operator warnings. */
fun radioOffAlerts(r: JsonElement?): List<List<org.natak.nucleus.ui.shell.Span>> {
  val mesh = r["mesh"]
  val mt = r["meshtastic"]
  val hl = r["halow"]
  val out = mutableListOf<List<org.natak.nucleus.ui.shell.Span>>()
  if (mesh["on"].bool == false) {
    out += listOf(b("Wi-Fi mesh radio is OFF."), t(" This node cannot see or reach " +
      "other Wi-Fi mesh nodes. Turn it on under RADIOS AND INTERFACES."))
  } else if (mesh["rf_mismatch"].bool == true) {
    out += listOf(b("Wi-Fi mesh is enabled but the wlan1 radio is still switched off."),
      t(" Apply the config or reboot the node."))
  }
  if (mt["receive_only"].bool == true) {
    out += listOf(b("Meshtastic is receive-only."), t(" LoRa nodes are still heard, " +
      "but this node will not transmit."))
  }
  if (hl["present"].bool == true && hl["enabled"].bool == false) {
    out += listOf(b("HaLow radio is plugged in but turned off."), t(" Enable it on the HALOW page."))
  }
  return out
}

/** web: linkPeersTable(peers, emptyMsg) */
private fun ContentBuilder.linkPeersTable(peers: List<JsonElement>, emptyMsg: String) {
  if (peers.isEmpty()) return off(emptyMsg)
  table(listOf("Node", "Link", "Signal", "Seen"), peers.map { p ->
    val node = p["ipv4"].str ?: p["ipv6"].str ?: p["mac"].str ?: ""
    val link = if (!p["link_pct"].isNull) p["link_pct"].js + "%" else "—"
    val sig = if (!p["signal_avg_dbm"].isNull) p["signal_avg_dbm"].js + " dBm" else "—"
    val seen = p["inactive_ms"].num?.let { ago(now() - it / 1000) } ?: "—"
    listOf(cell(node), cell(link), cell(sig), cell(seen))
  })
}

/** web: PAGES.monitor — direct peers per radio + whole-mesh routes + LoRa nodes. */
suspend fun buildMonitor(ctx: PageCtx): List<Item> {
  val st = ctx.api.get("/api/v1/status").d
  val meshNodes = st["mesh_nodes"].arr
  val radios = st["radios"]
  val meshOff = radios["mesh"]["on"].bool == false
  val loraRxOnly = radios["meshtastic"]["receive_only"].bool == true
  val items = mutableListOf<Item>()
  val alerts = radioOffAlerts(radios)
  if (alerts.isNotEmpty()) {
    items += Item.Content(alerts.map { Block.Alert(it) })
    items += Item.Nav("» OPEN RADIOS AND INTERFACES", "radios")
  }
  val md = ctx.api.get("$MB/nodes").d
  items += content {
    title("Wifi mesh peers")
    if (meshOff) warn("Wi-Fi mesh is turned off — no nodes can be seen over wlan1")
    else linkPeersTable(st["wifi_peers"].arr, "no Wi-Fi peers — this node sees no other node over wlan1")

    if (radios["halow"]["present"].truthy) {
      title("HaLow mesh peers")
      linkPeersTable(st["halow_peers"].arr, "no HaLow peers — this node sees no other node over halow0")
    }

    title("Mesh routes")
    if (meshNodes.isEmpty()) {
      off("no routes — this node cannot reach any other mesh node")
    } else {
      table(listOf("Node", "Via", "Iface", "Cost", "Seen"), meshNodes.map { r ->
        val reachable = r["reachable"].truthy
        val direct = r["direct"].truthy
        val via = if (!reachable) "—" else if (direct) "direct" else (r["via"].str ?: "—")
        val iface = if (reachable) (r["iface"].str ?: "—") else "—"
        val cost = if (reachable) ((r["metric"].num ?: 0.0) / 256).fixed(1) else "—"
        val hop = if (direct) r["node"].str else r["via"].str
        val peers = when (r["iface"].str) { "wlan1" -> st["wifi_peers"].arr; "halow0" -> st["halow_peers"].arr; else -> emptyList() }
        val p = peers.find { it["ipv4"].str == hop || it["ipv6"].str == hop }
        val seen = if (!reachable) ago(r["last_seen"])
          else p?.get("inactive_ms").num?.let { ago(now() - it / 1000) } ?: "—"
        listOf(cell(r["node"].str ?: ""), cell(via), cell(iface), cell(cost),
          cell(seen, if (reachable) C.Plain else C.Warn))
      })
    }

    title("Meshtastic Nodes")
    val nodes = md["nodes"].arr
    if (!md["bridge_running"].truthy) {
      warn("cot-bridge not running — LoRa visibility unavailable")
    } else if (nodes.isEmpty()) {
      off("no LoRa nodes heard in the last 15 min")
    } else {
      table(listOf("Node", "Heard", "SNR", "Hops"), nodes.map { n ->
        val lh = n["last_heard"].num
        val recent = lh != null && lh != 0.0 && (now() - lh) < 300
        listOf(cell(mcNodeName(n)), cell(ago(lh), if (recent) C.Ok else C.Warn),
          cell(if (!n["snr"].isNull) n["snr"].js else "—"),
          cell(if (!n["hops_away"].isNull) n["hops_away"].js else "—"))
      })
    }
    if (loraRxOnly) hint("receive-only — this node hears LoRa nodes but does not transmit")
  }
  items += Item.Nav("» LINK TEST (ping / throughput)", "linktest")
  return items
}