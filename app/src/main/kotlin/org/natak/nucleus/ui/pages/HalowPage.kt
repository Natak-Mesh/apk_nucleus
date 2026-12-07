package org.natak.nucleus.ui.pages

import org.natak.nucleus.net.arr
import org.natak.nucleus.net.bool
import org.natak.nucleus.net.get
import org.natak.nucleus.net.int
import org.natak.nucleus.net.isNull
import org.natak.nucleus.net.js
import org.natak.nucleus.net.obj
import org.natak.nucleus.net.str
import org.natak.nucleus.net.stringify
import org.natak.nucleus.net.truthy
import org.natak.nucleus.net.with
import org.natak.nucleus.ui.shell.Block
import org.natak.nucleus.ui.shell.C
import org.natak.nucleus.ui.shell.Item
import org.natak.nucleus.ui.shell.PageCtx
import org.natak.nucleus.ui.shell.Shell
import org.natak.nucleus.ui.shell.b
import org.natak.nucleus.ui.shell.blocks
import org.natak.nucleus.ui.shell.cell
import org.natak.nucleus.ui.shell.content
import org.natak.nucleus.ui.shell.t

/** web: deployHalow(S) — PUT the edited halow block, then apply. */
suspend fun deployHalow(s: Shell) {
  val hl = St.HL ?: return s.msg("nothing to deploy", false)
  val cfg0 = s.configNoDerived()
  val halow =
    cfg0["halow"].with("enabled", hl.enabled).with("bandwidth_mhz", hl.bandwidthMhz).with("channel", hl.channel)
  val put = s.api.send("PUT", "/api/v1/config", cfg0.with("halow", halow))
  if (!put.ok) return s.msg("validation failed: " + put.d["detail"].stringify(), false)
  val r = s.api.send("POST", "/api/v1/apply?dry_run=false")
  if (!r.ok) return s.msg("apply failed", false)
  St.HL = null
  val n = r.d["changed"].arr.size
  val m =
    if (n == 0) "no changes — system in sync"
    else "deployed — changed $n file(s); units: " + units(r.d).ifEmpty { "none" }
  s.reload()
  s.msg(m)
}

private fun fmtMhz(n: Double): String = org.natak.nucleus.net.jsNum(Math.round(n * 10) / 10.0)

private fun centreMhz(ch: Int) = 902 + 0.5 * ch

/** web: PAGES.halow — HaLow status + config (only when halow0 is present). */
suspend fun buildHalow(ctx: PageCtx): List<Item> {
  val st = ctx.api.get("/api/v1/status").d
  val radio = st["radios"]["halow"]
  val cfg = ctx.api.get("/api/v1/config").d
  val der = cfg["_derived"]
  val chans: Map<Int, List<Int>> =
    der["halow_channels"].obj.mapNotNull { (k, v) -> k.toIntOrNull()?.let { it to v.arr.mapNotNull { c -> c.int } } }
      .toMap()
  if (St.HL == null) {
    val hw = cfg["halow"]
    St.HL = St.Halow(hw["enabled"].bool != false, hw["bandwidth_mhz"].int ?: 1, hw["channel"].int ?: 27)
  }
  val hl = St.HL!!
  val bws = chans.keys.sorted()
  val chOpts = chans[hl.bandwidthMhz] ?: emptyList()

  // Live readout follows the edited selection without a rebuild (web: rebuild on change).
  val readout = Block.Dyn {
    val c = centreMhz(hl.channel)
    blocks {
      hint("ch ", b(hl.channel.toString()), " · ", b("${fmtMhz(c)} MHz"), " centre · ",
        "${fmtMhz(c - hl.bandwidthMhz / 2.0)}–${fmtMhz(c + hl.bandwidthMhz / 2.0)} MHz · ",
        b("${hl.bandwidthMhz} MHz"), " wide")
    }
  }
  val refRows = bws.flatMap { bw ->
    (chans[bw] ?: emptyList()).map { ch ->
      val c = centreMhz(ch)
      listOf(cell(ch.toString()), cell("$bw MHz"), cell("${fmtMhz(c - bw / 2.0)}–${fmtMhz(c + bw / 2.0)} MHz"))
    }
  }
  val ref = Block.Details("Channel reference (US)", { St.HL_REF_OPEN }, { St.HL_REF_OPEN = it },
    listOf(Block.Table(listOf("Ch", "BW", "Band"), refRows, boldHead = true)))

  val svc = radio["service"].str ?: "unknown"
  val present = radio["present"].truthy
  val s = ctx.shell
  return listOf(
    content { title("Status") },
    content {
      table(null, listOf(
        listOf(cell("Interface"), cell(if (present) "present (halow0)" else "absent", if (present) C.Ok else C.Off)),
        listOf(cell("IP"), cell(der["halow_ip"].str ?: "—")),
        listOf(cell("Channel"), cell((if (!radio["channel"].isNull) radio["channel"].js else "—") +
          (if (!radio["freq_mhz"].isNull) " (${radio["freq_mhz"].js} MHz)" else ""))),
        listOf(cell("Bandwidth"), cell(if (!radio["bandwidth_mhz"].isNull) radio["bandwidth_mhz"].js + " MHz" else "—")),
        listOf(cell("Service"), cell(svc, if (svc == "active") C.Ok else C.Off)),
      ))
    },
    content {
      title("Settings")
      hint("SSID, password and country are shared with the Wi-Fi mesh — change them on the Radio Configuration page.")
    },
    Item.Select("Enabled", listOf("on", "off"), if (hl.enabled) "on" else "off") { v -> hl.enabled = v == "on" },
    Item.Select("Bandwidth (MHz)", bws.map { it.toString() }, hl.bandwidthMhz.toString()) { v ->
      hl.bandwidthMhz = v.toInt()
      // Keep channel valid for the new bandwidth (and refresh the channel list).
      val opts = chans[hl.bandwidthMhz] ?: emptyList()
      if (hl.channel !in opts) opts.firstOrNull()?.let { hl.channel = it }
      s.launch { s.reload() }
    },
    Item.Select("Channel (S1G)", chOpts.map { it.toString() }, hl.channel.toString()) { v -> hl.channel = v.toInt() },
    Item.Content(listOf(readout)),
    Item.Content(listOf(ref, Block.Hint(listOf(t("All nodes in the mesh must use the same bandwidth and channel.")))))
    ,
    content {
      title("SSID (read-only)")
      hint(b(der["halow_ssid"].str ?: "—"), " · country ", b(cfg["mesh"]["country"].str ?: "—"))
    },
    Item.Button("» Deploy") { deployHalow(it) },
  )
}