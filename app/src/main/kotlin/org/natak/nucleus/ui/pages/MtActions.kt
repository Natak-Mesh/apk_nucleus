package org.natak.nucleus.ui.pages

import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonElement
import org.natak.nucleus.net.arr
import org.natak.nucleus.net.detail
import org.natak.nucleus.net.get
import org.natak.nucleus.net.int
import org.natak.nucleus.net.jobj
import org.natak.nucleus.net.js
import org.natak.nucleus.net.str
import org.natak.nucleus.net.truthy
import org.natak.nucleus.ui.shell.Shell

// Meshtastic radio ops (web: radioOp, meshApply, meshImportUrl, loadPeers, joinPeer).

val MODEMS = listOf("LONG_FAST", "LONG_SLOW", "LONG_MODERATE", "MEDIUM_FAST", "MEDIUM_SLOW", "SHORT_FAST",
  "SHORT_SLOW", "SHORT_TURBO")
val REGIONS = listOf("US", "EU_433", "EU_868", "ANZ", "CN", "JP", "KR", "TW", "RU", "IN", "NZ_865", "TH", "UA_433",
  "UA_868", "LORA_24")
val ROLES = listOf("CLIENT", "CLIENT_MUTE", "CLIENT_HIDDEN", "TRACKER", "TAK", "TAK_TRACKER", "SENSOR", "ROUTER",
  "ROUTER_CLIENT", "ROUTER_LATE", "REPEATER")
val PSK_MODES = listOf("keep", "random", "default", "none")

/** web: meshFillFrom(cfg) */
fun meshFillFrom(cfg: JsonElement) {
  val region = cfg["region"].str
  St.M = St.MeshCfg(
    owner = cfg["owner"].str ?: "",
    ownerShort = cfg["owner_short"].str ?: "",
    modemPreset = cfg["modem_preset"].str?.ifEmpty { null } ?: "LONG_FAST",
    frequencySlot = cfg["frequency_slot"].int ?: 0,
    channelName = cfg["channel_name"].str ?: "",
    pskMode = "keep",
    region = if (!region.isNullOrEmpty() && region != "UNSET") region else "US",
    hopLimit = cfg["hop_limit"].int ?: 3,
    txPower = cfg["tx_power"].int ?: 30,
    role = cfg["role"].str?.ifEmpty { null } ?: "CLIENT",
    channelUrl = cfg["channel_url"].str ?: "",
    base = cfg,
  )
}

/** web: radioOp(S, url, body, label) — POST, then poll op-status every 2 s (≤ 90×). */
suspend fun radioOp(s: Shell, url: String, body: JsonElement?, label: String) {
  s.msg("$label…")
  val r = s.api.send("POST", url, body)
  if (!(r.ok && r.d["started"].truthy)) return s.msg("$label failed: ${r.d.detail()}", false)
  for (i in 0 until 90) {
    delay(2000)
    val st = s.api.get("$MB/config/op-status").d
    when (st["status"].str) {
      "done" -> {
        if (st["config"].truthy) meshFillFrom(st["config"]!!)
        s.reload()
        s.msg("$label done")
        return
      }
      "error" -> return s.msg("$label failed: ${st["error"].js}", false)
    }
    s.msg("$label… (${(i + 1) * 2}s)")
  }
  s.msg("$label timed out", false)
}

/** web: meshApply(S) */
suspend fun meshApply(s: Shell) {
  val m = St.M ?: return s.msg("read config first", false)
  val changes =
    linkedMapOf<String, Any?>(
      "owner" to m.owner.trim(), "owner_short" to m.ownerShort.trim(),
      "modem_preset" to m.modemPreset, "frequency_slot" to m.frequencySlot,
      "hop_limit" to m.hopLimit, "tx_power" to m.txPower,
      "role" to m.role, "channel_name" to m.channelName.trim(), "region" to m.region,
    )
  changes.entries.removeAll { it.value == "" }
  if (m.pskMode != "keep") changes["psk"] = m.pskMode
  if (changes["region"] == m.base["region"].str) changes.remove("region")
  if (changes["frequency_slot"] == m.base["frequency_slot"].int) changes.remove("frequency_slot")
  if (changes.containsKey("psk") && !s.confirm(
      "Change the encryption key? Other radios can't communicate until they " +
        "receive the new channel URL (QR / paste / peer join).")) return
  radioOp(s, "$MB/config/apply", jobj("changes" to changes), "apply")
}

/** web: meshImportUrl(S) */
suspend fun meshImportUrl(s: Shell) {
  val url = St.MCHURL.trim()
  if (url.isEmpty()) return s.msg("enter a channel URL in the field first", false)
  radioOp(s, "$MB/config/channel-url", jobj("url" to url), "apply")
}

/** web: loadPeers(S) */
suspend fun loadPeers(s: Shell) {
  s.msg("querying Nucleus devices on the wifi mesh for Meshtastic configs…")
  val r = s.api.get("$MB/peers")
  if (!r.ok) return s.msg("peer query failed: " + r.d.detail(), false)
  St.PEERS = St.Peers(r.d["peers"].arr, r.d["local"] ?: jobj())
  val n = St.PEERS!!.peers.size
  s.reload()
  s.msg(
    if (n > 0) "$n Nucleus peer${if (n == 1) "" else "s"} found — select a Join row to copy its channel"
    else "no other Nucleus devices reachable on the wifi mesh",
    n > 0,
  )
}

/** web: joinPeer(S, ip) */
suspend fun joinPeer(s: Shell, ip: String) {
  if (!s.confirm("Join $ip's Meshtastic channel? Copies its channel name, key, region, " +
      "preset and slot to this device's Meshtastic radio (role, TX power, hop limit unchanged). " +
      "Meshtastic radio reboots.")) return
  radioOp(s, "$MB/config/join-peer", jobj("host" to ip), "join")
  // Refresh the comparison, keeping radioOp's result message.
  val keep = s.msgNow
  val r = s.api.get("$MB/peers")
  if (r.ok) St.PEERS = St.Peers(r.d["peers"].arr, r.d["local"] ?: jobj())
  s.reload()
  keep?.let { s.msg(it.text, it.ok) }
}