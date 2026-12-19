package org.natak.nucleus.ui.shell

// App-only monitor view (no web equivalent): the web's Wifi / HaLow peers and
// Mesh routes tables merged into one view per direct peer, with every value of
// those tables kept on screen. Built by MonitorPage.kt, drawn by MeshView.kt.

/** A multi-hop route nested under the peer link it leaves on (its next hop). */
data class MeshRoute(val node: String, val cost: String)

/** One radio link to a direct peer (web: one row of the Wifi / HaLow mesh peers table). */
data class MeshLink(
  val radio: String,
  val linkPct: Int?,
  val signalDbm: Int?,
  val seen: String,
  /** Reachable routes whose next hop is this peer on this radio. */
  val routes: List<MeshRoute>,
)

/** A direct peer: one link per radio it is heard on, plus its own route summary. */
data class MeshPeer(val node: String, val links: List<MeshLink>, val route: String, val routeCls: C)

/**
 * Reachable route whose next hop is not in that radio's peer list (rare:
 * status reads Babel more than once, so a link change between reads can
 * leave one refresh out of step). [via] is "direct" or "next hop <ip>".
 */
data class MeshUnmatched(val node: String, val via: String, val radio: String, val cost: String)

/** Unreachable node (web: Mesh routes row with reachable == false). */
data class MeshLost(val node: String, val ago: String)

data class MeshState(val peers: List<MeshPeer>, val unmatched: List<MeshUnmatched>, val lost: List<MeshLost>)

// Thresholds (app-only; the web tables do not colour these values). The Link %
// bar length carries the level too, so themes whose ok/warn/off are close in
// colour (night) still read correctly; signal is coloured text only.

/** Link %: >= 80 ok, 50-79 warn, < 50 off. */
internal fun linkCls(pct: Int?): C =
  when {
    pct == null -> C.Dim
    pct >= 80 -> C.Ok
    pct >= 50 -> C.Warn
    else -> C.Off
  }

/** Signal dBm: >= -60 ok, -61..-80 warn, < -80 off. */
internal fun signalCls(dbm: Int?): C =
  when {
    dbm == null -> C.Dim
    dbm >= -60 -> C.Ok
    dbm >= -80 -> C.Warn
    else -> C.Off
  }
