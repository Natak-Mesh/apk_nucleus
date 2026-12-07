package org.natak.nucleus.ui.pages

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonElement
import org.natak.nucleus.net.arr
import org.natak.nucleus.net.get
import org.natak.nucleus.net.js
import org.natak.nucleus.net.str
import org.natak.nucleus.net.truthy
import org.natak.nucleus.ui.shell.Item
import org.natak.nucleus.ui.shell.PageCtx
import org.natak.nucleus.ui.shell.content

/** web: PAGES.linktest — on-demand link tests to one peer. */
suspend fun buildLinktest(ctx: PageCtx): List<Item> = coroutineScope {
  val stR = async { ctx.api.get("/api/v1/status") }
  val mcR = async { ctx.api.get("$MC/nodes") }
  val rcR = async { ctx.api.get("/api/v1/messaging/rns/contacts") }
  val st = stR.await().d
  val mc = mcR.await()
  val rc = rcR.await()
  val lt = St.LT
  val s = ctx.shell
  val items =
    mutableListOf<Item>(
      Item.Select("Link", LT_LINKS.keys.toList(), lt.link) { v ->
        lt.link = v
        s.launch { s.reload() }
      }
    )
  fun <T> pick(label: String, opts: Map<String, T>, get: () -> String, set: (String) -> Unit) {
    val names = opts.keys.toList()
    if (get() !in names) set(names.firstOrNull() ?: "")
    if (names.isEmpty()) {
      items += content { off("no ${label.lowercase()}s known") }
      return
    }
    items += Item.Select(label, names, get()) { v -> set(v) }
  }
  when (lt.link) {
    "wifi", "halow" -> {
      pick("Peer", ltMeshPeers(st), { lt.mesh }, { lt.mesh = it })
      items += Item.Button("» PING") { ltRun(it, "ping") }
      items += Item.Button("» THROUGHPUT SEND (this node → peer)") { ltRun(it, "iperf", false) }
      items += Item.Button("» THROUGHPUT RECEIVE (peer → this node)") { ltRun(it, "iperf", true) }
    }
    "lora" -> {
      val opts = LinkedHashMap<String, JsonElement>()
      (if (mc.ok) mc.d["nodes"].arr else emptyList()).forEach { n -> opts["${mcNodeName(n)} ${n["id"].js}"] = n }
      pick("Node", opts, { lt.lora }, { lt.lora = it })
      items += Item.Button("» TRACEROUTE") { ltRun(it, "traceroute", opts[lt.lora]) }
      val n = opts[lt.lora]
      if (n != null && n["traceroute"].truthy) items += Item.Content(ltTraceBlocks(n["traceroute"]!!))
    }
    else -> {
      val opts = LinkedHashMap<String, String>()
      (if (rc.ok) rc.d["contacts"].arr else emptyList()).forEach { c ->
        val h = c["lxmf_hash"].str ?: ""
        opts["${rnsName(c)} <${h.take(8)}>"] = h
      }
      pick("Contact", opts, { lt.rns }, { lt.rns = it })
      items += Item.Button("» PROBE (3 packets)") { ltRun(it, "rnprobe", opts[lt.rns]) }
    }
  }
  items +=
    content {
      hint(LT_LINKS[lt.link] ?: "")
      // The 5 s refresh clears the shell message; keep "running" visible here.
      if (lt.busy) warn("test running…")
      if (lt.result.isNotEmpty()) {
        title("Last result")
        addAll(lt.result)
      }
    }
  items
}