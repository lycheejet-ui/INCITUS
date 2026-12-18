package com.incitus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 单动作时长覆盖与时间轴兼容性测试。
 */
class ExerciseTimingTest {

    // ------------------------------------------------------------ codec

    @Test
    fun codec_round_trips_work_and_optional_rest_sorted_by_id() {
        val raw = ExerciseTimingCodec.encode(
            mapOf(
                5 to ExerciseTiming(20, null),
                1 to ExerciseTiming(45, 20),
                3 to ExerciseTiming(10, 0)
            )
        )

        assertEquals("1:45:20,3:10:0,5:20", raw)
        assertEquals(
            mapOf(
                1 to ExerciseTiming(45, 20),
                3 to ExerciseTiming(10, 0),
                5 to ExerciseTiming(20, null)
            ),
            ExerciseTimingCodec.decode(raw)
        )
    }

    @Test
    fun codec_encodes_empty_map_as_blank_and_decodes_blank_as_empty() {
        assertEquals("", ExerciseTimingCodec.encode(emptyMap()))
        assertEquals(emptyMap<Int, ExerciseTiming>(), ExerciseTimingCodec.decode(""))
        assertEquals(emptyMap<Int, ExerciseTiming>(), ExerciseTimingCodec.decode(null))
        assertEquals(emptyMap<Int, ExerciseTiming>(), ExerciseTimingCodec.decode("   "))
    }

    @Test
    fun codec_ignores_malformed_entries_and_clamps_out_of_range_values() {
        val decoded = ExerciseTimingCodec.decode(
            "abc:30,1:45,0:10,2:,3:x,4:9999:9999,6:30:abc,7:45:10"
        )

        assertEquals(setOf(1, 4, 7), decoded.keys)
        assertEquals(ExerciseTiming(45, null), decoded[1])
        assertEquals(
            ExerciseTiming(ExerciseTiming.MAX_WORK_SEC, ExerciseTiming.MAX_REST_SEC),
            decoded[4]
        )
        assertEquals(ExerciseTiming(45, 10), decoded[7])
    }

    @Test
    fun apply_overrides_only_known_exercises_and_keeps_others_untouched() {
        val exercises = Workout.DEFAULT_EXERCISES.take(3)
        val applied = ExerciseTimingCodec.apply(
            exercises,
            mapOf(
                1 to ExerciseTiming(45, 20),
                999 to ExerciseTiming(10, 5)
            )
        )

        assertEquals(45, applied[0].durationSec)
        assertEquals(20, applied[0].restSec)
        assertEquals(30, applied[1].durationSec)
        assertNull(applied[1].restSec)
        assertEquals(3, applied.size)
    }

    // ------------------------------------------------------------ timing

    @Test
    fun default_plan_timing_is_unchanged_at_785_seconds() {
        assertEquals(785, WorkoutTiming.totalDurationSec(Workout.DEFAULT_EXERCISES))
        assertEquals(785, WorkoutTiming.buildSchedule(Workout.DEFAULT_EXERCISES).last().endSec)
    }

    @Test
    fun custom_work_duration_changes_exercise_and_total_duration() {
        val plan = listOf(
            Workout.DEFAULT_EXERCISES[0].copy(durationSec = 45),
            Workout.DEFAULT_EXERCISES[1].copy(durationSec = 20),
            Workout.DEFAULT_EXERCISES[2].copy(durationSec = 10)
        )

        val schedule = WorkoutTiming.buildSchedule(plan)
        val exercises = schedule.filter { it.phase == WorkoutPhase.EXERCISE }
        assertEquals(listOf(45, 20, 10), exercises.map { it.durationSec })
        // 5 + 45 + 15(同 Block 默认休息) + 20 + 0(末两个背靠背) + 10 = 95
        assertEquals(95, WorkoutTiming.totalDurationSec(plan))
        assertEquals(95, schedule.last().endSec)
    }

    @Test
    fun custom_rest_overrides_default_rest_and_zero_removes_the_rest_segment() {
        val plan = listOf(
            Workout.DEFAULT_EXERCISES[0].copy(restSec = 20),
            Workout.DEFAULT_EXERCISES[1].copy(restSec = 0),
            Workout.DEFAULT_EXERCISES[2].copy(restSec = null)
        )

        val schedule = WorkoutTiming.buildSchedule(plan)
        val rests = schedule.filter { it.phase == WorkoutPhase.REST }
        assertEquals(1, rests.size)
        assertEquals(20, rests.single().durationSec)
        assertEquals(0, rests.single().exerciseIndex)
        // 5 + 30 + 20 + 30 + 0 + 30 = 115
        assertEquals(115, WorkoutTiming.totalDurationSec(plan))
        assertEquals(115, schedule.last().endSec)
    }

    @Test
    fun custom_rest_on_second_last_exercise_is_honoured_only_when_explicitly_set() {
        val defaultPlan = Workout.DEFAULT_EXERCISES.take(3)
        val withCustomFinale = listOf(
            defaultPlan[0],
            defaultPlan[1].copy(restSec = 12),
            defaultPlan[2]
        )

        assertTrue(
            WorkoutTiming.buildSchedule(defaultPlan)
                .none { it.phase == WorkoutPhase.REST && it.exerciseIndex == 1 }
        )
        val customRest = WorkoutTiming.buildSchedule(withCustomFinale)
            .single { it.phase == WorkoutPhase.REST && it.exerciseIndex == 1 }
        assertEquals(12, customRest.durationSec)
        // 5 + 30 + 15 + 30 + 12 + 30 = 122
        assertEquals(122, WorkoutTiming.totalDurationSec(withCustomFinale))
    }

    @Test
    fun engine_lookup_uses_overridden_exercise_and_rest_durations() {
        val plan = listOf(
            Workout.DEFAULT_EXERCISES[0].copy(durationSec = 45, restSec = 20),
            Workout.DEFAULT_EXERCISES[1].copy(durationSec = 20),
            Workout.DEFAULT_EXERCISES[2].copy(durationSec = 10)
        )
        val engine = WorkoutEngine(plan)

        assertEquals(100, engine.totalDurationSec)
        assertEquals(WorkoutPhase.PRE_START, engine.lookup(4).phase)
        val first = engine.lookup(5)
        assertEquals(WorkoutPhase.EXERCISE, first.phase)
        assertEquals(45, first.phaseDurationSec)
        assertEquals(WorkoutPhase.EXERCISE, engine.lookup(49).phase)
        val rest = engine.lookup(50)
        assertEquals(WorkoutPhase.REST, rest.phase)
        assertEquals(20, rest.phaseDurationSec)
        assertEquals(WorkoutPhase.EXERCISE, engine.lookup(70).phase)
        assertEquals(WorkoutPhase.FINISHED, engine.lookup(100).phase)
    }
}
