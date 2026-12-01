package com.incitus.service

import com.incitus.domain.Exercise
import com.incitus.domain.WorkoutPhase
import com.incitus.domain.WorkoutState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class WorkoutNotificationSnapshot(
    val active: Boolean = false,
    val title: String = "",
    val text: String = "",
    val isPaused: Boolean = false
)

fun formatWorkoutNotification(
    state: WorkoutState,
    plan: List<Exercise>
): WorkoutNotificationSnapshot {
    val active = state.phase == WorkoutPhase.PRE_START ||
        state.phase == WorkoutPhase.EXERCISE ||
        state.phase == WorkoutPhase.REST
    if (!active) return WorkoutNotificationSnapshot(active = false)
    val title = when (state.phase) {
        WorkoutPhase.REST -> "休息 ${state.remainingInPhase}s"
        WorkoutPhase.PRE_START -> "准备开始"
        else -> state.currentExercise.chineseName
    }
    val text = when (state.phase) {
        WorkoutPhase.REST -> {
            val next = plan.getOrNull(state.currentExerciseIndex + 1)
            if (next != null) "下一个:${next.chineseName}" else "即将进入下一个动作"
        }
        WorkoutPhase.PRE_START -> "第一个动作:${plan.firstOrNull()?.chineseName ?: ""}"
        else -> "剩余 ${state.remainingInPhase}s · Block ${state.currentBlock}"
    }
    return WorkoutNotificationSnapshot(
        active = true,
        title = title,
        text = text,
        isPaused = state.isPaused
    )
}

/**
 * 进程内训练会话桥接：让 [WorkoutService] 在后台或锁屏期间也能持续接收状态更新并响应通知栏操作。
 */
class WorkoutSessionBridge {
    private val _notification = MutableStateFlow(WorkoutNotificationSnapshot())
    val notification: StateFlow<WorkoutNotificationSnapshot> = _notification.asStateFlow()

    @Volatile
    private var togglePauseHandler: (() -> Unit)? = null

    fun updateNotification(snapshot: WorkoutNotificationSnapshot) {
        _notification.value = snapshot
    }

    fun clearNotification() {
        _notification.value = WorkoutNotificationSnapshot(active = false)
    }

    fun registerTogglePauseHandler(handler: (() -> Unit)?) {
        togglePauseHandler = handler
    }

    fun requestTogglePause() {
        togglePauseHandler?.invoke()
    }
}
