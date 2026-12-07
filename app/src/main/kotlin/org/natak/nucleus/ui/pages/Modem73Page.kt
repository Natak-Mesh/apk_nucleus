package org.natak.nucleus.ui.pages

import org.natak.nucleus.net.bool
import org.natak.nucleus.net.get
import org.natak.nucleus.net.int
import org.natak.nucleus.net.isNull
import org.natak.nucleus.net.num
import org.natak.nucleus.net.obj
import org.natak.nucleus.net.str
import org.natak.nucleus.ui.shell.Block
import org.natak.nucleus.ui.shell.Item
import org.natak.nucleus.ui.shell.PageCtx
import org.natak.nucleus.ui.shell.content

/** web: PAGES.rns_modem73 — RECEIVE / TRANSMIT / SETUP + frames heard. */
suspend fun buildRnsModem73(ctx: PageCtx): List<Item> {
  if (St.M73_VIEW == null || M73_WS.ws == null || M73_WS.poll) {
    val r = ctx.api.get("/api/v1/modem73/status")
    if (r.ok) St.M73_VIEW = r.d
  }
  val v = St.M73_VIEW ?: return listOf(content { off("modem73 status unavailable") })
  if (St.M73_EDIT == null) {
    fun cur(k: String) = if (!v["live"][k].isNull) v["live"][k] else v["saved"][k]
    St.M73_EDIT = St.M73Edit(
      txLevel = cur("tx_level").int,
      rxGain = cur("rx_gain").int,
      txGain = cur("tx_gain").int,
      mode = cur("mode").str,
      enabled = v["saved"]["enabled"].bool == true,
      callsign = v["saved"]["callsign"].str ?: "",
    )
  }
  val e = St.M73_EDIT!!
  val modes = v["modes"].obj
  fun modeLabel(k: String?): String {
    val m = modes[k ?: ""] ?: return k ?: ""
    return "$k (${((m["bitrate"].num ?: 0.0) / 1000).fixed(2)} kbps)"
  }
  val labelToKey = modes.keys.associateBy { modeLabel(it) }
  val sec = m73Sections(v)
  val s = ctx.shell
  val items = mutableListOf<Item>()
  if (sec.top.isNotEmpty()) items += Item.Content(sec.top)
  items += Item.Content(listOf(Block.Section("Receive")) + sec.rx)
  items += Item.Num("RX gain (0-35)", e.rxGain, 0, 35) { x -> e.rxGain = x; m73Live(s, "rx_gain", x) }
  items += Item.Content(listOf(Block.Section("Transmit")) + sec.tx)
  items += Item.Select("Mode", modes.keys.map { modeLabel(it) }, modeLabel(e.mode)) { x ->
    e.mode = labelToKey[x] ?: e.mode
  }
  items += Item.Num("TX level (%)", e.txLevel, 5, 100) { x -> e.txLevel = x; m73Live(s, "tx_level", x) }
  items += Item.Num("TX gain (0-37)", e.txGain, 0, 37) { x -> e.txGain = x; m73Live(s, "tx_gain", x) }
  items += Item.Button("» SEND TEST FRAME") { m73Test(it) }
  items += Item.Content(listOf(Block.Section("Setup")))
  items += Item.Select("modem73", listOf("on", "off"), if (e.enabled) "on" else "off") { x -> e.enabled = x == "on" }
  items += Item.Text("Callsign", e.callsign, max = 9, placeholder = v["callsign"].str?.ifEmpty { null } ?: "node id") { x ->
    e.callsign = x
  }
  items += Item.Button("» SAVE + APPLY") { m73Save(it) }
  items += Item.Content(listOf(Block.Section("Frames heard")))
  if (sec.table.isNotEmpty()) {
    items += Item.Content(sec.table)
    items += Item.Button("» CLEAR") { m73Clear(it) }
  } else {
    items += content { off("none") }
  }
  return items
}