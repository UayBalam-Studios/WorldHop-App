package com.uaybalam.worldhop.ecs

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.Material
import com.pico.spatial.core.ecs.resource.ShaderGraphMaterial
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial

class SurfaceLook(
    private val albedo: TextureResource,
    private val shaded: ShaderGraphMaterial?,
) {
    private var unlit: UnlitMaterial? = null

    fun first(reliefOn: Boolean): Material = if (reliefOn && shaded != null) shaded else newUnlit()

    fun set(
        reliefOn: Boolean,
        models: List<Entity>,
    ) {
        val material: Material =
            if (reliefOn && shaded != null) {
                if (unlit == null) return
                unlit = null
                shaded
            } else {
                if (unlit != null) return
                newUnlit()
            }
        models.forEach { it.components[ModelComponent::class.java]?.materials?.set(0, material) }
    }

    private fun newUnlit(): UnlitMaterial =
        UnlitMaterial.create(BlendingMode.OPAQUE).apply { setBaseColorTexture(albedo) }.also { unlit = it }
}
