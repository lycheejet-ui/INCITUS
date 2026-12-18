package com.incitus.data

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.incitus.data.db.AppDatabase
import com.incitus.data.db.ExerciseDefEntity
import com.incitus.data.repo.IdListCodec
import com.incitus.data.repo.PlanRepositoryImpl
import com.incitus.data.repo.WorkoutRepositoryImpl
import com.incitus.domain.ExerciseTiming
import com.incitus.domain.Workout
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneId

/**
 * Room In-Memory 集成测试：验证 SQLite 查询、DAO 排序与 Repository Flow 更新。
 */
@RunWith(AndroidJUnit4::class)
class AppDatabaseIntegrationTest {

    private lateinit var db: AppDatabase

    @get:Rule
    val migrationHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun plan_repository_crud_and_flow_updates() = runTest {
        val repo = PlanRepositoryImpl(db.planDao(), now = { 10_000L })

        val id = repo.createPlan("极速燃脂", listOf(1, 2, 3))
        var all = repo.observePlans().first()
        assertEquals(1, all.size)
        assertEquals("极速燃脂", all.first().planName)
        assertEquals(110, all.first().totalSec)

        repo.updatePlan(id, "核心强化", listOf(4, 8))
        all = repo.observePlans().first()
        assertEquals("核心强化", all.first().planName)
        assertEquals(listOf(4, 8), IdListCodec.decode(all.first().exerciseIds))
        assertEquals(65, all.first().totalSec)

        repo.deletePlan(id)
        assertEquals(0, repo.observePlans().first().size)
        assertNull(repo.getPlan(id))
    }

    @Test
    fun workout_repository_records_and_queries_history_in_desc_order() = runTest {
        val repo = WorkoutRepositoryImpl(db.historyDao(), ZoneId.of("UTC"))

        val firstId = repo.recordCompletion(
            startedAt = 1_792_650_000_000L,
            duration = 785,
            completedAll = true
        )
        val secondId = repo.recordCompletion(
            startedAt = 1_792_660_000_000L,
            duration = 785,
            completedAll = true,
            note = "早间训练"
        )

        val history = repo.observeHistory().first()
        assertEquals(listOf(secondId, firstId), history.map { it.id })
        // date 由 startedAt + 时区派生,是历史页按日聚合的唯一依据。
        // 两个时间戳都落在 UTC 2026-10-22,因此必须聚到同一天。
        assertEquals(listOf("2026-10-22", "2026-10-22"), history.map { it.date })
    }

    @Test
    fun exercise_def_dao_seeds_and_reads_all_17_exercises() = runTest {
        val dao = db.exerciseDefDao()
        dao.upsertAll(
            Workout.DEFAULT_EXERCISES.map {
                ExerciseDefEntity(
                    id = it.id,
                    chineseName = it.chineseName,
                    englishName = it.englishName,
                    blockNo = it.blockNo,
                    durationSec = it.durationSec,
                    hasSideSwitch = it.hasSideSwitch
                )
            }
        )

        assertEquals(17, dao.count())
        val rows = dao.getAll()
        assertEquals((1..17).toList(), rows.map { it.id })
    }

    @Test
    fun exported_v1_schema_creates_and_validates_cleanly() = runTest {
        val testDbName = "incitus-schema-v1-test.db"
        ApplicationProvider.getApplicationContext<android.content.Context>().deleteDatabase(testDbName)

        migrationHelper.createDatabase(testDbName, 1).use { sqLiteDb ->
            sqLiteDb.execSQL(
                "INSERT INTO workout_plan (planName, exerciseIds, totalSec, updatedAt) VALUES ('SchemaTest', '[1,2]', 65, 1000)"
            )
            sqLiteDb.query("SELECT planName, exerciseIds, totalSec FROM workout_plan").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("SchemaTest", cursor.getString(0))
                assertEquals("[1,2]", cursor.getString(1))
                assertEquals(65, cursor.getInt(2))
            }

            sqLiteDb.execSQL(
                "INSERT INTO workout_history (date, startedAt, durationSec, completedAll, noteText) VALUES ('2026-11-30', 1000, 65, 1, 'v1')"
            )
            sqLiteDb.query("SELECT date, durationSec, completedAll FROM workout_history").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("2026-11-30", cursor.getString(0))
                assertEquals(65, cursor.getInt(1))
                assertEquals(1, cursor.getInt(2))
            }
        }

        val verified = Room.databaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java,
            testDbName
        )
            .addMigrations(AppDatabase.MIGRATION_1_2)
            .allowMainThreadQueries().build()
        try {
            val plans = verified.planDao().observeAll().first()
            assertEquals(listOf("SchemaTest"), plans.map { it.planName })
            val history = verified.historyDao().observeAll().first()
            assertEquals(listOf("2026-11-30"), history.map { it.date })
        } finally {
            verified.close()
            ApplicationProvider.getApplicationContext<android.content.Context>().deleteDatabase(testDbName)
        }
    }
    @Test
    fun failed_plan_update_cannot_commit_a_new_name_without_the_new_exercises() = runTest {
        val repo = PlanRepositoryImpl(db.planDao(), now = { 10_000L })
        val id = repo.createPlan("原计划", listOf(1, 2, 3))
        val before = repo.getPlan(id)
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER reject_plan_update BEFORE UPDATE OF exerciseIds ON workout_plan " +
                "BEGIN SELECT RAISE(ABORT, 'simulated constraint failure'); END"
        )

        assertTrue(runCatching { repo.updatePlan(id, "新名称", listOf(4, 5)) }.isFailure)
        assertEquals(before, repo.getPlan(id))
    }

    @Test
    fun migration_1_2_preserves_existing_plans_and_history_rows() = runTest {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val testDbName = "incitus-migration-1-2-test.db"
        context.deleteDatabase(testDbName)

        migrationHelper.createDatabase(testDbName, 1).use { sqLiteDb ->
            sqLiteDb.execSQL(
                "INSERT INTO workout_plan (planName, exerciseIds, totalSec, updatedAt) " +
                    "VALUES ('Legacy', '[1,2,3]', 110, 1000)"
            )
            sqLiteDb.execSQL(
                "INSERT INTO workout_history (date, startedAt, durationSec, completedAll, noteText) " +
                    "VALUES ('2026-11-30', 1000, 785, 1, '旧备注')"
            )
        }

        migrationHelper.runMigrationsAndValidate(
            testDbName,
            2,
            true,
            AppDatabase.MIGRATION_1_2
        ).use { migrated ->
            migrated.query(
                "SELECT planName, exerciseIds, totalSec, timingOverrides FROM workout_plan"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Legacy", cursor.getString(0))
                assertEquals("[1,2,3]", cursor.getString(1))
                assertEquals(110, cursor.getInt(2))
                assertEquals("", cursor.getString(3))
            }
            migrated.query(
                "SELECT date, startedAt, durationSec, completedAll, noteText FROM workout_history"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("2026-11-30", cursor.getString(0))
                assertEquals(1000L, cursor.getLong(1))
                assertEquals(785, cursor.getInt(2))
                assertEquals(1, cursor.getInt(3))
                assertEquals("旧备注", cursor.getString(4))
            }
        }

        val verified = Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            testDbName
        )
            .addMigrations(AppDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
        try {
            val plans = verified.planDao().observeAll().first()
            assertEquals(listOf("Legacy"), plans.map { it.planName })
            assertEquals("", plans.single().timingOverrides)
            val history = verified.historyDao().observeAll().first()
            assertEquals(listOf("旧备注"), history.map { it.noteText })
        } finally {
            verified.close()
            context.deleteDatabase(testDbName)
        }
    }

    @Test
    fun history_delete_restore_and_note_update_round_trip_through_room() = runTest {
        val repo = WorkoutRepositoryImpl(db.historyDao(), ZoneId.of("UTC"))
        val id = repo.recordCompletion(
            startedAt = 1_792_650_000_000L,
            duration = 785,
            completedAll = true
        )
        val original = repo.observeHistory().first().single()

        repo.updateNote(id, "晚间训练")
        assertEquals("晚间训练", repo.observeHistory().first().single().noteText)

        repo.deleteRecord(id)
        assertTrue(repo.observeHistory().first().isEmpty())

        repo.restoreRecord(original.copy(noteText = "晚间训练"))
        val restored = repo.observeHistory().first().single()
        assertEquals(id, restored.id)
        assertEquals("晚间训练", restored.noteText)

        repo.updateNote(id, null)
        assertNull(repo.observeHistory().first().single().noteText)
    }

    @Test
    fun plan_repository_persists_custom_timing_overrides_across_updates() = runTest {
        val repo = PlanRepositoryImpl(db.planDao(), now = { 10_000L })
        val id = repo.createPlan(
            name = "节奏计划",
            exerciseIds = listOf(1, 2, 3),
            timings = mapOf(1 to ExerciseTiming(45, 20))
        )
        var stored = repo.getPlan(id)!!
        assertEquals("1:45:20", stored.timingOverrides)
        assertEquals(130, stored.totalSec)

        repo.updatePlan(
            id = id,
            name = "节奏计划 v2",
            exerciseIds = listOf(1, 2, 3),
            timings = mapOf(2 to ExerciseTiming(60, 0))
        )
        stored = repo.getPlan(id)!!
        assertEquals("2:60:0", stored.timingOverrides)
        assertEquals(140, stored.totalSec)
    }
}
