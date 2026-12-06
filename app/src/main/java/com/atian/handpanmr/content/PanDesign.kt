package com.atian.handpanmr.content

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal const val EXTRA_NOTE = 9
internal const val MAX_TONES = 10
internal const val C4_PLAYBACK_RATE = 0.8908987f

internal data class Tone(val x: Float, val z: Float, val radius: Float)

internal enum class PanLayout(val title: String, outerCount: Int, ringRadius: Double, padRadius: Float) {
    NINE("九音", 8, 0.169, 0.050f),
    TEN("十音", 9, 0.178, 0.045f);

    val tones: List<Tone> = listOf(Tone(0f, 0f, 0.069f)) + List(outerCount) { index ->
        val angle = PI / 2 + index * 2 * PI / outerCount
        Tone((ringRadius * cos(angle)).toFloat(), (ringRadius * sin(angle)).toFloat(), padRadius)
    }
}

internal enum class PanNotation(val title: String, val assetSuffix: String) {
    OFF("音符关", ""),
    NAMES("音名", "_engraved"),
    NUMBERED("简谱", "_numbered"),
}

internal enum class PanSkin(val title: String, val assetSuffix: String) {
    COPPER("烟熏古铜", ""),
    STEEL("缎面钢", "_steel"),
    NIGHT("蓝黑钢", "_night"),
    GOLD("香槟金", "_gold");

    fun asset(layout: PanLayout, notation: PanNotation): String =
        "asset://Handpan/steel_${layout.tones.size}$assetSuffix${notation.assetSuffix}.glb"
}


internal const val NOTE_ENTITY_PREFIX = "handpan-note-"

internal fun sharedNoteIndex(name: String, noteCount: Int): Int? {
    val suffix = name.removePrefix(NOTE_ENTITY_PREFIX)
    if (suffix == name || suffix.any { it !in '0'..'9' }) return null
    return suffix.toIntOrNull()?.takeIf { it in 0 until noteCount }
}
