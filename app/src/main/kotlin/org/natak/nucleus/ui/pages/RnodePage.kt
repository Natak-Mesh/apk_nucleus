package org.natak.nucleus.ui.pages

import org.natak.nucleus.net.arr
import org.natak.nucleus.net.bool
import org.natak.nucleus.net.get
import org.natak.nucleus.net.int
import org.natak.nucleus.net.jsNum
import org.natak.nucleus.net.num
import org.natak.nucleus.net.str
import org.natak.nucleus.net.stringify
import org.natak.nucleus.net.with
import org.natak.nucleus.ui.shell.Item
import org.natak.nucleus.ui.shell.PageCtx
import org.natak.nucleus.ui.shell.Shell
import org.natak.nucleus.ui.shell.content

/** web: saveRnode(S) — read-modify-write only the rnode_* keys. */
suspend fun saveRnode(s: Shell) {
  val rn = St.RN ?: return s.msg("nothing to save", false)
  val cfg = s.configNoDerived()
  val ret =
    cfg["reticulum"]
      .with("rnode_enabled", rn.enabled)
      .with("rnode_frequency", rn.frequency)
      .with("rnode_bandwidth", rn.bandwidth)
      .with("rnode_txpower", rn.txpower)
      .with("rnode_spreadingfactor", rn.spreadingfactor)
      .with("rnode_codingrate", rn.codingrate)
  val r = s.api.send("PUT", "/api/v1/config", cfg.with("reticulum", ret))
  if (r.ok) s.msg("RNode saved — not yet applied; press Apply to restart rnsd")
  else s.msg("validation failed: " + r.d["detail"].stringify(), false)
}

/** web: PAGES.rns_rnode — RNode LoRa settings, bounds from /api/v1/config/schema. */
suspend fun buildRnsRnode(ctx: PageCtx): List<Item> {
  if (St.RN_SCHEMA == null) {
    val r = ctx.api.get("/api/v1/config/schema")
    if (!r.ok) return listOf(content { off("could not load config schema") })
    St.RN_SCHEMA = r.d["\$defs"]["ReticulumConfig"]["properties"]
  }
  if (St.RN == null) {
    val rc = ctx.api.get("/api/v1/config").d["reticulum"]
    St.RN = St.Rnode(
      enabled = rc["rnode_enabled"].bool != false,
      frequency = rc["rnode_frequency"].num?.toLong(),
      bandwidth = rc["rnode_bandwidth"].int,
      txpower = rc["rnode_txpower"].int,
      spreadingfactor = rc["rnode_spreadingfactor"].int,
      codingrate = rc["rnode_codingrate"].int,
    )
  }
  val rn = St.RN!!
  val p = St.RN_SCHEMA
  fun numRow(key: String, get: () -> Int?, set: (Int) -> Unit): Item {
    val prop = p[key]
    return Item.Num(prop["title"].str ?: key, get(), prop["minimum"].int, prop["maximum"].int) { v -> set(v) }
  }
  val bw = p["rnode_bandwidth"]
  return listOf(
    content {
      hint("USB LoRa radio for Reticulum. All nodes on this link must use identical radio settings. " +
        "Save, then Apply to restart rnsd.")
    },
    Item.Select("RNode", listOf("on", "off"), if (rn.enabled) "on" else "off") { v -> rn.enabled = v == "on" },
    // Frequency: Hz with a wide range -> free text, shown/edited in MHz.
    Item.Text("Frequency (MHz)", rn.frequency?.let { jsNum(it / 1e6) } ?: "") { v ->
      v.toDoubleOrNull()?.let { rn.frequency = Math.round(it * 1e6) }
    },
    Item.Select("Bandwidth (kHz)", bw["enum"].arr.mapNotNull { it.num }.map { jsNum(it / 1000) },
      rn.bandwidth?.let { jsNum(it / 1000.0) } ?: "") { v ->
      v.toDoubleOrNull()?.let { rn.bandwidth = Math.round(it * 1000).toInt() }
    },
    numRow("rnode_spreadingfactor", { rn.spreadingfactor }, { rn.spreadingfactor = it }),
    numRow("rnode_codingrate", { rn.codingrate }, { rn.codingrate = it }),
    numRow("rnode_txpower", { rn.txpower }, { rn.txpower = it }),
    Item.Button("» Save (not applied)") { saveRnode(it) },
    Item.Button("» Apply") { applyCfg(it, false) },
    Item.Button("» Reload") {
      St.RN = null
      it.reload()
    },
  )
}