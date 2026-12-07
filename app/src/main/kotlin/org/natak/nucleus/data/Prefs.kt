package org.natak.nucleus.data

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.natak.nucleus.net.num

/**
 * Local storage that the web UI keeps in localStorage. Same key names.
 *   nucleus-rns-read : {peer hash -> epoch of newest DM seen} (● markers)
 *   nucleus-theme    : classic | htop | day | dark | night
 */
class Prefs(context: Context) {
  private val sp = context.getSharedPreferences("nucleus", Context.MODE_PRIVATE)

  /** web: rnsReadMap() */
  fun rnsReadMap(): Map<String, Double> =
    runCatching {
        (Json.parseToJsonElement(sp.getString(KEY_RNS_READ, "{}") ?: "{}") as JsonObject)
          .mapNotNull { (k, v) -> v.num?.let { k to it } }
          .toMap()
      }
      .getOrElse { emptyMap() }

  /** web: rnsMarkRead(peer, ts) */
  fun rnsMarkRead(peer: String, ts: Double) {
    val m = rnsReadMap().toMutableMap()
    if ((m[peer] ?: 0.0) >= ts) return
    m[peer] = ts
    val json = JsonObject(m.mapValues { JsonPrimitive(it.value) })
    sp.edit().putString(KEY_RNS_READ, json.toString()).apply()
  }

  /** web: getTheme() */
  fun theme(): String = sp.getString(KEY_THEME, null) ?: "classic"

  /** web: setTheme(name) (storage part; the palette is switched by the caller). */
  fun setTheme(name: String) {
    sp.edit().putString(KEY_THEME, name).apply()
  }

  private companion object {
    const val KEY_RNS_READ = "nucleus-rns-read"
    const val KEY_THEME = "nucleus-theme"
  }
}
