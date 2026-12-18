package com.incitus.data

import com.incitus.data.db.WorkoutPlanDao
import com.incitus.data.db.WorkoutPlanEntity
import com.incitus.data.repo.IdListCodec
import com.incitus.data.repo.PlanRepositoryImpl
import com.incitus.domain.ExerciseTiming
import com.incitus.domain.ExerciseTimingCodec
import com.incitus.domain.Workout
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
        var updates = 0

        override fun observeAll(): Flow<List<WorkoutPlanEntity>> = flowOf(store.values.toList())

        override suspend fun getById(id: Long): WorkoutPlanEntity? = store[id]

        override suspend fun insert(entity: WorkoutPlanEntity): Long {
            val id = if (entity.id == 0L) nextId++ else entity.id
            store[id] = entity.copy(id = id)
            return id
        }

        override suspend fun updatePlan(
            id: Long,
            name: String,
            ids: String,
            totalSec: Int,
            updatedAt: Long,
            timingOverrides: String
        ) {
            updates++
            store[id]?.let {
                store[id] = it.copy(
                    planName = name,
                    exerciseIds = ids,
                    totalSec = totalSec,
                    updatedAt = updatedAt,
                    timingOverrides = timingOverrides
                )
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

        // 5s 准备 + 3×30s 动作 + 1×15s 间歇(最后两个背靠背)
        assertEquals(5 + 90 + 15, stored.totalSec)
    }

    @Test
    fun update_plan_renames_and_refreshes_timestamp() = runTest {
        var now = 1_000L
        val (_, repository) = repo(clock = { now })
        val id = repository.createPlan("旧名", listOf(1, 2, 3))

        now = 2_000L
        repository.updatePlan(id, "新名", listOf(1, 2, 3))

        val stored = repository.getPlan(id)!!
        assertEquals("新名", stored.planName)
        assertEquals(2_000L, stored.updatedAt)
    }

    @Test
    fun update_plan_recomputes_total_and_preserves_order() = runTest {
        val (_, repository) = repo()
        val id = repository.createPlan("计划", listOf(1, 2, 3))

        repository.updatePlan(id, "计划", listOf(3, 2, 1, 4))

        val stored = repository.getPlan(id)!!
        assertEquals(listOf(3, 2, 1, 4), IdListCodec.decode(stored.exerciseIds))
        // 5s 准备 + 4×30s + 2×15s(最后两个动作背靠背)= 155
        assertEquals(155, stored.totalSec)
    }

    @Test
    fun update_plan_filters_unknown_ids_so_stored_order_is_rebuilt() = runTest {
        val (_, repository) = repo()
        val id = repository.createPlan("计划", listOf(1))

        repository.updatePlan(id, "计划", listOf(2, 999, 3))

        val stored = repository.getPlan(id)!!
        assertEquals(listOf(2, 3), IdListCodec.decode(stored.exerciseIds))
    }

    @Test
    fun update_plan_writes_name_and_exercises_in_one_atomic_statement() = runTest {
        val dao = FakePlanDao()
        val repository = PlanRepositoryImpl(
            dao = dao,
            now = { 1_000L }
        )
        val id = repository.createPlan("旧名", listOf(1, 2, 3))

        repository.updatePlan(id, "新名", listOf(4, 5))

        assertEquals(1, dao.updates)
        val stored = repository.getPlan(id)!!
        assertEquals("新名", stored.planName)
        assertEquals(listOf(4, 5), IdListCodec.decode(stored.exerciseIds))
    }

    @Test
    fun delete_plan_removes_it() = runTest {
        val (_, repository) = repo()
        val id = repository.createPlan("待删", listOf(1))

        repository.deletePlan(id)

        assertNull(repository.getPlan(id))
    }

    @Test
    fun update_plan_with_unknown_id_is_a_noop_rather_than_a_crash() = runTest {
        val (_, repository) = repo()
        // SQL UPDATE 命中 0 行不会抛异常,仓储层也不应因此崩溃
        repository.updatePlan(999L, "不存在", listOf(1, 2))
        assertNull(repository.getPlan(999L))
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

    @Test
    fun create_plan_with_custom_timing_persists_overrides_and_recomputes_total() = runTest {
        val (_, repository) = repo()
        val id = repository.createPlan(
            name = "自定义节奏",
            exerciseIds = listOf(1, 2, 3),
            timings = mapOf(1 to ExerciseTiming(workSec = 45, restSec = 20))
        )

        val stored = repository.getPlan(id)!!
        assertEquals("1:45:20", stored.timingOverrides)
        // 5s 准备 + 45s 动作 + 20s 自定义休息 + 30s + 30s(末两个背靠背)
        assertEquals(130, stored.totalSec)
    }

    @Test
    fun update_plan_replaces_overrides_and_drops_unknown_ids() = runTest {
        val (_, repository) = repo()
        val id = repository.createPlan(
            name = "原计划",
            exerciseIds = listOf(1, 2, 3),
            timings = mapOf(1 to ExerciseTiming(45, 20))
        )

        repository.updatePlan(
            id = id,
            name = "新计划",
            exerciseIds = listOf(1, 2, 3),
            timings = mapOf(2 to ExerciseTiming(workSec = 60, restSec = 0), 999 to ExerciseTiming(10))
        )

        val stored = repository.getPlan(id)!!
        assertEquals("2:60:0", stored.timingOverrides)
        // 5 + 30 + 15(默认同 Block 休息) + 60 + 0(自定义无休息) + 30 = 140
        assertEquals(140, stored.totalSec)
    }

    @Test
    fun create_plan_without_timings_keeps_legacy_empty_overrides_and_785s() = runTest {
        val (_, repository) = repo()
        val id = repository.createPlan("默认计划", Workout.idsOf(Workout.DEFAULT_EXERCISES))

        val stored = repository.getPlan(id)!!
        assertEquals("", stored.timingOverrides)
        assertEquals(785, stored.totalSec)
        assertEquals(emptyMap<Int, ExerciseTiming>(), ExerciseTimingCodec.decode(stored.timingOverrides))
    }
}
