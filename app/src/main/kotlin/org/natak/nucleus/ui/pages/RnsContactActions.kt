package org.natak.nucleus.ui.pages

import kotlinx.serialization.json.JsonElement
import org.natak.nucleus.net.detail
import org.natak.nucleus.net.get
import org.natak.nucleus.net.jobj
import org.natak.nucleus.net.js
import org.natak.nucleus.net.str
import org.natak.nucleus.net.truthy
import org.natak.nucleus.ui.shell.Shell

// Contact admin actions (web: rnsAddMesh … rnsHeardDelete). None transmit.

/** web: rnsAddMesh(S, card) */
suspend fun rnsAddMesh(s: Shell, card: JsonElement) {
  val r = s.api.send("POST", "$RNS/contacts", jobj("card" to card, "source" to "mesh"))
  if (!r.ok) return s.msg("add failed: " + r.d.detail(), false)
  s.reload()
  s.msg("added " + (card["name"].str?.ifEmpty { null } ?: card["id"].takeIf { it.truthy }?.js ?: "contact"))
}

/** web: rnsAddHash(S) */
suspend fun rnsAddHash(s: Shell) {
  val dest = St.RNS_ADD_HASH.trim().lowercase()
  if (dest.isEmpty()) return s.msg("enter an lxmf.delivery address first", false)
  val name = St.RNS_ADD_NAME.trim()
  val r = s.api.send("POST", "$RNS/contacts", jobj("dest" to dest, "name" to name, "source" to "hash"))
  if (!r.ok) return s.msg("add failed: " + r.d.detail(), false)
  St.RNS_ADD_HASH = ""
  St.RNS_ADD_NAME = ""
  val c = r.d["contact"]
  val who = if (c.truthy) (c["name"].str?.ifEmpty { null } ?: (c["lxmf_hash"].str ?: "").take(10)) else dest.take(10)
  s.reload()
  s.msg("added $who — no key yet (req path to fetch it)")
}

/** web: rnsRename(S, peer, cur) */
suspend fun rnsRename(s: Shell, peer: String, cur: String) {
  val name = s.prompt("Nickname for this contact (blank to clear):", cur) ?: return
  val r = s.api.send("PATCH", "$RNS/contacts/" + enc(peer), jobj("name" to name.trim()))
  if (!r.ok) return s.msg("rename failed: " + r.d.detail(), false)
  s.reload()
  s.msg("renamed")
}

/** web: rnsClearChat(S, peer, who) */
suspend fun rnsClearChat(s: Shell, peer: String, who: String?) {
  if (!s.confirm("Clear chat log with " + (who?.ifEmpty { null } ?: peer) + "?")) return
  val r = s.api.send("DELETE", "$RNS/messages?peer=" + enc(peer))
  if (!r.ok) return s.msg("clear failed: " + r.d.detail(), false)
  synchronized(St) { St.RNS_CACHE.remove(peer) }
  s.reload()
  s.msg("chat log cleared")
}

/** web: rnsRemove(S, peer, who) */
suspend fun rnsRemove(s: Shell, peer: String, who: String?) {
  if (!s.confirm("Remove contact " + (who?.ifEmpty { null } ?: peer) + "?")) return
  val r = s.api.send("DELETE", "$RNS/contacts/" + enc(peer))
  if (!r.ok) return s.msg("remove failed: " + r.d.detail(), false)
  s.back()
  s.msg("removed")
}

/** web: rnsHeardAdd(S, peer, who) */
suspend fun rnsHeardAdd(s: Shell, peer: String, who: String) {
  val r = s.api.send("POST", "$RNS/heard/${enc(peer)}/add", jobj())
  if (!r.ok) return s.msg("add failed: " + r.d.detail(), false)
  s.reload()
  s.msg("added " + who.ifEmpty { "contact" } + " to contacts")
}

/** web: rnsHeardDelete(S, peer, who) */
suspend fun rnsHeardDelete(s: Shell, peer: String) {
  val r = s.api.send("DELETE", "$RNS/heard/" + enc(peer))
  if (!r.ok) return s.msg("dismiss failed: " + r.d.detail(), false)
  s.reload()
  s.msg("dismissed")
}