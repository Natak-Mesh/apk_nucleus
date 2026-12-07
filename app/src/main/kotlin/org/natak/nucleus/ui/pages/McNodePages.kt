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
import org.natak.nucleus.ui.shell.t

/** web: PAGES.mc_nodes — filter, sort, show all / favorites / ignored. */
suspend fun buildMcNodes(ctx: PageCtx): List<Item> {
  val r = ctx.api.get("$MC/nodes")
  val all = if (r.ok) r.d["nodes"].arr else emptyList()
  val f = St.MC_FILTER.trim().lowercase()
  val list =
    all.filter { n ->
      val show =
        when (St.MC_SHOW) {
          "favorites" -> n["favorite"].truthy
          "ignored" -> n["ignored"].truthy
          else -> !n["ignored"].truthy
        }
      show && (f.isEmpty() || mcNodeName(n).lowercase().contains(f) ||
        (n["short_name"].str ?: "").lowercase().contains(f) || (n["id"].str ?: "").contains(f))
    }
  val num: ((JsonElement) -> Double)? =
    when (St.MC_SORT) {
      "hops" -> { n -> n["hops_away"].num ?: 99.0 }
      "snr" -> { n -> -(n["snr"].num ?: -99.0) }
      "distance" -> { n -> n["distance_m"].num ?: 1e12 }
      "name" -> null
      else -> { n -> -(n["last_heard"].num ?: 0.0) }
    }
  val byFav = compareBy<JsonElement> { if (it["favorite"].truthy) 0 else 1 }
  val sorted =
    if (num == null) list.sortedWith(byFav.thenBy { mcNodeName(it).lowercase() })
    else list.sortedWith(byFav.thenBy(num))
  val s = ctx.shell
  val items =
    mutableListOf<Item>(
      Item.Text("Filter", St.MC_FILTER, max = 40, placeholder = "name or !id") { v ->
        St.MC_FILTER = v
        s.launch { s.reload() }
      },
      Item.Select("Sort", listOf("heard", "name", "hops", "snr", "distance"), St.MC_SORT) { v -> St.MC_SORT = v },
      Item.Select("Show", listOf("all", "favorites", "ignored"), St.MC_SHOW) { v -> St.MC_SHOW = v },
      content {
        if (!r.ok || !r.d["bridge_running"].truthy) warn("cot-bridge not running")
        hint("${sorted.size} of ${all.size} nodes")
      },
    )
  sorted.forEach { n ->
    val bits =
      listOfNotNull(
        ago(n["last_heard"]),
        if (!n["hops_away"].isNull) n["hops_away"].js + "h" else null,
        if (!n["snr"].isNull) n["snr"].js + "dB" else null,
        if (!n["battery"].isNull) n["battery"].js + "%" else null,
        n["distance_m"].num?.let { mcDist(it) },
      )
    items +=
      Item.Nav("${if (n["favorite"].truthy) "★ " else ""}${mcNodeName(n)}  ·  ${bits.joinToString(" · ")}",
        "mc_node", n["id"].str)
  }
  return items
}

/** web: PAGES.mc_positions — distance + bearing, nearest first. */
suspend fun buildMcPositions(ctx: PageCtx): List<Item> {
  val r = ctx.api.get("$MC/nodes")
  val me = if (r.ok) r.d["me"] else null
  val list =
    (if (r.ok) r.d["nodes"].arr else emptyList())
      .filter { it["position"].truthy && !it["ignored"].truthy }
      .sortedBy { it["distance_m"].num ?: 1e12 }
  val items =
    mutableListOf<Item>(
      content {
        val mp = me["position"]
        if (me.truthy && mp.truthy)
          spans(listOf(t("me: ${(mp["lat"].num ?: 0.0).fixed(5)}, ${(mp["lon"].num ?: 0.0).fixed(5)}")))
        else warn("this node has no position — distance/bearing unavailable")
        if (list.isEmpty()) off("no nodes with a position")
      }
    )
  list.forEach { n ->
    val tm = n["position"]["time"].num?.takeIf { it != 0.0 } ?: n["last_heard"].num
    items +=
      Item.Nav("${mcNodeName(n)}  ·  ${mcDist(n["distance_m"].num)}" +
        (if (!n["bearing"].isNull) " · ${n["bearing"].js}°" else "") + "  ·  ${ago(tm)}", "mc_node", n["id"].str)
  }
  return items
}