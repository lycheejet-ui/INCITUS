package com.incitus.data.repo

import com.incitus.data.db.WorkoutPlanDao
import com.incitus.data.db.WorkoutPlanEntity
import com.incitus.domain.Exercise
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

/**
 * 训练计划仓储(v3.0 F14)。
 */
interface PlanRepository {
    fun observePlans(): Flow<List<WorkoutPlanEntity>>
    suspend fun getPlan(id: Long): WorkoutPlanEntity?
    suspend fun createPlan(name: String, exerciseIds: List<Int>): Long
    suspend fun renamePlan(id: Long, name: String)
    suspend fun updateExercises(id: Long, exerciseIds: List<Int>)
    suspend fun deletePlan(id: Long)
    suspend fun exercisesFor(id: Long): List<Exercise>
}

class PlanRepositoryImpl(
    private val dao: WorkoutPlanDao,
    private val now: () -> Long = { System.currentTimeMillis() }
) : PlanRepository {

    override fun observePlans(): Flow<List<WorkoutPlanEntity>> = dao.observeAll()

    override suspend fun getPlan(id: Long): WorkoutPlanEntity? = dao.getById(id)

    override suspend fun createPlan(name: String, exerciseIds: List<Int>): Long {
        val exercises = Workout.fromIds(exerciseIds)
        return dao.insert(
            WorkoutPlanEntity(
                planName = name,
                exerciseIds = IdListCodec.encode(Workout.idsOf(exercises)),
                totalSec = WorkoutTiming.totalDurationSec(exercises),
                updatedAt = now()
            )
        )
    }

    override suspend fun renamePlan(id: Long, name: String) {
        dao.rename(id, name, now())
    }

    override suspend fun updateExercises(id: Long, exerciseIds: List<Int>) {
        val exercises = Workout.fromIds(exerciseIds)
        dao.updateExercises(
            id = id,
            ids = IdListCodec.encode(Workout.idsOf(exercises)),
            totalSec = WorkoutTiming.totalDurationSec(exercises),
            updatedAt = now()
        )
    }

    override suspend fun deletePlan(id: Long) = dao.deleteById(id)

    override suspend fun exercisesFor(id: Long): List<Exercise> {
        val plan = dao.getById(id) ?: return emptyList()
        return Workout.fromIds(IdListCodec.decode(plan.exerciseIds))
    }
}
