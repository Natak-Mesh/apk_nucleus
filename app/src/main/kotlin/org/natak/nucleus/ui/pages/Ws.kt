package org.natak.nucleus.ui.pages

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.natak.nucleus.net.get
import org.natak.nucleus.net.str
import org.natak.nucleus.ui.shell.Shell

/**
 * One live-push WebSocket (web: msgWsOpen/msgWsClose, m73WsOpen/m73WsClose).
 * `poll` becomes true when the socket fails, so the page's own refresh
 * fetches instead (web: MSG_WS_POLL / M73_WS_POLL).
 */
class Ws(private val path: String, private val onEvent: (JsonElement) -> Boolean) {
  @Volatile var ws: WebSocket? = null
  @Volatile var poll = false

  fun open(s: Shell) {
    close()
    poll = false
    val listener =
      object : WebSocketListener() {
        override fun onMessage(webSocket: WebSocket, text: String) {
          val obj = runCatching { Json.parseToJsonElement(text) }.getOrNull() ?: return
          if (onEvent(obj)) s.launch { s.reload() }
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
          if (ws === webSocket) {
            ws = null
            poll = true
          }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
          poll = true
          if (ws === webSocket) ws = null
        }
      }
    ws =
      try {
        s.api.webSocket(path, listener)
      } catch (e: Exception) {
        null
      }
    if (ws == null) poll = true
  }

  fun close() {
    val w = ws
    ws = null
    runCatching { w?.close(1000, null) }
  }
}

/** web: MSG_WS — Reticulum DMs pushed as {event:"rns_message", message}. */
val MSG_WS =
  Ws("/api/v1/messaging/ws") { obj ->
    if (obj["event"].str == "rns_message") {
      St.rnsUpsert(obj["message"])
      true
    } else false
  }

/** web: M73_WS — modem73 view pushed as {event:"modem73", view}. */
val M73_WS =
  Ws("/api/v1/modem73/ws") { obj ->
    if (obj["event"].str == "modem73") {
      St.M73_VIEW = obj["view"]
      true
    } else false
  }