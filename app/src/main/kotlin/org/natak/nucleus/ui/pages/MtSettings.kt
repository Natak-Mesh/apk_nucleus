package org.natak.nucleus.ui.pages

import org.natak.nucleus.net.bool
import org.natak.nucleus.net.detail
import org.natak.nucleus.net.get
import org.natak.nucleus.net.int
import org.natak.nucleus.net.jobj
import org.natak.nucleus.net.stringify
import org.natak.nucleus.net.with
import org.natak.nucleus.ui.shell.Item
import org.natak.nucleus.ui.shell.PageCtx
import org.natak.nucleus.ui.shell.Shell
import org.natak.nucleus.ui.shell.content

/** web: saveHeartbeat(S) */
suspend fun saveHeartbeat(s: Shell) {
  val hb = St.HB ?: return s.msg("nothing to save", false)
  val cfg = s.configNoDerived()
  val mt = cfg["meshtastic"].with("heartbeat",
    jobj("enabled" to hb.enabled, "interval_secs" to (hb.intervalSecs.takeIf { it != 0 } ?: 300)))
  val r = s.api.send("PUT", "/api/v1/config", cfg.with("meshtastic", mt))
  if (r.ok) s.msg("heartbeat saved — active within one bridge cycle (~10s)")
  else s.msg("save failed: " + r.d["detail"].stringify(), false)
}

/** web: sendHeartbeatNow(S) */
suspend fun sendHeartbeatNow(s: Shell) {
  s.msg("sending heartbeat…")
  val r = s.api.send("POST", "/api/v1/meshtastic/heartbeat", jobj())
  if (r.ok) s.msg("heartbeat sent") else s.msg("send failed: " + r.d.detail(), false)
}

/** web: saveTxRateLimit(S) */
suspend fun saveTxRateLimit(s: Shell) {
  val txr = St.TXR ?: return s.msg("nothing to save", false)
  val cfg = s.configNoDerived()
  val r = s.api.send("PUT", "/api/v1/config",
    cfg.with("meshtastic", cfg["meshtastic"].with("tx_min_interval_secs", txr)))
  if (r.ok) s.msg("TX rate limit saved — active within one bridge cycle (~10s)")
  else s.msg("save failed: " + r.d["detail"].stringify(), false)
}

/** web: PAGES.mt_heartbeat */
suspend fun buildMtHeartbeat(ctx: PageCtx): List<Item> {
  if (St.HB == null) {
    val hb = ctx.api.get("/api/v1/config").d["meshtastic"]["heartbeat"]
    St.HB = St.Heartbeat(hb["enabled"].bool != false, hb["interval_secs"].int ?: 300)
  }
  val hb = St.HB!!
  return listOf(
    content {
      hint("Keeps this node in peers' LoRa list without ATAK traffic. Nodes drop off after 15 min of silence.")
    },
    Item.Select("Heartbeat", listOf("on", "off"), if (hb.enabled) "on" else "off") { v -> hb.enabled = v == "on" },
    Item.Num("Interval (s)", hb.intervalSecs, 60, 3600) { v -> hb.intervalSecs = v },
    Item.Button("» Save heartbeat") { saveHeartbeat(it) },
    Item.Button("» Send heartbeat now") { sendHeartbeatNow(it) },
  )
}

/** web: PAGES.mt_txrate */
suspend fun buildMtTxrate(ctx: PageCtx): List<Item> {
  if (St.TXR == null) St.TXR = ctx.api.get("/api/v1/config").d["meshtastic"]["tx_min_interval_secs"].int ?: 2
  return listOf(
    content {
      hint("Min seconds between LoRa transmissions of the same CoT UID. 0 disables the limit.")
    },
    Item.Num("TX rate limit (s)", St.TXR, 0, 3600) { v -> St.TXR = v },
    Item.Button("» Save TX rate limit") { saveTxRateLimit(it) },
  )
}