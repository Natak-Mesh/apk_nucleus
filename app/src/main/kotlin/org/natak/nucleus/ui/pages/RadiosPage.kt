package org.natak.nucleus.ui.pages

import kotlinx.serialization.json.JsonElement
import org.natak.nucleus.net.arr
import org.natak.nucleus.net.bool
import org.natak.nucleus.net.detail
import org.natak.nucleus.net.get
import org.natak.nucleus.net.jobj
import org.natak.nucleus.net.obj
import org.natak.nucleus.net.str
import org.natak.nucleus.net.truthy
import org.natak.nucleus.ui.shell.C
import org.natak.nucleus.ui.shell.Item
import org.natak.nucleus.ui.shell.PageCtx
import org.natak.nucleus.ui.shell.RowAction
import org.natak.nucleus.ui.shell.Shell
import org.natak.nucleus.ui.shell.Sw
import org.natak.nucleus.ui.shell.cell
import org.natak.nucleus.ui.shell.content

/** web: rfSetMesh(S, on) */
suspend fun rfSetMesh(s: Shell, on: Boolean) {
  if (!on && !s.confirm(
      "Turn the Wi-Fi MESH (wlan1) OFF? If you're connected over the mesh you " +
        "will lose this session. Wired fallbacks: USB-C (RNDIS), eth0, or console. " +
        "Persists across reboots — turn it back on here or edit config.yaml.")) return
  rfSaveAndApply(s, "mesh", "enabled", on, if (on) "mesh on" else "mesh off")
}

/** web: rfSetMeshtasticTx(S, rxOnly) — rxOnly=true means turn TX back on. */
suspend fun rfSetMeshtasticTx(s: Shell, rxOnly: Boolean) {
  val on = rxOnly
  rfSaveAndApply(s, "meshtastic", "tx_enabled", on, if (on) "Meshtastic TX on" else "Meshtastic receive-only")
}

/** web: rfSetAp(S, on) — LIVE toggle, resets ON at boot. Off cuts this phone's link. */
suspend fun rfSetAp(s: Shell, on: Boolean) {
  if (!on && !s.confirm(
      "Turn the Wi-Fi AP (wlan0) OFF? If you're connected over the AP you will " +
        "lose this session. Wired fallbacks: USB-C (RNDIS), eth0, or console. " +
        "The AP always turns back ON at the next reboot (lockout recovery).")) return
  s.msg(if (on) "AP on…" else "AP off…")
  val r = s.api.send("POST", "/api/v1/rf/ap", jobj("on" to on))
  if (!(r.ok && r.d["ok"].truthy)) return s.msg("AP toggle failed: " + r.d.detail(), false)
  s.msg(if (on) "AP on" else "AP off")
  s.reload()
}

/** web: setEth0Dhcp(S, on) */
suspend fun setEth0Dhcp(s: Shell, on: Boolean) {
  if (!s.confirm(
      if (on)
        "Turn the eth0 DHCP server ON? eth0 drops its DHCP-learned address and " +
          "serves addresses instead — never do this on a cable to a router. " +
          "Persists across reboots."
      else
        "Turn the eth0 DHCP server OFF? eth0 becomes a DHCP client; devices " +
          "plugged into it stop getting addresses. Persists across reboots.")) return
  rfSaveAndApply(s, "eth0", "mode", if (on) "lan" else "wan",
    if (on) "eth0 DHCP server on" else "eth0 DHCP server off")
}

/** web: sw(on, toggle) — inline ON/OFF switch; null -> "—". */
private fun sw(on: Boolean?, toggle: suspend (Shell) -> Unit) =
  RowAction(
    label = if (on == null) "—" else if (on) "ON" else "OFF",
    sw = if (on == null) Sw.Unknown else if (on) Sw.On else Sw.Off,
    onRun = toggle,
  )

/** web: PAGES.radios — per-radio ON/OFF switches + interface table. */
suspend fun buildRadios(ctx: PageCtx): List<Item> {
  val r0 = ctx.api.get("/api/v1/status")
  val st = r0.d
  if (!r0.ok || !st["radios"].truthy) return listOf(content { off("radio status unavailable") })
  val r = st["radios"]
  val mesh: JsonElement? = r["mesh"]
  val mt = r["meshtastic"]
  val ap = r["ap"]
  val dhcp = r["eth0_dhcp"]
  val meshOn = mesh["on"].bool != false
  val rxOnly = mt["receive_only"].bool == true
  val apOn = ap["on"].truthy
  val dhcpOn = dhcp["on"].truthy
  val ifaces = content {
    title("Interfaces")
    table(listOf("Iface", "State", "Addr"), st["interfaces"].obj.map { (name, i) ->
      val os = i["oper_state"].str ?: i["state"].str ?: ""
      val cls = if (os == "UP") C.Ok else if (i["state"].str == "absent") C.Off else C.Warn
      listOf(cell(name), cell(os, cls), cell(i["addrs"].arr.mapNotNull { it.str }.joinToString(", ").ifEmpty { "—" }))
    })
  }
  val meshT: suspend (Shell) -> Unit = { rfSetMesh(it, !meshOn) }
  val mtT: suspend (Shell) -> Unit = { rfSetMeshtasticTx(it, rxOnly) }
  val apT: suspend (Shell) -> Unit = { rfSetAp(it, !apOn) }
  val dhcpT: suspend (Shell) -> Unit = { setEth0Dhcp(it, !dhcpOn) }
  return listOf(
    Item.Button("Wi-Fi mesh", sw(mesh["on"].bool, meshT), meshT),
    Item.Button("Meshtastic", sw(mt["on"].bool, mtT), mtT),
    Item.Button("Access point", sw(ap["on"].bool, apT), apT),
    Item.Button("eth0 DHCP server", sw(dhcp["on"].bool, dhcpT), dhcpT),
    ifaces,
  )
}