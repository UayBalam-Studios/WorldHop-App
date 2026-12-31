package com.uaybalam.worldhop.ecs

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.OpacityControllerComponent
import com.uaybalam.worldhop.core.config.GlobeConfig

class LevelFade(private val incoming: List<Entity>, private val outgoing: List<Entity>, private val startMs: Long) {
    private val incomingOpacity = incoming.map { OpacityControllerComponent(0f).also(it.components::set) }
    private val outgoingOpacity = outgoing.map { OpacityControllerComponent(1f).also(it.components::set) }
    private var ended = false

    fun tick(nowMs: Long): Boolean {
        if (ended) return true
        val t = ((nowMs - startMs).toFloat() / GlobeConfig.LEVEL_FADE_MS).coerceIn(0f, 1f)
        incomingOpacity.forEach { it.opacity = t }
        outgoingOpacity.forEach { it.opacity = 1f - t }
        ended = t >= 1f
        return false
    }

    fun finish() {
        (incoming + outgoing).forEach { it.components.remove(OpacityControllerComponent::class.java) }
    }
}
