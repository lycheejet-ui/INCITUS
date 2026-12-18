package com.incitus.domain

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * WorkoutEngine 计时内核单测(F18 / §13 Prompt 6)。
 */
class WorkoutEngineTest {

    private class FakeClock(var now: Long = 0L) : MonotonicClock {
        override fun nowMs(): Long = now
    }

    private fun engine(clock: FakeClock = FakeClock()) =
        WorkoutEngine(Workout.DEFAULT_EXERCISES, clock)

    // ---------------------------------------------------------- 调度表

    @Test
    fun schedule_total_duration_is_785_seconds() {
        val e = engine()
        assertEquals(785, e.totalDurationSec)
        assertEquals(Workout.TOTAL_DURATION_SEC, e.totalDurationSec)
    }

    @Test
    fun schedule_matches_documented_composition() {
        val schedule = WorkoutTiming.buildSchedule(Workout.DEFAULT_EXERCISES)

        val exercises = schedule.filter { it.phase == WorkoutPhase.EXERCISE }
        val rests = schedule.filter { it.phase == WorkoutPhase.REST }
        val preStart = schedule.filter { it.phase == WorkoutPhase.PRE_START }

        assertEquals(17, exercises.size)
        assertEquals(1, preStart.size)
        assertEquals(5, preStart.first().durationSec)
        assertTrue(exercises.all { it.durationSec == 30 })

        // 动作间 15s × 12 + Block 间 30s × 3 = 15 段休息
        assertEquals(15, rests.size)
        assertEquals(12, rests.count { it.durationSec == 15 })
        assertEquals(3, rests.count { it.durationSec == 30 })

        assertEquals(5 + 17 * 30 + 12 * 15 + 3 * 30, e785())
        assertEquals(785, e785())
    }

    private fun e785() = WorkoutTiming.buildSchedule(Workout.DEFAULT_EXERCISES).last().endSec

    @Test
    fun schedule_has_no_rest_between_last_two_exercises() {
        val schedule = WorkoutTiming.buildSchedule(Workout.DEFAULT_EXERCISES)
        val lastExercise = schedule.last()
        assertEquals(WorkoutPhase.EXERCISE, lastExercise.phase)
        assertEquals(16, lastExercise.exerciseIndex)

        val secondLast = schedule[schedule.lastIndex - 1]
        assertEquals(WorkoutPhase.EXERCISE, secondLast.phase)
        assertEquals(15, secondLast.exerciseIndex)
    }

    // ---------------------------------------------------------- lookup

    @Test
    fun lookup_at_5s_returns_first_exercise() {
        val state = engine().lookup(5)
        assertEquals(WorkoutPhase.EXERCISE, state.phase)
        assertEquals(0, state.currentExerciseIndex)
        assertEquals(0, state.elapsedInPhase)
        assertEquals(30, state.phaseDurationSec)
        assertEquals(1, state.currentBlock)
        assertEquals("开合跳", state.currentExercise.chineseName)
    }

    @Test
    fun lookup_at_35s_returns_first_rest() {
        val state = engine().lookup(35)
        assertEquals(WorkoutPhase.REST, state.phase)
        assertEquals(0, state.elapsedInPhase)
        assertEquals(15, state.phaseDurationSec)
        assertEquals(0, state.currentExerciseIndex)
    }

    @Test
    fun lookup_at_block_boundary_returns_30s_block_rest() {
        // 5 + 4*30 + 3*15 = 170,即 Block1 结束后的 30s 休息
        val state = engine().lookup(170)
        assertEquals(WorkoutPhase.REST, state.phase)
        assertEquals(30, state.phaseDurationSec)
        assertEquals(1, state.currentBlock)

        val next = engine().lookup(200)
        assertEquals(WorkoutPhase.EXERCISE, next.phase)
        assertEquals(4, next.currentExerciseIndex)
        assertEquals(2, next.currentBlock)
    }

    @Test
    fun lookup_at_0s_returns_pre_start() {
        val state = engine().lookup(0)
        assertEquals(WorkoutPhase.PRE_START, state.phase)
        assertEquals(5, state.phaseDurationSec)
    }

    @Test
    fun lookup_at_784s_is_still_exercising() {
        val state = engine().lookup(784)
        assertEquals(WorkoutPhase.EXERCISE, state.phase)
        assertEquals(16, state.currentExerciseIndex)
    }

    @Test
    fun lookup_at_785s_returns_finished() {
        val state = engine().lookup(785)
        assertEquals(WorkoutPhase.FINISHED, state.phase)
        assertEquals(785, state.totalElapsed)
    }

    @Test
    fun lookup_beyond_total_stays_finished() {
        assertEquals(WorkoutPhase.FINISHED, engine().lookup(900).phase)
    }

    @Test
    fun lookup_flags_side_switch_at_15s() {
        // 动作 #2(索引 1)是换边动作,起始于 50s,第 15s 即 65s
        assertEquals(true, engine().lookup(65).sideSwitchFlashing)
        assertEquals(false, engine().lookup(64).sideSwitchFlashing)
        // 非换边动作不闪
        assertEquals(false, engine().lookup(20).sideSwitchFlashing)
    }

    // ---------------------------------------------------------- 暂停 / 恢复

    @Test
    fun pause_freezes_elapsed_and_resume_compensates_offset() {
        val clock = FakeClock(1_000L)
        val e = engine(clock)
        e.startSession()

        clock.now = 1_000L + 10_000L
        assertEquals(10, e.elapsedSeconds())

        e.pause()
        assertTrue(e.isPaused)
        clock.now = 1_000L + 15_000L // 暂停 5s
        assertEquals(10, e.elapsedSeconds())

        e.resume()
        assertFalse(e.isPaused)
        clock.now = 1_000L + 17_000L // 恢复后再走 2s
        assertEquals(12, e.elapsedSeconds())
    }

    // ---------------------------------------------------------- 跳过

    @Test
    fun skip_from_exercise_jumps_to_following_rest() {
        val clock = FakeClock(0L)
        val e = engine(clock)
        e.startSession()
        clock.now = 10_000L // 动作 1(5-34s)进行中

        e.skip()

        assertEquals(35, e.elapsedSeconds())
        assertEquals(WorkoutPhase.REST, e.lookup(e.elapsedSeconds()).phase)
    }

    @Test
    fun skip_from_rest_jumps_to_next_exercise() {
        val clock = FakeClock(0L)
        val e = engine(clock)
        e.startSession()
        clock.now = 40_000L // 第一段休息(35-49s)

        e.skip()

        assertEquals(50, e.elapsedSeconds())
        val state = e.lookup(e.elapsedSeconds())
        assertEquals(WorkoutPhase.EXERCISE, state.phase)
        assertEquals(1, state.currentExerciseIndex)
    }

    @Test
    fun skip_while_paused_keeps_paused_state() {
        val clock = FakeClock(0L)
        val e = engine(clock)
        e.startSession()
        clock.now = 10_000L
        e.pause()
        clock.now = 20_000L

        e.skip()

        assertTrue(e.isPaused)
        assertEquals(35, e.elapsedSeconds())
    }

    @Test
    fun skip_at_last_segment_finishes_workout() {
        val clock = FakeClock(0L)
        val e = engine(clock)
        e.startSession()
        clock.now = 760_000L // 最后一个动作(755-784s)

        e.skip()

        assertEquals(785, e.elapsedSeconds())
        assertEquals(WorkoutPhase.FINISHED, e.lookup(e.elapsedSeconds()).phase)
    }

    @Test
    fun skip_rest_does_not_count_as_skipped_exercise() {
        val clock = FakeClock(0L)
        val e = engine(clock)
        e.startSession()
        clock.now = 40_000L // 第一段休息(35-49s)

        e.skip()

        assertEquals(0, e.skippedExerciseCount)
    }

    @Test
    fun skipping_every_segment_marks_all_exercises_skipped() {
        val clock = FakeClock(0L)
        val e = engine(clock)
        e.startSession()

        // 连点"跳过"直到结束:17 个动作段全部被跨越
        repeat(64) {
            if (e.lookup(e.elapsedSeconds()).phase == WorkoutPhase.FINISHED) return@repeat
            clock.now += 1_000L
            e.skip()
        }

        assertEquals(WorkoutPhase.FINISHED, e.lookup(e.elapsedSeconds()).phase)
        assertEquals(17, e.skippedExerciseCount)
    }

    @Test
    fun start_session_resets_skipped_counter() {
        val clock = FakeClock(0L)
        val e = engine(clock)
        e.startSession()
        clock.now = 10_000L
        e.skip()
        assertEquals(1, e.skippedExerciseCount)

        e.reset()
        e.startSession()

        assertEquals(0, e.skippedExerciseCount)
    }

    @Test
    fun side_switch_flash_window_tolerates_a_dropped_second() {
        // 第 65s 是换边动作的第 15s,第 66s 仍应保持闪烁(容忍单帧丢失)
        assertEquals(true, engine().lookup(65).sideSwitchFlashing)
        assertEquals(true, engine().lookup(66).sideSwitchFlashing)
        assertEquals(false, engine().lookup(67).sideSwitchFlashing)
    }

    @Test
    fun reset_clears_running_state() {
        val clock = FakeClock(0L)
        val e = engine(clock)
        e.startSession()
        clock.now = 5_000L
        e.reset()
        assertFalse(e.isRunning)
        assertEquals(0, e.elapsedSeconds())
        assertEquals(WorkoutPhase.IDLE, e.snapshot().phase)
    }

    @Test
    fun snapshot_carries_running_flag() {
        val clock = FakeClock(0L)
        val e = engine(clock)
        e.startSession()
        clock.now = 6_000L
        val snap = e.snapshot()
        assertTrue(snap.isRunning)
        assertEquals(WorkoutPhase.EXERCISE, snap.phase)
    }

    // ---------------------------------------------------------- Flow

    @Test
    fun flow_emits_finished_when_clock_reaches_785s() = runTest {
        val clock = FakeClock(0L)
        val e = engine(clock)
        e.startSession()
        clock.now = 785_000L

        val last = e.start().last()
        assertEquals(WorkoutPhase.FINISHED, last.phase)
        assertTrue(e.isFinished)
    }

    @Test
    fun flow_first_emission_at_100s_is_third_exercise() = runTest {
        val clock = FakeClock(0L)
        val e = engine(clock)
        e.startSession()
        clock.now = 100_000L

        val first = e.start().first()
        assertEquals(WorkoutPhase.EXERCISE, first.phase)
        assertEquals(2, first.currentExerciseIndex)
    }

    // ---------------------------------------------------------- 进度

    @Test
    fun progress_reaches_one_at_end() {
        val clock = FakeClock(0L)
        val e = engine(clock)
        e.startSession()
        clock.now = 785_000L
        assertEquals(1f, e.progress(), 0.0001f)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun skip_wakes_running_flow_immediately() = runTest {
        val clock = FakeClock(0L)
        val e = engine(clock)
        val emitted = mutableListOf<WorkoutState>()

        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            e.start().collect { emitted += it }
        }
        assertEquals(1, emitted.size)
        assertEquals(WorkoutPhase.PRE_START, emitted.last().phase)

        clock.now = 1_000L
        e.skip()
        runCurrent()

        assertEquals(WorkoutPhase.EXERCISE, emitted.last().phase)
        assertEquals(0, emitted.last().currentExerciseIndex)
        job.cancel()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun skip_while_paused_at_last_segment_finishes_with_paused_cleared() = runTest {
        val clock = FakeClock(0L)
        val e = engine(clock)
        val emitted = mutableListOf<WorkoutState>()
        e.startSession()
        clock.now = 760_000L
        e.pause()

        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            e.start().collect { emitted += it }
        }
        assertEquals(WorkoutPhase.EXERCISE, emitted.last().phase)
        assertTrue(emitted.last().isPaused)

        e.skip()
        runCurrent()

        assertEquals(WorkoutPhase.FINISHED, emitted.last().phase)
        assertFalse(emitted.last().isPaused)
        assertTrue(e.isFinished)
        job.cancel()
    }

    @Test
    fun very_short_single_exercise_plan_has_35s_and_no_rest() {
        val shortPlan = listOf(Workout.DEFAULT_EXERCISES.first())
        val e = WorkoutEngine(shortPlan, FakeClock())

        assertEquals(35, e.totalDurationSec)
        assertTrue(e.schedule.none { it.phase == WorkoutPhase.REST })
        assertEquals(WorkoutPhase.PRE_START, e.lookup(4).phase)
        assertEquals(WorkoutPhase.EXERCISE, e.lookup(5).phase)
        assertEquals(WorkoutPhase.EXERCISE, e.lookup(34).phase)
        assertEquals(WorkoutPhase.FINISHED, e.lookup(35).phase)
    }

    @Test
    fun two_exercise_plan_has_back_to_back_finale_without_rest() {
        val twoPlan = Workout.DEFAULT_EXERCISES.take(2)
        val e = WorkoutEngine(twoPlan, FakeClock())

        assertEquals(65, e.totalDurationSec)
        assertTrue(e.schedule.none { it.phase == WorkoutPhase.REST })
        assertEquals(0, e.lookup(34).currentExerciseIndex)
        assertEquals(1, e.lookup(35).currentExerciseIndex)
        assertEquals(WorkoutPhase.FINISHED, e.lookup(65).phase)
    }

    @Test
    fun rapid_consecutive_pause_resume_skip_keeps_monotonic_valid_state() {
        val clock = FakeClock(0L)
        val e = engine(clock)
        e.startSession()

        clock.now = 6_000L
        var lastElapsed = e.elapsedSeconds()

        e.pause()
        clock.now = 8_000L
        e.resume()
        clock.now = 9_000L
        e.skip()
        e.pause()
        e.skip()
        clock.now = 12_000L
        e.resume()

        val snap = e.snapshot()
        assertTrue(snap.elapsedInPhase >= 0)
        assertTrue(e.elapsedSeconds() >= lastElapsed)
        lastElapsed = e.elapsedSeconds()
        assertEquals(50, lastElapsed)
        assertEquals(WorkoutPhase.EXERCISE, snap.phase)
        assertEquals(1, snap.currentExerciseIndex)
        assertFalse(e.isPaused)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun pre_initialized_start_session_preserves_anchor_when_flow_collects() = runTest {
        val clock = FakeClock(10_000L)
        val e = engine(clock)
        e.startSession()
        val snap = e.snapshot()
        assertEquals(WorkoutPhase.PRE_START, snap.phase)
        assertEquals(0, snap.totalElapsed)

        // Advance clock 1s before Flow collection starts; anchor must not be reset
        clock.now = 11_000L
        val emitted = mutableListOf<WorkoutState>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            e.start().collect { emitted += it }
        }
        runCurrent()

        assertEquals(WorkoutPhase.PRE_START, emitted.first().phase)
        assertEquals(1, emitted.first().totalElapsed)
        job.cancel()
    }
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun reset_wakes_and_terminates_a_paused_collector() = runTest {
        val e = engine()
        val emitted = mutableListOf<WorkoutState>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            e.start().collect { emitted += it }
        }
        e.pause()
        runCurrent()
        val beforeReset = emitted.size

        e.reset()
        runCurrent()

        assertTrue("Reset must terminate the old collection immediately", job.isCompleted)
        assertEquals(beforeReset, emitted.size)
        assertEquals(WorkoutPhase.IDLE, e.snapshot().phase)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun old_collector_cannot_follow_a_restarted_session() = runTest {
        val e = engine()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            e.start().collect { }
        }
        e.reset()
        e.startSession()
        runCurrent()
        testScheduler.advanceTimeBy(1_001)
        runCurrent()

        assertTrue("A previous collector must not run the new session", job.isCompleted)
        assertTrue(e.isRunning)
    }

    @Test
    fun engine_owns_a_snapshot_of_the_input_plan() {
        val plan = Workout.DEFAULT_EXERCISES.take(2).toMutableList()
        val e = WorkoutEngine(plan, FakeClock())
        plan.clear()

        assertEquals(2, e.exercises.size)
        assertEquals(Workout.DEFAULT_EXERCISES[1], e.lookup(35).currentExercise)
        assertEquals(65, e.totalDurationSec)
    }

    @Test
    fun late_completion_does_not_inflate_recorded_training_duration() = runTest {
        val clock = FakeClock()
        val e = engine(clock)
        e.startSession()
        clock.now = 900_000L

        val finished = e.start().last()

        assertEquals(WorkoutPhase.FINISHED, finished.phase)
        assertEquals(785, finished.totalElapsed)
    }
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun reset_and_restart_terminate_the_old_paused_collector_even_if_new_flow_collects_first() = runTest {
        val e = engine()
        val old = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { e.start().collect { } }
        e.pause()
        runCurrent()
        e.reset()
        e.startSession()
        val new = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { e.start().collect { } }
        runCurrent()
        assertTrue(old.isCompleted)
        assertTrue(new.isActive)
    }

    @OptIn(kotlinx.coroutines.InternalCoroutinesApi::class, ExperimentalCoroutinesApi::class)
    @Test
    fun paused_flow_has_no_periodic_timeouts_and_resumes_immediately() = runTest {
        val delegate = kotlinx.coroutines.test.StandardTestDispatcher(testScheduler)
        var timeouts = 0
        val dispatcher = object : kotlinx.coroutines.CoroutineDispatcher(), kotlinx.coroutines.Delay {
            override fun dispatch(context: kotlin.coroutines.CoroutineContext, block: Runnable) =
                delegate.dispatch(context, block)
            override fun scheduleResumeAfterDelay(timeMillis: Long, continuation: kotlinx.coroutines.CancellableContinuation<Unit>) =
                (delegate as kotlinx.coroutines.Delay).scheduleResumeAfterDelay(timeMillis, continuation)
            override fun invokeOnTimeout(timeMillis: Long, block: Runnable, context: kotlin.coroutines.CoroutineContext): kotlinx.coroutines.DisposableHandle {
                timeouts++
                return (delegate as kotlinx.coroutines.Delay).invokeOnTimeout(timeMillis, block, context)
            }
        }
        val e = engine()
        val states = mutableListOf<WorkoutState>()
        val job = backgroundScope.launch(dispatcher) { e.start().collect { states += it } }
        runCurrent()
        e.pause()
        runCurrent()
        val initialTimeouts = timeouts
        testScheduler.advanceTimeBy(60_000)
        runCurrent()
        assertEquals(initialTimeouts, timeouts)
        e.resume()
        runCurrent()
        assertFalse(states.last().isPaused)
        job.cancel()
    }
}
