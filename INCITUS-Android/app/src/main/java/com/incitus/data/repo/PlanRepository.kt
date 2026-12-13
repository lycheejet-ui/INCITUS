package com.incitus.data.repo

import com.incitus.data.db.WorkoutPlanDao
import com.incitus.data.db.WorkoutPlanEntity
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
 *
 * 界面侧的所有写入都走 [updatePlan](改名与换动作在同一事务内完成),
 * 因此独立的 [renamePlan] / [updateExercises] 没有调用方,已移除;
 * DAO 层的 `rename` / `updateExercises` 仍保留,因为 [updatePlan] 依赖它们。
 */
interface PlanRepository {
    fun observePlans(): Flow<List<WorkoutPlanEntity>>
    suspend fun getPlan(id: Long): WorkoutPlanEntity?
    suspend fun createPlan(name: String, exerciseIds: List<Int>): Long

    /** 原子地更新名称与动作列表(单事务),避免两步写入之间被中断产生半更新数据。 */
    suspend fun updatePlan(id: Long, name: String, exerciseIds: List<Int>)

    suspend fun deletePlan(id: Long)
}

/**
 * @param inTransaction 事务执行器。生产环境注入 `RoomDatabase.withTransaction`,
 *   保证"改名 + 换动作"两次写入要么全部生效、要么全部回滚;纯 JVM 单测默认直接执行。
 */
class PlanRepositoryImpl(
    private val dao: WorkoutPlanDao,
    private val now: () -> Long = { System.currentTimeMillis() },
    private val inTransaction: suspend (suspend () -> Unit) -> Unit = { block -> block() }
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

    override suspend fun updatePlan(id: Long, name: String, exerciseIds: List<Int>) {
        val exercises = Workout.fromIds(exerciseIds)
        val ids = IdListCodec.encode(Workout.idsOf(exercises))
        val totalSec = WorkoutTiming.totalDurationSec(exercises)
        val updatedAt = now()
        inTransaction {
            dao.rename(id, name, updatedAt)
            dao.updateExercises(id, ids, totalSec, updatedAt)
        }
    }

    override suspend fun deletePlan(id: Long) = dao.deleteById(id)
}
