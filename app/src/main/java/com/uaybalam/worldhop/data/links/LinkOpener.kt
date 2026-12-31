package com.uaybalam.worldhop.data.links

import android.content.Context

data class LinkResult(val ok: Boolean, val handler: String?, val reason: String?)

interface LinkOpener {
    fun open(context: Context, url: String): LinkResult
}
