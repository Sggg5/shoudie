package com.atian.handpanmr.content

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.atian.handpanmr.R
import java.util.concurrent.ConcurrentHashMap

internal class PanSoundBank(context: Context) {
    private val ready = ConcurrentHashMap.newKeySet<Int>()
    private val sounds = SoundPool.Builder().setMaxStreams(12)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
        .build()
    private val soundIds: List<List<Int>>

    init {
        sounds.setOnLoadCompleteListener { _, id, status -> if (status == 0) ready.add(id) }
        soundIds = samples.map { group -> group.map { sounds.load(context, it, 1) } }
    }

    private fun layers(note: Int): List<Int> = soundIds.getOrNull(if (note == EXTRA_NOTE) 0 else note).orEmpty()


    fun play(note: Int, layer: Int, volume: Float, pan: Float): Boolean {
        val layers = layers(note)
        val id = layers.getOrNull(layer)?.takeIf { it in ready }
            ?: layers.firstOrNull { it in ready } ?: return false
        val rate = if (note == EXTRA_NOTE) C4_PLAYBACK_RATE else 1f
        return sounds.play(id, volume * (1f - pan), volume * (1f + pan), 1, 0, rate) != 0
    }

    fun release() = sounds.release()
}

private val samples = arrayOf(
    intArrayOf(R.raw.hang0_0, R.raw.hang0_1, R.raw.hang0_2),
    intArrayOf(R.raw.hang1_0, R.raw.hang1_1, R.raw.hang1_2),
    intArrayOf(R.raw.hang2_0, R.raw.hang2_1, R.raw.hang2_2),
    intArrayOf(R.raw.hang3_0, R.raw.hang3_1, R.raw.hang3_2),
    intArrayOf(R.raw.hang4_0, R.raw.hang4_1, R.raw.hang4_2),
    intArrayOf(R.raw.hang5_0, R.raw.hang5_1, R.raw.hang5_2),
    intArrayOf(R.raw.hang6_0, R.raw.hang6_1, R.raw.hang6_2),
    intArrayOf(R.raw.hang7_0, R.raw.hang7_1, R.raw.hang7_2),
    intArrayOf(R.raw.hang8_0, R.raw.hang8_1, R.raw.hang8_2),
)
