package com.incitus

import android.app.Application
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.incitus.data.datastore.SettingsData
import com.incitus.data.datastore.SettingsRepository
import com.incitus.data.db.WorkoutHistoryEntity
import com.incitus.data.db.WorkoutPlanEntity
import com.incitus.data.repo.DateFormats
import com.incitus.data.repo.IdListCodec
import com.incitus.data.repo.PlanRepository
import com.incitus.data.repo.WorkoutRepository
import com.incitus.domain.AudioEngine
import com.incitus.domain.Exercise
import com.incitus.domain.ExerciseTiming
import com.incitus.domain.ExerciseTimingCodec
import com.incitus.domain.ExoAudioTrack
import com.incitus.domain.ShareData
import com.incitus.domain.ShareMotivation
import com.incitus.domain.Workout
import com.incitus.domain.WorkoutEngine
import com.incitus.domain.WorkoutPhase
import com.incitus.domain.WorkoutState
import com.incitus.domain.WorkoutTiming
import com.incitus.service.WorkoutService
import com.incitus.service.WorkoutSessionBridge
import com.incitus.service.formatWorkoutNotification
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 全局唯一 ViewModel,承载训练状态、设置、计划与历史。
 *
 * UDF:UI 只发 intent,所有状态变更经 Domain / Repository 后回流到 [state]。
 */
class AppViewModel internal constructor(
    application: Application,
    private val settingsRepo: SettingsRepository,
    private val planRepo: PlanRepository,
    private val workoutRepo: WorkoutRepository,
    private val sessionBridge: WorkoutSessionBridge
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application,
        (application as IncitusApp).container.settingsRepository,
        application.container.planRepository,
        application.container.workoutRepository,
        application.container.workoutSessionBridge
    )

    private val _state = MutableStateFlow(WorkoutState())
    val state: StateFlow<WorkoutState> = _state.asStateFlow()

    /** null 表示 DataStore 尚未加载完成,UI 需等待,避免引导页闪一下。 */
    private val _settings = MutableStateFlow<SettingsData?>(null)
    val settings: StateFlow<SettingsData?> = _settings.asStateFlow()

    private val _plans = MutableStateFlow<List<WorkoutPlanEntity>>(emptyList())
    val plans: StateFlow<List<WorkoutPlanEntity>> = _plans.asStateFlow()

    private val _history = MutableStateFlow<List<WorkoutHistoryEntity>>(emptyList())
    val history: StateFlow<List<WorkoutHistoryEntity>> = _history.asStateFlow()

    private val _activePlan = MutableStateFlow<List<Exercise>>(Workout.DEFAULT_EXERCISES)
    val activePlan: StateFlow<List<Exercise>> = _activePlan.asStateFlow()

    /** 当前进行中会话锁定的动作列表，避免训练中途修改默认计划导致 UI/统计错位。 */
    private val _sessionPlan = MutableStateFlow<List<Exercise>?>(null)
    val sessionPlan: StateFlow<List<Exercise>?> = _sessionPlan.asStateFlow()

    private val _lastShare = MutableStateFlow<ShareData?>(null)
    val lastShare: StateFlow<ShareData?> = _lastShare.asStateFlow()

    private var engine: WorkoutEngine? = null
    private var audio: AudioEngine? = null
    private var collectJob: Job? = null
    private var audioReleaseJob: Job? = null

    init {
        sessionBridge.registerTogglePauseHandler { togglePause() }
        viewModelScope.launch {
            settingsRepo.settings.collect { s ->
                _settings.value = s
                audio?.enabled = s.audioEnabled
            }
        }
        viewModelScope.launch {
            planRepo.observePlans()
                .catch { e -> Log.e(TAG, "Failed to observe plans", e) }
                .collect { _plans.value = it }
        }
        viewModelScope.launch {
            workoutRepo.observeHistory()
                .catch { e -> Log.e(TAG, "Failed to observe history", e) }
                .collect { _history.value = it }
        }
        viewModelScope.launch {
            combine(
                _settings.filterNotNull().map { it.preferredPlanId }.distinctUntilChanged(),
                _plans
            ) { planId, allPlans ->
                resolveActivePlan(planId, allPlans)
            }.collect { resolved ->
                _activePlan.value = resolved
            }
        }
    }

    internal companion object {
        private const val TAG = "AppViewModel"
        private const val AUDIO_RELEASE_INITIAL_DELAY_MS = 500L
        private const val AUDIO_RELEASE_POLL_MS = 250L
        private const val AUDIO_RELEASE_MAX_WAIT_MS = 10_000L

        fun resolveActivePlan(
            planId: Long,
            allPlans: List<WorkoutPlanEntity>
        ): List<Exercise> {
            if (planId <= 0L) return Workout.DEFAULT_EXERCISES
            val plan = allPlans.firstOrNull { it.id == planId } ?: return Workout.DEFAULT_EXERCISES
            val timings = ExerciseTimingCodec.decode(plan.timingOverrides)
            return ExerciseTimingCodec.apply(
                Workout.fromIds(IdListCodec.decode(plan.exerciseIds)),
                timings
            ).ifEmpty { Workout.DEFAULT_EXERCISES }
        }
    }

    // ------------------------------------------------------------ 训练控制

    private val inProgress: Boolean
        get() = _state.value.phase in setOf(
            WorkoutPhase.PRE_START,
            WorkoutPhase.EXERCISE,
            WorkoutPhase.REST
        )

    fun startWorkout() {
        if (inProgress || collectJob?.isActive == true) return
        collectJob?.cancel()
        audioReleaseJob?.cancel()
        audioReleaseJob = null
        audio?.release()
        audio = null

        val plan = _activePlan.value.ifEmpty { Workout.DEFAULT_EXERCISES }
        val newEngine = WorkoutEngine(plan)
        val app = getApplication<Application>()
        val sessionAudio = AudioEngine(
            trackA = ExoAudioTrack(app),
            trackB = ExoAudioTrack(app),
            halfwaySec = (newEngine.totalDurationSec / 2).coerceAtLeast(1)
        ).apply {
            enabled = _settings.value?.audioEnabled ?: true
        }
        audio = sessionAudio

        engine = newEngine
        _sessionPlan.value = newEngine.exercises
        val sessionStartedAt = System.currentTimeMillis()
        _lastShare.value = null
        newEngine.startSession()
        val initial = newEngine.snapshot()
        _state.value = initial
        sessionBridge.updateNotification(formatWorkoutNotification(initial, newEngine.exercises))
        runCatching {
            ContextCompat.startForegroundService(app, Intent(app, WorkoutService::class.java))
        }.onFailure { e ->
            Log.w(TAG, "Unable to start foreground WorkoutService", e)
        }

        collectJob = viewModelScope.launch {
            var persisted = false
            newEngine.start().collect { tick ->
                _state.value = tick
                sessionAudio.onTick(tick)
                val snap = formatWorkoutNotification(tick, newEngine.exercises)
                if (snap.active) {
                    sessionBridge.updateNotification(snap)
                } else {
                    sessionBridge.clearNotification()
                }
                if (tick.phase == WorkoutPhase.FINISHED && !persisted) {
                    persisted = true
                    if (engine === newEngine) engine = null
                    // 只有全程未被"跳过"跨越动作段才算完整完成,避免连点跳过刷出完整记录
                    scheduleAudioRelease(sessionAudio)
                    persistCompletion(
                        startedAt = sessionStartedAt,
                        tick = tick,
                        plan = newEngine.exercises,
                        completedAll = newEngine.skippedExerciseCount == 0
                    )
                }
            }
        }
    }

    private fun scheduleAudioRelease(target: AudioEngine) {
        audioReleaseJob?.cancel()
        if (!target.enabled) {
            target.release()
            if (audio === target) audio = null
            return
        }
        audioReleaseJob = viewModelScope.launch {
            delay(AUDIO_RELEASE_INITIAL_DELAY_MS)
            var waited = AUDIO_RELEASE_INITIAL_DELAY_MS
            while (waited < AUDIO_RELEASE_MAX_WAIT_MS && target.isActive()) {
                delay(AUDIO_RELEASE_POLL_MS)
                waited += AUDIO_RELEASE_POLL_MS
            }
            target.release()
            if (audio === target) audio = null
        }
    }

    fun pauseWorkout() {
        val current = engine ?: return
        if (!current.isRunning || current.isPaused || current.isFinished) return
        current.pause()
        audio?.stop()
    }

    fun resumeWorkout() {
        val current = engine ?: return
        if (!current.isPaused || current.isFinished) return
        current.resume()
        audio?.announceResume()
    }

    fun togglePause() {
        if (_state.value.isPaused) resumeWorkout() else pauseWorkout()
    }

    /**
     * 取消 / 结束训练。
     *
     * 规则:未跑完整轮的一律丢弃,**不写入训练历史**;
     * 只有自然完成(phase == FINISHED)时才会由 [persistCompletion] 记账。
     */
    fun stopWorkout() {
        collectJob?.cancel()
        collectJob = null
        audioReleaseJob?.cancel()
        audioReleaseJob = null
        engine?.reset()
        engine = null
        audio?.release()
        audio = null
        sessionBridge.clearNotification()
        _sessionPlan.value = null
        _lastShare.value = null
        _state.value = WorkoutState()
    }

    /** 跳过当前动作 / 休息,直接进入下一段。 */
    fun skipPhase() {
        if (!inProgress) return
        val current = engine ?: return
        audio?.stop()
        current.skip()
    }

    override fun onCleared() {
        sessionBridge.registerTogglePauseHandler(null)
        sessionBridge.clearNotification()
        collectJob?.cancel()
        audioReleaseJob?.cancel()
        engine?.reset()
        audio?.release()
        audio = null
        runCatching {
            val app = getApplication<Application>()
            app.stopService(Intent(app, WorkoutService::class.java))
        }
        super.onCleared()
    }

    internal suspend fun persistCompletion(
        startedAt: Long,
        tick: WorkoutState,
        plan: List<Exercise>,
        completedAll: Boolean
    ) {
        withContext(NonCancellable) {
            runCatching {
                workoutRepo.recordCompletion(
                    startedAt = startedAt,
                    duration = tick.totalElapsed,
                    completedAll = completedAll
                )
            }.onFailure { e ->
                Log.e(TAG, "Failed to persist workout completion", e)
            }
        }
        // 已完成的历史写入不因 UI 离开丢失;被取消的旧会话不能再覆盖新会话的卡片。
        currentCoroutineContext().ensureActive()
        val schedule = WorkoutTiming.buildSchedule(plan)
        _lastShare.value = ShareData(
            date = DateFormats.of(startedAt),
            startTime = DateFormats.timeOf(startedAt),
            durationSec = tick.totalElapsed,
            completedAll = completedAll,
            motivation = ShareMotivation.pick(),
            exerciseCount = plan.size,
            blockCount = plan.map { it.blockNo }.distinct().size,
            restCount = schedule.count { it.phase == WorkoutPhase.REST },
            styleSeed = kotlin.random.Random.nextInt(0, 1_000_000)
        )
    }

    // ------------------------------------------------------------ 历史管理

    /** 删除单条训练记录;UI 层负责确认与撤销提示。 */
    fun deleteHistoryRecord(record: WorkoutHistoryEntity) {
        viewModelScope.launch {
            runCatching {
                workoutRepo.deleteRecord(record.id)
            }.onFailure { e ->
                Log.e(TAG, "Failed to delete history record ${record.id}", e)
            }
        }
    }

    /** 撤销删除:按原 id 恢复记录。 */
    fun restoreHistoryRecord(record: WorkoutHistoryEntity) {
        viewModelScope.launch {
            runCatching {
                workoutRepo.restoreRecord(record)
            }.onFailure { e ->
                Log.e(TAG, "Failed to restore history record ${record.id}", e)
            }
        }
    }

    /** 更新训练备注;空白输入按清空处理。 */
    fun updateHistoryNote(id: Long, note: String?) {
        val normalized = note?.trim()?.takeIf { it.isNotEmpty() }
        viewModelScope.launch {
            runCatching {
                workoutRepo.updateNote(id, normalized)
            }.onFailure { e ->
                Log.e(TAG, "Failed to update note for history record $id", e)
            }
        }
    }

    // ------------------------------------------------------------ 设置

    /** 统一兜底:任何设置写入失败只记录日志,不允许因磁盘异常崩溃或静默卡死 UI。 */
    private fun persist(action: suspend () -> Unit) {
        viewModelScope.launch {
            runCatching { action() }.onFailure { e ->
                Log.e(TAG, "Failed to persist settings", e)
            }
        }
    }

    fun setColorTheme(index: Int) = persist { settingsRepo.setColorTheme(index) }

    fun setUseDynamicColor(enabled: Boolean) = persist { settingsRepo.setUseDynamicColor(enabled) }

    fun setVibrationLevel(level: Int) = persist { settingsRepo.setVibrationLevel(level) }

    fun setAudioEnabled(enabled: Boolean) = persist { settingsRepo.setAudioEnabled(enabled) }

    fun setUseDarkTheme(mode: Int) = persist { settingsRepo.setUseDarkTheme(mode) }

    fun completeOnboarding() = persist { settingsRepo.setHasShownOnboarding(true) }

    fun selectPlan(planId: Long) = persist { settingsRepo.setPreferredPlanId(planId) }

    // ------------------------------------------------------------ 计划 CRUD(F14)

    suspend fun loadPlanForEdit(planId: Long): WorkoutPlanEntity? =
        if (planId <= 0L) null else planRepo.getPlan(planId)

    /**
     * 新建或更新计划。
     *
     * 更新走 [PlanRepository.updatePlan] 单条 SQL,避免"改了名字但动作表没换"的半更新状态;
     * 失败时回调 [onError],由编辑器复位保存按钮,不再永久卡在 `isSaving`。
     */
    fun savePlan(
        planId: Long,
        name: String,
        exerciseIds: List<Int>,
        timings: Map<Int, ExerciseTiming> = emptyMap(),
        onSaved: () -> Unit = {},
        onError: (Throwable) -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching {
                if (planId <= 0L) {
                    val newId = planRepo.createPlan(name, exerciseIds, timings)
                    settingsRepo.setPreferredPlanId(newId)
                } else {
                    planRepo.updatePlan(planId, name, exerciseIds, timings)
                }
            }.onSuccess {
                onSaved()
            }.onFailure { e ->
                Log.e(TAG, "Failed to save plan $planId", e)
                onError(e)
            }
        }
    }

    fun deletePlan(planId: Long) {
        viewModelScope.launch {
            runCatching {
                planRepo.deletePlan(planId)
                if (_settings.value?.preferredPlanId == planId) {
                    settingsRepo.setPreferredPlanId(-1L)
                }
            }.onFailure { e ->
                Log.e(TAG, "Failed to delete plan $planId", e)
            }
        }
    }
}
