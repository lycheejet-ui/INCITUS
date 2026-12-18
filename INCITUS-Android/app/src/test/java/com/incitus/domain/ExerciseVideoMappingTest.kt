package com.incitus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.incitus.ui.components.exerciseDrawableRes

class ExerciseVideoMappingTest {
    @Test
    fun allWorkoutExercisesMapToUniqueVideoAssetsUsingTheirAudioPrefixes() {
        val exercises = Workout.DEFAULT_EXERCISES

        assertEquals(17, exercises.size)
        assertEquals(17, exercises.map { it.videoAssetPath }.distinct().size)
        exercises.forEach { exercise ->
            assertEquals("videos/exercise_${exercise.audioPrefix}.mp4", exercise.videoAssetPath)
            assertTrue(exercise.videoAssetPath.endsWith(".mp4"))
            assertTrue("Missing WebP mapping for ${exercise.audioPrefix}", exerciseDrawableRes(exercise.audioPrefix) != 0)
        }
    }
}
