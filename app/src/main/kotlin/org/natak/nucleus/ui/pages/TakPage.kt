package org.natak.nucleus.ui.pages

import org.natak.nucleus.net.arr
import org.natak.nucleus.net.get
import org.natak.nucleus.net.js
import org.natak.nucleus.net.str
import org.natak.nucleus.net.truthy
import org.natak.nucleus.ui.shell.C
import org.natak.nucleus.ui.shell.Item
import org.natak.nucleus.ui.shell.PageCtx
import org.natak.nucleus.ui.shell.Shell
import org.natak.nucleus.ui.shell.b
import org.natak.nucleus.ui.shell.content
import org.natak.nucleus.ui.shell.link
import org.natak.nucleus.ui.shell.t
import org.natak.nucleus.ui.shell.tx

/**
 * web: takDownload(name) — the browser saves /api/v1/tak/certs/{name}. The app
 * saves it into the phone's Downloads folder.
 */
suspend fun takDownload(s: Shell, name: String) {
  s.msg("downloading $name…")
  val bytes = s.api.getBytes("/api/v1/tak/certs/" + enc(name))
  val where = s.saveDownload(name, bytes)
  s.msg("saved $where")
}

/** web: PAGES.tak — TAK Server (official or OpenTAKServer). */
suspend fun buildTak(ctx: PageCtx): List<Item> {
  val r = ctx.api.get("/api/v1/tak/status")
  val sd = r.d
  val items = mutableListOf<Item>()
  if (!r.ok || !sd["installed"].truthy) {
    items += content { off("TAK Server is not installed on this node") }
    return items
  }
  val cls = if (sd["service"].str == "active") C.Ok else C.Off
  // web: location.hostname — the host this UI is reached on (the node address).
  val host = ctx.api.baseUrl()?.removePrefix("http://") ?: ""
  val certs = sd["certs"].arr.mapNotNull { it.str }

  if (sd["variant"].str == "opentakserver") {
    val url = "https://$host:8444"
    items += content {
      spans(tx("server ", b("OpenTAKServer")), tx("status ", t(sd["service"].js, cls)))
      spans(tx("web UI ", link(url, url)))
      off("Log in to the OpenTAKServer web UI to manage users. " +
        "Install the truststore on client devices; they connect on port 8089 " +
        "(TLS) and enroll on 8446.")
    }
    items += Item.Button("» OPEN OPENTAKSERVER WEB UI") { it.openUrl(url) }
    val ts = certs.filter { it.startsWith("truststore") }
    if (ts.isEmpty()) {
      items += content { warn("no truststore staged — run sudo nucleus-ots-fixup.sh") }
    } else {
      items += content { title("Download truststore") }
      ts.forEach { name -> items += Item.Button("» $name") { takDownload(it, name) } }
    }
    return items
  }

  items += content {
    spans(tx("status ", t(sd["service"].js, cls)))
    spans(tx("web admin ", b("https://$host:8443")))
    off("Import webadmin.p12 into your browser first, " +
      "then open the web admin to manage users and certificates. " +
      "Client devices connect on port 8089.")
  }
  if (certs.isEmpty()) {
    items += content { warn("no certs staged in /opt/nucleus/tak-certs") }
  } else {
    items += content { title("Download certificates") }
    certs.forEach { name -> items += Item.Button("» $name") { takDownload(it, name) } }
  }
  return items
}