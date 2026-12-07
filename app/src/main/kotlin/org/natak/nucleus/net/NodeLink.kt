package org.natak.nucleus.net

import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import java.net.Inet4Address
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Keeps the app on the node's Wi-Fi AP.
 *
 * The Nucleus AP has no internet, so Android would not route app traffic over
 * it by default (it prefers a validated network, or has none in airplane
 * mode). We request any Wi-Fi network without requiring internet and bind the
 * whole process to it, so every socket (OkHttp, later WebSockets) uses it.
 *
 * The node address is the Wi-Fi DHCP gateway (the node's br-lan, e.g.
 * 10.20.42.1).
 */
class NodeLink(private val cm: ConnectivityManager) {

  data class State(val network: Network? = null, val gateway: String? = null)

  private val _state = MutableStateFlow(State())
  val state: StateFlow<State> = _state

  /** Called when the bound network changes (drop pooled connections). */
  var onNetworkChanged: (() -> Unit)? = null

  private val callback =
    object : ConnectivityManager.NetworkCallback() {
      override fun onAvailable(network: Network) {
        cm.bindProcessToNetwork(network)
        update(network, cm.getLinkProperties(network))
      }

      override fun onLinkPropertiesChanged(network: Network, lp: LinkProperties) {
        update(network, lp)
      }

      override fun onLost(network: Network) {
        if (_state.value.network == network) {
          cm.bindProcessToNetwork(null)
          _state.value = State()
          onNetworkChanged?.invoke()
        }
      }
    }

  fun start() {
    val request =
      NetworkRequest.Builder()
        .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
        .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        .build()
    cm.requestNetwork(request, callback)
  }

  private fun update(network: Network, lp: LinkProperties?) {
    val gw =
      lp?.routes
        ?.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
        ?.gateway
        ?.hostAddress
    val old = _state.value
    _state.value = State(network, gw)
    if (old.network != network || old.gateway != gw) onNetworkChanged?.invoke()
  }
}
