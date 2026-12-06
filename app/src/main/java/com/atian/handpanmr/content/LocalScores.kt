package com.atian.handpanmr.content

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

internal object LocalScores {
    const val KEY = "localScores"
    const val MAX_TEXT_LENGTH = 16_384
    private const val MAX_NOTES = 2_048
    private const val MAX_SCORES = 64
    private val separator = Regex("[\\s|｜]+")
    private val noteIndex = buildMap {
        noteNames.forEachIndexed { index, name -> put(name, index) }
        numberedNotes.forEachIndexed { index, note ->
            put(note.fileToken, index)
            val dot = if (note.octave > 0) "\u0307" else "\u0323"
            if (note.octave != 0) put(note.label + dot, index)
        }
    }

    fun parse(text: String): Practice {
        require(text.length <= MAX_TEXT_LENGTH) { "曲谱文件太长" }
        val lines = text.removePrefix("\uFEFF").lineSequence().map(String::trim).filter(String::isNotEmpty)
            .toList()
        val title = lines.firstOrNull()?.removeSurrounding("《", "》")?.trim().orEmpty()
        require(title.length in 1..80) { "第一行请填写曲名" }
        val notes = lines.drop(1).flatMap { line ->
            line.split(separator).filter(String::isNotEmpty).map { token ->
                val normalized = token.replace('b', '♭').replace('’', '\'').replace('，', ',')
                requireNotNull(noteIndex[normalized]) { "手碟上没有这个音：${token.take(12)}" }
            }
        }
        require(notes.size in 1..MAX_NOTES) { "曲谱需包含 1 至 ${MAX_NOTES} 个可演奏的音" }
        return Practice(title, notes.map(::PracticeStep))
    }

    fun load(preferences: SharedPreferences): List<Practice> = runCatching {
        val json = JSONArray(preferences.getString(KEY, "[]") ?: "[]")
        List(json.length().coerceAtMost(MAX_SCORES)) { index ->
            val item = json.getJSONObject(index)
            val notes = item.getJSONArray("notes")
            Practice(item.getString("title"), List(notes.length()) { position ->
                PracticeStep(notes.getInt(position).also { require(it in noteNames.indices) })
            })
        }
    }.getOrDefault(emptyList())

    fun save(preferences: SharedPreferences, score: Practice) {
        val existing = load(preferences).filter { it.title != score.title }
        require(existing.size < MAX_SCORES) { "本地曲库已满" }
        val json = JSONArray()
        (listOf(score) + existing).forEach { item ->
            json.put(JSONObject().put("title", item.title).put("notes", JSONArray(item.steps.map { it.note })))
        }
        preferences.edit().putString(KEY, json.toString()).apply()
    }
}
