package org.natak.nucleus.data

import kotlin.coroutines.cancellation.CancellationException
import kotlinx.serialization.json.JsonObject
import org.natak.nucleus.net.NodeApi
import org.natak.nucleus.net.arr
import org.natak.nucleus.net.get
import org.natak.nucleus.net.num
import org.natak.nucleus.net.str

// Menu new-message dots (web: mcHasUnread / rnsHasUnread). Never throw:
// any failure -> false (no dot).

suspend fun mcHasUnread(api: NodeApi): Boolean =
  try {
    val r = api.get("/api/v1/meshtastic/client")
    r.ok && r.d["chats"].arr.any { (it["unread"].num ?: 0.0) > 0 }
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    false
  }

suspend fun rnsHasUnread(api: NodeApi, prefs: Prefs): Boolean =
  try {
    val r = api.get("/api/v1/messaging/rns/latest")
    val latest = r.d["latest"]
    if (!r.ok || latest !is JsonObject) {
      false
    } else {
      val read = prefs.rnsReadMap()
      latest.any { (hash, l) ->
        l["direction"].str == "in" && (l["ts"].num ?: 0.0) > (read[hash] ?: 0.0)
      }
    }
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    false
  }
