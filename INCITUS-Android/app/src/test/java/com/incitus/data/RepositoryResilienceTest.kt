package com.incitus.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import com.incitus.data.datastore.SettingsData
import com.incitus.data.datastore.SettingsRepository
import com.incitus.data.db.WorkoutHistoryDao
import com.incitus.data.db.WorkoutHistoryEntity
import com.incitus.data.repo.WorkoutRepositoryImpl
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.Instant
import java.time.ZoneId

class RepositoryResilienceTest {

    private class FakeHistoryDao : WorkoutHistoryDao {
        val inserted = mutableListOf<WorkoutHistoryEntity>()
        override fun observeAll(): Flow<List<WorkoutHistoryEntity>> = flowOf(inserted.toList())
        override fun observeByDate(date: String): Flow<List<WorkoutHistoryEntity>> =
            flowOf(inserted.filter { it.date == date })

        override suspend fun getByDate(date: String): List<WorkoutHistoryEntity> =
            inserted.filter { it.date == date }

        override fun observeTrainedDates(): Flow<List<String>> =
            flowOf(inserted.map { it.date }.distinct())

        override suspend fun latest(): WorkoutHistoryEntity? = inserted.lastOrNull()
        override fun observeCount(): Flow<Int> = flowOf(inserted.size)
        override suspend fun insert(entity: WorkoutHistoryEntity): Long {
            val id = inserted.size + 1L
            inserted += entity.copy(id = id)
            return id
        }

        override suspend fun deleteById(id: Long) {
            inserted.removeAll { it.id == id }
        }

        override suspend fun clear() {
            inserted.clear()
        }
    }

    @Test
    fun workout_repository_reads_zone_id_dynamically_per_completion() = runTest {
        val dao = FakeHistoryDao()
        var currentZone = ZoneId.of("UTC")
        val repo = WorkoutRepositoryImpl(dao, zoneIdProvider = { currentZone })

        val instantMs = Instant.parse("2026-12-01T20:00:00Z").toEpochMilli()
        repo.recordCompletion(startedAt = instantMs, duration = 785, completedAll = true)

        currentZone = ZoneId.of("Asia/Tokyo")
        repo.recordCompletion(startedAt = instantMs, duration = 785, completedAll = true)

        assertEquals(listOf("2026-12-01", "2026-12-02"), dao.inserted.map { it.date })
    }

    @Test
    fun settings_repository_retains_last_known_values_on_io_exception() = runTest {
        val fakeStore = object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flow {
                emit(
                    mutablePreferencesOf(
                        intPreferencesKey("colorTheme") to 3,
                        booleanPreferencesKey("hasShownOnboarding") to true,
                        longPreferencesKey("preferredPlanId") to 42L
                    )
                )
                throw IOException("transient disk failure")
            }

            override suspend fun updateData(
                transform: suspend (t: Preferences) -> Preferences
            ): Preferences = throw UnsupportedOperationException()
        }

        val repo = SettingsRepository(fakeStore)
        val emissions = repo.settings.toList()

        assertEquals(2, emissions.size)
        val expected = SettingsData(
            colorTheme = 3,
            hasShownOnboarding = true,
            preferredPlanId = 42L
        )
        assertEquals(expected, emissions[0])
        assertEquals(expected, emissions[1])
    }

    @Test
    fun settings_repository_rethrows_non_io_exceptions() = runTest {
        val fakeStore = object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flow {
                throw IllegalStateException("corrupted state")
            }

            override suspend fun updateData(
                transform: suspend (t: Preferences) -> Preferences
            ): Preferences = throw UnsupportedOperationException()
        }

        val repo = SettingsRepository(fakeStore)
        val caught = runCatching { repo.settings.toList() }.exceptionOrNull()
        assertTrue(caught is IllegalStateException)
    }
}
