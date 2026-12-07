package org.natak.nucleus.ui.pages

import android.net.Uri
import java.util.Locale
import kotlinx.serialization.json.JsonElement
import org.natak.nucleus.net.get
import org.natak.nucleus.net.num
import org.natak.nucleus.net.str

// Data helpers shared by the pages (web: app.js lines 38-499).

const val MB = "/api/v1/meshtastic"
const val MC = "$MB/client"

fun now(): Double = System.currentTimeMillis() / 1000.0

/** web: encodeURIComponent */
fun enc(s: String): String = Uri.encode(s)

/** web: Number.toFixed(d) */
fun Double.fixed(d: Int): String = String.format(Locale.US, "%.${d}f", this)

/** web: ago(epoch) — human "time since" for last-heard epochs. */
fun ago(epoch: Double?): String {
  if (epoch == null || epoch == 0.0) return "never"
  val s = maxOf(0L, Math.floor(now() - epoch).toLong())
  if (s < 60) return "${s}s"
  if (s < 3600) return "${s / 60}m"
  if (s < 86400) return "${s / 3600}h"
  return "${s / 86400}d"
}

fun ago(e: JsonElement?): String = ago(e.num)

/** web: fmtBytes(n) */
fun fmtBytes(n: Double?): String {
  if (n == null) return "—"
  val u = listOf("B", "KB", "MB", "GB", "TB")
  var i = 0
  var v = n
  while (v >= 1024 && i < u.size - 1) {
    v /= 1024
    i++
  }
  return (if (i == 0) v.fixed(0) else v.fixed(1)) + " " + u[i]
}

/** web: fmtDur(sec) */
fun fmtDur(sec: Double?): String {
  if (sec == null) return "—"
  var s = Math.floor(sec).toLong()
  val d = s / 86400
  s -= d * 86400
  val h = s / 3600
  s -= h * 3600
  val m = s / 60
  if (d > 0) return "${d}d ${h}h"
  if (h > 0) return "${h}h ${m}m"
  if (m > 0) return "${m}m"
  return "${Math.floor(sec).toLong()}s"
}

/** web: mcDist(m) */
fun mcDist(m: Double?): String {
  if (m == null) return "—"
  return if (m < 1000) "${org.natak.nucleus.net.jsNum(m)} m" else (m / 1000).fixed(1) + " km"
}

/** web: mcNodeName(n) — long_name || short_name || id */
fun mcNodeName(n: JsonElement?): String =
  n["long_name"].str?.ifEmpty { null } ?: n["short_name"].str?.ifEmpty { null } ?: n["id"].str ?: ""

/** web: rnsIface(raw) — shorten an rnsd interface string. */
fun rnsIface(raw: String?): String {
  if (raw.isNullOrEmpty()) return "unknown iface"
  val m = Regex("""^([A-Za-z0-9_]+?)(?:Peer)?\[(.+)]$""").find(raw) ?: return raw
  val type = m.groupValues[1].replace(Regex("Interface$"), "")
  val inner = m.groupValues[2].split("/")[0].trim()
  return if (inner.isNotEmpty()) "$type:$inner" else type
}

/** web: rnsName(c) — nickname, else announced name, else short hash. */
fun rnsName(c: JsonElement?): String {
  if (c == null) return "?"
  val nick = (c["name"].str ?: "").trim()
  if (nick.isNotEmpty()) return nick
  val announced = (c["announced_name"].str ?: "").trim()
  if (announced.isNotEmpty()) return announced
  return (c["lxmf_hash"].str ?: "").take(10).ifEmpty { "?" }
}