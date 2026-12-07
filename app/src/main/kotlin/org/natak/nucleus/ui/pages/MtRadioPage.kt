package org.natak.nucleus.ui.pages

import org.natak.nucleus.net.bool
import org.natak.nucleus.net.get
import org.natak.nucleus.net.int
import org.natak.nucleus.net.num
import org.natak.nucleus.net.truthy
import org.natak.nucleus.ui.shell.Block
import org.natak.nucleus.ui.shell.Item
import org.natak.nucleus.ui.shell.PageCtx
import org.natak.nucleus.ui.shell.Shell
import org.natak.nucleus.ui.shell.b
import org.natak.nucleus.ui.shell.blocks

/** web: mtFreqLine(F) — real band edges for the selected slot. */
fun mtFreqBlocks(f: St.Freq?): List<Block> = blocks {
  if (f == null) return@blocks hint("frequency: —")
  fun fmt(n: Double) = (Math.round(n * 1000) / 1000.0).fixed(3)
  if (f.lowMhz == null || f.highMhz == null) {
    hint("slot ${f.resolvedSlot ?: ""} out of range (region allows 1–${f.numSlots ?: ""})")
  } else {
    val band = "${fmt(f.lowMhz)}–${fmt(f.highMhz)} MHz"
    if (f.auto) hint("auto → slot ", b("${f.resolvedSlot ?: ""}"), " · ", b(band))
    else hint("slot ", b("${f.resolvedSlot ?: ""}"), " · ", b(band))
  }
}

/** web: mtFetchFreq() — pure server-side math, no radio access; null on error. */
suspend fun mtFetchFreq(s: Shell): St.Freq? {
  val m = St.M ?: return null
  val q = "region=" + enc(m.region.ifEmpty { "US" }) + "&preset=" + enc(m.modemPreset.ifEmpty { "LONG_FAST" }) +
    "&name=" + enc(m.channelName) + "&slot=" + m.frequencySlot
  val r = s.api.get("$MB/freq?$q")
  if (!r.ok) return null
  val d = r.d
  return St.Freq(
    lowMhz = d["low_mhz"].num, highMhz = d["high_mhz"].num, resolvedSlot = d["resolved_slot"].int,
    numSlots = d["num_slots"].int, auto = d["auto"].bool == true, bandwidthKhz = d["bandwidth_khz"].num,
    freqStartMhz = d["freq_start_mhz"].num,
  )
}

/** web: mtRefreshFreq(freqRow, refetch) — after a field edit. */
fun mtRefreshFreq(s: Shell, refetch: Boolean) {
  val mf = St.MF
  val m = St.M ?: return
  if (!refetch && mf?.numSlots != null && mf.bandwidthKhz != null && mf.freqStartMhz != null) {
    // Slot-only change: recompute edges from the known grid (freq_start + bw).
    val slot = m.frequencySlot
    val bwMhz = mf.bandwidthKhz / 1000
    val resolved = if (slot != 0) slot else (mf.resolvedSlot ?: 0) // 0 keeps the auto slot
    var f = mf.copy(auto = slot == 0, resolvedSlot = resolved)
    f = if (resolved in 1..mf.numSlots) {
      val centre = mf.freqStartMhz + bwMhz / 2 + (resolved - 1) * bwMhz
      f.copy(lowMhz = centre - bwMhz / 2, highMhz = centre + bwMhz / 2)
    } else f.copy(lowMhz = null, highMhz = null)
    St.MF_SHOWN = f
    return
  }
  s.launch {
    val f = mtFetchFreq(s)
    if (f != null) St.MF = f
    St.MF_SHOWN = f
  }
}

/** web: PAGES.mt_radio — fields written to the radio by hand, plus read / apply. */
suspend fun buildMtRadio(ctx: PageCtx): List<Item> {
  if (St.M == null) {
    val d = ctx.api.get("$MB/config").d
    if (d["config"].truthy) meshFillFrom(d["config"]!!)
  }
  val items = mutableListOf<Item>(
    Item.Button("» Read config from radio") { radioOp(it, "$MB/config/read", null, "read") },
  )
  val m = St.M ?: return items
  val s = ctx.shell
  St.MF = mtFetchFreq(s)
  St.MF_SHOWN = St.MF
  val slotMax = St.MF?.numSlots ?: 104
  items += Item.Text("Long name", m.owner, max = 39) { v -> m.owner = v }
  items += Item.Text("Short name", m.ownerShort, max = 4) { v -> m.ownerShort = v }
  items += Item.Select("Modem preset", MODEMS, m.modemPreset) { v -> m.modemPreset = v; mtRefreshFreq(s, true) }
  items += Item.Num("Freq slot (0=auto)", m.frequencySlot, 0, slotMax) { v -> m.frequencySlot = v; mtRefreshFreq(s, false) }
  items += Item.Content(listOf(Block.Dyn { mtFreqBlocks(St.MF_SHOWN) }))
  items += Item.Text("Channel name", m.channelName, max = 11) { v -> m.channelName = v; mtRefreshFreq(s, true) }
  items += Item.Select("Encryption key", PSK_MODES, m.pskMode) { v -> m.pskMode = v }
  items += Item.Select("Region", REGIONS, m.region) { v -> m.region = v; mtRefreshFreq(s, true) }
  items += Item.Num("Hop limit", m.hopLimit, 1, 7) { v -> m.hopLimit = v }
  items += Item.Num("TX power (dBm)", m.txPower, 0, 30) { v -> m.txPower = v }
  items += Item.Select("Role", ROLES, m.role) { v -> m.role = v }
  items += Item.Button("» Apply to radio (reboots, ~30-120s)") { meshApply(it) }
  return items
}