package com.atian.handpanmr.content

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import com.pico.spatial.core.ecs.AttachmentPanelComponent
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ImageBasedLightComponent
import com.pico.spatial.core.ecs.ImageBasedLightReceiverComponent
import com.pico.spatial.core.ecs.ImageBasedLightSource
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.ImageBasedLightingGenerationOption
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.gesture.SpatialPointerInfo
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.data.InteractionKind
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialPointerEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import com.atian.handpanmr.platform.findLaunchActivity

private const val SOUND_LOADING = "音色载入中，再试一次"
private const val PANEL_ID = "handpan-panel"
private const val TRAIL_PREFERENCE = "fingertipTrail"
private const val NOTE_LABELS_PREFERENCE = "showNoteLabels"
private const val NOTATION_PREFERENCE = "panNotation"
private const val PLACEMENT_GRIP = "handpan-placement-grip"
private val builtInScores = Practice.scores.sortedByDescending { it.isPublicDomain }

@Composable
internal fun SharedHandpan() {
    val context = LocalContext.current
    val activity = remember(context) { context.findLaunchActivity() }
    val scope = rememberCoroutineScope()
    val preferences = remember(context) { context.getSharedPreferences("handpan", Context.MODE_PRIVATE) }
    fun loadLayout() = PanLayout.entries.firstOrNull { it.name == preferences.getString("panLayout", null) } ?: PanLayout.NINE
    fun loadSkin() = PanSkin.entries.firstOrNull { it.name == preferences.getString("panSkin", null) } ?: PanSkin.COPPER
    var layout by remember(preferences) { mutableStateOf(loadLayout()) }
    var skin by remember(preferences) { mutableStateOf(loadSkin()) }
    var trailEnabled by remember(preferences) { mutableStateOf(preferences.getBoolean(TRAIL_PREFERENCE, false)) }
    var notation by remember(preferences) {
        val saved = preferences.getString(NOTATION_PREFERENCE, null)
        val previous = if (preferences.getBoolean(NOTE_LABELS_PREFERENCE, false)) PanNotation.NAMES else PanNotation.OFF
        mutableStateOf(PanNotation.entries.firstOrNull { it.name == saved } ?: previous)
    }
    var placementPreset by remember(preferences) { mutableStateOf(PanPlacement.lastUsed(preferences)) }
    var panPosition by remember(preferences) { mutableStateOf(placementPreset.load(preferences)) }
    var adjustingPlacement by remember { mutableStateOf(false) }
    var dock by remember { mutableStateOf(SharedDock.COMPACT) }
    var practice by remember { mutableStateOf(Practice.FREE) }
    var step by remember { mutableStateOf(0) }
    var loadingNotice by remember { mutableStateOf(false) }
    var bank by remember { mutableStateOf<PanSoundBank?>(null) }
    var localScores by remember(preferences) { mutableStateOf(LocalScores.load(preferences)) }
    val library = remember(localScores) { localScores + builtInScores }

    DisposableEffect(context, preferences) {
        val sounds = PanSoundBank(context)
        bank = sounds
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "panLayout") layout = loadLayout()
            if (key == "panSkin") skin = loadSkin()
            if (key == LocalScores.KEY) localScores = LocalScores.load(preferences)
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            preferences.unregisterOnSharedPreferenceChangeListener(listener)
            bank = null
            sounds.release()
        }
    }
    LaunchedEffect(loadingNotice) {
        if (loadingNotice) {
            delay(2200)
            loadingNotice = false
        }
    }
    val importMessage = activity?.scoreImportMessage
    LaunchedEffect(importMessage) {
        if (importMessage != null) {
            delay(3000)
            activity?.clearScoreImportMessage(importMessage)
        }
    }

    fun play(note: Int) {
        if (adjustingPlacement) return
        val tone = layout.tones.getOrNull(note) ?: return
        if (bank?.play(note, layer = 1, volume = 0.75f, pan = tone.x * 0.70f) != true) {
            loadingNotice = true
            return
        }
        loadingNotice = false
        if (practice.steps.getOrNull(step)?.note == note) step++
    }

    fun selectPractice(selection: Practice) {
        if (selection.needsTenTones && layout != PanLayout.TEN) {
            layout = PanLayout.TEN
            preferences.edit().putString("panLayout", layout.name).apply()
        }
        practice = selection
        step = 0
        dock = if (selection.isScore) SharedDock.SCORE else SharedDock.COMPACT
    }

    fun finishPlacement() {
        if (!adjustingPlacement) return
        adjustingPlacement = false
        placementPreset.save(preferences, panPosition)
    }

    fun selectPlacement(preset: PanPlacement) {
        if (placementPreset == preset) return
        finishPlacement()
        placementPreset = preset
        panPosition = preset.load(preferences)
        preset.save(preferences, panPosition)
    }

    fun offsetPlacement(delta: Vector3) {
        val position = panPosition
        panPosition = PanPlacement.constrain(
            Vector3(position.x + delta.x, position.y + delta.y, position.z + delta.z),
            fallback = position,
        )
    }

    fun togglePanel(panel: SharedDock) {
        finishPlacement()
        dock = when {
            dock != panel -> panel
            practice.isScore -> SharedDock.SCORE
            else -> SharedDock.COMPACT
        }
    }

    val tap by rememberUpdatedState<(Int) -> Unit>(::play)
    var scene by remember { mutableStateOf<SharedPanScene?>(null) }
    val placementOpen = dock == SharedDock.PLACEMENT
    val lengthConverter = LocalPhysicalLengthConverter.current
    val panelHeightLimit = lengthConverter.lengthToDp(0.33f, LengthUnit.Meters)
    val metersPerPixel by rememberUpdatedState(
        with(LocalDensity.current) { lengthConverter.dpToLength(1f.toDp(), LengthUnit.Meters) },
    )
    val localLight = remember { Entity() }
    var studioReady by remember { mutableStateOf(false) }
    LaunchedEffect(localLight) {
        try {
            val studio = withContext(Dispatchers.IO) {
                TextureResource.load("Handpan/steel_studio.hdr",
                    option = ImageBasedLightingGenerationOption().apply { desiredCubemapFaceSize = 64L })
            }
            localLight.components.set(ImageBasedLightComponent(ImageBasedLightSource.Single(studio), 1.2f))
            studioReady = true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // The shared volume still receives the system's environment lighting.
        }
    }

    SpatialView(
        modifier = Modifier.fillMaxSize().pointerInput(context, placementOpen) {
            if (placementOpen) {
                try {
                    detectSpatialDragGesture(
                        context = context,
                        targetedToEntity = TargetEntity.any { target ->
                            val name = target.getName()
                            name == PLACEMENT_GRIP || sharedNoteIndex(name, MAX_TONES) != null
                        },
                        onDragStart = { _, _ ->
                            adjustingPlacement = true
                            scene?.clearTrail()
                        },
                        onDragEnd = { finishPlacement() },
                        onDragCancel = { finishPlacement() },
                    ) { drag ->
                        if (!adjustingPlacement) return@detectSpatialDragGesture
                        val delta = drag.dragAmount
                        val scale = metersPerPixel
                        offsetPlacement(Vector3(delta.x * scale, -delta.y * scale, delta.z * scale))
                    }
                } finally {
                    finishPlacement()
                }
            } else {
                detectSpatialPointerEvent(
                    context = context,
                    targetedToEntity = TargetEntity.any { sharedNoteIndex(it.getName(), MAX_TONES) != null },
                ) { events ->
                    var handled = false
                    for (event in events) {
                        val target = event.targetedEntity ?: continue
                        val index = sharedNoteIndex(target.getName(), MAX_TONES) ?: continue
                        handled = true
                        if (event.isDownEvent()) tap(index)
                        if (trailEnabled && event.kind == InteractionKind.Poke) {
                            scene?.sampleTrail(event, index, metersPerPixel)
                        }
                    }
                    handled
                }
            }
        },
        initial = { content, attachments ->
            content.addEntity(localLight)
            scene = SharedPanScene(scope, panPosition).also { content.addEntity(it.root) }
            attachments.entity(PANEL_ID)?.let { panel ->
                panel.components[TransformComponent::class.java]?.setPosition(Vector3(0f, 0.27f, -0.24f))
                content.addEntity(panel)
            }
        },
        update = { _, _ ->
            val guide = practice.steps.getOrNull(step)?.note
            scene?.place(panPosition)
            scene?.showGrip(placementOpen)
            scene?.show(layout, skin, notation, guide, if (studioReady) localLight else null)
        },
        attachments = {
            AttachmentPanel(
                PANEL_ID,
                alignment = AttachmentPanelComponent.Alignment.TOP_CENTER,
                style = glassPanelStyle,
            ) {
                GlassPanel(
                    modifier = Modifier.width(344.dp).heightIn(max = panelHeightLimit),
                    notice = when {
                        loadingNotice -> SOUND_LOADING
                        dock == SharedDock.LIBRARY -> importMessage
                        else -> null
                    },
                    expanded = dock != SharedDock.COMPACT,
                    actions = {
                        GlassAction("曲库", selected = dock == SharedDock.LIBRARY) { togglePanel(SharedDock.LIBRARY) }
                        GlassAction("外观", selected = dock == SharedDock.DESIGN) { togglePanel(SharedDock.DESIGN) }
                        GlassAction(if (placementOpen) "完成" else "摆放", selected = placementOpen) {
                            togglePanel(SharedDock.PLACEMENT)
                        }
                    },
                ) {
                    when (dock) {
                        SharedDock.COMPACT -> Unit
                        SharedDock.PLACEMENT -> PlacementControls(
                            preset = placementPreset,
                            isDragging = adjustingPlacement,
                            onPreset = ::selectPlacement,
                            onNudgeDepth = { delta ->
                                finishPlacement()
                                offsetPlacement(Vector3(0f, 0f, delta))
                                placementPreset.save(preferences, panPosition)
                            },
                            onReset = {
                                finishPlacement()
                                panPosition = placementPreset.defaultPosition
                                placementPreset.save(preferences, panPosition)
                            },
                        )
                        SharedDock.LIBRARY -> Column {
                            if (activity != null) GlassAction("导入曲谱", onClick = activity::openScoreFile)
                            ScoreLibrary(library, practice, ::selectPractice)
                        }
                        SharedDock.SCORE -> PracticePanel(
                            practice, step, notation, onFreePlay = { selectPractice(Practice.FREE) },
                            onSeek = { index -> step = index.coerceIn(practice.steps.indices) },
                        )
                        SharedDock.DESIGN -> DesignControls(
                            layout, { choice ->
                                if (choice == PanLayout.NINE && practice.needsTenTones) {
                                    practice = Practice.FREE
                                    step = 0
                                }
                                layout = choice
                                preferences.edit().putString("panLayout", choice.name).apply()
                            },
                            skin, { skin = it; preferences.edit().putString("panSkin", it.name).apply() },
                            notation = notation,
                            onNotation = { choice ->
                                notation = choice
                                preferences.edit().putString(NOTATION_PREFERENCE, choice.name).apply()
                            },
                            trailEnabled = trailEnabled,
                            onTrailToggle = {
                                trailEnabled = !trailEnabled
                                if (!trailEnabled) scene?.clearTrail()
                                preferences.edit().putBoolean(TRAIL_PREFERENCE, trailEnabled).apply()
                            },
                        )
                    }
                }
            }
        },
    )
}

private enum class SharedDock { COMPACT, LIBRARY, SCORE, DESIGN, PLACEMENT }

private class SharedPanScene(scope: CoroutineScope, initialPosition: Vector3) {
    private val placement = TransformComponent().apply { setPosition(initialPosition) }
    private var lastPosition = initialPosition
    val root = Entity().apply {
        components.set(placement)
    }
    private val glow = PracticeGlow(root)
    private val trail = FingertipTrail(root, scope)
    private var model: Entity? = null
    private var toneTargets = emptyList<Entity>()
    private var shownLayout: PanLayout? = null
    private var shownAsset: String? = null
    private var litModel: Entity? = null
    private var gripAttached = false
    private val grip by lazy {
        ModelEntity(
            mesh = MeshResource.createBox(Vector3(0.084f, 0.009f, 0.018f), 0.004f),
            material = UnlitMaterial.create().apply { setBaseColor(Color4(0.68f, 0.76f, 0.79f, 1f)) },
        ).apply {
            setName(PLACEMENT_GRIP)
            components.set(TransformComponent().apply { setPosition(Vector3(0f, 0.006f, 0.232f)) })
            components.set(InteractableComponent())
            components.set(CollisionComponent(
                collisionShape = listOf(ShapeResource.createBox(Vector3(0.11f, 0.036f, 0.044f))),
                physicsMaterial = PhysicsMaterialResource(),
            ))
        }
    }

    fun showGrip(visible: Boolean) {
        if (visible == gripAttached) return
        if (visible) root.addChild(grip) else root.removeChild(grip)
        gripAttached = visible
    }

    fun place(position: Vector3) {
        if (position == lastPosition) return
        placement.setPosition(position)
        lastPosition = position
        trail.clear()
    }

    fun sampleTrail(event: SpatialPointerInfo, note: Int, metersPerPixel: Float) {
        val tone = shownLayout?.tones?.getOrNull(note) ?: return
        val surface = if (note == 0) 0.030f else 0.007f
        trail.sample(event, Vector3(tone.x, surface, tone.z), metersPerPixel)
    }

    fun clearTrail() = trail.clear()

    fun show(layout: PanLayout, skin: PanSkin, notation: PanNotation, note: Int?, light: Entity?) {
        val newLayout = layout != shownLayout
        val asset = skin.asset(layout, notation)
        if (asset != shownAsset) {
            val replacement = Entity.load(asset)
            model?.let { root.removeChild(it) }
            root.addChild(replacement)
            model = replacement
            shownAsset = asset
        }
        if (newLayout) {
            clearTrail()
            toneTargets.forEach { root.removeChild(it) }
            toneTargets = layout.tones.mapIndexed(::createTarget)
            toneTargets.forEach { root.addChild(it) }
            shownLayout = layout
        }

        if (light != null) model?.takeIf { it != litModel }?.let { entity ->
            entity.components.set(ImageBasedLightReceiverComponent(light))
            litModel = entity
        }
        glow.show(layout, note)
    }

    private fun createTarget(index: Int, tone: Tone): Entity {
        val width = tone.radius * 1.74f
        val top = if (index == 0) 0.026f else 0.009f
        val halfDepth = 0.018f
        return Entity().apply {
            setName(NOTE_ENTITY_PREFIX + index)
            components.set(TransformComponent().apply { setPosition(Vector3(tone.x, top - halfDepth, tone.z)) })
            components.set(InteractableComponent())
            components.set(CollisionComponent(
                collisionShape = listOf(ShapeResource.createBox(Vector3(width, 2 * halfDepth, width))),
                physicsMaterial = PhysicsMaterialResource(),
            ))
        }
    }
}
