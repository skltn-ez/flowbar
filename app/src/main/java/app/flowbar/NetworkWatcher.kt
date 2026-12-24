package app.flowbar

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.TrafficStats
import android.net.wifi.WifiManager
import android.os.Handler

enum class Link { NONE, WIFI, MOBILE, OTHER }

/** What the connection is, plus Wi-Fi strength when it is Wi-Fi and the reading is valid. */
data class Connection(val link: Link, val dbm: Int? = null) {
    /** The usual linear scale: -100 dBm or weaker is 0%, -50 dBm or stronger is 100%. */
    val percent: Int? get() = dbm?.let { (2 * (it + 100)).coerceIn(0, 100) }
}

/**
 * Follows the phone's real networks. NetworkRequest leaves VPNs out by default, so
 * traffic through a VPN is counted once, on the network that carries it.
 */
class NetworkWatcher(context: Context, private val handler: Handler, known: Map<String, Boolean>) {
    private class Entry(var iface: String? = null, var caps: NetworkCapabilities? = null)

    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val wifi = context.applicationContext.getSystemService(WifiManager::class.java)
    private val networks = HashMap<Network, Entry>()

    /** Every Wi-Fi and mobile interface seen so far, and whether it is mobile. */
    private val seen = HashMap(known)

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            networks.getOrPut(network, ::Entry).caps = caps
            remember(network)
        }

        override fun onLinkPropertiesChanged(network: Network, link: LinkProperties) {
            networks.getOrPut(network, ::Entry).iface = link.interfaceName
            remember(network)
        }

        override fun onLost(network: Network) {
            networks.remove(network)
        }
    }

    fun start() {
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        connectivity.registerNetworkCallback(request, callback, handler)
    }

    fun stop() {
        connectivity.unregisterNetworkCallback(callback)
        networks.clear()
    }

    private fun remember(network: Network) {
        val entry = networks[network] ?: return
        val name = entry.iface ?: return
        val caps = entry.caps ?: return
        when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> seen[name] = false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> seen[name] = true
        }
    }

    /** Counters for the networks connected now. */
    fun counters(): Map<String, Counters> = buildMap {
        for (entry in networks.values) {
            val name = entry.iface ?: continue
            read(name)?.let { put(name, it) }
        }
    }

    /** Counters for the usage log, including networks that have since disconnected. */
    fun samples(): Map<String, Sample> = buildMap {
        for ((name, mobile) in seen) read(name)?.let { put(name, Sample(mobile, it)) }
    }

    private fun read(name: String): Counters? {
        val rx = TrafficStats.getRxBytes(name)
        val tx = TrafficStats.getTxBytes(name)
        return if (rx >= 0 && tx >= 0) Counters(rx, tx) else null
    }

    fun connection(): Connection {
        val all = networks.values.mapNotNull { it.caps }
        return when {
            all.any { it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) } -> wifiConnection(all)
            all.any { it.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) } -> Connection(Link.MOBILE)
            all.isNotEmpty() -> Connection(Link.OTHER)
            else -> Connection(Link.NONE)
        }
    }

    private fun wifiConnection(all: List<NetworkCapabilities>): Connection {
        // Deprecated, but it gives the current reading without location permission.
        // The network callback only reports strength when it changes noticeably.
        @Suppress("DEPRECATION")
        val live = wifi.connectionInfo?.rssi
        val reported = all.first { it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) }.signalStrength
        val dbm = listOfNotNull(live, reported).firstOrNull { it in -126..-1 }
        return Connection(Link.WIFI, dbm)
    }
}
