package com.incitus.service

import com.incitus.domain.Workout
import com.incitus.domain.WorkoutPhase
import com.incitus.domain.WorkoutState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutSessionBridgeTest {

    @Test
    fun format_notification_handles_pre_start_exercise_rest_and_inactive_phases() {
        val plan = Workout.DEFAULT_EXERCISES.take(3)

        val pre = formatWorkoutNotification(
            WorkoutState(phase = WorkoutPhase.PRE_START, elapsedInPhase = 1, phaseDurationSec = 5),
            plan
        )
        assertTrue(pre.active)
        assertEquals("准备开始", pre.title)
        assertEquals("第一个动作:${plan[0].chineseName}", pre.text)
        assertFalse(pre.isPaused)

        val ex = formatWorkoutNotification(
            WorkoutState(
                phase = WorkoutPhase.EXERCISE,
                currentExercise = plan[1],
                currentExerciseIndex = 1,
                elapsedInPhase = 10,
                phaseDurationSec = 30,
                currentBlock = 1,
                isPaused = true
            ),
            plan
        )
        assertTrue(ex.active)
        assertEquals(plan[1].chineseName, ex.title)
        assertEquals("剩余 20s · Block 1", ex.text)
        assertTrue(ex.isPaused)

        val restWithNext = formatWorkoutNotification(
            WorkoutState(
                phase = WorkoutPhase.REST,
                currentExercise = plan[0],
                currentExerciseIndex = 0,
                elapsedInPhase = 5,
                phaseDurationSec = 15
            ),
            plan
        )
        assertTrue(restWithNext.active)
        assertEquals("休息 10s", restWithNext.title)
        assertEquals("下一个:${plan[1].chineseName}", restWithNext.text)

        val restAtEnd = formatWorkoutNotification(
            WorkoutState(
                phase = WorkoutPhase.REST,
                currentExercise = plan[2],
                currentExerciseIndex = 2,
                elapsedInPhase = 2,
                phaseDurationSec = 15
            ),
            plan
        )
        assertEquals("即将进入下一个动作", restAtEnd.text)

        assertFalse(formatWorkoutNotification(WorkoutState(phase = WorkoutPhase.FINISHED), plan).active)
        assertFalse(formatWorkoutNotification(WorkoutState(phase = WorkoutPhase.IDLE), plan).active)
    }

    @Test
    fun bridge_updates_clears_and_dispatches_toggle_pause_handler() {
        val bridge = WorkoutSessionBridge()
        assertFalse(bridge.notification.value.active)

        val snap = WorkoutNotificationSnapshot(
            active = true,
            title = "开合跳",
            text = "剩余 25s · Block 1",
            isPaused = false
        )
        bridge.updateNotification(snap)
        assertEquals(snap, bridge.notification.value)

        var toggled = 0
        bridge.registerTogglePauseHandler { toggled++ }
        bridge.requestTogglePause()
        assertEquals(1, toggled)

        bridge.registerTogglePauseHandler(null)
        bridge.requestTogglePause()
        assertEquals(1, toggled)

        bridge.clearNotification()
        assertFalse(bridge.notification.value.active)
    }
}
