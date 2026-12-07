package org.natak.nucleus.ui.pages

import kotlinx.serialization.json.JsonElement
import org.natak.nucleus.net.arr
import org.natak.nucleus.net.bool
import org.natak.nucleus.net.get
import org.natak.nucleus.net.int
import org.natak.nucleus.net.js
import org.natak.nucleus.net.str
import org.natak.nucleus.net.without
import org.natak.nucleus.ui.shell.Item
import org.natak.nucleus.ui.shell.PageCtx
import org.natak.nucleus.ui.shell.b
import org.natak.nucleus.ui.shell.content

/** web: PAGES.config — schema-driven form; section headers show derived values. */
suspend fun buildConfig(ctx: PageCtx): List<Item> {
  val d = ctx.api.get("/api/v1/config").d
  val der = d["_derived"]
  CFG = d.without("_derived")
  val c: JsonElement = CFG!!
  val node = c["node"]
  val mesh = c["mesh"]
  val brlan = c["br_lan"]
  val ap = c["ap"]
  val eth0 = c["eth0"]
  val mt = c["meshtastic"]
  val web = c["web"]
  fun head(name: String, vararg sub: Any) = content {
    title(name)
    if (sub.isNotEmpty()) hint(*sub)
  }
  fun text(label: String, sec: String, key: String, cur: String) = Item.Text(label, cur) { v -> setCfg(sec, key, v) }
  fun num(label: String, sec: String, key: String, cur: Int?, min: Int, max: Int) =
    Item.Num(label, cur, min, max) { v -> setCfg(sec, key, v) }
  fun sel(label: String, sec: String, key: String, opts: List<String>, cur: String) =
    Item.Select(label, opts, cur) { v -> setCfg(sec, key, v) }
  fun bsel(label: String, sec: String, key: String, cur: Boolean) =
    Item.Select(label, listOf("on", "off"), if (cur) "on" else "off") { v -> setCfg(sec, key, v == "on") }
  fun s(e: JsonElement?, def: String) = e.str?.ifEmpty { null } ?: def

  return listOf(
    head("Node", "hostname ", b(s(der["hostname"], "—")), " · mesh IP ", b(s(der["mesh_ip"], "—"))),
    num("Node id (blank=hostname)", "node", "id", node["id"].int, 1, 254),
    text("Name (hostname override)", "node", "name", node["name"].str ?: ""),
    head("Wifi Mesh", "subnet ", b(s(der["mesh_subnet"], "—"))),
    text("SSID", "mesh", "ssid", mesh["ssid"].str ?: ""),
    num("Channel (2.4GHz)", "mesh", "channel", mesh["channel"].int ?: 3, 1, 13),
    text("Password (min 8)", "mesh", "password", mesh["password"].str ?: ""),
    text("Subnet prefix", "mesh", "subnet_prefix", mesh["subnet_prefix"].str ?: ""),
    text("Country", "mesh", "country", s(mesh["country"], "US")),
    num("mcast TTL", "mesh", "mcast_ttl", mesh["mcast_ttl"].int ?: 8, 0, 64),
    num("802.11s TTL", "mesh", "mesh_802_ttl", mesh["mesh_802_ttl"].int ?: 8, 0, 31),
    num("RTS threshold (0=off)", "mesh", "rts_threshold", mesh["rts_threshold"].int ?: 500, 0, 2347),
    head("Access Point", "SSID ", b(s(der["ap_name"], "—"))),
    num("Channel (5GHz)", "ap", "channel", ap["channel"].int ?: 36, 1, 165),
    text("Password (min 8)", "ap", "password", ap["password"].str ?: ""),
    text("SSID override", "ap", "name", ap["name"].str ?: ""),
    head("br-lan", "IP ", b(s(der["br_lan_ip"], "—"))),
    text("Subnet prefix (blank=auto)", "br_lan", "subnet_prefix", brlan["subnet_prefix"].str ?: ""),
    num("DHCP pool offset", "br_lan", "dhcp_pool_offset", brlan["dhcp_pool_offset"].int ?: 10, 0, 254),
    num("DHCP pool size", "br_lan", "dhcp_pool_size", brlan["dhcp_pool_size"].int ?: 50, 1, 254),
    text("DNS", "br_lan", "dns", s(brlan["dns"], "8.8.8.8")),
    head("eth0"),
    sel("Mode", "eth0", "mode", listOf("wan", "lan"), s(eth0["mode"], "wan")),
    num("DHCP pool offset", "eth0", "dhcp_pool_offset", eth0["dhcp_pool_offset"].int ?: 10, 0, 254),
    num("DHCP pool size", "eth0", "dhcp_pool_size", eth0["dhcp_pool_size"].int ?: 100, 1, 254),
    bsel("Babel routing", "eth0", "babel", eth0["babel"].bool == true),
    sel("ATAK mcast mode", "eth0", "mcast_mode", listOf("off", "br_lan", "mesh_relay"), s(eth0["mcast_mode"], "off")),
    Item.Text("Relay source node IDs (comma-sep)", eth0["mcast_source_node_ids"].arr.joinToString(",") { it.js }) { v ->
      setCfg("eth0", "mcast_source_node_ids", v.split(",").mapNotNull { it.trim().toIntOrNull() })
    },
    head("Meshtastic Radio"),
    bsel("Enabled", "meshtastic", "enabled", mt["enabled"].bool != false),
    sel("Region", "meshtastic", "region", REGIONS, s(mt["region"], "US")),
    sel("HAT / slot", "meshtastic", "hat", listOf("rak6421-slot1", "rak6421-slot2", "auto"), s(mt["hat"], "rak6421-slot2")),
    sel("GPS", "meshtastic", "gps", listOf("off", "uart", "i2c"), s(mt["gps"], "uart")),
    text("GPS serial path", "meshtastic", "gps_serial_path", s(mt["gps_serial_path"], "/dev/ttyS0")),
    text("I2C device", "meshtastic", "i2c_device", s(mt["i2c_device"], "/dev/i2c-1")),
    bsel("CoT bridge", "meshtastic", "cot_bridge", mt["cot_bridge"].bool != false),
    head("Web UI", "Password only required over the ethernet port; " +
      "mesh/AP/Tailscale clients are trusted. Change the default (see manual)."),
    text("Web password (blank = keep current)", "web", "password", web["password"].str ?: ""),
    bsel("Allow web UI over ethernet", "web", "eth0_access", web["eth0_access"].bool != false),
    Item.Button("» Save (not applied)") { saveCfg(it) },
    Item.Button("» Dry-run apply") { applyCfg(it, true) },
    Item.Button("» Apply") { applyCfg(it, false) },
    Item.Button("» Reload") {
      CFG = null
      it.reload()
    },
  )
}