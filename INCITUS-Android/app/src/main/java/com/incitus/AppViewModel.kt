package com.incitus

import android.app.Application
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.incitus.data.datastore.SettingsData
import com.incitus.data.db.WorkoutHistoryEntity
import com.incitus.data.db.WorkoutPlanEntity
import com.incitus.data.repo.DateFormats
import com.incitus.data.repo.IdListCodec
import com.incitus.domain.AudioEngine
import com.incitus.domain.Exercise
import com.incitus.domain.ExoAudioTrack
import com.incitus.domain.ShareData
import com.incitus.domain.ShareMotivation
import com.incitus.domain.Workout
import com.incitus.domain.WorkoutEngine
import com.incitus.domain.WorkoutPhase
import com.incitus.domain.WorkoutState
import com.incitus.domain.WorkoutTiming
import com.incitus.service.WorkoutService
import com.incitus.service.formatWorkoutNotification
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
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
class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as IncitusApp).container
    private val settingsRepo = container.settingsRepository
    private val planRepo = container.planRepository
    private val workoutRepo = container.workoutRepository
    private val sessionBridge = container.workoutSessionBridge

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
    private var sessionStartedAt: Long = 0L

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
            return Workout.fromIds(IdListCodec.decode(plan.exerciseIds))
                .ifEmpty { Workout.DEFAULT_EXERCISES }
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
        sessionStartedAt = System.currentTimeMillis()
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
                    persistCompletion(tick, newEngine.exercises)
                    scheduleAudioRelease(sessionAudio)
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

    private suspend fun persistCompletion(tick: WorkoutState, plan: List<Exercise>) {
        withContext(NonCancellable) {
            runCatching {
                workoutRepo.recordCompletion(
                    startedAt = sessionStartedAt,
                    duration = tick.totalElapsed,
                    completedAll = true
                )
            }.onFailure { e ->
                Log.e(TAG, "Failed to persist workout completion", e)
            }
        }
        val schedule = WorkoutTiming.buildSchedule(plan)
        _lastShare.value = ShareData(
            date = DateFormats.of(sessionStartedAt),
            startTime = DateFormats.timeOf(sessionStartedAt),
            durationSec = tick.totalElapsed,
            completedAll = true,
            motivation = ShareMotivation.pick(),
            exerciseCount = plan.size,
            blockCount = plan.map { it.blockNo }.distinct().size,
            restCount = schedule.count { it.phase == WorkoutPhase.REST },
            styleSeed = kotlin.random.Random.nextInt(0, 1_000_000)
        )
    }

    // ------------------------------------------------------------ 设置

    fun setColorTheme(index: Int) = viewModelScope.launch { settingsRepo.setColorTheme(index) }

    fun setUseDynamicColor(enabled: Boolean) =
        viewModelScope.launch { settingsRepo.setUseDynamicColor(enabled) }

    fun setVibrationLevel(level: Int) =
        viewModelScope.launch { settingsRepo.setVibrationLevel(level) }

    fun setAudioEnabled(enabled: Boolean) =
        viewModelScope.launch { settingsRepo.setAudioEnabled(enabled) }

    fun setUseDarkTheme(mode: Int) = viewModelScope.launch { settingsRepo.setUseDarkTheme(mode) }

    fun completeOnboarding() =
        viewModelScope.launch { settingsRepo.setHasShownOnboarding(true) }

    fun selectPlan(planId: Long) = viewModelScope.launch { settingsRepo.setPreferredPlanId(planId) }

    // ------------------------------------------------------------ 计划 CRUD(F14)

    suspend fun loadPlanForEdit(planId: Long): WorkoutPlanEntity? =
        if (planId <= 0L) null else planRepo.getPlan(planId)

    fun createPlan(name: String, exerciseIds: List<Int>, onCreated: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val newId = planRepo.createPlan(name, exerciseIds)
            settingsRepo.setPreferredPlanId(newId)
            onCreated(newId)
        }
    }

    fun savePlan(planId: Long, name: String, exerciseIds: List<Int>, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            if (planId <= 0L) {
                val newId = planRepo.createPlan(name, exerciseIds)
                settingsRepo.setPreferredPlanId(newId)
            } else {
                planRepo.renamePlan(planId, name)
                planRepo.updateExercises(planId, exerciseIds)
            }
            onSaved()
        }
    }

    fun deletePlan(planId: Long) {
        viewModelScope.launch {
            planRepo.deletePlan(planId)
            if (_settings.value?.preferredPlanId == planId) {
                settingsRepo.setPreferredPlanId(-1L)
            }
        }
    }
}
