package com.incitus.domain

/**
 * 单个动作的自定义节奏:工作秒数 + 可选休息秒数。
 *
 * [restSec] 为 `null` 表示沿用 [WorkoutTiming] 的默认休息规则(同 Block 15s、
 * 跨 Block 30s、末尾两个动作背靠背);显式设置(含 0)则以用户值为准。
 */
data class ExerciseTiming(
    val workSec: Int,
    val restSec: Int? = null
) {
    companion object {
        const val MIN_WORK_SEC = 5
        const val MAX_WORK_SEC = 600
        const val MIN_REST_SEC = 0
        const val MAX_REST_SEC = 300
    }
}

/**
 * 计划内单动作时长覆盖的持久化编解码。
 *
 * 采用与 [com.incitus.data.repo.IdListCodec] 一致的轻量文本格式,便于纯 JVM 单测:
 * `id:work` 或 `id:work:rest`,多条以 `,` 分隔并按 id 升序输出。
 * 空字符串表示没有覆盖;解析时忽略脏数据并把数值夹取到合法区间。
 */
object ExerciseTimingCodec {

    fun encode(overrides: Map<Int, ExerciseTiming>): String {
        if (overrides.isEmpty()) return ""
        return overrides.toSortedMap().entries.joinToString(",") { (id, timing) ->
            val rest = timing.restSec?.let { ":$it" } ?: ""
            "$id:${timing.workSec}$rest"
        }
    }

    fun decode(raw: String?): Map<Int, ExerciseTiming> {
        if (raw.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<Int, ExerciseTiming>()
        raw.split(',').forEach { entry ->
            val parts = entry.trim().split(':')
            if (parts.size !in 2..3) return@forEach
            val id = parts[0].trim().toIntOrNull()?.takeIf { it > 0 } ?: return@forEach
            val work = parts[1].trim().toIntOrNull() ?: return@forEach
            val rest = if (parts.size == 3 && parts[2].isNotBlank()) {
                parts[2].trim().toIntOrNull() ?: return@forEach
            } else {
                null
            }
            out[id] = ExerciseTiming(
                workSec = work.coerceIn(ExerciseTiming.MIN_WORK_SEC, ExerciseTiming.MAX_WORK_SEC),
                restSec = rest?.coerceIn(ExerciseTiming.MIN_REST_SEC, ExerciseTiming.MAX_REST_SEC)
            )
        }
        return out
    }

    /** 把覆盖应用到动作列表;未知 id 的覆盖自然被忽略。 */
    fun apply(exercises: List<Exercise>, overrides: Map<Int, ExerciseTiming>): List<Exercise> {
        if (overrides.isEmpty()) return exercises
        return exercises.map { exercise ->
            val timing = overrides[exercise.id] ?: return@map exercise
            exercise.copy(
                durationSec = timing.workSec.coerceIn(
                    ExerciseTiming.MIN_WORK_SEC,
                    ExerciseTiming.MAX_WORK_SEC
                ),
                restSec = timing.restSec?.coerceIn(
                    ExerciseTiming.MIN_REST_SEC,
                    ExerciseTiming.MAX_REST_SEC
                )
            )
        }
    }
}
