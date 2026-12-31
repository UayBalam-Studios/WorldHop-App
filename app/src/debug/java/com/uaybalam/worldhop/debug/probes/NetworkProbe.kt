package com.uaybalam.worldhop.debug.probes

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.SystemClock
import android.provider.Settings
import com.uaybalam.worldhop.log.GhLog

class NetworkProbe(context: Context) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private var callback: ConnectivityManager.NetworkCallback? = null
    private var startMs = 0L
    private var lastMs = 0L
    private val lastSeen = HashMap<String, String>()

    val isOn: Boolean
        get() = callback != null

    fun command(arg: String?, opener: Context): Unit? =
        when (arg) {
            "on" -> start()
            "off" -> stop()
            "state" -> logState()
            "wifi_settings" -> open(opener, "wifi_settings", Settings.ACTION_WIFI_SETTINGS)
            "panel" -> open(opener, "panel", Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
            else -> null
        }

    private fun start() {
        if (callback != null) stop()
        startMs = SystemClock.elapsedRealtime()
        lastMs = startMs
        synchronized(lastSeen) { lastSeen.clear() }
        val cb =
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = log("available", network, null)

                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) =
                    log("capabilities", network, caps)

                override fun onBlockedStatusChanged(network: Network, blocked: Boolean) =
                    log("blocked_$blocked", network, null)

                override fun onLosing(network: Network, maxMsToLive: Int) = log("losing", network, null)

                override fun onLost(network: Network) = log("lost", network, null)

                override fun onUnavailable() = log("unavailable", null, null)
            }
        callback = cb
        connectivity.registerDefaultNetworkCallback(cb)
        GhLog.evt("probe_network", "event" to "on")
    }

    private fun stop() {
        callback?.let { connectivity.unregisterNetworkCallback(it) }
        callback = null
        GhLog.evt("probe_network", "event" to "off")
    }

    private fun logState() {
        val network = connectivity.activeNetwork
        val caps = network?.let { connectivity.getNetworkCapabilities(it) }
        GhLog.evt(
            "probe_network",
            "event" to "state",
            "net" to (network?.toString() ?: NONE),
            "internet" to caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
            "validated" to caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
            "captive" to caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL),
            "transport" to transport(caps),
        )
    }

    private fun log(event: String, network: Network?, caps: NetworkCapabilities?) {
        val net = network?.toString() ?: NONE
        val internet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val captive = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)
        val transport = transport(caps)
        if (caps != null) {
            val signature = "$internet $validated $captive $transport"
            val changed = synchronized(lastSeen) { lastSeen.put(net, signature) != signature }
            if (!changed) return
        }
        val now = SystemClock.elapsedRealtime()
        val gap = now - lastMs
        lastMs = now
        GhLog.evt(
            "probe_network",
            "event" to event,
            "net" to net,
            "internet" to internet,
            "validated" to validated,
            "captive" to captive,
            "transport" to transport,
            "ms" to now - startMs,
            "gap_ms" to gap,
        )
    }

    private fun open(context: Context, target: String, action: String) {
        val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val (ok, reason) =
            try {
                context.startActivity(intent)
                true to "-"
            } catch (e: ActivityNotFoundException) {
                false to "not_found"
            } catch (e: SecurityException) {
                false to "security"
            }
        GhLog.evt("probe_network", "event" to "open", "target" to target, "ok" to ok, "reason" to reason)
    }

    private fun transport(caps: NetworkCapabilities?): String =
        when {
            caps == null -> NONE
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "vpn"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_USB) -> "usb"
            else -> "other"
        }

    private companion object {
        const val NONE = "-"
    }
}
