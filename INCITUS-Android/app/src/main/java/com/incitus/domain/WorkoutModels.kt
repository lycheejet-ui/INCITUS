package com.incitus.domain

/**
 * 训练相位。
 */
enum class WorkoutPhase { IDLE, PRE_START, EXERCISE, REST, FINISHED }

/**
 * 单个训练动作定义。
 *
 * 资源契约(v3.0 §17.2):
 *  - 配图 `res/drawable/name_<audioPrefix>.webp`
 *  - 动作名语音 `assets/audio/name_<audioPrefix>.ogg`
 *  - 要点语音 `assets/audio/tip_<audioPrefix>.ogg`
 */
data class Exercise(
    val id: Int,
    val chineseName: String,
    val englishName: String,
    val blockNo: Int,
    val durationSec: Int = 30,
    val hasSideSwitch: Boolean = false,
    val audioPrefix: String,
    val category: String = "徒手",
    val difficulty: Int = 1,
    val equipment: String = "徒手(0kg)",
    val tipText: String = "",
    /**
     * 该动作之后的休息秒数覆盖。`null` 表示沿用 [WorkoutTiming] 默认规则
     * (同 Block 15s、跨 Block 30s、末尾两个动作背靠背),0 表示不休息。
     */
    val restSec: Int? = null
) {
    /** 与 §8.3 命名契约一致:`name_<prefix>` */
    val imageFile: String get() = "name_$audioPrefix"
    /** 离线动作演示视频资源路径:`assets/videos/exercise_<prefix>.mp4`。 */
    val videoAssetPath: String get() = "videos/exercise_$audioPrefix.mp4"
    val nameAudio: String get() = "name_$audioPrefix"
    val tipAudio: String get() = "tip_$audioPrefix"
}

/**
 * 调度表中的一个片段。总时长 = 各片段 durationSec 之和。
 */
data class TimelineSegment(
    val index: Int,
    val startSec: Int,
    val durationSec: Int,
    val phase: WorkoutPhase,
    val exerciseIndex: Int,
    val blockNo: Int,
    val isBlockRest: Boolean = false
) {
    val endSec: Int get() = startSec + durationSec
}

/**
 * UI 唯一消费的状态对象(UDF 单向数据流)。
 */
data class WorkoutState(
    val phase: WorkoutPhase = WorkoutPhase.IDLE,
    val currentExercise: Exercise = Workout.DEFAULT_EXERCISES[0],
    val currentExerciseIndex: Int = 0,
    val elapsedInPhase: Int = 0,
    val phaseDurationSec: Int = 0,
    val totalElapsed: Int = 0,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val currentBlock: Int = 1,
    val sideSwitchFlashing: Boolean = false
) {
    /** 当前相位剩余秒数,用于倒计时展示与 C 组语音判定。 */
    val remainingInPhase: Int get() = (phaseDurationSec - elapsedInPhase).coerceAtLeast(0)
}

/**
 * 可注入的单调时钟。生产实现走 [android.os.SystemClock.elapsedRealtime],
 * 单元测试注入假时钟,保证计时逻辑可在 JVM 上验证。
 */
fun interface MonotonicClock {
    fun nowMs(): Long
}
