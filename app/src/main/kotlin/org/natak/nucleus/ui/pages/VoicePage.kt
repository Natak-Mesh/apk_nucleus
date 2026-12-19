package org.natak.nucleus.ui.pages

import org.natak.nucleus.net.arr
import org.natak.nucleus.net.detail
import org.natak.nucleus.net.get
import org.natak.nucleus.net.int
import org.natak.nucleus.net.jobj
import org.natak.nucleus.net.js
import org.natak.nucleus.net.str
import org.natak.nucleus.net.truthy
import org.natak.nucleus.net.VoiceLink
import org.natak.nucleus.ui.shell.C
import org.natak.nucleus.ui.shell.Item
import org.natak.nucleus.ui.shell.PageCtx
import org.natak.nucleus.ui.shell.Shell
import org.natak.nucleus.ui.shell.content
import org.natak.nucleus.ui.shell.t

/** web: setVoiceChannel(S) */
suspend fun setVoiceChannel(s: Shell) {
  if (!St.VOICE_HAS) return s.msg("no channel selected", false)
  val n = St.VOICE_CUR ?: return s.msg("pick a channel first", false)
  val r = s.api.send("POST", "/api/v1/voice/channel", jobj("n" to n))
  if (!r.ok) return s.msg("switch failed: " + r.d.detail(), false)
  s.reload()
  s.msg("channel $n")
}

/**
 * The soft-PTT handset link (web: /voice → voice.html over /voice-ws). One per
 * app; opened on entering `voice_ptt`, closed on leaving it or on app pause.
 */
val VOICE = VoiceLink()

/** web: <a href="/voice"> — the handset page in the app. */
private val handset = Item.Nav("» Open soft-PTT handset (/voice)", "voice_ptt")

/** The handset page (web: voice.html): everything renders live from VOICE.state. */
@Suppress("UNUSED_PARAMETER")
suspend fun buildVoicePtt(ctx: PageCtx): List<Item> = listOf(Item.Handset(VOICE))

/** web: PAGES.voice — voice daemon status + channel switch. */
suspend fun buildVoice(ctx: PageCtx): List<Item> {
  val r = ctx.api.get("/api/v1/voice/status")
  if (!r.ok) return listOf(content { warn("voice daemon unavailable") }, handset)
  val d = r.d
  val talkers = d["sources"].arr.size
  val ptt = d["ptt"].truthy
  val hw = d["hardware"].truthy
  val lora = d["lora"]
  val items = mutableListOf<Item>(content {
    kvTx("PTT", t(if (ptt) "TX" else "idle", if (ptt) C.Ok else C.Off))
    kv("Channel", "${d["channel"].js} (${d["channel_label"].str?.ifEmpty { null } ?: "—"})")
    kvTx("Talkers", t(talkers.toString(), if (talkers > 0) C.Ok else C.Plain))
    kvTx("Handset", t(if (hw) "OpenVLM card ${d["card"].js}" else "none (phone only)", if (hw) C.Ok else C.Off))
    kv("Transport", d["transport"].str?.ifEmpty { null } ?: "ip")
    if (lora["enabled"].truthy) {
      val ready = lora["ready"].truthy
      kvTx("LoRa STT", t(if (ready) (lora["stt"].str?.ifEmpty { null } ?: "ready") else "not ready",
        if (ready) C.Ok else C.Warn))
    }
  })
  val opts = d["channels"].arr.map { it["n"].js }
  St.VOICE_HAS = true
  St.VOICE_CUR = d["channel"].int
  if (opts.isNotEmpty()) {
    items += Item.Select("Set channel", opts, d["channel"].js) { v -> St.VOICE_CUR = v.toIntOrNull() }
    items += Item.Button("» Switch channel") { setVoiceChannel(it) }
  }
  items += handset
  return items
}