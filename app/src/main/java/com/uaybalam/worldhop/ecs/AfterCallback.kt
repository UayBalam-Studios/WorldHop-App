package com.uaybalam.worldhop.ecs

import android.os.Handler
import android.os.Looper

object AfterCallback {
    private val handler = Handler(Looper.getMainLooper())

    fun post(block: () -> Unit) {
        handler.post(block)
    }
}
