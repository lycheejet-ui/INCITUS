package com.incitus.domain

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

class WorkoutTimingTest {
    @Test
    fun direct_duration_matches_schedule_for_empty_short_and_reordered_plans() {
        val random = Random(20261215)
        repeat(500) {
            val plan = List(random.nextInt(0, 80)) {
                Workout.DEFAULT_EXERCISES.random(random).copy(durationSec = random.nextInt(1, 120))
            }
            assertEquals(WorkoutTiming.buildSchedule(plan).last().endSec, WorkoutTiming.totalDurationSec(plan))
        }
    }

    @Test
    fun block_change_before_the_final_exercise_keeps_the_back_to_back_finale() {
        val plan = listOf(
            Workout.DEFAULT_EXERCISES.first().copy(blockNo = 1),
            Workout.DEFAULT_EXERCISES.last().copy(blockNo = 4)
        )
        assertEquals(65, WorkoutTiming.totalDurationSec(plan))
        assertEquals(65, WorkoutTiming.buildSchedule(plan).last().endSec)
    }
}
