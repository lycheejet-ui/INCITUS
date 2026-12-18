package com.incitus

import android.app.Application
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.ViewModelStore
import com.incitus.data.datastore.SettingsRepository
import com.incitus.data.db.WorkoutHistoryEntity
import com.incitus.data.db.WorkoutPlanEntity
import com.incitus.data.repo.DateFormats
import com.incitus.data.repo.PlanRepository
import com.incitus.data.repo.WorkoutRepository
import com.incitus.domain.ExerciseTiming
import com.incitus.domain.Workout
import com.incitus.domain.WorkoutPhase
import com.incitus.domain.WorkoutState
import com.incitus.service.WorkoutSessionBridge
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModelCompletionTest {
    private val store = ViewModelStore()

    @Before fun setUp() { Dispatchers.setMain(StandardTestDispatcher()) }
    @After fun tearDown() {
        store.clear()
        Dispatchers.resetMain()
    }

    private class HistoryRepository : WorkoutRepository {
        val timestamps = mutableListOf<Long>()
        val deletedIds = mutableListOf<Long>()
        val restored = mutableListOf<WorkoutHistoryEntity>()
        val notes = mutableListOf<Pair<Long, String?>>()
        val gate = CompletableDeferred<Unit>()
        var fail = false
        override fun observeHistory(): Flow<List<WorkoutHistoryEntity>> = flowOf(emptyList())
        override suspend fun recordCompletion(startedAt: Long, duration: Int, completedAll: Boolean, note: String?): Long {
            timestamps += startedAt
            gate.await()
            if (fail) throw IOException("disk full")
            return timestamps.size.toLong()
        }

        override suspend fun deleteRecord(id: Long) {
            deletedIds += id
        }

        override suspend fun restoreRecord(entity: WorkoutHistoryEntity) {
            restored += entity
        }

        override suspend fun updateNote(id: Long, note: String?) {
            notes += id to note
        }
    }

    private fun viewModel(history: WorkoutRepository): AppViewModel {
        val settings = SettingsRepository(object : DataStore<Preferences> {
            override val data = flowOf(emptyPreferences())
            override suspend fun updateData(transform: suspend (Preferences) -> Preferences) = transform(emptyPreferences())
        })
        val plans = object : PlanRepository {
            override fun observePlans(): Flow<List<WorkoutPlanEntity>> = flowOf(emptyList())
            override suspend fun getPlan(id: Long): WorkoutPlanEntity? = null
            override suspend fun createPlan(
                name: String,
                exerciseIds: List<Int>,
                timings: Map<Int, ExerciseTiming>
            ): Long = error("unused")

            override suspend fun updatePlan(
                id: Long,
                name: String,
                exerciseIds: List<Int>,
                timings: Map<Int, ExerciseTiming>
            ) = error("unused")

            override suspend fun deletePlan(id: Long) = Unit
        }
        return AppViewModel(Application(), settings, plans, history, WorkoutSessionBridge()).also {
            store.put("workout", it)
        }
    }

    private val finished = WorkoutState(phase = WorkoutPhase.FINISHED, totalElapsed = 785)

    @Test
    fun cancellation_keeps_completed_history_but_cannot_publish_a_stale_share() = runTest {
        val history = HistoryRepository()
        val vm = viewModel(history)
        val job = launch { vm.persistCompletion(1_000L, finished, Workout.DEFAULT_EXERCISES, true) }
        runCurrent()
        job.cancel()
        vm.stopWorkout()
        history.gate.complete(Unit)
        job.join()

        assertTrue(job.isCancelled)
        assertEquals(listOf(1_000L), history.timestamps)
        assertNull(vm.lastShare.value)
    }

    @Test
    fun an_old_write_cannot_overwrite_the_new_sessions_share() = runTest {
        val history = HistoryRepository()
        val vm = viewModel(history)
        val old = launch { vm.persistCompletion(1_000L, finished, Workout.DEFAULT_EXERCISES, true) }
        runCurrent()
        old.cancel()
        val newStart = 86_400_000L
        val new = launch { vm.persistCompletion(newStart, finished, Workout.DEFAULT_EXERCISES.take(2), false) }
        runCurrent()
        history.gate.complete(Unit)
        old.join()
        new.join()

        assertEquals(listOf(1_000L, newStart), history.timestamps)
        assertEquals(DateFormats.of(newStart), vm.lastShare.value?.date)
        assertEquals(2, vm.lastShare.value?.exerciseCount)
        assertEquals(false, vm.lastShare.value?.completedAll)
    }

    @Test
    fun a_history_write_failure_preserves_the_existing_share_behavior() = runTest {
        val history = HistoryRepository().apply { fail = true; gate.complete(Unit) }
        val vm = viewModel(history)
        vm.persistCompletion(1_000L, finished, Workout.DEFAULT_EXERCISES, true)
        assertEquals(785, vm.lastShare.value?.durationSec)
        assertEquals(listOf(1_000L), history.timestamps)
    }

    @Test
    fun history_delete_restore_and_note_updates_are_forwarded_and_notes_are_normalized() = runTest {
        val history = HistoryRepository()
        val vm = viewModel(history)
        val record = WorkoutHistoryEntity(
            id = 7L,
            date = "2026-12-18",
            startedAt = 1_000L,
            durationSec = 785,
            completedAll = true,
            noteText = "旧备注"
        )

        vm.deleteHistoryRecord(record)
        vm.restoreHistoryRecord(record)
        vm.updateHistoryNote(7L, "  晚间训练  ")
        vm.updateHistoryNote(8L, "   ")
        runCurrent()

        assertEquals(listOf(7L), history.deletedIds)
        assertEquals(listOf(record), history.restored)
        assertEquals(listOf(7L to "晚间训练", 8L to null), history.notes)
    }

    @Test
    fun resolve_active_plan_applies_saved_timing_overrides() {
        val plan = WorkoutPlanEntity(
            id = 5L,
            planName = "自定义",
            exerciseIds = "[1,2,3]",
            totalSec = 130,
            updatedAt = 1L,
            timingOverrides = "1:45:20"
        )

        val resolved = AppViewModel.resolveActivePlan(5L, listOf(plan))

        assertEquals(3, resolved.size)
        assertEquals(45, resolved[0].durationSec)
        assertEquals(20, resolved[0].restSec)
        assertEquals(30, resolved[1].durationSec)
        assertEquals(null, resolved[1].restSec)
    }
}
