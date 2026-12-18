package com.incitus.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * 训练历史读写。
 *
 * 历史页订阅全量列表后在内存里按月份分组 / 计算连续天数。删除与撤销删除共用
 * `id` 主键:删除按 id 移除,撤销时用原 id 重新插入。
 */
@Dao
interface WorkoutHistoryDao {

    @Query("SELECT * FROM workout_history ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<WorkoutHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: WorkoutHistoryEntity): Long

    @Query("DELETE FROM workout_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE workout_history SET noteText = :note WHERE id = :id")
    suspend fun updateNote(id: Long, note: String?)
}

@Dao
interface WorkoutPlanDao {

    @Query("SELECT * FROM workout_plan ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<WorkoutPlanEntity>>

    @Query("SELECT * FROM workout_plan WHERE id = :id")
    suspend fun getById(id: Long): WorkoutPlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: WorkoutPlanEntity): Long

    @Query("UPDATE workout_plan SET planName = :name, exerciseIds = :ids, totalSec = :totalSec, updatedAt = :updatedAt, timingOverrides = :timingOverrides WHERE id = :id")
    suspend fun updatePlan(
        id: Long,
        name: String,
        ids: String,
        totalSec: Int,
        updatedAt: Long,
        timingOverrides: String
    )

    @Query("DELETE FROM workout_plan WHERE id = :id")
    suspend fun deleteById(id: Long)
}

/**
 * 内置动作定义表访问。
 *
 * 生产代码不再读写该表:动作定义是编译期常量([com.incitus.domain.Workout.DEFAULT_EXERCISES]),
 * 早期在 `Application.onCreate` 里把 17 条复制进 SQLite 属于纯粹的启动期无效 IO
 * (全工程无任何读取方),已移除。
 *
 * 表结构与 DAO 之所以保留,是因为它属于已导出的 schema v1 契约:删除需要
 * 破坏性迁移(version 1 → 2),对功能没有任何收益,反而引入升级风险。
 * 若后续确认无需保留历史库,可整体移除并加 `DROP TABLE` 迁移。
 * 当前仅由 `AppDatabaseIntegrationTest` 用于验证表结构与实体映射。
 */
@Dao
interface ExerciseDefDao {

    @Query("SELECT * FROM exercise_def ORDER BY id ASC")
    suspend fun getAll(): List<ExerciseDefEntity>

    @Query("SELECT COUNT(*) FROM exercise_def")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<ExerciseDefEntity>)
}
