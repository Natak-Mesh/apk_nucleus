package org.natak.nucleus.ui.pages

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.JsonElement
import org.natak.nucleus.net.get
import org.natak.nucleus.net.num
import org.natak.nucleus.net.str

/**
 * Page-to-page state the web dashboard keeps in module globals (app.js lines
 * 156-410): working copies of forms, drafts, the open chat, caches. Kept for
 * the app's lifetime, like a browser tab.
 */
object St {
  // ── Meshtastic radio config (web: M, MF, MCHURL, HB, TXR, PEERS) ──
  class MeshCfg(
    var owner: String,
    var ownerShort: String,
    var modemPreset: String,
    var frequencySlot: Int,
    var channelName: String,
    var pskMode: String,
    var region: String,
    var hopLimit: Int,
    var txPower: Int,
    var role: String,
    var channelUrl: String,
    val base: JsonElement,
  )

  var M: MeshCfg? = null

  /** A /meshtastic/freq descriptor (web: MF / F in mtFreqLine). */
  data class Freq(
    val lowMhz: Double?,
    val highMhz: Double?,
    val resolvedSlot: Int?,
    val numSlots: Int?,
    val auto: Boolean,
    val bandwidthKhz: Double?,
    val freqStartMhz: Double?,
  )

  /** Last server descriptor (web: MF). */
  var MF: Freq? = null
  /** Readout shown on the page; snapshot state so it redraws live (web: freqRow.html + S.redraw). */
  var MF_SHOWN by mutableStateOf<Freq?>(null)
  var MCHURL = ""

  class Heartbeat(var enabled: Boolean, var intervalSecs: Int)

  var HB: Heartbeat? = null
  var TXR: Int? = null

  class Peers(val peers: List<JsonElement>, val local: JsonElement)

  var PEERS: Peers? = null

  // ── Config / HaLow / RNode (web: CFG, HL, HL_REF_OPEN, RN, RN_SCHEMA) ──
  class Halow(var enabled: Boolean, var bandwidthMhz: Int, var channel: Int)

  var HL: Halow? = null
  var HL_REF_OPEN by mutableStateOf(false)

  class Rnode(
    var enabled: Boolean,
    var frequency: Long?,
    var bandwidth: Int?,
    var txpower: Int?,
    var spreadingfactor: Int?,
    var codingrate: Int?,
  )

  var RN: Rnode? = null
  var RN_SCHEMA: JsonElement? = null

  // ── modem73 (web: M73_VIEW, M73_EDIT; sockets live in Ws) ──
  var M73_VIEW: JsonElement? = null

  class M73Edit(
    var txLevel: Int?,
    var rxGain: Int?,
    var txGain: Int?,
    var mode: String?,
    var enabled: Boolean,
    var callsign: String,
  )

  var M73_EDIT: M73Edit? = null

  // ── Reticulum DMs (web: RNS_*) ──
  var RNS_DRAFT = ""
  var RNS_ADD_HASH = ""
  var RNS_ADD_NAME = ""
  val RNS_CACHE = mutableMapOf<String, MutableList<JsonElement>>()
  val RNS_PATH_SEEN = mutableMapOf<String, Long>()

  /** web: rnsUpsert(m) — merge a DM into the per-peer cache. */
  @Synchronized
  fun rnsUpsert(m: JsonElement?) {
    val peer = m["peer"].str ?: return
    val list = RNS_CACHE.getOrPut(peer) { mutableListOf() }
    val i =
      list.indexOfFirst {
        it["ts"].num == m["ts"].num && it["direction"].str == m["direction"].str && it["text"].str == m["text"].str
      }
    if (i >= 0) list[i] = m!! else list.add(m!!)
    list.sortBy { it["ts"].num ?: 0.0 }
  }

  // ── Meshtastic client (web: MC_*) ──
  var MC_DRAFT = ""

  data class Chat(val chat: String, val title: String?)

  var MC_CUR: Chat? = null
  var MC_NODE: String? = null

  data class Reply(val chat: String, val pktId: JsonElement, val from: String, val text: String)

  var MC_REPLY: Reply? = null
  var MC_LAST_CHAT: String? = null
  var MC_LAST: List<JsonElement> = emptyList()
  var MC_FILTER = ""
  var MC_SORT = "heard"
  var MC_SHOW = "all"

  // ── Link test (web: LT) ──
  object LT {
    var link = "wifi"
    var mesh = ""
    var lora = ""
    var rns = ""
    var result: List<org.natak.nucleus.ui.shell.Block> = emptyList()
    var busy = false
  }

  // ── Voice / Tailscale (web: VOICE_CH, TS_*) ──
  var VOICE_CUR: Int? = null
  var VOICE_HAS = false
  var TS_AUTHKEY = ""
  var TS_ACCT: String? = null
  var TS_ACCT_IDS: Map<String, String> = emptyMap()
  /** web: #ts-auth slot — login URL shown until the next successful connect. */
  var TS_AUTH_URL by mutableStateOf<String?>(null)

  /** web: #upd-log — update log lines written while polling progress. */
  var UPD_LOG by mutableStateOf<List<String>?>(null)
}