package org.natak.nucleus.ui.pages

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import org.natak.nucleus.net.arr
import org.natak.nucleus.net.get
import org.natak.nucleus.net.isNull
import org.natak.nucleus.net.jobj
import org.natak.nucleus.net.js
import org.natak.nucleus.net.num
import org.natak.nucleus.net.str
import org.natak.nucleus.net.truthy
import org.natak.nucleus.ui.shell.Block
import org.natak.nucleus.ui.shell.C
import org.natak.nucleus.ui.shell.Shell
import org.natak.nucleus.ui.shell.blocks
import org.natak.nucleus.ui.shell.t

/** web: LT_LINKS */
val LT_LINKS =
  linkedMapOf(
    "wifi" to "Wi-Fi mesh (wlan1): ping + iperf3. The peer starts iperf3 only for the test.",
    "halow" to "HaLow mesh (halow0): ping + iperf3. The peer starts iperf3 only for the test.",
    "lora" to "Meshtastic LoRa: traceroute — hops, per-hop SNR and round-trip time. Uses airtime.",
    "reticulum" to "Reticulum: rnprobe to a contact over whichever interface rnsd routes it " +
      "(RNode LoRa, mesh, eth0). Shows RTT, hops and RNode RSSI/SNR. Can take ~40 s.",
  )

/** web: ltMeshPeers(st) — mesh peers by node id ("0047" -> 47). */
fun ltMeshPeers(st: JsonElement): LinkedHashMap<String, Int> {
  val ids = sortedSetOf<Int>()
  val re = Regex("""^10\.20\.1\.(\d+)$""")
  fun add(ip: String?) {
    re.find(ip ?: "")?.let { ids += it.groupValues[1].toInt() }
  }
  st["mesh_nodes"].arr.forEach { add(it["node"].str) }
  st["neighbour_nodes"].arr.forEach { add(it["node"].str) }
  st["wifi_peers"].arr.forEach { add(it["ipv4"].str) }
  st["halow_peers"].arr.forEach { add(it["ipv4"].str) }
  val out = LinkedHashMap<String, Int>()
  ids.forEach { out[it.toString().padStart(4, '0')] = it }
  return out
}

/** web: ids.map((x, i) => (i ? `${snr[i-1] ?? "?"}dB → ` : "") + x).join(" ") */
fun trHops(ids: List<JsonElement>, snr: List<JsonElement>): String =
  ids
    .mapIndexed { i, x ->
      (if (i > 0) "${snr.getOrNull(i - 1)?.takeUnless { it.isNull }?.js ?: "?"}dB → " else "") + x.js
    }
    .joinToString(" ")

/** web: ltTraceHtml(tr) */
fun ltTraceBlocks(tr: JsonElement): List<Block> = blocks {
  val k = "Traceroute (${ago(tr["ts"])})"
  if (tr["pending"].truthy) return@blocks kv(k, "waiting for reply…")
  if (tr["error"].truthy) return@blocks kv(k, "failed: ${tr["error"].js}")
  val r = tr["route"]
  val back = r["back"].arr
  kv(k, trHops(r["towards"].arr, r["snr_towards"].arr))
  if (back.isNotEmpty()) kv("Back", trHops(back, r["snr_back"].arr))
  kv("Hops", "${r["towards"].arr.size - 2} towards" + (if (back.isNotEmpty()) " / ${back.size - 2} back" else ""))
  if (!tr["rtt_s"].isNull) kv("Round trip", "${tr["rtt_s"].js} s")
}

private fun vOrNull(e: JsonElement?): String? = if (e.isNull) null else e.js

/** web: ltResultHtml(kind, r) */
fun ltResultBlocks(kind: String, r: JsonElement): List<Block> = blocks {
  fun lossCls(p: JsonElement?) = if (p.num == 0.0) C.Ok else C.Warn
  when (kind) {
    "ping" -> {
      val rtt = r["rtt_ms"]
      kv("Ping", "${r["dev"].js} → ${r["peer_ip"].js}")
      kv("Received", "${r["received"].js}/${r["sent"].js} (loss ${r["loss_pct"].js}%)", lossCls(r["loss_pct"]))
      kv("RTT min/avg/max", if (rtt.truthy) "${rtt["min"].js} / ${rtt["avg"].js} / ${rtt["max"].js} ms" else null)
    }
    "iperf" -> {
      val send = r["direction"].str == "send"
      kv("Throughput", "${if (send) "send" else "receive"} ${r["dev"].js} ${if (send) "→" else "←"} ${r["peer_ip"].js}")
      kv("Rate", "${r["mbps"].js} Mbit/s", C.Ok)
      kv("Transferred", "${fmtBytes(r["bytes"].num)} in ${r["seconds"].js} s")
      kv("Retransmits", vOrNull(r["retransmits"]))
    }
    else -> {
      if (r["error"].truthy && !r["sent"].truthy) return@blocks warn(r["error"].js)
      val phy =
        listOfNotNull(
            vOrNull(r["rssi_dbm"])?.let { "RSSI $it dBm" },
            vOrNull(r["snr_db"])?.let { "SNR $it dB" },
            vOrNull(r["quality_pct"])?.let { "quality $it%" },
          )
          .joinToString(" · ")
      kv("Probe", "<${r["dest"].js}>")
      kv("Received", "${r["received"].js}/${r["sent"].js} (loss ${r["loss_pct"].js}%)", lossCls(r["loss_pct"]))
      kv("RTT avg", vOrNull(r["rtt_avg_ms"])?.let { "$it ms" })
      kv("Hops", vOrNull(r["hops"]))
      kv("Interface", vOrNull(r["interface"]))
      kv("Signal", phy.ifEmpty { null })
    }
  }
}

/** web: ltRun(S, kind, arg) — one link test; the result lands in LT.result. */
suspend fun ltRun(s: Shell, kind: String, arg: Any? = null) {
  val lt = St.LT
  if (lt.busy) return s.msg("a test is already running", false)
  val url: String
  val body: JsonElement
  val label: String
  if (kind == "ping" || kind == "iperf") {
    val peer = ltMeshPeers(s.api.get("/api/v1/status").d)[lt.mesh] ?: return s.msg("pick a peer", false)
    if (kind == "ping") {
      url = "/api/v1/linktest/ping"
      body = jobj("link" to lt.link, "peer_id" to peer, "count" to 5)
      label = "ping"
    } else {
      url = "/api/v1/linktest/iperf"
      body = jobj("link" to lt.link, "peer_id" to peer, "secs" to 5, "reverse" to (arg == true))
      label = "throughput test (5 s)"
    }
  } else if (kind == "traceroute") {
    val n = arg as? JsonElement ?: return s.msg("pick a node", false)
    return mcAction(s, n["id"].str ?: "", "traceroute")
  } else {
    val dest = arg as? String ?: return s.msg("pick a contact", false)
    url = "/api/v1/linktest/rnprobe"
    body = jobj("dest" to dest)
    label = "rnprobe"
  }
  lt.busy = true
  s.msg("$label running…")
  try {
    val r = s.api.send("POST", url, body)
    if (!r.ok) {
      val d = r.d["detail"]
      val det = if (d is JsonPrimitive) d.content else (d?.toString() ?: "\"error\"")
      lt.result = listOf(Block.Line(listOf(t("$label failed: $det")), C.Warn))
      s.msg("$label failed", false)
    } else {
      lt.result = ltResultBlocks(kind, r.d)
      s.msg("$label done")
    }
  } finally {
    lt.busy = false
  }
  s.reload()
}