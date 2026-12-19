package org.natak.nucleus.ui.pages

import org.natak.nucleus.ui.shell.PageDef

/**
 * All 34 pages of V3_OS nucleusd/web/app.js `PAGES` (0.26.3): key, title,
 * help, dynamic, stickBottom, onEnter/onLeave. Each build() is a line-by-line
 * port of the web page (see the web: comments in each file).
 */
object Pages {
  private val all: Map<String, PageDef> =
    listOf(
        PageDef("home", "Main Menu", "README", 5000, build = ::buildHome),
        PageDef("monitor", "Monitor", "monitor", 5000, build = ::buildMonitor),
        PageDef("linktest", "Link Test", "monitor#Link test", 5000, build = ::buildLinktest),
        PageDef("tak", "TAK Server", "takserver", 5000, build = ::buildTak),
        PageDef("radios", "Radios and Interfaces", "radios", 5000, build = ::buildRadios),
        PageDef("halow", "HaLow", "halow", 5000, build = ::buildHalow),
        PageDef("tailscale", "Tailscale", "tailscale", 5000, build = ::buildTailscale),
        PageDef("reticulum", "Reticulum", "reticulum", 5000,
          onEnter = { MSG_WS.open(it) }, onLeave = { MSG_WS.close() }, build = ::buildReticulum),
        PageDef("rns_node", "Reticulum Node", "reticulum", 5000, build = ::buildRnsNode),
        PageDef("rns_rnode", "RNode LoRa", "reticulum", null, build = ::buildRnsRnode),
        PageDef("rns_modem73", "modem73", "modem73", 3000,
          onEnter = { M73_WS.open(it) },
          onLeave = {
            M73_WS.close()
            St.M73_EDIT = null
          },
          build = ::buildRnsModem73),
        PageDef("meshtastic", "Meshtastic Radio", "meshtastic", 5000, build = ::buildMeshtastic),
        PageDef("mc_chats", "Chats", "meshtastic", 5000, build = ::buildMcChats),
        PageDef("mc_chat", "Chat", "meshtastic", 3000, stickBottom = true, build = ::buildMcChat),
        PageDef("mc_pick", "Reply / React", "meshtastic", null, build = ::buildMcPick),
        PageDef("mc_react", "React", "meshtastic", null, build = ::buildMcReact),
        PageDef("mc_nodes", "Nodes", "meshtastic", 10000, build = ::buildMcNodes),
        PageDef("mc_node", "Node", "meshtastic", 5000, build = ::buildMcNode),
        PageDef("mc_positions", "Positions", "meshtastic", 10000, build = ::buildMcPositions),
        PageDef("mt_radio", "Radio Configuration", "meshtastic", null, build = ::buildMtRadio),
        PageDef("mt_channel", "Set Channel", "meshtastic", null, build = ::buildMtChannel),
        PageDef("mt_ch_share", "Share Channel", "meshtastic", null, build = ::buildMtChShare),
        PageDef("mt_ch_apply", "Apply Channel URL", "meshtastic", null, build = ::buildMtChApply),
        PageDef("mt_ch_join", "Join Peer Channel", "meshtastic", null, build = ::buildMtChJoin),
        PageDef("mt_heartbeat", "Presence Heartbeat", "meshtastic", null, build = ::buildMtHeartbeat),
        PageDef("mt_txrate", "CoT TX Rate Limit", "meshtastic#TX rate limit", null, build = ::buildMtTxrate),
        PageDef("config", "Config", "config", null, build = ::buildConfig),
        PageDef("update", "Update", "update", null, build = ::buildUpdate),
        PageDef("node", "Node Settings", "power", null, build = ::buildNode),
        PageDef("rns_heard", "Network", "reticulum", 5000, build = ::buildRnsHeard),
        PageDef("rns_add", "Add Contact", "reticulum", null, build = ::buildRnsAdd),
        PageDef("rns_chat", "DM", "reticulum", 3000, stickBottom = true,
          onEnter = { MSG_WS.open(it) }, onLeave = { MSG_WS.close() }, build = ::buildRnsChat),
        PageDef("rns_contact", "Contact", "reticulum", 5000, build = ::buildRnsContact),
        PageDef("voice", "Voice", "voice", 5000, build = ::buildVoice),
        // App-only page for the web's standalone /voice handset (voice.html).
        // The link (mic, speaker, socket) only runs while this page is on screen.
        PageDef("voice_ptt", "Voice Handset", "voice", null,
          onEnter = { VOICE.open(it.api) },
          onLeave = { VOICE.close() },
          onPause = { VOICE.close() },
          onResume = { VOICE.open(it.api) },
          build = ::buildVoicePtt),
      )
      .associateBy { it.key }

  operator fun get(key: String): PageDef? = all[key]
}