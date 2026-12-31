package com.uaybalam.worldhop.ecs

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.TransformComponent

val Entity.transform: TransformComponent
    get() = components[TransformComponent::class.java] ?: TransformComponent().also { components.set(it) }
