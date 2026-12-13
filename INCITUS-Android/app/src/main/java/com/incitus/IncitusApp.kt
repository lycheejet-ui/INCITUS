package com.incitus

import android.app.Application
import android.content.Context
import androidx.room.withTransaction
import com.incitus.data.db.AppDatabase
import com.incitus.data.datastore.SettingsRepository
import com.incitus.data.repo.PlanRepository
import com.incitus.data.repo.PlanRepositoryImpl
import com.incitus.data.repo.WorkoutRepository
import com.incitus.data.repo.WorkoutRepositoryImpl
import com.incitus.service.WorkoutSessionBridge

/**
 * 轻量手工依赖容器。个人自用项目不引入 Hilt,避免额外的编译期成本。
 */
class AppContainer(context: Context) {
    val database: AppDatabase = AppDatabase.get(context)
    val settingsRepository: SettingsRepository = SettingsRepository(context)
    val workoutRepository: WorkoutRepository = WorkoutRepositoryImpl(database.historyDao())
    val planRepository: PlanRepository = PlanRepositoryImpl(
        dao = database.planDao(),
        inTransaction = { block -> database.withTransaction { block() } }
    )
    val workoutSessionBridge: WorkoutSessionBridge = WorkoutSessionBridge()
}

class IncitusApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    // 早期在此处把 17 条内置动作写入 exercise_def 表,但全工程没有任何读取方
    // (动作定义始终直接使用编译期常量 Workout.DEFAULT_EXERCISES)。
    // 这段写入会与首屏渲染争抢 IO 线程池,且首次启动时白白触发一次数据库创建,
    // 属于纯粹的无效启动开销,已移除。
    // exercise_def 表本身按已导出的 schema v1 保留,理由见 ExerciseDefDao 的注释。
}
