package com.incitus.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 训练历史:每次完成(或中途结束)一条记录。
 */
@Entity(tableName = "workout_history")
data class WorkoutHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    /** yyyy-MM-dd,便于按天聚合与打卡日历查询 */
    val date: String,
    val startedAt: Long,
    val durationSec: Int,
    val completedAll: Boolean,
    val noteText: String? = null
)

/**
 * 用户训练计划(v3.0 F14 CRUD 载体)。exerciseIds 为 JSON 数组字符串,如 "[1,2,3]"。
 */
@Entity(tableName = "workout_plan")
data class WorkoutPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val planName: String,
    val exerciseIds: String,
    val totalSec: Int,
    val updatedAt: Long,
    /**
     * 单动作时长覆盖,格式见 [com.incitus.domain.ExerciseTimingCodec]。
     * 空字符串表示沿用默认 30s 动作 / 15s 休息节奏,兼容 v1 数据。
     */
    @ColumnInfo(defaultValue = "''")
    val timingOverrides: String = ""
)

/**
 * 动作定义(内置 17 条,可扩展)。
 */
@Entity(tableName = "exercise_def")
data class ExerciseDefEntity(
    @PrimaryKey val id: Int,
    val chineseName: String,
    val englishName: String,
    val blockNo: Int,
    val durationSec: Int,
    val hasSideSwitch: Boolean
)
