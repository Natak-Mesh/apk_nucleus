package org.natak.nucleus.ui.pages

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.natak.nucleus.ui.shell.Item
import org.natak.nucleus.ui.shell.PageCtx
import org.natak.nucleus.ui.shell.PageDef
import org.natak.nucleus.ui.theme.NucleusColors

/** Placeholder build() for pages not implemented yet. */
private val notBuilt: suspend (PageCtx) -> List<Item> = {
  listOf(
    Item.Content {
      Text(
        "not built yet in the app",
        modifier = Modifier.padding(16.dp),
        color = NucleusColors.warn,
        style = MaterialTheme.typography.bodyMedium,
      )
    }
  )
}

/**
 * All 34 pages of V3_OS nucleusd/web/app.js `PAGES` (0.26.3): key, title,
 * help, dynamic. Pages are filled in group by group (docs/03-dashboard-app.md).
 */
object Pages {
  private val all: Map<String, PageDef> =
    listOf(
        PageDef("home", "Main Menu", "README", 5000, ::buildHome),
        PageDef("monitor", "Monitor", "monitor", 5000, notBuilt),
        PageDef("linktest", "Link Test", "monitor#Link test", 5000, notBuilt),
        PageDef("tak", "TAK Server", "takserver", 5000, notBuilt),
        PageDef("radios", "Radios and Interfaces", "radios", 5000, notBuilt),
        PageDef("halow", "HaLow", "halow", 5000, notBuilt),
        PageDef("tailscale", "Tailscale", "tailscale", 5000, notBuilt),
        PageDef("reticulum", "Reticulum", "reticulum", 5000, notBuilt),
        PageDef("rns_node", "Reticulum Node", "reticulum", 5000, notBuilt),
        PageDef("rns_rnode", "RNode LoRa", "reticulum", null, notBuilt),
        PageDef("rns_modem73", "modem73", "modem73", 3000, notBuilt),
        PageDef("meshtastic", "Meshtastic Radio", "meshtastic", 5000, notBuilt),
        PageDef("mc_chats", "Chats", "meshtastic", 5000, notBuilt),
        PageDef("mc_chat", "Chat", "meshtastic", 3000, notBuilt),
        PageDef("mc_pick", "Reply / React", "meshtastic", null, notBuilt),
        PageDef("mc_react", "React", "meshtastic", null, notBuilt),
        PageDef("mc_nodes", "Nodes", "meshtastic", 10000, notBuilt),
        PageDef("mc_node", "Node", "meshtastic", 5000, notBuilt),
        PageDef("mc_positions", "Positions", "meshtastic", 10000, notBuilt),
        PageDef("mt_radio", "Radio Configuration", "meshtastic", null, notBuilt),
        PageDef("mt_channel", "Set Channel", "meshtastic", null, notBuilt),
        PageDef("mt_ch_share", "Share Channel", "meshtastic", null, notBuilt),
        PageDef("mt_ch_apply", "Apply Channel URL", "meshtastic", null, notBuilt),
        PageDef("mt_ch_join", "Join Peer Channel", "meshtastic", null, notBuilt),
        PageDef("mt_heartbeat", "Presence Heartbeat", "meshtastic", null, notBuilt),
        PageDef("mt_txrate", "CoT TX Rate Limit", "meshtastic#TX rate limit", null, notBuilt),
        PageDef("config", "Config", "config", null, notBuilt),
        PageDef("update", "Update", "update", null, notBuilt),
        PageDef("node", "Node Settings", "power", null, notBuilt),
        PageDef("rns_heard", "Network", "reticulum", 5000, notBuilt),
        PageDef("rns_add", "Add Contact", "reticulum", null, notBuilt),
        PageDef("rns_chat", "DM", "reticulum", 3000, notBuilt),
        PageDef("rns_contact", "Contact", "reticulum", 5000, notBuilt),
        PageDef("voice", "Voice", "voice", 5000, notBuilt),
      )
      .associateBy { it.key }

  operator fun get(key: String): PageDef? = all[key]
}
