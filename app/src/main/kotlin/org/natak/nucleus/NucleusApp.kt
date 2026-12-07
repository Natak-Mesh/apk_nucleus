package org.natak.nucleus

import android.app.Application
import android.net.ConnectivityManager
import org.natak.nucleus.data.Prefs
import org.natak.nucleus.net.NodeApi
import org.natak.nucleus.net.NodeLink

/** App-wide singletons: Wi-Fi link to the node, API client, local storage. */
class NucleusApp : Application() {
  lateinit var link: NodeLink
    private set
  lateinit var api: NodeApi
    private set
  lateinit var prefs: Prefs
    private set

  override fun onCreate() {
    super.onCreate()
    link = NodeLink(getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager)
    api = NodeApi(link)
    prefs = Prefs(this)
    // web: index.html pre-paint loader applies the saved theme.
    org.natak.nucleus.ui.theme.NucleusColors.setTheme(prefs.theme())
    link.start()
  }
}
