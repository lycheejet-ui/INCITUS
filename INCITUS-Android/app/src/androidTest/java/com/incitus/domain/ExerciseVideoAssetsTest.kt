package com.incitus.domain

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 校验 17 个动作演示视频确实随 APK 打包在 `assets/videos/` 且文件名与动作前缀一一对应。
 */
@RunWith(AndroidJUnit4::class)
class ExerciseVideoAssetsTest {

    @Test
    fun all_exercise_videos_are_packaged_with_non_empty_payloads() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val assets = context.assets
        val packaged = assets.list("videos").orEmpty().filter { it.endsWith(".mp4") }.toSet()

        val expected = Workout.DEFAULT_EXERCISES.map { "exercise_${it.audioPrefix}.mp4" }.toSet()
        assertEquals(17, expected.size)
        assertEquals(expected, packaged)
        expected.forEach { fileName ->
            val bytes = assets.open("videos/$fileName").use { it.readBytes() }
            assertTrue("$fileName must not be empty", bytes.size > 1_000)
        }
    }
}
