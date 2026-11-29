package com.incitus

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.incitus.data.datastore.SettingsData
import com.incitus.domain.WorkoutPhase
import com.incitus.service.WorkoutService
import com.incitus.ui.HistoryDetailScreen
import com.incitus.ui.HistoryScreen
import com.incitus.ui.OnboardingScreen
import com.incitus.ui.PlanEditorRoute
import com.incitus.ui.PlanListScreen
import com.incitus.ui.SettingsScreen
import com.incitus.ui.ShareCardScreen
import com.incitus.ui.WorkoutScreen
import com.incitus.ui.theme.IncitusTheme
import com.incitus.ui.theme.LocalIncitusPalette
import com.incitus.ui.theme.LocalIsDarkTheme

class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* 拒绝也可用,只是没有常驻通知 */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)

        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val systemDark = androidx.compose.foundation.isSystemInDarkTheme()

            val loaded = settings
            if (loaded == null) {
                // DataStore 首帧加载占位,避免引导页闪一下与深色模式闪白
                Surface(
                    color = if (systemDark) Color(0xFF151413) else Color(0xFFF5F3F0),
                    modifier = Modifier.fillMaxSize()
                ) {}
            } else {
                val dark = loaded.resolveDark(systemDark)
                // 应用内强制深/浅色时,系统栏图标也要跟着走,否则状态栏会看不清
                LaunchedEffect(dark) {
                    enableEdgeToEdge(
                        statusBarStyle = if (dark) {
                            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(
                                android.graphics.Color.TRANSPARENT,
                                android.graphics.Color.TRANSPARENT
                            )
                        },
                        navigationBarStyle = if (dark) {
                            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(
                                android.graphics.Color.TRANSPARENT,
                                android.graphics.Color.TRANSPARENT
                            )
                        }
                    )
                }
                IncitusTheme(
                    darkTheme = dark,
                    dynamicColor = loaded.useDynamicColor,
                    paletteIndex = loaded.colorTheme
                ) {
                    IncitusRoot(
                        vm = vm,
                        settings = loaded,
                        onRequestNotificationPermission = ::requestNotificationPermission
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == WorkoutService.ACTION_TOGGLE_PAUSE) {
            vm.togglePause()
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

private data class TabItem(val label: String, val icon: ImageVector)

private val tabs = listOf(
    TabItem("训练", Icons.Filled.PlayArrow),
    TabItem("历史", Icons.Filled.DateRange),
    TabItem("计划", Icons.AutoMirrored.Filled.List),
    TabItem("设置", Icons.Filled.Settings)
)

@Composable
private fun IncitusRoot(
    vm: AppViewModel,
    settings: SettingsData,
    onRequestNotificationPermission: () -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val plans by vm.plans.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val activePlan by vm.activePlan.collectAsStateWithLifecycle()
    val sessionPlan by vm.sessionPlan.collectAsStateWithLifecycle()
    val lastShare by vm.lastShare.collectAsStateWithLifecycle()
    val displayPlan = sessionPlan ?: activePlan

    val palette = LocalIncitusPalette.current
    val isDark = LocalIsDarkTheme.current

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showOnboarding by rememberSaveable { mutableStateOf(!settings.hasShownOnboarding) }
    var editorPlanId by rememberSaveable { mutableStateOf<Long?>(null) }
    var detailDate by rememberSaveable { mutableStateOf<String?>(null) }
    var showShare by rememberSaveable { mutableStateOf(false) }
    var lastAutoShownShareSeed by rememberSaveable { mutableStateOf<Int?>(null) }

    // 仅在首次引导结束后再请求通知权限，避免系统权限弹窗压在引导页上
    LaunchedEffect(showOnboarding) {
        if (!showOnboarding) {
            onRequestNotificationPermission()
        }
    }

    // 仅"进行中"才算占用全屏、屏幕常亮与前台服务;FINISHED 后恢复底部导航,让用户能离开
    val workoutRunning = state.phase == WorkoutPhase.PRE_START ||
        state.phase == WorkoutPhase.EXERCISE ||
        state.phase == WorkoutPhase.REST
    val latestRunning by rememberUpdatedState(workoutRunning)

    val view = LocalView.current
    DisposableEffect(workoutRunning) {
        view.keepScreenOn = workoutRunning
        onDispose { view.keepScreenOn = false }
    }

    // 整轮跑完后自动生成并弹出分享卡片(每个会话/seed 仅自动弹出一次，重建不重复打开)
    LaunchedEffect(state.phase, lastShare) {
        val share = lastShare
        if (state.phase == WorkoutPhase.FINISHED && share != null &&
            lastAutoShownShareSeed != share.styleSeed
        ) {
            lastAutoShownShareSeed = share.styleSeed
            showShare = true
        }
    }

    val planName = remember(settings.preferredPlanId, plans) {
        if (settings.preferredPlanId <= 0L) {
            "内置默认计划"
        } else {
            plans.firstOrNull { it.id == settings.preferredPlanId }?.planName ?: "内置默认计划"
        }
    }

    // ---------------- 前台服务生命周期 ----------------
    val context = LocalContext.current
    var service by remember { mutableStateOf<WorkoutService?>(null) }

    DisposableEffect(workoutRunning) {
        if (!workoutRunning) {
            return@DisposableEffect onDispose {}
        }
        val intent = Intent(context, WorkoutService::class.java)
        runCatching { ContextCompat.startForegroundService(context, intent) }
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                service = (binder as? WorkoutService.LocalBinder)?.service
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                service = null
            }
        }
        val bound = runCatching {
            context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        }.getOrDefault(false)

        onDispose {
            if (bound) runCatching { context.unbindService(connection) }
            // Activity 因配置变更重建时 workoutRunning 仍为 true，保持前台服务存活，避免被意外停止
            if (!latestRunning) {
                service?.finish()
                runCatching { context.stopService(intent) }
            }
            service = null
        }
    }

    LaunchedEffect(state, service, workoutRunning, displayPlan) {
        if (!workoutRunning) return@LaunchedEffect
        val svc = service ?: return@LaunchedEffect
        val title = when (state.phase) {
            WorkoutPhase.REST -> "休息 ${state.remainingInPhase}s"
            WorkoutPhase.PRE_START -> "准备开始"
            else -> state.currentExercise.chineseName
        }
        val text = when (state.phase) {
            WorkoutPhase.REST -> {
                val next = displayPlan.getOrNull(state.currentExerciseIndex + 1)
                if (next != null) "下一个:${next.chineseName}" else "即将进入下一个动作"
            }
            WorkoutPhase.PRE_START -> "第一个动作:${displayPlan.firstOrNull()?.chineseName ?: ""}"
            else -> "剩余 ${state.remainingInPhase}s · Block ${state.currentBlock}"
        }
        svc.update(title, text, state.isPaused)
    }

    // ---------------- 主体 ----------------
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) {
                when (tab) {
                    0 -> WorkoutScreen(
                        state = state,
                        plan = displayPlan,
                        planName = planName,
                        palette = palette,
                        isDark = isDark,
                        vibrationLevel = settings.vibrationLevel,
                        onStart = { vm.startWorkout() },
                        onPause = { vm.pauseWorkout() },
                        onResume = { vm.resumeWorkout() },
                        onSkip = { vm.skipPhase() },
                        onStop = { vm.stopWorkout() },
                        onShare = { showShare = true }
                    )

                    1 -> HistoryScreen(
                        history = history,
                        onOpenDetail = { detailDate = it }
                    )

                    2 -> PlanListScreen(
                        plans = plans,
                        preferredPlanId = settings.preferredPlanId,
                        onSelectPlan = { vm.selectPlan(it) },
                        onEditPlan = { editorPlanId = it },
                        onCreatePlan = { editorPlanId = -1L },
                        onDeletePlan = { vm.deletePlan(it) }
                    )

                    else -> SettingsScreen(
                        settings = settings,
                        onColorTheme = { vm.setColorTheme(it) },
                        onDarkTheme = { vm.setUseDarkTheme(it) },
                        onVibration = { vm.setVibrationLevel(it) },
                        onAudio = { vm.setAudioEnabled(it) },
                        onDynamicColor = { vm.setUseDynamicColor(it) }
                    )
                }
            }

            if (!workoutRunning) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    tabs.forEachIndexed { index, item ->
                        NavigationBarItem(
                            selected = tab == index,
                            onClick = { tab = index },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                indicatorColor = palette.work(isDark).copy(alpha = 0.16f),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }

        if (showOnboarding) {
            OnboardingScreen(
                onFinish = {
                    vm.completeOnboarding()
                    showOnboarding = false
                }
            )
        }

        editorPlanId?.let { planId ->
            PlanEditorRoute(
                vm = vm,
                planId = planId,
                onBack = { editorPlanId = null }
            )
        }

        detailDate?.let { date ->
            HistoryDetailScreen(
                date = date,
                records = history,
                onBack = { detailDate = null }
            )
        }

        if (showShare) {
            val data = lastShare
            if (data != null) {
                ShareCardScreen(
                    data = data,
                    palette = palette,
                    isDark = isDark,
                    onClose = { showShare = false }
                )
            } else {
                LaunchedEffect(Unit) { showShare = false }
            }
        }
    }
}
