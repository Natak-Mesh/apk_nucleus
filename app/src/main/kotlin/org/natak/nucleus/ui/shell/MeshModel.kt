package org.natak.nucleus.ui.shell

// App-only monitor view (no web equivalent): the web's Wifi / HaLow peers and
// Mesh routes tables merged into one view per direct peer, with every value of
// those tables kept on screen. Built by MonitorPage.kt, drawn by MeshView.kt.

/** A multi-hop route nested under the peer link it leaves on (its next hop). */
data class MeshRoute(val node: String, val cost: String, val seen: String)

/** One radio link to a direct peer (web: one row of the Wifi / HaLow mesh peers table). */
data class MeshLink(
  val radio: String,
  val linkPct: Int?,
  val signalDbm: Int?,
  val seen: String,
  /** This node's direct route to the peer goes over this link. */
  val inUse: Boolean,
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

/** A Meshtastic node (web: one row of the Meshtastic Nodes table). */
data class LoraNode(
  val name: String,
  val heard: String,
  val recent: Boolean,
  val snr: Double?,
  val snrText: String,
  val hops: String,
)

// Thresholds (app-only; the web tables do not colour these values). Bar
// length / bar count carry the level too, so themes whose ok/warn/off are
// close in colour (night) still read correctly.

/** Link %: >= 80 ok, 50-79 warn, < 50 off. */
internal fun linkCls(pct: Int?): C =
  when {
    pct == null -> C.Dim
    pct >= 80 -> C.Ok
    pct >= 50 -> C.Warn
    else -> C.Off
  }

/** Signal dBm -> 0..4 bars: >= -60 four, >= -70 three, >= -80 two, else one (0 = unknown). */
internal fun signalLevel(dbm: Int?): Int =
  when {
    dbm == null -> 0
    dbm >= -60 -> 4
    dbm >= -70 -> 3
    dbm >= -80 -> 2
    else -> 1
  }

/** LoRa SNR dB -> 0..4 bars: >= 0 four, >= -5 three, >= -10 two, else one (0 = unknown). */
internal fun snrLevel(snr: Double?): Int =
  when {
    snr == null -> 0
    snr >= 0 -> 4
    snr >= -5 -> 3
    snr >= -10 -> 2
    else -> 1
  }

/** Bar count -> colour class (4/3 ok, 2 warn, 1 off, 0 dim). */
internal fun levelCls(level: Int): C =
  when (level) {
    0 -> C.Dim
    1 -> C.Off
    2 -> C.Warn
    else -> C.Ok
  }
