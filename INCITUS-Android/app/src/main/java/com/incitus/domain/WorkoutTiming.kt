package com.incitus.domain

import java.util.Locale

/**
 * 785s 调度表构建器(§5.1)。
 *
 * 时长构成:
 *  - 起始缓冲 5s
 *  - 17 动作 × 30s = 510s
 *  - 动作间休息 15s × 12 = 180s
 *  - Block 间休息 30s × 3 = 90s
 *  - Block 4 中最后两个动作之间不插休息(终曲高潮)
 * 合计 5 + 510 + 180 + 90 = 785s
 */
object WorkoutTiming {

    const val PRE_START_SEC = 5
    const val EXERCISE_SEC = 30
    const val REST_SEC = 15
    const val BLOCK_REST_SEC = 30

    /**
     * 依据动作序列构建时间轴。规则对内置计划与自定义计划通用:
     *  - Block 变化处插入 30s 休息
     *  - 同 Block 相邻动作间插入 15s 休息
     *  - 末尾两个动作之间不插休息
     */
    fun buildSchedule(exercises: List<Exercise>): List<TimelineSegment> {
        if (exercises.isEmpty()) {
            return listOf(
                TimelineSegment(
                    index = 0,
                    startSec = 0,
                    durationSec = PRE_START_SEC,
                    phase = WorkoutPhase.PRE_START,
                    exerciseIndex = 0,
                    blockNo = 1
                )
            )
        }

        val out = ArrayList<TimelineSegment>(exercises.size * 2 + 2)
        var cursor = 0

        out += TimelineSegment(
            index = out.size,
            startSec = cursor,
            durationSec = PRE_START_SEC,
            phase = WorkoutPhase.PRE_START,
            exerciseIndex = 0,
            blockNo = exercises.first().blockNo
        )
        cursor += PRE_START_SEC

        exercises.forEachIndexed { i, ex ->
            out += TimelineSegment(
                index = out.size,
                startSec = cursor,
                durationSec = ex.durationSec,
                phase = WorkoutPhase.EXERCISE,
                exerciseIndex = i,
                blockNo = ex.blockNo
            )
            cursor += ex.durationSec

            if (i < exercises.lastIndex) {
                val restSec = restAfter(exercises, i)
                if (restSec > 0) {
                    out += TimelineSegment(
                        index = out.size,
                        startSec = cursor,
                        durationSec = restSec,
                        phase = WorkoutPhase.REST,
                        exerciseIndex = i,
                        blockNo = ex.blockNo,
                        isBlockRest = ex.restSec == null && restSec == BLOCK_REST_SEC
                    )
                    cursor += restSec
                }
            }
        }

        return out
    }

    /** 计划总时长(秒),用于计划列表与编辑器预估。 */
    fun totalDurationSec(exercises: List<Exercise>): Int {
        var total = PRE_START_SEC
        for (index in exercises.indices) {
            total += exercises[index].durationSec + restAfter(exercises, index)
        }
        return total
    }

    /**
     * 时间轴与总时长共用休息规则,避免两个计算路径随业务演进分叉。
     *
     * 优先使用动作自身的 [Exercise.restSec] 覆盖;未设置时沿用默认节奏。
     * 最后一个动作之后不插入休息。
     */
    private fun restAfter(exercises: List<Exercise>, index: Int): Int {
        if (index >= exercises.lastIndex) return 0
        exercises[index].restSec?.let { return it.coerceAtLeast(0) }
        return when {
            index >= exercises.lastIndex - 1 -> 0
            exercises[index + 1].blockNo != exercises[index].blockNo -> BLOCK_REST_SEC
            else -> REST_SEC
        }
    }

    /** 计划总时长文本,如 "13:05"。 */
    fun formatDuration(totalSec: Int): String {
        val m = totalSec / 60
        val s = totalSec % 60
        return String.format(Locale.US, "%02d:%02d", m, s)
    }
}
