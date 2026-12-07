package org.natak.nucleus.net

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.WebSocket
import okhttp3.WebSocketListener

/** Same shape as the web UI's jget(): {ok, status, d}. */
data class ApiResult(val ok: Boolean, val status: Int, val d: JsonElement)

/**
 * Node API client (http://<node>/api/v1/...). No auth: AP clients are trusted
 * by the node's nginx.
 */
class NodeApi(private val link: NodeLink) {

  private val client =
    OkHttpClient.Builder()
      .connectTimeout(5, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .build()

  init {
    link.onNetworkChanged = { client.connectionPool.evictAll() }
  }

  /** Base URL, e.g. "http://10.20.42.1"; null when not on a Wi-Fi network. */
  fun baseUrl(): String? = link.state.value.gateway?.let { "http://$it" }

  /** GET path; body parsed as JSON ({} if not JSON, like the web UI). */
  suspend fun get(path: String): ApiResult =
    withContext(Dispatchers.IO) {
      val req = Request.Builder().url(url(path)).build()
      client.newCall(req).execute().use { r -> ApiResult(r.isSuccessful, r.code, parse(r.body.string())) }
    }

  /**
   * web: jsend(method, url, body) — POST/PUT/PATCH/DELETE with an optional
   * JSON body. Long-running ops (link tests, rnprobe) use a longer read timeout.
   */
  suspend fun send(method: String, path: String, body: JsonElement? = null): ApiResult =
    withContext(Dispatchers.IO) {
      val rb = body?.toString()?.toRequestBody(JSON)
      // fetch() sends an empty body for a body-less POST/PUT/PATCH.
      val rbOrEmpty = rb ?: if (method == "DELETE") null else ByteArray(0).toRequestBody(null)
      val req = Request.Builder().url(url(path)).method(method, rbOrEmpty).build()
      slow.newCall(req).execute().use { r -> ApiResult(r.isSuccessful, r.code, parse(r.body.string())) }
    }

  /** GET path as raw text (web: fetch(url).then(r => r.text()), e.g. the QR SVG). */
  suspend fun getText(path: String): Pair<Boolean, String> =
    withContext(Dispatchers.IO) {
      val req = Request.Builder().url(url(path)).build()
      client.newCall(req).execute().use { r -> r.isSuccessful to r.body.string() }
    }

  /** GET path as bytes (TAK cert download). Throws on HTTP error. */
  suspend fun getBytes(path: String): ByteArray =
    withContext(Dispatchers.IO) {
      val req = Request.Builder().url(url(path)).build()
      client.newCall(req).execute().use { r ->
        if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
        r.body.bytes()
      }
    }

  /** ws://<node><path> for the WebSocket endpoints. */
  fun wsUrl(path: String): String? = link.state.value.gateway?.let { "ws://$it$path" }

  /** Open a WebSocket (OkHttp; same client so it is bound to the Wi-Fi network). */
  fun webSocket(path: String, listener: WebSocketListener): WebSocket? {
    val u = wsUrl(path) ?: return null
    return wsClient.newWebSocket(Request.Builder().url(u).build(), listener)
  }

  // WebSockets sit idle between pushes: no read timeout.
  private val wsClient by lazy { client.newBuilder().readTimeout(0, TimeUnit.SECONDS).build() }

  private fun url(path: String): String {
    val base = baseUrl() ?: throw IOException("not connected to a Nucleus Wi-Fi AP")
    return base + path
  }

  private val slow = client.newBuilder().readTimeout(120, TimeUnit.SECONDS).build()

  private fun parse(body: String): JsonElement =
    runCatching { Json.parseToJsonElement(body) }.getOrElse { JsonObject(emptyMap()) }

  private companion object {
    val JSON = "application/json".toMediaType()
  }
}
