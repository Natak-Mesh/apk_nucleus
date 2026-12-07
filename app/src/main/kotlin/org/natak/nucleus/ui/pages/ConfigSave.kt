package org.natak.nucleus.ui.pages

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.natak.nucleus.net.get
import org.natak.nucleus.net.js
import org.natak.nucleus.net.stringify
import org.natak.nucleus.net.with
import org.natak.nucleus.net.withIn
import org.natak.nucleus.net.without
import org.natak.nucleus.ui.shell.Shell

/** web: CFG — working copy of the full node config (without _derived). */
internal var CFG: JsonObject? = null

internal fun setCfg(section: String, key: String, v: Any?) {
  CFG = CFG.withIn(section, key, v)
}

/** web: saveCfg(S) — prune empty optionals, PUT the whole config. */
suspend fun saveCfg(s: Shell) {
  var body = CFG ?: return s.msg("nothing to save", false)
  fun prune(section: String, keys: List<String>) {
    val sec = body[section] as? JsonObject ?: return
    var out = sec
    for (k in keys) {
      val v = sec[k]
      if (v == null || v is JsonNull || (v is JsonPrimitive && v.isString && v.content.isEmpty())) out = out.without(k)
    }
    body = body.with(section, out)
  }
  prune("node", listOf("id", "name"))
  prune("br_lan", listOf("subnet_prefix"))
  prune("ap", listOf("name"))
  val r = s.api.send("PUT", "/api/v1/config", body)
  if (r.ok) s.msg("saved (" + r.d["hostname"].js + ") — not yet applied")
  else s.msg("validation failed: " + r.d["detail"].stringify(), false)
}