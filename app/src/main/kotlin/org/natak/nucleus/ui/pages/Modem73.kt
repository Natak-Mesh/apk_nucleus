package org.natak.nucleus.ui.pages

import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonElement
import org.natak.nucleus.net.arr
import org.natak.nucleus.net.detail
import org.natak.nucleus.net.get
import org.natak.nucleus.net.isNull
import org.natak.nucleus.net.jobj
import org.natak.nucleus.net.js
import org.natak.nucleus.net.num
import org.natak.nucleus.net.str
import org.natak.nucleus.net.stringify
import org.natak.nucleus.net.truthy
import org.natak.nucleus.ui.shell.Block
import org.natak.nucleus.ui.shell.C
import org.natak.nucleus.ui.shell.Shell
import org.natak.nucleus.ui.shell.Span
import org.natak.nucleus.ui.shell.b
import org.natak.nucleus.ui.shell.blocks
import org.natak.nucleus.ui.shell.cell
import org.natak.nucleus.ui.shell.t
import org.natak.nucleus.ui.shell.tx

// modem73 helpers (web: m73Cls, m73Num, m73Val, m73Sections, m73Test, m73Clear, m73Live, m73Save).

/** web: m73Cls(kind, x) — targets: RX level -10..-30 dBFS, SNR >= 15 dB, BER < 1 %. */
fun m73Cls(kind: String, x: Double?): C {
  if (x == null) return C.Plain
  return when (kind) {
    "level" -> if (x == 0.0 || x > -6 || x < -40) C.Off else C.Ok
    "snr" -> if (x >= 15) C.Ok else if (x >= 10) C.Warn else C.Off
    "ber" -> if (x < 1) C.Ok else if (x < 3) C.Warn else C.Off
    else -> C.Plain
  }
}

fun m73Num(x: Double?, d: Int = 1): String = x?.fixed(d) ?: "—"

fun m73Val(kind: String, x: Double?, unit: String, d: Int = 1): Span =
  b(if (x == null) "—" else m73Num(x, d) + unit, m73Cls(kind, x))

class M73Sections(val top: List<Block>, val rx: List<Block>, val tx: List<Block>, val table: List<Block>)

private fun modeStr(a: JsonElement?) =
  "${a["modulation"].takeUnless { it.isNull }?.js ?: "?"} ${a["code_rate"].takeUnless { it.isNull }?.js ?: ""}"

/** web: m73Sections(v) */
fun m73Sections(v: JsonElement): M73Sections {
  val st = v["status"]
  val lv = v["live"]
  // Callsign-less entries are noise (hiss false syncs/decodes).
  val att = v["attempts"].arr.filter { it["callsign"].truthy && !it["ok"].isNull }
  val frames = v["frames"].arr.filter { it["callsign"].truthy }
  val a = att.firstOrNull()
  val f = frames.firstOrNull()
  val top = blocks {
    if (!v["online"].truthy) off("modem73 offline: ${v["error"].str?.ifEmpty { null } ?: "unknown"}")
    if (v["status"].truthy && !st["audio_connected"].truthy) off("sound card disconnected")
  }
  val last10 = att.take(10)
  val nOk = last10.count { it["ok"].truthy }
  val rx = blocks {
    if (a != null) {
      spans(tx("from ", b(a["callsign"].js)), tx("mode ", b(modeStr(a))),
        tx("last ${last10.size}: ", b("$nOk OK / ${last10.size - nOk} FAIL", if (nOk == last10.size) C.Ok else C.Off)))
    } else {
      spans(listOf(t("nothing heard", C.Off)))
    }
    spans(tx("level ", m73Val("level", f?.get("level_db").num, " dBFS")),
      tx("SNR ", m73Val("snr", a?.get("snr").num, " dB")),
      tx("BER ", m73Val("ber", if (a != null && a["ok"].truthy) a["ber_pct"].num else null, "%", 2)))
  }
  val txb = blocks { spans(tx("mode ", b(lv["mode"].str?.ifEmpty { null } ?: lv["modulation"].str?.ifEmpty { null } ?: "—"))) }
  val tbl = if (att.isEmpty()) emptyList() else blocks {
    table(listOf("When", "From", "Mode", "SNR", "Result"), att.map { x ->
      val ok = x["ok"].truthy
      listOf(cell(if (x["time"].truthy) ago(x["time"]) else "?"), cell(x["callsign"].js), cell(modeStr(x)),
        cell(m73Num(x["snr"].num), m73Cls("snr", x["snr"].num)),
        cell(if (ok) "OK BER ${m73Num(x["ber_pct"].num, 2)}%" else "CRC FAIL", if (ok) C.Ok else C.Off))
    })
  }
  return M73Sections(top, rx, txb, tbl)
}

suspend fun m73Test(s: Shell) {
  val r = s.api.send("POST", "/api/v1/modem73/test")
  if (!r.ok) return s.msg("test frame failed: " + r.d.detail(), false)
  s.msg("test frame #${r.d["seq"].js} queued — check the far node's modem73 page")
}

suspend fun m73Clear(s: Shell) {
  val r = s.api.send("POST", "/api/v1/modem73/clear")
  if (!r.ok) return s.msg("clear failed: " + r.d.detail(), false)
  s.msg("frames cleared")
}

/** web: m73Live(key, value) — live gain/level change, debounced 300 ms. */
private val M73_TIMERS = mutableMapOf<String, Job>()

fun m73Live(s: Shell, key: String, value: Int) {
  M73_TIMERS[key]?.cancel()
  M73_TIMERS[key] = s.launch {
    delay(300)
    val r = if (key == "tx_level") s.api.send("PUT", "/api/v1/modem73/tx_level", jobj("tx_level" to value))
      else s.api.send("PUT", "/api/v1/modem73/mixer", jobj(key to value))
    s.msg(if (r.ok) "$key = $value (live, not saved)" else "$key failed: " + r.d.detail(), r.ok)
  }
}

suspend fun m73Save(s: Shell) {
  val e = St.M73_EDIT ?: return s.msg("nothing to save", false)
  s.msg("saving + applying…")
  val body = jobj("mode" to e.mode, "tx_level" to e.txLevel, "rx_gain" to e.rxGain, "tx_gain" to e.txGain,
    "enabled" to e.enabled, "callsign" to e.callsign.trim())
  val r = s.api.send("POST", "/api/v1/modem73/save", body)
  if (!r.ok) return s.msg("save failed: " + (r.d["detail"].takeIf { it.truthy }?.stringify() ?: "\"error\""), false)
  val m = if (r.d["changed"].arr.isNotEmpty()) "saved — restarted: " + units(r.d).ifEmpty { "none" } else "saved — no changes"
  St.M73_EDIT = null
  s.reload()
  s.msg(m)
}