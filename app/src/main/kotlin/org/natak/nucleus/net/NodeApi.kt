package org.natak.nucleus.net

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import okhttp3.OkHttpClient
import okhttp3.Request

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
      val base = baseUrl() ?: throw IOException("not connected to a Nucleus Wi-Fi AP")
      val req = Request.Builder().url(base + path).build()
      client.newCall(req).execute().use { r -> ApiResult(r.isSuccessful, r.code, parse(r.body.string())) }
    }

  private fun parse(body: String): JsonElement =
    runCatching { Json.parseToJsonElement(body) }.getOrElse { JsonObject(emptyMap()) }
}
