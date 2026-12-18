package com.incitus.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.incitus.domain.Exercise
import com.incitus.domain.WorkoutPhase
import com.incitus.domain.WorkoutState
import com.incitus.domain.WorkoutTiming
import com.incitus.ui.components.ExerciseImage
import com.incitus.ui.components.ExerciseVideo
import com.incitus.ui.components.Haptics
import com.incitus.ui.components.IncitusMark
import com.incitus.ui.components.PauseGlyph
import com.incitus.ui.theme.CountdownTextStyle
import com.incitus.ui.theme.IncitusPalette
import com.incitus.ui.theme.blend
import com.incitus.ui.theme.contentOn
import com.incitus.ui.theme.contentOnGradient
import com.incitus.ui.theme.phaseGradientStops
import com.incitus.ui.theme.softContentOn
import com.incitus.ui.theme.tintAwayFrom

/** Calm session overview; an active workout keeps its full-screen phase colors. */
@Composable
fun WorkoutScreen(
    state: WorkoutState,
    plan: List<Exercise>,
    planName: String,
    palette: IncitusPalette,
    isDark: Boolean,
    vibrationLevel: Int,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onSkip: () -> Unit,
    onStop: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val phaseColor = when (state.phase) {
        WorkoutPhase.REST -> palette.restBackground(isDark)
        else -> palette.workBackground(isDark)
    }
    val bg by animateColorAsState(
        targetValue = phaseColor,
        animationSpec = tween(durationMillis = 420),
        label = "phaseBackground"
    )
    // 渐变停靠点与前景色必须一起推导:前景要在**最差的那个停靠点**上仍然可读,
    // 否则文字落在渐变暗端时会跌破 WCAG AA(实测最低仅 2.07:1)。
    val gradientStops = remember(bg, isDark) { phaseGradientStops(bg, isDark) }
    val contentColor = remember(gradientStops) { contentOnGradient(gradientStops) }
    val backgroundBrush = remember(gradientStops) {
        Brush.verticalGradient(colors = gradientStops)
    }

    // 换边动作第 15s:震动 + 卡片闪烁(无语音)。
    // 以动作索引去重:即使某一帧 state 被系统调度丢弃,只要 2s 窗口内收到任意一帧,
    // 震动仍会补发且只发一次,避免"漏帧即永久丢失"。
    var vibratedExerciseIndex by remember { mutableIntStateOf(-1) }
    LaunchedEffect(state.phase, state.currentExerciseIndex, state.sideSwitchFlashing) {
        if (state.sideSwitchFlashing && vibratedExerciseIndex != state.currentExerciseIndex) {
            vibratedExerciseIndex = state.currentExerciseIndex
            Haptics.sideSwitch(context, vibrationLevel)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (state.phase == WorkoutPhase.IDLE) {
            IdleContent(
                plan = plan,
                planName = planName,
                onStart = onStart
            )
        } else {
            Box(Modifier.fillMaxSize().background(backgroundBrush)) {
                ActiveContent(
                    state = state,
                    plan = plan,
                    contentColor = contentColor,
                    gradientStops = gradientStops,
                    onPause = onPause,
                    onResume = onResume,
                    onSkip = onSkip,
                    onStop = onStop,
                    onShare = onShare
                )
            }
        }
    }
}

// ------------------------------------------------------------------ 空闲态

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IdleContent(
    plan: List<Exercise>,
    planName: String,
    onStart: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val schedule = remember(plan) {
        if (plan.isEmpty()) emptyList() else WorkoutTiming.buildSchedule(plan)
    }
    val totalSec = schedule.lastOrNull()?.endSec ?: 0
    val blockCount = remember(plan) { plan.map { it.blockNo }.distinct().size }
    val preStartSec = remember(schedule) {
        schedule.firstOrNull { it.phase == WorkoutPhase.PRE_START }?.durationSec ?: 0
    }
    val structureLabel = remember(schedule, preStartSec) {
        val exerciseSecs = schedule.filter { it.phase == WorkoutPhase.EXERCISE }
            .map { it.durationSec }.distinct()
        val work = if (exerciseSecs.size == 1) "${exerciseSecs.first()} 秒训练" else "按计划训练"
        val shortRests = schedule.filter { it.phase == WorkoutPhase.REST && !it.isBlockRest }
        val blockRests = schedule.filter { it.isBlockRest }
        buildList {
            add("${preStartSec} 秒准备")
            add(work)
            if (shortRests.isNotEmpty()) add("${shortRests.size} 次 ${shortRests.first().durationSec} 秒间歇")
            if (blockRests.isNotEmpty()) add("${blockRests.size} 次 ${blockRests.first().durationSec} 秒组间休息")
        }.joinToString(" · ")
    }
    val heroBackground = if (com.incitus.ui.theme.LocalIsDarkTheme.current) {
        colors.surfaceContainerHigh
    } else colors.onBackground
    val heroForeground = contentOn(heroBackground)
    val heroMuted = remember(heroBackground) {
        softContentOn(heroForeground, listOf(heroBackground), preferBlend = 0.32f)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .padding(horizontal = 24.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
        ) {
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IncitusMark(Modifier.size(34.dp), boltColor = com.incitus.ui.theme.LocalIncitusPalette.current.workColorDark)
                Spacer(Modifier.width(6.dp))
                Text(
                    "INCITUS",
                    color = colors.onBackground,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 3.sp,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text("离线 · 无广告", color = colors.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.weight(0.7f))
            }
            Spacer(Modifier.height(26.dp))
            Text(
                "专注当下，\n即刻开练。",
                color = colors.onBackground,
                fontSize = 34.sp,
                lineHeight = 45.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-1).sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "高强度间歇 · 杠铃片训练",
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(24.dp))
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = heroBackground,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box {
                    Canvas(Modifier.matchParentSize()) {
                        val center = Offset(size.width * 1.03f, size.height * 0.16f)
                        listOf(0.32f, 0.52f, 0.72f).forEach { scale ->
                            drawCircle(
                                color = heroForeground.copy(alpha = 0.07f),
                                radius = size.width * scale,
                                center = center,
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }
                    }
                    Column(Modifier.padding(24.dp)) {
                        Text(
                            "本次训练 · $planName",
                            color = heroMuted,
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        )
                        Spacer(Modifier.height(8.dp))
                        SessionDuration(WorkoutTiming.formatDuration(totalSec), heroForeground)
                        Spacer(Modifier.height(16.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(28.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SessionMetric("${plan.size}", "个动作", heroForeground, heroMuted)
                            SessionMetric("$blockCount", "组训练", heroForeground, heroMuted)
                        }
                    }
                }
            }
            plan.firstOrNull()?.let { first ->
                Spacer(Modifier.height(16.dp))
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(shape = RoundedCornerShape(16.dp), color = Color.White) {
                            ExerciseImage(first, Modifier.size(70.dp).padding(4.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("首个动作", color = colors.onSurfaceVariant, fontSize = 11.sp)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                first.chineseName,
                                color = colors.onSurface,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Text("训练节奏", color = colors.onBackground, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(structureLabel, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            Text(
                "换边动作第 15 秒，以闪烁和震动提醒。",
                color = colors.onSurfaceVariant,
                fontSize = 11.sp,
                lineHeight = 18.sp
            )
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(16.dp))
        PrimaryAction(
            label = "开始训练",
            contentColor = colors.primary,
            enabled = plan.isNotEmpty(),
            onClick = onStart
        )
        Spacer(Modifier.height(18.dp))
    }
}

/** Keep the complete duration readable on narrow screens and at large system font scales. */
@Composable
private fun SessionDuration(text: String, color: Color) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = TextStyle(
        fontSize = 58.sp,
        lineHeight = 66.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-2.5).sp,
        fontFeatureSettings = "tnum"
    )
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = with(density) { maxWidth.toPx() }
        val fittedStyle = remember(text, width, density, measurer) {
            fun atSize(sp: Float) = style.copy(
                fontSize = sp.sp,
                lineHeight = (sp * 1.2f).sp,
                letterSpacing = (-2.5f * sp / 58f).sp
            )
            // Android can scale sp nonlinearly; a proportional estimate is not sufficient.
            val preferred = atSize(58f)
            if (measurer.measure(text, preferred, softWrap = false).size.width <= width - 1f) {
                preferred
            } else {
                var low = 1f
                var high = 58f
                repeat(12) {
                    val mid = (low + high) / 2f
                    val measuredWidth = measurer.measure(text, atSize(mid), softWrap = false).size.width
                    if (measuredWidth <= width - 1f) low = mid else high = mid
                }
                atSize(low)
            }
        }
        Text(
            text = text,
            color = color,
            style = fittedStyle,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun SessionMetric(value: String, label: String, foreground: Color, muted: Color) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(value, color = foreground, fontSize = 23.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.width(6.dp))
        Text(label, color = muted, fontSize = 11.sp, modifier = Modifier.padding(bottom = 3.dp))
    }
}

// ------------------------------------------------------------------ 训练态

@Composable
private fun ActiveContent(
    state: WorkoutState,
    plan: List<Exercise>,
    contentColor: Color,
    gradientStops: List<Color>,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onSkip: () -> Unit,
    onStop: () -> Unit,
    onShare: () -> Unit
) {
    val isRest = state.phase == WorkoutPhase.REST
    val isFinished = state.phase == WorkoutPhase.FINISHED
    var showStopConfirm by rememberSaveable { mutableStateOf(false) }

    // 与空闲态同源:次要文字显式混色并夹取安全幅度。
    val mutedColor = remember(contentColor, gradientStops) {
        softContentOn(contentColor, gradientStops, preferBlend = 0.38f)
    }

    BackHandler(enabled = !isFinished) { showStopConfirm = true }
    BackHandler(enabled = isFinished) { onStop() }

    // 休息时提前展示下一个动作,降低认知负荷
    val displayExercise = remember(state.phase, state.currentExerciseIndex, plan) {
        if (isRest) plan.getOrElse(state.currentExerciseIndex + 1) { state.currentExercise }
        else state.currentExercise
    }

    val totalSec = remember(plan) { WorkoutTiming.totalDurationSec(plan) }
    val progress = if (totalSec <= 0) 0f else (state.totalElapsed.toFloat() / totalSec).coerceIn(0f, 1f)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // 横屏(含折叠屏展开态)走左右双栏;竖屏走单列,内容超长时可滚动,
        // 避免大字号 / 小屏下底部控制按钮被裁掉而无法点击。
        val landscape = maxWidth > maxHeight
        val density = LocalDensity.current
        val countdownSize = if (landscape) {
            64.sp
        } else {
            // 用物理尺寸上限而非纯 sp:系统字号放大时倒计时仍能完整落在屏幕内
            val rawSp = with(density) { (maxHeight * 0.13f).toSp().value }
            rawSp.coerceIn(56f, 110f).sp
        }

        val body = WorkoutBody(
            state = state,
            displayExercise = displayExercise,
            isRest = isRest,
            isFinished = isFinished,
            totalSec = totalSec,
            progress = progress,
            contentColor = contentColor,
            mutedColor = mutedColor,
            bottomBackground = gradientStops.last(),
            countdownSize = countdownSize
        )
        val actions = WorkoutActions(
            onPause = onPause,
            onResume = onResume,
            onSkip = onSkip,
            onRequestStop = { showStopConfirm = true },
            onStop = onStop,
            onShare = onShare
        )

        if (landscape) {
            LandscapeWorkout(body = body, actions = actions, modifier = Modifier.fillMaxSize())
        } else {
            PortraitWorkout(body = body, actions = actions, maxHeight = maxHeight)
        }
    }

    if (showStopConfirm) {
        AlertDialog(
            onDismissRequest = { showStopConfirm = false },
            title = { Text("放弃本次训练?") },
            text = {
                Text("已训练 ${WorkoutTiming.formatDuration(state.totalElapsed)},放弃后本次不会计入训练历史。")
            },
            confirmButton = {
                TextButton(onClick = {
                    showStopConfirm = false
                    onStop()
                }) { Text("放弃") }
            },
            dismissButton = {
                TextButton(onClick = { showStopConfirm = false }) { Text("继续训练") }
            }
        )
    }
}

/** 训练态渲染所需的只读数据,避免竖屏 / 横屏两套布局重复取值。 */
private data class WorkoutBody(
    val state: WorkoutState,
    val displayExercise: Exercise,
    val isRest: Boolean,
    val isFinished: Boolean,
    val totalSec: Int,
    val progress: Float,
    val contentColor: Color,
    /** 次要文字色:已按渐变最差背景夹取到 AA 安全幅度。 */
    val mutedColor: Color,
    /** 渐变最末停靠点(屏幕底部),容器底纹以它为基准反向偏移。 */
    val bottomBackground: Color,
    val countdownSize: TextUnit
)

/** 训练态回调集合。`onRequestStop` 打开确认弹窗,`onStop` 才是真正放弃。 */
private class WorkoutActions(
    val onPause: () -> Unit,
    val onResume: () -> Unit,
    val onSkip: () -> Unit,
    val onRequestStop: () -> Unit,
    val onStop: () -> Unit,
    val onShare: () -> Unit
)

@Composable
private fun PortraitWorkout(
    body: WorkoutBody,
    actions: WorkoutActions,
    maxHeight: Dp
) {
    val dense = maxHeight < 700.dp
    val imageHeight = (maxHeight * if (dense) 0.24f else 0.33f).coerceIn(110.dp, 320.dp)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp)
    ) {
        Spacer(Modifier.height(if (dense) 8.dp else 12.dp))
        WorkoutTopBar(body)
        Spacer(Modifier.height(if (dense) 8.dp else 12.dp))
        WorkoutProgressBar(body.progress, body.contentColor, body.bottomBackground)
        Spacer(Modifier.height(if (dense) 10.dp else 18.dp))
        ExerciseCard(
            body = body,
            modifier = Modifier
                .fillMaxWidth()
                .height(imageHeight)
        )
        Spacer(Modifier.height(if (dense) 10.dp else 16.dp))
        ExerciseNameBlock(body, compact = false)
        Spacer(Modifier.height(6.dp))
        CountdownBlock(body)
        PhaseHintBlock(body)
        Spacer(Modifier.height(if (dense) 10.dp else 14.dp))
        WorkoutControls(body, actions)
        Spacer(Modifier.height(22.dp))
    }
}

@Composable
private fun LandscapeWorkout(
    body: WorkoutBody,
    actions: WorkoutActions,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ExerciseCard(
            body = body,
            modifier = Modifier
                .weight(0.92f)
                .fillMaxHeight()
        )
        Column(
            modifier = Modifier
                .weight(1.08f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.fillMaxWidth()) {
                WorkoutTopBar(body)
                Spacer(Modifier.height(6.dp))
                WorkoutProgressBar(body.progress, body.contentColor, body.bottomBackground)
                Spacer(Modifier.height(10.dp))
                ExerciseNameBlock(body, compact = true)
                Spacer(Modifier.height(2.dp))
                CountdownBlock(body)
                PhaseHintBlock(body)
            }
            Column(Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(10.dp))
                WorkoutControls(body, actions)
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun WorkoutTopBar(body: WorkoutBody) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BlockChip(
            text = if (body.isRest) "REST" else "BLOCK ${body.state.currentBlock}",
            contentColor = body.contentColor,
            background = body.bottomBackground
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = "${WorkoutTiming.formatDuration(body.state.totalElapsed)} / " +
                WorkoutTiming.formatDuration(body.totalSec),
            color = body.mutedColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun WorkoutProgressBar(progress: Float, contentColor: Color, background: Color) {
    LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier
            .fillMaxWidth()
            .height(5.dp),
        color = contentColor,
        trackColor = blend(background, contentColor, 0.22f),
        strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {}
    )
}

@Composable
private fun ExerciseCard(body: WorkoutBody, modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color.White,
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxSize()
        ) {
            ExerciseVideo(
                exercise = body.displayExercise,
                phase = body.state.phase,
                isPaused = body.state.isPaused,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                contentDescription = "${body.displayExercise.chineseName} 动作示范"
            )
        }

        val flashAlpha by animateFloatAsState(
            targetValue = if (body.state.sideSwitchFlashing) 1f else 0f,
            animationSpec = tween(durationMillis = 180),
            label = "sideSwitchFlash"
        )
        if (flashAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(14.dp)
                    .background(
                        color = Color(0xFFFFC400).copy(alpha = 0.95f * flashAlpha),
                        shape = RoundedCornerShape(50)
                    )
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(
                    text = "换边",
                    color = Color(0xFF1A171C),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ExerciseNameBlock(body: WorkoutBody, compact: Boolean) {
    val nameSize = when {
        compact -> if (body.isRest) 18.sp else 22.sp
        body.isRest -> 22.sp
        else -> 30.sp
    }
    Text(
        text = if (body.isRest) "下一个:${body.displayExercise.chineseName}" else body.displayExercise.chineseName,
        color = body.contentColor,
        fontSize = nameSize,
        lineHeight = if (compact) 26.sp else 36.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(4.dp))
    Text(
        text = body.displayExercise.englishName.uppercase(),
        color = body.mutedColor,
        fontSize = 11.sp,
        letterSpacing = 1.6.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun CountdownBlock(body: WorkoutBody) {
    val text = if (body.isFinished) "完成" else body.state.remainingInPhase.toString().padStart(2, '0')
    val description = if (body.isFinished) "训练已完成" else "剩余 ${body.state.remainingInPhase} 秒"
    Text(
        text = text,
        style = if (body.isFinished) {
            CountdownTextStyle.copy(fontSize = 64.sp, lineHeight = 70.sp)
        } else {
            CountdownTextStyle.copy(
                fontSize = body.countdownSize,
                lineHeight = body.countdownSize * 1.05f
            )
        },
        color = body.contentColor,
        maxLines = 1,
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = description },
        textAlign = TextAlign.Center
    )
}

@Composable
private fun PhaseHintBlock(body: WorkoutBody) {
    val hint = if (body.state.isPaused && !body.isFinished) {
        "已暂停 · 点击中间按钮继续"
    } else {
        phaseHint(body.state, body.displayExercise)
    }
    Text(
        text = hint,
        // 暂停提示属于状态信息,用主前景色强调;常规提示走安全次要色。
        color = if (body.state.isPaused && !body.isFinished) body.contentColor else body.mutedColor,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 38.dp)
    )
}

@Composable
private fun WorkoutControls(body: WorkoutBody, actions: WorkoutActions) {
    if (body.isFinished) {
        FinishedControls(
            contentColor = body.contentColor,
            background = body.bottomBackground,
            onShare = actions.onShare,
            onStop = actions.onStop
        )
        return
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = if (maxWidth >= 286.dp) 26.dp else 8.dp
        val actionSize = ((maxWidth - gap * 2) / 3).coerceIn(48.dp, 78.dp)
        val controls: @Composable () -> Unit = {
            SecondaryAction(
                label = "跳过",
                contentColor = body.contentColor,
                background = body.bottomBackground,
                onClick = actions.onSkip,
                width = actionSize
            )
            CircleAction(
                onClick = { if (body.state.isPaused) actions.onResume() else actions.onPause() },
                container = body.contentColor,
                content = contentColorFor(bg = body.contentColor),
                description = if (body.state.isPaused) "继续训练" else "暂停训练",
                diameter = actionSize
            ) {
                if (body.state.isPaused) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(34.dp)
                    )
                } else {
                    PauseGlyph(color = contentColorFor(bg = body.contentColor), size = 30.dp)
                }
            }
            SecondaryAction(
                label = "取消",
                contentColor = body.contentColor,
                background = body.bottomBackground,
                onClick = actions.onRequestStop,
                width = actionSize
            )
        }

        if (maxWidth < 160.dp) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) { controls() }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) { controls() }
        }
    }
}

@Composable
private fun phaseHint(state: WorkoutState, exercise: Exercise): String = when (state.phase) {
    WorkoutPhase.PRE_START -> "准备开始,调整呼吸"
    WorkoutPhase.EXERCISE -> exercise.tipText
    WorkoutPhase.REST -> if (state.phaseDurationSec >= 30) "Block 间休息,充分恢复" else "调整呼吸,准备下一个动作"
    WorkoutPhase.FINISHED -> "今天表现出色,记得补水"
    WorkoutPhase.IDLE -> ""
}

@Composable
private fun BlockChip(text: String, contentColor: Color, background: Color) {
    Box(
        modifier = Modifier
            .background(tintAwayFrom(background, contentColor, 0.14f), RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            color = contentColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp
        )
    }
}

@Composable
private fun FinishedControls(
    contentColor: Color,
    background: Color,
    onShare: () -> Unit,
    onStop: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            onClick = onShare,
            shape = RoundedCornerShape(18.dp),
            color = contentColor,
            contentColor = contentColorFor(bg = contentColor),
            modifier = Modifier
                .weight(1f)
                .height(54.dp)
                .semantics { contentDescription = "生成并分享训练卡片" }
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("分享卡片", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Surface(
            onClick = onStop,
            shape = RoundedCornerShape(18.dp),
            color = tintAwayFrom(background, contentColor, 0.16f),
            contentColor = contentColor,
            modifier = Modifier
                .weight(1f)
                .height(54.dp)
                .semantics { contentDescription = "重新开始训练" }
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("重新开始", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun CircleAction(
    onClick: () -> Unit,
    container: Color,
    content: Color,
    description: String,
    diameter: Dp = 78.dp,
    contentBlock: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = container,
        contentColor = content,
        shadowElevation = 6.dp,
        modifier = Modifier
            .size(diameter)
            .semantics { contentDescription = description }
    ) {
        Box(contentAlignment = Alignment.Center) {
            contentBlock()
        }
    }
}

@Composable
private fun SecondaryAction(
    label: String,
    contentColor: Color,
    background: Color,
    onClick: () -> Unit,
    enabled: Boolean = true,
    width: Dp = 78.dp
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        color = tintAwayFrom(background, contentColor, 0.18f),
        contentColor = if (enabled) contentColor else contentColor.copy(alpha = 0.55f),
        modifier = Modifier
            .height(46.dp)
            .width(width)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun PrimaryAction(
    label: String,
    contentColor: Color,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(20.dp),
        color = contentColor,
        contentColor = contentColorFor(bg = contentColor),
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .semantics { contentDescription = label }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 17.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                text = label,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** 与 [contentOn] 相反:给定前景色反推可读的容器文字色。 */
private fun contentColorFor(bg: Color): Color = contentOn(bg)
