package com.uaybalam.worldhop.core.keys

import com.uaybalam.worldhop.core.config.ApiKeyConfig

object LiveGate {
    fun ready(slots: Map<ApiKind, KeySlot>): Boolean = ApiKeyConfig.LIVE_NEEDS.all { slots[it]?.set == true }
}
