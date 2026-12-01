package com.incitus

import android.app.Application
import android.content.Context
import com.incitus.data.db.AppDatabase
import com.incitus.data.db.ExerciseDefEntity
import com.incitus.data.datastore.SettingsRepository
import com.incitus.data.repo.PlanRepository
import com.incitus.data.repo.PlanRepositoryImpl
import com.incitus.data.repo.WorkoutRepository
import com.incitus.data.repo.WorkoutRepositoryImpl
import com.incitus.domain.Workout
import com.incitus.service.WorkoutSessionBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 轻量手工依赖容器。个人自用项目不引入 Hilt,避免额外的编译期成本。
 */
class AppContainer(context: Context) {
    val database: AppDatabase = AppDatabase.get(context)
    val settingsRepository: SettingsRepository = SettingsRepository(context)
    val workoutRepository: WorkoutRepository = WorkoutRepositoryImpl(database.historyDao())
    val planRepository: PlanRepository = PlanRepositoryImpl(database.planDao())
    val workoutSessionBridge: WorkoutSessionBridge = WorkoutSessionBridge()
}

class IncitusApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        seedExerciseDefs()
    }

    /** exercise_def 表首次创建时写入内置 17 条动作定义(§9.3)。 */
    private fun seedExerciseDefs() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            runCatching {
                val dao = container.database.exerciseDefDao()
                if (dao.count() == 0) {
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
                }
            }
        }
    }
}
