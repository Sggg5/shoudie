package com.atian.handpanmr.content

internal val noteNames = listOf("D4", "A3", "E4", "F4", "G4", "A4", "B♭4", "C5", "D5", "C4")

internal data class NumberedNote(val label: String, val octave: Int) {
    val fileToken: String get() = label + when {
        octave < 0 -> ","
        octave > 0 -> "'"
        else -> ""
    }
}

// Same order as noteNames, with D4 as 1. The asset generator also reads this mapping.
internal val numberedNotes = listOf(
    NumberedNote("1", 0), NumberedNote("5", -1), NumberedNote("2", 0), NumberedNote("♭3", 0),
    NumberedNote("4", 0), NumberedNote("5", 0), NumberedNote("♭6", 0), NumberedNote("♭7", 0),
    NumberedNote("1", 1), NumberedNote("♭7", -1),
)

internal data class PracticeStep(val note: Int)

internal data class Practice(
    val title: String,
    val steps: List<PracticeStep>,
    val isPublicDomain: Boolean = false,
) {
    val isScore: Boolean get() = steps.isNotEmpty()
    val needsTenTones: Boolean = steps.any { it.note == EXTRA_NOTE }

    companion object {
        val FREE = Practice("自由演奏", emptyList())
        val scores = listOf(
            Practice("《涟漪》", score(
                "0234", "3210", "0235", "4321", "2342", "1010",
            )),
            Practice("《月下》", score(
                "0154", "3750", "0154", "3652",
                "2375", "4321", "0154", "3750",
            )),
            Practice("《竹影》", score(
                "1042", "3041", "1043", "5032",
                "2464", "2353", "1042", "3210",
            )),
            Practice("《窗前雨》", score(
                "0123", "5432", "0124", "6532", "2345",
                "7654", "3456", "8532", "1234", "3210",
            )),
            Practice("《远山回声》", score(
                "1035", "6431", "1037", "8653", "3578",
                "7653", "1356", "5431", "1035", "3210",
            )),
            Practice("《潮汐》", score(
                "0124", "5321", "0235", "6432", "2347", "8654",
                "3458", "7532", "0145", "6431", "0234", "3210",
            )),
            Practice("《小星星》", importedScore(ImportedScores.twinkle), isPublicDomain = true),
            Practice("《两只老虎》", importedScore(ImportedScores.jacques), isPublicDomain = true),
            Practice("《玛丽有只小羊羔》", importedScore(ImportedScores.lamb), isPublicDomain = true),
            Practice("《伦敦桥》", importedScore(ImportedScores.london), isPublicDomain = true),
            Practice("《划小船》", importedScore(ImportedScores.boat), isPublicDomain = true),
            Practice("《扬基歌》", importedScore(ImportedScores.yankee), isPublicDomain = true),
            Practice("《欢乐颂》", importedScore(ImportedScores.joy), isPublicDomain = true),
            Practice("《奇异恩典》", importedScore(ImportedScores.grace), isPublicDomain = true),
        )
    }
}

private fun score(vararg bars: String): List<PracticeStep> = bars.flatMap { bar ->
    require(bar.length == 4)
    bar.map { pitch -> PracticeStep(pitch.digitToInt().also { require(it in noteNames.indices) }) }
}

private fun importedScore(notes: String): List<PracticeStep> =
    notes.map { pitch -> PracticeStep(pitch.digitToInt().also { require(it in noteNames.indices) }) }

internal const val NOTES_PER_SCORE_PAGE = 8

internal fun scorePageStart(completedNotes: Int, totalNotes: Int): Int {
    if (totalNotes <= 0) return 0
    return completedNotes.coerceIn(0, totalNotes - 1) / NOTES_PER_SCORE_PAGE * NOTES_PER_SCORE_PAGE
}
