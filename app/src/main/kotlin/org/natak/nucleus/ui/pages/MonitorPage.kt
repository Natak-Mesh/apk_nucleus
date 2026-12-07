package org.natak.nucleus.ui.pages

import kotlinx.serialization.json.JsonElement
import org.natak.nucleus.net.arr
import org.natak.nucleus.net.bool
import org.natak.nucleus.net.get
import org.natak.nucleus.net.int
import org.natak.nucleus.net.isNull
import org.natak.nucleus.net.js
import org.natak.nucleus.net.num
import org.natak.nucleus.net.str
import org.natak.nucleus.net.truthy
import org.natak.nucleus.ui.shell.Block
import org.natak.nucleus.ui.shell.C
import org.natak.nucleus.ui.shell.Item
import org.natak.nucleus.ui.shell.LoraNode
import org.natak.nucleus.ui.shell.MeshLink
import org.natak.nucleus.ui.shell.MeshLost
import org.natak.nucleus.ui.shell.MeshPeer
import org.natak.nucleus.ui.shell.MeshRoute
import org.natak.nucleus.ui.shell.MeshState
import org.natak.nucleus.ui.shell.MeshUnmatched
import org.natak.nucleus.ui.shell.PageCtx
import org.natak.nucleus.ui.shell.b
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

// ── App-only mesh view (replaces the web's Wifi / HaLow peers + Mesh routes tables) ──

private fun radioLabel(iface: String?): String =
  when (iface) {
    "wlan1" -> "WiFi"
    "halow0" -> "HaLow"
    else -> iface ?: "—"
  }

/** web: the Node column — ipv4, else ipv6, else MAC. */
private fun peerKey(p: JsonElement): String = p["ipv4"].str ?: p["ipv6"].str ?: p["mac"].str ?: ""

/** IPv4s in numeric order (10.20.1.5 before 10.20.1.47), anything else after. */
private fun ipSortKey(s: String): String {
  val o = s.split(".")
  return if (o.size == 4 && o.all { it.toIntOrNull() != null }) "0" + o.joinToString(".") { it.padStart(3, '0') }
  else "1$s"
}

/** web: Seen column — time since the radio last heard the peer (inactive_ms). */
private fun peerSeen(p: JsonElement?): String = p?.get("inactive_ms").num?.let { ago(now() - it / 1000) } ?: "—"

/** web: Cost column — metric / 256, 1 dp. */
private fun routeCost(r: JsonElement): String = ((r["metric"].num ?: 0.0) / 256).fixed(1)

/**
 * One card per direct peer (a link row per radio it is heard on, each with
 * the routes whose next hop is that peer on that radio nested under it), then
 * unmatched routes and lost nodes. Every value of the web tables is kept.
 */
private fun meshState(wifi: List<JsonElement>, halow: List<JsonElement>, meshNodes: List<JsonElement>): MeshState {
  val byRadio = linkedMapOf("wlan1" to wifi, "halow0" to halow)
  // Peer key -> (iface -> peer json). Same node over both radios = one card, two links.
  val peers = linkedMapOf<String, LinkedHashMap<String, JsonElement>>()
  for ((iface, list) in byRadio) for (p in list) peers.getOrPut(peerKey(p)) { linkedMapOf() }[iface] = p

  fun findPeer(iface: String?, hop: String?): JsonElement? =
    byRadio[iface]?.find { hop != null && (it["ipv4"].str == hop || it["ipv6"].str == hop) }

  val nested = mutableMapOf<Pair<String, String>, MutableList<MeshRoute>>() // (peerKey, iface) -> routes
  val summary = mutableMapOf<String, Pair<String, C>>()
  val inUse = mutableSetOf<Pair<String, String>>()
  val unmatched = mutableListOf<MeshUnmatched>()
  val lost = mutableListOf<MeshLost>()

  for (r in meshNodes) {
    val node = r["node"].str ?: continue
    val iface = r["iface"].str
    if (!r["reachable"].truthy) {
      // Lost: just "lost <age>" (on the peer's card if it is still a radio peer).
      if (node in peers) summary[node] = "lost ${ago(r["last_seen"])}" to C.Warn
      else lost += MeshLost(node, ago(r["last_seen"]))
      continue
    }
    val cost = routeCost(r)
    if (r["direct"].truthy) {
      val p = findPeer(iface, node)
      if (p != null && iface != null) {
        inUse += peerKey(p) to iface
        summary[node] = "direct · ${radioLabel(iface)} · cost $cost" to C.Plain
      } else {
        unmatched += MeshUnmatched(node, "direct", radioLabel(iface), cost)
      }
    } else {
      val via = r["via"].str
      val p = findPeer(iface, via)
      if (p != null && iface != null) {
        nested.getOrPut(peerKey(p) to iface) { mutableListOf() } += MeshRoute(node, cost, peerSeen(p))
        // A node that is also a radio peer, but routed through another node.
        summary[node] = "next hop ${via ?: "—"} · ${radioLabel(iface)} · cost $cost" to C.Plain
      } else {
        unmatched += MeshUnmatched(node, "next hop ${via ?: "—"}", radioLabel(iface), cost)
      }
    }
  }

  val cards = peers.entries.sortedBy { ipSortKey(it.key) }.map { (key, links) ->
    val (route, cls) = summary[key] ?: ("no route yet" to C.Dim)
    MeshPeer(key, links.map { (iface, p) ->
      MeshLink(
        radio = radioLabel(iface),
        linkPct = p["link_pct"].int,
        signalDbm = p["signal_avg_dbm"].int,
        seen = peerSeen(p),
        inUse = (key to iface) in inUse,
        routes = nested[key to iface].orEmpty().sortedBy { ipSortKey(it.node) },
      )
    }, route, cls)
  }
  return MeshState(cards, unmatched.sortedBy { ipSortKey(it.node) }, lost.sortedBy { ipSortKey(it.node) })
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
  // App-only: the web's Wifi / HaLow peers + Mesh routes tables as one view
  // (MeshView.kt). Same data, same empty / off messages.
  val halowPresent = radios["halow"]["present"].truthy
  val wifi = if (meshOff) emptyList() else st["wifi_peers"].arr
  val halow = if (halowPresent) st["halow_peers"].arr else emptyList()
  items += content {
    title("Mesh connections")
    if (meshOff) warn("Wi-Fi mesh is turned off — no nodes can be seen over wlan1")
    else if (wifi.isEmpty()) off("no Wi-Fi peers — this node sees no other node over wlan1")
    if (halowPresent && halow.isEmpty()) off("no HaLow peers — this node sees no other node over halow0")
    if (meshNodes.isEmpty()) off("no routes — this node cannot reach any other mesh node")
    val mesh = meshState(wifi, halow, meshNodes)
    if (mesh.peers.isNotEmpty() || mesh.unmatched.isNotEmpty() || mesh.lost.isNotEmpty()) add(Block.Mesh(mesh))

    title("Meshtastic Nodes")
    val nodes = md["nodes"].arr
    if (!md["bridge_running"].truthy) {
      warn("cot-bridge not running — LoRa visibility unavailable")
    } else if (nodes.isEmpty()) {
      off("no LoRa nodes heard in the last 15 min")
    } else {
      add(Block.Lora(nodes.map { n ->
        val lh = n["last_heard"].num
        val recent = lh != null && lh != 0.0 && (now() - lh) < 300
        LoraNode(
          name = mcNodeName(n),
          heard = ago(lh),
          recent = recent,
          snr = n["snr"].num,
          snrText = if (!n["snr"].isNull) n["snr"].js else "—",
          hops = if (!n["hops_away"].isNull) n["hops_away"].js else "—",
        )
      }))
    }
    if (loraRxOnly) hint("receive-only — this node hears LoRa nodes but does not transmit")
  }
  items += Item.Nav("» LINK TEST (ping / throughput)", "linktest")
  return items
}