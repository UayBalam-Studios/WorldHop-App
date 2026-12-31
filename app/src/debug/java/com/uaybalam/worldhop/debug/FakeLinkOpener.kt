package com.uaybalam.worldhop.debug

import android.content.Context
import com.uaybalam.worldhop.data.links.LinkOpener
import com.uaybalam.worldhop.data.links.LinkResult
import com.uaybalam.worldhop.log.GhLog

class FakeLinkOpener : LinkOpener {
    val captured = mutableListOf<String>()

    override fun open(context: Context, url: String): LinkResult {
        captured += url
        GhLog.evt("link_captured", "url" to url)
        return LinkResult(ok = true, handler = HANDLER, reason = null)
    }

    private companion object {
        const val HANDLER = "fake"
    }
}
