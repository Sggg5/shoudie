package com.atian.handpanmr.platform

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.atian.handpanmr.content.LocalScores
import com.pico.spatial.ui.platform.stub.SpatialLaunchActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LaunchActivity : SpatialLaunchActivity() {
    internal var scoreImportMessage by mutableStateOf<String?>(null)
        private set

    private val scorePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importScore(uri)
    }

    internal fun openScoreFile() {
        scoreImportMessage = null
        try {
            scorePicker.launch(arrayOf("text/plain"))
        } catch (_: ActivityNotFoundException) {
            scoreImportMessage = "当前设备无法打开文件选择器"
        }
    }

    internal fun clearScoreImportMessage(message: String) {
        if (scoreImportMessage == message) scoreImportMessage = null
    }

    private fun importScore(uri: Uri) {
        lifecycleScope.launch {
            scoreImportMessage = try {
                val score = withContext(Dispatchers.IO) {
                    val input = requireNotNull(contentResolver.openInputStream(uri)) { "无法读取曲谱" }
                    val text = input.bufferedReader(Charsets.UTF_8).use { reader ->
                        val chars = CharArray(LocalScores.MAX_TEXT_LENGTH + 1)
                        var count = 0
                        while (count < chars.size) {
                            val read = reader.read(chars, count, chars.size - count)
                            if (read < 0) break
                            count += read
                        }
                        String(chars, 0, count)
                    }
                    LocalScores.parse(text)
                }
                LocalScores.save(getSharedPreferences("handpan", Context.MODE_PRIVATE), score)
                "已导入 ${score.title}"
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (invalid: IllegalArgumentException) {
                invalid.message ?: "曲谱格式不正确"
            } catch (_: Exception) {
                "无法读取曲谱文件"
            }
        }
    }
}

internal fun Context.findLaunchActivity(): LaunchActivity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is LaunchActivity) return current
        current = current.baseContext
    }
    return null
}
