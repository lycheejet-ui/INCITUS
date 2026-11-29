package com.incitus.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkoutHistoryDao {

    @Query("SELECT * FROM workout_history ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<WorkoutHistoryEntity>>

    @Query("SELECT * FROM workout_history WHERE date = :date ORDER BY startedAt DESC")
    fun observeByDate(date: String): Flow<List<WorkoutHistoryEntity>>

    @Query("SELECT * FROM workout_history WHERE date = :date ORDER BY startedAt DESC")
    suspend fun getByDate(date: String): List<WorkoutHistoryEntity>

    @Query("SELECT DISTINCT date FROM workout_history ORDER BY date DESC")
    fun observeTrainedDates(): Flow<List<String>>

    @Query("SELECT * FROM workout_history ORDER BY startedAt DESC LIMIT 1")
    suspend fun latest(): WorkoutHistoryEntity?

    @Query("SELECT COUNT(*) FROM workout_history")
    fun observeCount(): Flow<Int>

    @Insert
    suspend fun insert(entity: WorkoutHistoryEntity): Long

    @Query("DELETE FROM workout_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM workout_history")
    suspend fun clear()
}

@Dao
interface WorkoutPlanDao {

    @Query("SELECT * FROM workout_plan ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<WorkoutPlanEntity>>

    @Query("SELECT * FROM workout_plan WHERE id = :id")
    suspend fun getById(id: Long): WorkoutPlanEntity?

    @Query("SELECT * FROM workout_plan ORDER BY updatedAt DESC LIMIT 1")
    suspend fun latest(): WorkoutPlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: WorkoutPlanEntity): Long

    @Query("UPDATE workout_plan SET planName = :name, updatedAt = :updatedAt WHERE id = :id")
    suspend fun rename(id: Long, name: String, updatedAt: Long)

    @Query("UPDATE workout_plan SET exerciseIds = :ids, totalSec = :totalSec, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateExercises(id: Long, ids: String, totalSec: Int, updatedAt: Long)

    @Query("DELETE FROM workout_plan WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ExerciseDefDao {

    @Query("SELECT * FROM exercise_def ORDER BY id ASC")
    suspend fun getAll(): List<ExerciseDefEntity>

    @Query("SELECT COUNT(*) FROM exercise_def")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<ExerciseDefEntity>)
}
