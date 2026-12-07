package org.natak.nucleus.ui.pages

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.natak.nucleus.net.arr
import org.natak.nucleus.net.get
import org.natak.nucleus.net.str
import org.natak.nucleus.net.stringify
import org.natak.nucleus.net.withIn
import org.natak.nucleus.net.without
import org.natak.nucleus.ui.shell.Shell

// Config actions shared by several pages (web: app.js applyCfg, rfSaveAndApply).

/** web: `const { d: cfg } = await jget("/api/v1/config"); delete cfg._derived;` */
suspend fun Shell.configNoDerived(): JsonObject = api.get("/api/v1/config").d.without("_derived")

/** web: d.units_restarted.join(", ") */
fun units(d: JsonElement): String = d["units_restarted"].arr.mapNotNull { it.str }.joinToString(", ")

/** web: applyCfg(S, dry) */
suspend fun applyCfg(s: Shell, dry: Boolean) {
  val r = s.api.send("POST", "/api/v1/apply?dry_run=$dry")
  if (!r.ok) return s.msg("apply failed", false)
  val n = r.d["changed"].arr.size
  if (n == 0) return s.msg("no changes — system in sync")
  s.msg((if (dry) "would change " else "changed ") + n + " file(s); units: " + (units(r.d).ifEmpty { "none" }))
}

/** web: rfSaveAndApply(S, section, key, val, label) — read-modify-write one key, then apply. */
suspend fun rfSaveAndApply(s: Shell, section: String, key: String, v: Any?, label: String) {
  s.msg("$label… (saving)")
  val cfg = s.configNoDerived().withIn(section, key, v)
  val put = s.api.send("PUT", "/api/v1/config", cfg)
  if (!put.ok) return s.msg("validation failed: " + put.d["detail"].stringify(), false)
  s.msg("$label… (applying)")
  val r = s.api.send("POST", "/api/v1/apply?dry_run=false")
  if (!r.ok) return s.msg("apply failed", false)
  s.msg("$label done — units: " + units(r.d).ifEmpty { "none" })
  s.reload()
}