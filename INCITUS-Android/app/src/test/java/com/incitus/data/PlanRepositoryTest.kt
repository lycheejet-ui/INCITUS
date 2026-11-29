package com.incitus.data

import com.incitus.data.db.WorkoutPlanDao
import com.incitus.data.db.WorkoutPlanEntity
import com.incitus.data.repo.IdListCodec
import com.incitus.data.repo.PlanRepositoryImpl
import com.incitus.domain.Workout
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * PlanRepository 单测(F18)。
 *
 * 说明:DAO 用内存假实现替代 Room in-memory,以保持纯 JVM 测试(无需 Robolectric),
 * 覆盖 Repository 的 id 编解码、总时长计算、重命名与删除语义。
 */
class PlanRepositoryTest {

    private class FakePlanDao : WorkoutPlanDao {
        private val store = linkedMapOf<Long, WorkoutPlanEntity>()
        private var nextId = 1L

        override fun observeAll(): Flow<List<WorkoutPlanEntity>> = flowOf(store.values.toList())

        override suspend fun getById(id: Long): WorkoutPlanEntity? = store[id]

        override suspend fun latest(): WorkoutPlanEntity? = store.values.maxByOrNull { it.updatedAt }

        override suspend fun insert(entity: WorkoutPlanEntity): Long {
            val id = if (entity.id == 0L) nextId++ else entity.id
            store[id] = entity.copy(id = id)
            return id
        }

        override suspend fun rename(id: Long, name: String, updatedAt: Long) {
            store[id]?.let { store[id] = it.copy(planName = name, updatedAt = updatedAt) }
        }

        override suspend fun updateExercises(id: Long, ids: String, totalSec: Int, updatedAt: Long) {
            store[id]?.let {
                store[id] = it.copy(exerciseIds = ids, totalSec = totalSec, updatedAt = updatedAt)
            }
        }

        override suspend fun deleteById(id: Long) {
            store.remove(id)
        }
    }

    private fun repo(dao: FakePlanDao = FakePlanDao(), clock: () -> Long = { 1_000L }) =
        dao to PlanRepositoryImpl(dao, clock)

    // ------------------------------------------------------------ codec

    @Test
    fun codec_encodes_documented_json_shape() {
        assertEquals("[1,2,3]", IdListCodec.encode(listOf(1, 2, 3)))
        assertEquals(emptyList<Int>(), IdListCodec.decode("[]"))
        assertEquals(listOf(1, 2, 3), IdListCodec.decode("[1,2,3]"))
        assertEquals(listOf(4, 5), IdListCodec.decode("[4, 5]"))
        assertEquals(emptyList<Int>(), IdListCodec.decode(null))
        assertEquals(listOf(7), IdListCodec.decode("[7,]"))
    }

    // ------------------------------------------------------------ CRUD

    @Test
    fun create_plan_then_read_back() = runTest {
        val (_, repository) = repo()
        val ids = Workout.idsOf(Workout.DEFAULT_EXERCISES)

        val id = repository.createPlan("晨练", ids)
        val stored = repository.getPlan(id)

        assertNotNull(stored)
        assertEquals("晨练", stored!!.planName)
        assertEquals(ids, IdListCodec.decode(stored.exerciseIds))
        assertEquals(785, stored.totalSec)
    }

    @Test
    fun create_plan_with_subset_computes_shorter_total() = runTest {
        val (_, repository) = repo()
        val subset = listOf(1, 2, 3)

        val id = repository.createPlan("三动作", subset)
        val stored = repository.getPlan(id)!!

        // 5s 准备 + 3×30s 动作 + 2×15s 间歇(最后两个背靠背)
        assertEquals(5 + 90 + 15, stored.totalSec)
    }

    @Test
    fun rename_plan_updates_name_and_timestamp() = runTest {
        var now = 1_000L
        val (_, repository) = repo(clock = { now })
        val id = repository.createPlan("旧名", listOf(1, 2, 3))

        now = 2_000L
        repository.renamePlan(id, "新名")

        val stored = repository.getPlan(id)!!
        assertEquals("新名", stored.planName)
        assertEquals(2_000L, stored.updatedAt)
    }

    @Test
    fun update_exercises_recomputes_total_and_order() = runTest {
        val (_, repository) = repo()
        val id = repository.createPlan("计划", listOf(1, 2, 3))

        repository.updateExercises(id, listOf(3, 2, 1, 4))

        val stored = repository.getPlan(id)!!
        assertEquals(listOf(3, 2, 1, 4), IdListCodec.decode(stored.exerciseIds))
        // 5s 准备 + 4×30s + 2×15s(最后两个动作背靠背)= 155
        assertEquals(155, stored.totalSec)
    }

    @Test
    fun delete_plan_removes_it() = runTest {
        val (_, repository) = repo()
        val id = repository.createPlan("待删", listOf(1))

        repository.deletePlan(id)

        assertNull(repository.getPlan(id))
    }

    @Test
    fun exercises_for_returns_domain_objects_in_saved_order() = runTest {
        val (_, repository) = repo()
        val id = repository.createPlan("倒序", listOf(5, 3, 1))

        val exercises = repository.exercisesFor(id)

        assertEquals(listOf("高抬腿跑", "杠铃片对角斜劈", "开合跳"), exercises.map { it.chineseName })
    }

    @Test
    fun exercises_for_unknown_id_returns_empty() = runTest {
        val (_, repository) = repo()
        assertTrue(repository.exercisesFor(999L).isEmpty())
    }

    @Test
    fun unknown_ids_are_filtered_out() = runTest {
        val (_, repository) = repo()
        val id = repository.createPlan("含脏数据", listOf(1, 999, 2))

        val stored = repository.getPlan(id)!!
        assertEquals(listOf(1, 2), IdListCodec.decode(stored.exerciseIds))
    }

    @Test
    fun observe_plans_exposes_inserted_rows() = runTest {
        val (_, repository) = repo()
        repository.createPlan("A", listOf(1))
        repository.createPlan("B", listOf(2))

        val names = repository.observePlans().first().map { it.planName }

        assertEquals(listOf("A", "B"), names)
    }
}
