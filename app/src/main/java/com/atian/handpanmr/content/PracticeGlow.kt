package com.atian.handpanmr.content

import com.pico.spatial.core.ecs.Entity

internal class PracticeGlow(private val parent: Entity) {
    private val meshes = mutableMapOf<Int, Entity>()
    private var appliedLayout: PanLayout? = null
    private var visible: Entity? = null
    private var shownNote: Int? = null

    fun show(layout: PanLayout, note: Int?) {
        val target = note?.takeIf { it in layout.tones.indices }
        if (layout == appliedLayout && target == shownNote) return

        visible?.let { parent.removeChild(it) }
        if (layout != appliedLayout) meshes.clear()
        visible = target?.let { index ->
            meshes.getOrPut(index) {
                Entity.load("asset://Handpan/practice_glow_${layout.tones.size}_${index}.glb")
            }.also { parent.addChild(it) }
        }
        appliedLayout = layout
        shownNote = target
    }
}
