package com.incitus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 双轨音频事件表单测(F18 / §9.2)。
 * 用假 AudioTrack 记录播放序列,验证"哪一秒播哪条"。
 */
class AudioEngineTest {

    private class FakeTrack : AudioTrack {
        val played = mutableListOf<String>()
        override fun play(assetName: String) {
            played += assetName
        }

        override fun stop() = Unit
        override fun release() = Unit
    }

    private class Fixture {
        val trackA = FakeTrack()
        val trackB = FakeTrack()
        val engine = AudioEngine(trackA, trackB)
    }

    private fun exerciseState(
        index: Int = 0,
        elapsedInPhase: Int = 0,
        totalElapsed: Int = 5
    ): WorkoutState {
        val ex = Workout.DEFAULT_EXERCISES[index]
        return WorkoutState(
            phase = WorkoutPhase.EXERCISE,
            currentExercise = ex,
            currentExerciseIndex = index,
            elapsedInPhase = elapsedInPhase,
            phaseDurationSec = 30,
            totalElapsed = totalElapsed
        )
    }

    private fun restState(
        elapsedInPhase: Int,
        phaseDurationSec: Int = 15,
        totalElapsed: Int = 35 + elapsedInPhase
    ) = WorkoutState(
        phase = WorkoutPhase.REST,
        currentExercise = Workout.DEFAULT_EXERCISES[0],
        currentExerciseIndex = 0,
        elapsedInPhase = elapsedInPhase,
        phaseDurationSec = phaseDurationSec,
        totalElapsed = totalElapsed
    )

    @Test
    fun pre_start_plays_workout_start_on_track_a() {
        val f = Fixture()
        f.engine.onTick(
            WorkoutState(phase = WorkoutPhase.PRE_START, elapsedInPhase = 0, phaseDurationSec = 5, totalElapsed = 0)
        )
        assertEquals(listOf("workout_start"), f.trackA.played)
        assertTrue(f.trackB.played.isEmpty())
    }

    @Test
    fun exercise_at_0s_plays_name_on_track_a() {
        val f = Fixture()
        f.engine.onTick(exerciseState(index = 0, elapsedInPhase = 0, totalElapsed = 5))
        assertEquals(listOf("name_jumping_jacks"), f.trackA.played)
        assertTrue(f.trackB.played.isEmpty())
    }

    @Test
    fun exercise_at_2s_plays_tip_on_track_b() {
        val f = Fixture()
        f.engine.onTick(exerciseState(index = 3, elapsedInPhase = 2, totalElapsed = 7))
        assertTrue(f.trackA.played.isEmpty())
        assertEquals(listOf("tip_squat_chest_press"), f.trackB.played)
    }

    @Test
    fun rest_plays_rest_cue_then_countdown() {
        val f = Fixture()
        f.engine.onTick(restState(elapsedInPhase = 0))
        f.engine.onTick(restState(elapsedInPhase = 1))
        f.engine.onTick(restState(elapsedInPhase = 2))
        f.engine.onTick(restState(elapsedInPhase = 12)) // 剩余 3s
        f.engine.onTick(restState(elapsedInPhase = 13)) // 剩余 2s
        f.engine.onTick(restState(elapsedInPhase = 14)) // 剩余 1s

        assertEquals(
            listOf("rest_1", "rest_2", "rest_3", "countdown_3", "countdown_2", "countdown_1"),
            f.trackA.played
        )
    }

    @Test
    fun block_rest_also_gets_rest_cue() {
        val f = Fixture()
        f.engine.onTick(restState(elapsedInPhase = 0, phaseDurationSec = 30, totalElapsed = 170))
        assertEquals(listOf("rest_1"), f.trackA.played)
    }

    @Test
    fun finished_plays_end_and_one_cheer() {
        val f = Fixture()
        f.engine.onTick(
            WorkoutState(phase = WorkoutPhase.FINISHED, elapsedInPhase = 0, phaseDurationSec = 0, totalElapsed = 785)
        )
        assertEquals(listOf("workout_end"), f.trackA.played)
        assertEquals(1, f.trackB.played.size)
        assertTrue(f.trackB.played.first().startsWith("cheer_"))
    }

    @Test
    fun halfway_is_played_exactly_once() {
        val f = Fixture()
        f.engine.onTick(exerciseState(index = 11, elapsedInPhase = 27, totalElapsed = 391))
        assertTrue(f.trackB.played.none { it == "workout_halfway" })

        f.engine.onTick(exerciseState(index = 11, elapsedInPhase = 28, totalElapsed = 392))
        assertTrue(f.trackB.played.contains("workout_halfway"))

        f.engine.onTick(exerciseState(index = 11, elapsedInPhase = 29, totalElapsed = 393))
        assertEquals(1, f.trackB.played.count { it == "workout_halfway" })
    }

    @Test
    fun disabled_engine_plays_nothing() {
        val f = Fixture()
        f.engine.enabled = false

        f.engine.onTick(exerciseState(index = 0, elapsedInPhase = 0, totalElapsed = 5))
        f.engine.onTick(exerciseState(index = 0, elapsedInPhase = 2, totalElapsed = 7))
        f.engine.onTick(restState(elapsedInPhase = 12))
        f.engine.onTick(
            WorkoutState(phase = WorkoutPhase.FINISHED, totalElapsed = 785)
        )
        f.engine.announceResume()

        assertTrue(f.trackA.played.isEmpty())
        assertTrue(f.trackB.played.isEmpty())
    }

    @Test
    fun same_tick_is_not_replayed() {
        val f = Fixture()
        val state = exerciseState(index = 0, elapsedInPhase = 0, totalElapsed = 5)
        f.engine.onTick(state)
        f.engine.onTick(state)
        assertEquals(listOf("name_jumping_jacks"), f.trackA.played)
    }

    @Test
    fun resume_announcement_uses_track_a() {
        val f = Fixture()
        f.engine.announceResume()
        assertEquals(listOf("workout_resume"), f.trackA.played)
    }

    @Test
    fun idle_state_is_ignored() {
        val f = Fixture()
        f.engine.onTick(WorkoutState())
        assertTrue(f.trackA.played.isEmpty())
        assertTrue(f.trackB.played.isEmpty())
    }

    @Test
    fun paused_state_does_not_play_audio() {
        val f = Fixture()
        f.engine.onTick(exerciseState(index = 0, elapsedInPhase = 0, totalElapsed = 5).copy(isPaused = true))
        f.engine.onTick(restState(elapsedInPhase = 0).copy(isPaused = true))
        assertTrue(f.trackA.played.isEmpty())
        assertTrue(f.trackB.played.isEmpty())
    }

    @Test
    fun custom_halfway_sec_triggers_for_short_plan() {
        val trackA = FakeTrack()
        val trackB = FakeTrack()
        val shortEngine = AudioEngine(trackA, trackB, halfwaySec = 100)

        shortEngine.onTick(exerciseState(index = 1, elapsedInPhase = 10, totalElapsed = 99))
        assertTrue(trackB.played.none { it == "workout_halfway" })

        shortEngine.onTick(exerciseState(index = 1, elapsedInPhase = 11, totalElapsed = 100))
        assertEquals(1, trackB.played.count { it == "workout_halfway" })

        shortEngine.onTick(exerciseState(index = 2, elapsedInPhase = 12, totalElapsed = 150))
        assertEquals(1, trackB.played.count { it == "workout_halfway" })
    }

    @Test
    fun throwing_audio_track_does_not_crash_engine() {
        val broken = object : AudioTrack {
            override fun play(assetName: String) {
                throw RuntimeException("simulated codec failure")
            }

            override fun stop() {
                throw RuntimeException("simulated stop failure")
            }

            override fun release() {
                throw RuntimeException("simulated release failure")
            }
        }
        val engine = AudioEngine(broken, broken)

        engine.onTick(exerciseState(index = 0, elapsedInPhase = 0, totalElapsed = 5))
        engine.announceResume()
        engine.stop()
        engine.release()

        assertEquals(listOf("name_jumping_jacks", "workout_resume"), engine.playedA)
    }

    @Test
    fun skipping_directly_to_finished_does_not_play_halfway_on_finish() {
        val f = Fixture()
        f.engine.onTick(exerciseState(index = 0, elapsedInPhase = 0, totalElapsed = 5))
        f.engine.onTick(
            WorkoutState(phase = WorkoutPhase.FINISHED, elapsedInPhase = 0, phaseDurationSec = 0, totalElapsed = 785)
        )

        assertTrue(f.trackB.played.none { it == "workout_halfway" })
        assertEquals(listOf("name_jumping_jacks", "workout_end"), f.trackA.played)
    }

    @Test
    fun is_active_reflects_tracks_and_handles_exceptions() {
        var activeA = false
        var throwB = false
        var activeB = false
        val trackA = object : AudioTrack {
            override fun play(assetName: String) = Unit
            override fun stop() = Unit
            override fun release() = Unit
            override fun isActive(): Boolean = activeA
        }
        val trackB = object : AudioTrack {
            override fun play(assetName: String) = Unit
            override fun stop() = Unit
            override fun release() = Unit
            override fun isActive(): Boolean {
                if (throwB) throw RuntimeException("player error")
                return activeB
            }
        }
        val engine = AudioEngine(trackA, trackB)

        assertTrue(!engine.isActive())
        activeA = true
        assertTrue(engine.isActive())
        activeA = false
        activeB = true
        assertTrue(engine.isActive())
        activeB = false
        throwB = true
        assertTrue(!engine.isActive())
    }
    @Test
    fun disabling_audio_immediately_stops_both_tracks_and_is_idempotent() {
        var stopsA = 0
        var stopsB = 0
        val a = object : AudioTrack {
            override fun play(assetName: String) = Unit
            override fun stop() { stopsA++ }
            override fun release() = Unit
        }
        val b = object : AudioTrack {
            override fun play(assetName: String) = Unit
            override fun stop() { stopsB++ }
            override fun release() = Unit
        }
        val engine = AudioEngine(a, b)
        engine.onTick(exerciseState())
        engine.onTick(exerciseState(elapsedInPhase = 2, totalElapsed = 7))

        engine.enabled = false
        engine.enabled = false

        assertEquals(1, stopsA)
        assertEquals(1, stopsB)
    }

    @Test
    fun muting_still_stops_track_b_if_track_a_stop_throws() {
        var stoppedB = false
        val a = object : AudioTrack {
            override fun play(assetName: String) = Unit
            override fun stop() { error("decoder unavailable") }
            override fun release() = Unit
        }
        val b = object : AudioTrack {
            override fun play(assetName: String) = Unit
            override fun stop() { stoppedB = true }
            override fun release() = Unit
        }
        AudioEngine(a, b).enabled = false
        assertTrue(stoppedB)
    }
}
