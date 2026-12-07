package org.natak.nucleus.data

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.natak.nucleus.net.num

/**
 * Local storage that the web UI keeps in localStorage. Same key names.
 *   nucleus-rns-read : {peer hash -> epoch of newest DM seen} (● markers)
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

  private companion object {
    const val KEY_RNS_READ = "nucleus-rns-read"
  }
}
