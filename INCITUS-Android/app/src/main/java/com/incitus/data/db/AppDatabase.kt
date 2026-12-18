package com.incitus.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [WorkoutHistoryEntity::class, WorkoutPlanEntity::class, ExerciseDefEntity::class],
    version = 2,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun historyDao(): WorkoutHistoryDao
    abstract fun planDao(): WorkoutPlanDao
    abstract fun exerciseDefDao(): ExerciseDefDao

    companion object {
        private const val DB_NAME = "incitus.db"

        /**
         * v1 -> v2:为计划增加单动作时长覆盖列。
         *
         * 仅追加带默认值的列,不触碰任何已有行,因此历史记录与既有计划完整保留,
         * 旧计划默认沿用 30s 动作 / 15s 休息节奏。
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE workout_plan ADD COLUMN timingOverrides TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}
