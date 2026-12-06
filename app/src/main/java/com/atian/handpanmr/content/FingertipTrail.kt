package com.atian.handpanmr.content

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.input.pointer.PointerId
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ParticleComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.particle.ParticleBlendingMode
import com.pico.spatial.core.ecs.particle.ParticleColorGradient
import com.pico.spatial.core.ecs.particle.ParticleColorMode
import com.pico.spatial.core.ecs.particle.ParticleColorType
import com.pico.spatial.core.ecs.particle.ParticleColorVaryingProperty
import com.pico.spatial.core.ecs.particle.ParticleCullingBehaviorMode
import com.pico.spatial.core.ecs.particle.ParticleEmissionLocation
import com.pico.spatial.core.ecs.particle.ParticleEmissionSpace
import com.pico.spatial.core.ecs.particle.ParticleEmitterShape
import com.pico.spatial.core.ecs.particle.ParticleEmitterShapeType
import com.pico.spatial.core.ecs.particle.ParticleFloatVaryingProperty
import com.pico.spatial.core.ecs.particle.ParticleMaterialType
import com.pico.spatial.core.ecs.particle.ParticleSpace
import com.pico.spatial.core.ecs.particle.ParticleType
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Int3
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.gesture.SpatialPointerInfo
import com.pico.spatial.ui.geometry.Offset3D
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal class FingertipTrail(private val parent: Entity, private val scope: CoroutineScope) {
    private val emitters = mutableListOf<Emitter>()
    private val puffTexture by lazy(::createPuffTexture)
    private var unavailable = false

    fun sample(event: SpatialPointerInfo, anchor: Vector3, metersPerPixel: Float) {
        if (unavailable) return
        try {
            val id = event.pointerId
            val active = emitters.firstOrNull { it.pointer == id }
            if (event.isDownEvent()) {
                val emitter = active ?: emitters.firstOrNull { it.pointer == null } ?: run {
                    if (emitters.size >= MAX_EMITTERS) return
                    Emitter().also { emitters.add(it) }
                }
                emitter.start(id, event.position3D, anchor)
            } else if (active != null) {
                active.move(event.position3D, metersPerPixel)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            unavailable = true
            Log.w("HandpanMR", "Could not start the optional fingertip trail", error)
            clear()
        }
    }

    fun clear() {
        emitters.forEach { emitter ->
            emitter.stopJob?.cancel()
            parent.removeChild(emitter.entity)
        }
        emitters.clear()
    }

    private inner class Emitter {
        val transform = TransformComponent()
        val particles = createParticles(puffTexture)
        val entity = Entity().apply {
            components.set(transform)
            components.set(particles)
            parent.addChild(this)
        }
        var pointer: PointerId? = null
        var stopJob: Job? = null
        private var origin = Offset3D.Zero
        private var anchor = Vector3.ZERO
        private var lastOffset = Vector3.ZERO
        private var lastMovement = 0L

        fun start(id: PointerId, position: Offset3D, hit: Vector3) {
            pointer = id
            origin = position
            anchor = hit
            lastOffset = Vector3.ZERO
            transform.setPosition(hit)
            lastMovement = SystemClock.uptimeMillis()
            particles.isEmitting = true
            if (stopJob?.isActive == true) return
            stopJob = scope.launch {
                var remaining = EMIT_AFTER_SAMPLE_MS
                while (remaining > 0L) {
                    delay(remaining)
                    remaining = EMIT_AFTER_SAMPLE_MS - (SystemClock.uptimeMillis() - lastMovement)
                }
                particles.isEmitting = false
                pointer = null
            }
        }

        fun move(position: Offset3D, metersPerPixel: Float) {
            // Preserve the pointer's movement around the known 3D hit target.
            val x = (position.x - origin.x) * metersPerPixel
            val y = (origin.y - position.y) * metersPerPixel
            val z = (position.z - origin.z) * metersPerPixel
            if (!x.isFinite() || !y.isFinite() || !z.isFinite()) return
            if (x * x + y * y + z * z > MAX_TRAVEL * MAX_TRAVEL) return
            val dx = x - lastOffset.x
            val dy = y - lastOffset.y
            val dz = z - lastOffset.z
            if (dx * dx + dy * dy + dz * dz < MIN_TRAVEL * MIN_TRAVEL) return
            lastOffset = Vector3(x, y, z)
            transform.setPosition(Vector3(anchor.x + x, (anchor.y + y).coerceAtLeast(anchor.y - 0.004f), anchor.z + z))
            lastMovement = SystemClock.uptimeMillis()
        }
    }
}

private const val MAX_EMITTERS = 4
private const val EMIT_AFTER_SAMPLE_MS = 60L
private const val MAX_TRAVEL = 0.10f
private const val MIN_TRAVEL = 0.0015f

private fun createParticles(texture: TextureResource) = ParticleComponent().apply {
    isEmitting = false
    isLoop = true
    isMainSimulationEnabled = true
    isSubSimulationEnabled = false
    birthRateFull = ParticleFloatVaryingProperty(value = 100f)
    emitterShape = ParticleEmitterShape(
        type = ParticleEmitterShapeType.POINT,
        size = Vector3.ZERO,
        emissionLocation = ParticleEmissionLocation.SURFACE,
        vertexCount = Int3(1, 1, 1),
        emissionSpace = ParticleEmissionSpace.WORLD,
        emissionDirection = Vector3(0f, 1f, 0f),
        radialSpan = 360f,
        torusInnerRadius = 0f,
    )
    mainSimulation.apply {
        isVisible = true
        maxParticleCount = 36
        particleType = ParticleType.BILLBOARD
        simulationSpace = ParticleSpace.WORLD
        cullingBehaviorMode = ParticleCullingBehaviorMode.ALWAYS_SIMULATE
        startColor = ParticleColorVaryingProperty(value = Color4(0.87f, 0.92f, 0.96f, 0.22f))
        startSize = ParticleFloatVaryingProperty(value = 0.011f)
        startSpeed = ParticleFloatVaryingProperty(value = 0.026f)
        lifetime = ParticleFloatVaryingProperty(value = 0.26f)
        emitSpreadingAngle = 28f
        isMotionEnabled = true
        isColorGradientEnabled = true
        colorGradient = ParticleColorGradient(
            colorType = ParticleColorType.LINEAR,
            startColor = Color4.WHITE,
            endColor = Color4(1f, 1f, 1f, 0f),
        )
        material.apply {
            materialType = ParticleMaterialType.DEFAULT_UNLIT
            blendingMode = ParticleBlendingMode.ALPHA
            colorMode = ParticleColorMode.MULTIPLY
            baseColorMap = texture
        }
    }
}

private fun createPuffTexture(): TextureResource {
    val bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            16f, 16f, 16f,
            intArrayOf(0xFFFFFFFF.toInt(), 0x65FFFFFF, 0x00FFFFFF),
            floatArrayOf(0f, 0.42f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    Canvas(bitmap).drawRect(0f, 0f, 32f, 32f, paint)
    return TextureResource.create(bitmap)
}
