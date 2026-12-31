package com.uaybalam.worldhop.platform

import com.uaybalam.worldhop.log.GhLog
import java.io.IOException
import java.net.URL

object NetworkGate {
    @Volatile
    var allowed: Boolean = false
        internal set

    fun isOpen(kind: String, url: URL): Boolean {
        if (allowed) return true
        GhLog.evt("network_blocked", "kind" to kind, "host" to url.host)
        return false
    }

    fun open(kind: String, url: URL) {
        if (!isOpen(kind, url)) throw Closed()
    }

    class Closed : IOException(OFFLINE_MODE)

    const val FARES = "fares"
    const val LOGO = "logo"
    const val DESTINATION = "destination"
    const val PHOTO = "photo"
    const val PLANNER = "planner"
    const val CHUPI = "chupi"

    const val KEY_CHECK = "key_check"
    const val OFFLINE_MODE = "offline_mode"
}
