package com.incitus.domain

import android.os.SystemClock
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 生产用单调时钟。`elapsedRealtime()` 不受系统时间修改影响,是防漂移的基础。
 */
object SystemMonotonicClock : MonotonicClock {
    override fun nowMs(): Long = SystemClock.elapsedRealtime()
}

/**
 * 计时内核(§9.1)。
 *
 * 设计要点:
 *  1. 基于单调时钟累计毫秒,不使用 `System.currentTimeMillis()`,避免改时间/网络对时导致漂移。
 *  2. 阶段切换通过预构建的 `IntArray` 秒级查找表,复杂度 O(1)。
 *  3. 暂停时记录 `pauseStartedAtMs`,恢复时把暂停时长累加进 `pausedAccumMs`,计时连续。
 *  4. `start()` 按秒边界唤醒;实际发射延迟取决于调度,结束状态封顶到计划时长。
 */
class WorkoutEngine(
    exercises: List<Exercise> = Workout.DEFAULT_EXERCISES,
    private val clock: MonotonicClock = SystemMonotonicClock
) {

    companion object {
        /** 换边动作在相位第 15s 触发 UI 闪烁 + 震动(§5.1)。 */
        const val SIDE_SWITCH_FLASH_SEC = 15

        /**
         * 闪烁窗口长度(秒)。取 2s 而非单帧,是为了容忍后台、主线程卡顿或系统调度
         * 导致的整秒 state 丢失——否则用户会错过换边这一唯一不可用视觉兜底的提示。
         * 震动由 UI 侧按动作索引去重,窗口变宽不会造成重复震动。
         */
        const val SIDE_SWITCH_FLASH_WINDOW_SEC = 1
    }

    /** 会话拥有独立列表,调用方后续编辑不能改变已构建的时间轴。 */
    val exercises: List<Exercise> = exercises.toList()

    val schedule: List<TimelineSegment> = WorkoutTiming.buildSchedule(this.exercises)
    val totalDurationSec: Int = schedule.lastOrNull()?.endSec ?: 0

    /** 秒 -> 片段下标,构建一次即可 O(1) 查询。 */
    private val segmentBySecond: IntArray = buildLookupTable()

    /** 跳过/暂停/恢复时立刻唤醒等待中的收集协程，避免最多 1 秒的界面响应延迟。 */
    @Volatile
    private var wakeSignal = Channel<Unit>(Channel.CONFLATED)

    private val lock = Any()

    @Volatile
    private var anchorMs = 0L

    @Volatile
    private var pausedAccumMs = 0L

    @Volatile
    private var pauseStartedAtMs: Long? = null

    @Volatile
    var isRunning: Boolean = false
        private set

    @Volatile
    var isPaused: Boolean = false
        private set

    @Volatile
    var isFinished: Boolean = false
        private set

    /**
     * 本次会话中被"跳过"按钮跨越的**动作**段数量(跳过休息不计)。
     *
     * 用于区分"完整完成"与"连点跳过跑到结尾":后者虽然同样进入 [WorkoutPhase.FINISHED],
     * 但不应记为一次完整训练。
     */
    @Volatile
    var skippedExerciseCount: Int = 0
        private set

    private fun buildLookupTable(): IntArray {
        if (totalDurationSec <= 0) return IntArray(0)
        val table = IntArray(totalDurationSec)
        var segIndex = 0
        for (sec in 0 until totalDurationSec) {
            while (segIndex < schedule.lastIndex && sec >= schedule[segIndex].endSec) {
                segIndex++
            }
            table[sec] = segIndex
        }
        return table
    }

    // ---------------------------------------------------------------- 查询

    /**
     * 纯函数:给定累计秒数返回状态。用于 UI 与单元测试。
     */
    fun lookup(totalElapsedSec: Int): WorkoutState {
        if (totalElapsedSec < 0) return WorkoutState()

        val lastExercise = exercises.lastOrNull() ?: Workout.DEFAULT_EXERCISES[0]

        if (totalElapsedSec >= totalDurationSec) {
            return WorkoutState(
                phase = WorkoutPhase.FINISHED,
                currentExercise = lastExercise,
                currentExerciseIndex = (exercises.lastIndex).coerceAtLeast(0),
                elapsedInPhase = 0,
                phaseDurationSec = 0,
                totalElapsed = totalDurationSec,
                currentBlock = lastExercise.blockNo
            )
        }

        val seg = schedule[segmentBySecond[totalElapsedSec]]
        val elapsedInPhase = totalElapsedSec - seg.startSec
        val exercise = exercises.getOrElse(seg.exerciseIndex) { lastExercise }
        val flashing = seg.phase == WorkoutPhase.EXERCISE &&
            exercise.hasSideSwitch &&
            elapsedInPhase in SIDE_SWITCH_FLASH_SEC..(
                SIDE_SWITCH_FLASH_SEC + SIDE_SWITCH_FLASH_WINDOW_SEC
                )

        return WorkoutState(
            phase = seg.phase,
            currentExercise = exercise,
            currentExerciseIndex = seg.exerciseIndex,
            elapsedInPhase = elapsedInPhase,
            phaseDurationSec = seg.durationSec,
            totalElapsed = totalElapsedSec,
            currentBlock = seg.blockNo,
            sideSwitchFlashing = flashing
        )
    }

    /** 当前时刻的实时快照(含运行/暂停标志),供通知栏使用。 */
    fun snapshot(): WorkoutState = synchronized(lock) {
        if (!isRunning) return@synchronized WorkoutState()
        val sec = elapsedSeconds()
        lookup(sec).copy(isRunning = true, isPaused = isPaused)
    }

    internal fun elapsedMsNow(): Long = synchronized(lock) {
        if (!isRunning) return@synchronized 0L
        val nowMs = pauseStartedAtMs ?: clock.nowMs()
        (nowMs - anchorMs - pausedAccumMs).coerceAtLeast(0L)
    }

    fun elapsedSeconds(): Int = (elapsedMsNow() / 1000L).toInt()

    /** 0f..1f 的总进度。 */
    fun progress(): Float =
        if (totalDurationSec <= 0) 0f
        else (elapsedSeconds().toFloat() / totalDurationSec).coerceIn(0f, 1f)

    // ---------------------------------------------------------------- 控制

    /** 重置计时锚点并进入运行态。内部可见,便于单测直接驱动时钟。 */
    internal fun startSession() {
        val previousSignal = synchronized(lock) {
            val previous = wakeSignal
            wakeSignal = Channel(Channel.CONFLATED)
            anchorMs = clock.nowMs()
            pausedAccumMs = 0L
            pauseStartedAtMs = null
            isPaused = false
            isRunning = true
            isFinished = false
            skippedExerciseCount = 0
            previous
        }
        // close 可同步恢复收集协程,必须先完成状态切换并退出锁。
        previousSignal.close()
    }

    fun pause() {
        synchronized(lock) {
            if (!isRunning || isPaused || isFinished) return
            pauseStartedAtMs = clock.nowMs()
            isPaused = true
        }
        wakeSignal.trySend(Unit)
    }

    fun resume() {
        synchronized(lock) {
            val pauseStart = pauseStartedAtMs ?: return
            pausedAccumMs += (clock.nowMs() - pauseStart).coerceAtLeast(0L)
            pauseStartedAtMs = null
            isPaused = false
        }
        wakeSignal.trySend(Unit)
    }

    /**
     * 跳过当前片段,直接进入下一个片段起点(动作→休息 / 休息→下一动作)。
     *
     * 实现方式是把计时锚点前移,使 `elapsed` 恰好等于下一段的 `startSec`,
     * 因此暂停状态下同样成立,且不会破坏单调时钟契约。
     */
    fun skip() {
        synchronized(lock) {
            if (!isRunning || isFinished) return
            val currentMs = elapsedMsNow()
            val currentSec = (currentMs / 1000L).toInt()
            if (currentSec >= totalDurationSec) return

            // 只有跳过"动作"段才影响完成度;跳过休息属于正常节奏调整。
            val currentSegment = schedule.getOrNull(segmentBySecond.getOrElse(currentSec) { 0 })
            if (currentSegment?.phase == WorkoutPhase.EXERCISE) {
                skippedExerciseCount++
            }

            val nextStartSec = currentSegment?.endSec ?: totalDurationSec
            val deltaMs = nextStartSec * 1000L - currentMs
            if (deltaMs > 0L) {
                anchorMs -= deltaMs
            }
        }
        wakeSignal.trySend(Unit)
    }

    fun reset() {
        val signal = synchronized(lock) {
            isRunning = false
            isPaused = false
            isFinished = false
            skippedExerciseCount = 0
            anchorMs = 0L
            pausedAccumMs = 0L
            pauseStartedAtMs = null
            wakeSignal
        }
        signal.close()
    }

    /**
     * 启动并逐秒发射状态。到 [totalDurationSec] 时发射 FINISHED 并结束。
     */
    fun start(): Flow<WorkoutState> = flow {
        val signal = synchronized(lock) {
            if (!isRunning || isFinished) startSession()
            wakeSignal
        }

        var lastEmitted: WorkoutState? = null
        while (true) {
            val (state, sleepMs) = synchronized(lock) {
                if (!isRunning || wakeSignal !== signal) return@synchronized null
                val elapsedMs = elapsedMsNow()
                val sec = (elapsedMs / 1000L).toInt()
                val rawState = lookup(sec)
                val computed = if (rawState.phase == WorkoutPhase.FINISHED) {
                    isPaused = false
                    pauseStartedAtMs = null
                    isFinished = true
                    rawState.copy(isRunning = true, isPaused = false)
                } else {
                    rawState.copy(isRunning = true, isPaused = isPaused)
                }
                val nextSleepMs = if (isPaused) {
                    null
                } else {
                    val nextBoundary = ((elapsedMs / 1000L) + 1L) * 1000L
                    (nextBoundary - elapsedMs).coerceIn(16L, 1000L)
                }
                computed to nextSleepMs
            } ?: break

            if (state != lastEmitted) {
                emit(state)
                lastEmitted = state
            }

            if (state.phase == WorkoutPhase.FINISHED) {
                break
            }

            // 对齐到下一个整秒边界,避免 20Hz 轮询带来的电量浪费与累积误差;操作信号可即时唤醒
            if (sleepMs == null) {
                // 暂停时完全等待操作信号,不再每 200ms 定时唤醒。
                if (signal.receiveCatching().isClosed) break
            } else {
                val wake = withTimeoutOrNull(sleepMs) { signal.receiveCatching() }
                if (wake?.isClosed == true) break
            }
        }
    }
}
