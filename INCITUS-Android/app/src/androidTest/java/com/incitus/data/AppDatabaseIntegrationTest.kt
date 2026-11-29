package com.incitus.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.incitus.data.db.AppDatabase
import com.incitus.data.db.ExerciseDefEntity
import com.incitus.data.repo.IdListCodec
import com.incitus.data.repo.PlanRepositoryImpl
import com.incitus.data.repo.WorkoutRepositoryImpl
import com.incitus.domain.Workout
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneId

/**
 * Room In-Memory 集成测试：验证 SQLite 查询、DAO 排序与 Repository Flow 更新。
 */
@RunWith(AndroidJUnit4::class)
class AppDatabaseIntegrationTest {

    private lateinit var db: AppDatabase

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

        repo.renamePlan(id, "核心强化")
        repo.updateExercises(id, listOf(4, 8))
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
        assertEquals(secondId, repo.latest()?.id)
        assertEquals(1, repo.observeTrainedDates().first().size)

        repo.delete(secondId)
        assertEquals(listOf(firstId), repo.observeHistory().first().map { it.id })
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
}
