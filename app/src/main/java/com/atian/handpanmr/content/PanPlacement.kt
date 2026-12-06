package com.atian.handpanmr.content

import android.content.SharedPreferences
import com.pico.spatial.core.math.Vector3

internal enum class PanPlacement(val title: String, val defaultPosition: Vector3) {
    DESK("桌面", Vector3(0f, -0.008f, -0.045f)),
    LAP("腿上", Vector3(0f, -0.156f, 0.025f));

    private val key: String get() = "panPlacement.$name"

    fun load(preferences: SharedPreferences): Vector3 {
        val position = Vector3(
            preferences.getFloat("$key.x", defaultPosition.x),
            preferences.getFloat("$key.y", defaultPosition.y),
            preferences.getFloat("$key.z", defaultPosition.z),
        )
        return constrain(position, defaultPosition)
    }

    fun save(preferences: SharedPreferences, position: Vector3) {
        preferences.edit()
            .putString(PRESET_KEY, name)
            .putFloat("$key.x", position.x)
            .putFloat("$key.y", position.y)
            .putFloat("$key.z", position.z)
            .apply()
    }

    companion object {
        private const val PRESET_KEY = "panPlacementPreset"

        fun lastUsed(preferences: SharedPreferences): PanPlacement =
            entries.firstOrNull { it.name == preferences.getString(PRESET_KEY, null) } ?: DESK

        // Keep the 26 cm radius and 18 cm deep shell inside the desktop volume.
        fun constrain(position: Vector3, fallback: Vector3): Vector3 = Vector3(
            position.x.finiteOr(fallback.x).coerceIn(-0.11f, 0.11f),
            position.y.finiteOr(fallback.y).coerceIn(-0.176f, 0.05f),
            position.z.finiteOr(fallback.z).coerceIn(-0.11f, 0.11f),
        )
    }
}

private fun Float.finiteOr(fallback: Float): Float = if (isFinite()) this else fallback
