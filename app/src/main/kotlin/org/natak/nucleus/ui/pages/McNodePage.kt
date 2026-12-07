package org.natak.nucleus.ui.pages

import kotlinx.serialization.json.JsonElement
import org.natak.nucleus.net.arr
import org.natak.nucleus.net.get
import org.natak.nucleus.net.isNull
import org.natak.nucleus.net.js
import org.natak.nucleus.net.num
import org.natak.nucleus.net.str
import org.natak.nucleus.net.truthy
import org.natak.nucleus.ui.shell.Item
import org.natak.nucleus.ui.shell.PageCtx
import org.natak.nucleus.ui.shell.content

/** web: PAGES.mc_node — node detail + actions. */
suspend fun buildMcNode(ctx: PageCtx): List<Item> {
  (ctx.params as? String)?.let { St.MC_NODE = it }
  val r = ctx.api.get("$MC/nodes")
  val n =
    (if (r.ok) r.d["nodes"].arr else emptyList()).find { it["id"].str == St.MC_NODE }
      ?: return listOf(content { off("node ${St.MC_NODE ?: ""} not in node list") })
  val id = n["id"].str ?: ""
  val pos = n["position"]
  fun v(e: JsonElement?) = if (e.isNull) "—" else e.js
  val items = mutableListOf<Item>()
  items +=
    content {
      kv("Name", "${n["long_name"].js} (${n["short_name"].js})")
      kv("ID", id)
      kv("Hardware", n["hw_model"].str)
      kv("Role", n["role"].str)
      kv("Last heard", ago(n["last_heard"]))
      kv("Hops / SNR", "${v(n["hops_away"])} / ${v(n["snr"])} dB")
      kv("Battery", if (!n["battery"].isNull) "${n["battery"].js}%" +
        (if (n["voltage"].truthy) " (${(n["voltage"].num ?: 0.0).fixed(2)} V)" else "") else null)
      kv("Ch util / air TX",
        n["channel_util"].num?.let { "${it.fixed(1)}% / ${(n["air_util_tx"].num ?: 0.0).fixed(1)}%" })
      kv("Uptime", if (!n["uptime"].isNull) fmtDur(n["uptime"].num) else null)
      kv("Position", if (pos.truthy) "${(pos["lat"].num ?: 0.0).fixed(5)}, ${(pos["lon"].num ?: 0.0).fixed(5)}" +
        (if (!pos["alt"].isNull) " · ${pos["alt"].js} m" else "") else null)
      kv("Distance", n["distance_m"].num?.let { "${mcDist(it)} · ${n["bearing"].js}°" })
      val tr = n["traceroute"]
      if (tr.truthy) {
        var tt = if (tr["pending"].truthy) "waiting for reply…" else if (tr["error"].truthy) "failed: ${tr["error"].js}" else ""
        val route = tr["route"]
        if (route.truthy) {
          tt = trHops(route["towards"].arr, route["snr_towards"].arr) +
            (if (route["back"].arr.isNotEmpty()) " | back: ${trHops(route["back"].arr, route["snr_back"].arr)}" else "")
        }
        kv("Traceroute (${ago(tr["ts"])})", tt)
      }
    }
  val fav = n["favorite"].truthy
  val ign = n["ignored"].truthy
  items += Item.Nav("» DIRECT MESSAGE", "mc_chat", St.Chat(id, mcNodeName(n)))
  items += Item.Button("» TRACEROUTE") { mcAction(it, id, "traceroute") }
  items += Item.Button("» REQUEST POSITION") { mcAction(it, id, "request_position") }
  items += Item.Button("» REQUEST TELEMETRY") { mcAction(it, id, "request_telemetry") }
  items += Item.Button(if (fav) "» UNFAVORITE" else "» FAVORITE") { mcFlag(it, id, "favorite", !fav) }
  items += Item.Button(if (ign) "» UNIGNORE" else "» IGNORE") { mcFlag(it, id, "ignored", !ign) }
  return items
}