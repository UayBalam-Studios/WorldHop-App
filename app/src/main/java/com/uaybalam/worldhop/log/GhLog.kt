package com.uaybalam.worldhop.log

import android.util.Log
import com.uaybalam.worldhop.core.log.Evt
import com.uaybalam.worldhop.core.log.EvtFormat

object GhLog {
    const val TAG = "GlobeHop"

    fun evt(name: String, vararg kv: Pair<String, Any?>) {
        Log.i(TAG, EvtFormat.format(name, *kv))
    }

    fun evt(event: Evt) {
        Log.i(TAG, event.format())
    }
}
