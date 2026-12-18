package com.incitus.data.repo

import com.incitus.data.db.WorkoutPlanDao
import com.incitus.data.db.WorkoutPlanEntity
import com.incitus.domain.Exercise
import com.incitus.domain.ExerciseTiming
import com.incitus.domain.ExerciseTimingCodec
import com.incitus.domain.Workout
import com.incitus.domain.WorkoutTiming
import kotlinx.coroutines.flow.Flow

/**
 * 动作 id 列表 <-> JSON 字符串编解码。
 * 契约(§9.3):exerciseIds 存 `"[1,2,...]"`。
 */
object IdListCodec {

    fun encode(ids: List<Int>): String = ids.joinToString(separator = ",", prefix = "[", postfix = "]")

    fun decode(raw: String?): List<Int> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.trim()
            .removePrefix("[")
            .removeSuffix("]")
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
    }
}

/** 训练计划仓储(v3.0 F14)。名称、动作、总时长与时长覆盖通过单条 SQL 原子更新。 */
interface PlanRepository {
    fun observePlans(): Flow<List<WorkoutPlanEntity>>
    suspend fun getPlan(id: Long): WorkoutPlanEntity?

    suspend fun createPlan(
        name: String,
        exerciseIds: List<Int>,
        timings: Map<Int, ExerciseTiming> = emptyMap()
    ): Long

    /** 原子地更新名称、动作列表与单动作时长覆盖(单事务),避免两步写入之间产生半更新数据。 */
    suspend fun updatePlan(
        id: Long,
        name: String,
        exerciseIds: List<Int>,
        timings: Map<Int, ExerciseTiming> = emptyMap()
    )

    suspend fun deletePlan(id: Long)
}

class PlanRepositoryImpl(
    private val dao: WorkoutPlanDao,
    private val now: () -> Long = { System.currentTimeMillis() }
) : PlanRepository {

    override fun observePlans(): Flow<List<WorkoutPlanEntity>> = dao.observeAll()

    override suspend fun getPlan(id: Long): WorkoutPlanEntity? = dao.getById(id)

    override suspend fun createPlan(
        name: String,
        exerciseIds: List<Int>,
        timings: Map<Int, ExerciseTiming>
    ): Long {
        val resolved = resolve(exerciseIds, timings)
        return dao.insert(
            WorkoutPlanEntity(
                planName = name,
                exerciseIds = IdListCodec.encode(Workout.idsOf(resolved.exercises)),
                totalSec = WorkoutTiming.totalDurationSec(resolved.exercises),
                updatedAt = now(),
                timingOverrides = ExerciseTimingCodec.encode(resolved.timings)
            )
        )
    }

    override suspend fun updatePlan(
        id: Long,
        name: String,
        exerciseIds: List<Int>,
        timings: Map<Int, ExerciseTiming>
    ) {
        val resolved = resolve(exerciseIds, timings)
        val ids = IdListCodec.encode(Workout.idsOf(resolved.exercises))
        val totalSec = WorkoutTiming.totalDurationSec(resolved.exercises)
        val updatedAt = now()
        dao.updatePlan(id, name, ids, totalSec, updatedAt, ExerciseTimingCodec.encode(resolved.timings))
    }

    override suspend fun deletePlan(id: Long) = dao.deleteById(id)

    /** 过滤未知 id 的覆盖,保证存储的覆盖与动作列表一一对应。 */
    private fun resolve(
        exerciseIds: List<Int>,
        timings: Map<Int, ExerciseTiming>
    ): ResolvedPlan {
        val exercises = Workout.fromIds(exerciseIds)
        val knownIds = exercises.map { it.id }.toSet()
        val filtered = timings.filterKeys { it in knownIds }
        return ResolvedPlan(
            exercises = ExerciseTimingCodec.apply(exercises, filtered),
            timings = filtered
        )
    }

    private data class ResolvedPlan(
        val exercises: List<Exercise>,
        val timings: Map<Int, ExerciseTiming>
    )
}
