package com.incitus.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.incitus.domain.Exercise
import com.incitus.domain.WorkoutPhase
import com.incitus.domain.WorkoutState
import com.incitus.domain.WorkoutTiming
import com.incitus.ui.components.ExerciseImage
import com.incitus.ui.components.Haptics
import com.incitus.ui.components.PauseGlyph
import com.incitus.ui.theme.CountdownTextStyle
import com.incitus.ui.theme.IncitusPalette
import com.incitus.ui.theme.contentOn
import com.incitus.ui.theme.deepen
import com.incitus.ui.theme.lighten

/**
 * 训练主屏(§10.3)。全屏、无 TopAppBar,相位色铺满背景。
 */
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
    val contentColor = contentOn(bg)
    val backgroundBrush = remember(bg) {
        Brush.verticalGradient(
            colors = listOf(bg.lighten(0.05f), bg, bg.deepen(0.26f))
        )
    }

    // 换边动作第 15s:震动 + 卡片闪烁(无语音)
    LaunchedEffect(state.sideSwitchFlashing) {
        if (state.sideSwitchFlashing) {
            Haptics.sideSwitch(context, vibrationLevel)
        }
    }

    Box(modifier = modifier.fillMaxSize().background(backgroundBrush)) {
        if (state.phase == WorkoutPhase.IDLE) {
            IdleContent(
                plan = plan,
                planName = planName,
                palette = palette,
                isDark = isDark,
                contentColor = contentColor,
                onStart = onStart
            )
        } else {
            ActiveContent(
                state = state,
                plan = plan,
                contentColor = contentColor,
                onPause = onPause,
                onResume = onResume,
                onSkip = onSkip,
                onStop = onStop,
                onShare = onShare
            )
        }
    }
}

// ------------------------------------------------------------------ 空闲态

@Composable
private fun IdleContent(
    plan: List<Exercise>,
    planName: String,
    palette: IncitusPalette,
    isDark: Boolean,
    contentColor: Color,
    onStart: () -> Unit
) {
    val totalSec = WorkoutTiming.totalDurationSec(plan)
    val schedule = remember(plan) { WorkoutTiming.buildSchedule(plan) }
    val shortRests = schedule.count { it.phase == WorkoutPhase.REST && !it.isBlockRest }
    val blockRests = schedule.count { it.isBlockRest }
    val blockCount = remember(plan) { plan.map { it.blockNo }.distinct().size }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = maxHeight)
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(28.dp))

                Text(
                    text = "INCITUS",
                    color = contentColor.copy(alpha = 0.65f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 6.sp
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "高强度间歇\n杠铃片训练",
                    color = contentColor,
                    fontSize = 34.sp,
                    lineHeight = 44.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "零干扰 · 全沉浸 · 打开即练",
                    color = contentColor.copy(alpha = 0.72f),
                    fontSize = 14.sp
                )

                Spacer(Modifier.height(16.dp))

                Box(
                    modifier = Modifier
                        .background(contentColor.copy(alpha = 0.14f), RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "当前计划 · $planName",
                        color = contentColor.copy(alpha = 0.92f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(Modifier.height(20.dp))

                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = contentColor.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 22.dp, horizontal = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatCell("总时长", WorkoutTiming.formatDuration(totalSec), contentColor)
                        StatDivider(contentColor)
                        StatCell("动作数", "${plan.size}", contentColor)
                        StatDivider(contentColor)
                        StatCell("Block", "$blockCount", contentColor)
                    }
                }

                Spacer(Modifier.height(16.dp))

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = contentColor.copy(alpha = 0.10f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Text(
                            text = "本轮结构",
                            color = contentColor.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "5s 准备 · ${plan.size} × 30s 训练 · ${shortRests} 次 15s 间歇 · ${blockRests} 次 30s Block 休息",
                            color = contentColor,
                            fontSize = 13.sp,
                            lineHeight = 20.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "换边动作会在第 15 秒闪烁并震动提醒",
                            color = contentColor.copy(alpha = 0.72f),
                            fontSize = 12.sp
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(24.dp))

                PrimaryAction(
                    label = "开始训练",
                    contentColor = contentColor,
                    accent = palette.work(isDark),
                    onClick = onStart,
                    leading = {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                )

                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

@Composable
private fun StatCell(title: String, value: String, contentColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            color = contentColor,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = title,
            color = contentColor.copy(alpha = 0.68f),
            fontSize = 11.sp
        )
    }
}

@Composable
private fun StatDivider(contentColor: Color) {
    Box(
        Modifier
            .height(28.dp)
            .width(1.dp)
            .background(contentColor.copy(alpha = 0.18f))
    )
}

// ------------------------------------------------------------------ 训练态

@Composable
private fun ActiveContent(
    state: WorkoutState,
    plan: List<Exercise>,
    contentColor: Color,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onSkip: () -> Unit,
    onStop: () -> Unit,
    onShare: () -> Unit
) {
    val isRest = state.phase == WorkoutPhase.REST
    val isFinished = state.phase == WorkoutPhase.FINISHED
    var showStopConfirm by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = !isFinished) { showStopConfirm = true }
    BackHandler(enabled = isFinished) { onStop() }

    // 休息时提前展示下一个动作,降低认知负荷
    val displayExercise = remember(state.phase, state.currentExerciseIndex, plan) {
        if (isRest) plan.getOrElse(state.currentExerciseIndex + 1) { state.currentExercise }
        else state.currentExercise
    }

    val totalSec = remember(plan) { WorkoutTiming.totalDurationSec(plan) }
    val progress = if (totalSec <= 0) 0f else (state.totalElapsed.toFloat() / totalSec).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp)
    ) {
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BlockChip(
                text = if (isRest) "REST" else "BLOCK ${state.currentBlock}",
                contentColor = contentColor
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "${WorkoutTiming.formatDuration(state.totalElapsed)} / ${WorkoutTiming.formatDuration(totalSec)}",
                color = contentColor.copy(alpha = 0.78f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(Modifier.height(12.dp))

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp),
            color = contentColor,
            trackColor = contentColor.copy(alpha = 0.22f),
            strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {}
        )

        Spacer(Modifier.height(18.dp))

        // 动作配图卡片
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color.White,
                shadowElevation = 10.dp,
                modifier = Modifier.fillMaxSize()
            ) {
                ExerciseImage(
                    exercise = displayExercise,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    contentDescription = "${displayExercise.chineseName} 动作示范"
                )
            }

            val flashAlpha by animateFloatAsState(
                targetValue = if (state.sideSwitchFlashing) 1f else 0f,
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

        Spacer(Modifier.height(16.dp))

        // 动作名 + 英文名
        Text(
            text = if (isRest) "下一个:${displayExercise.chineseName}" else displayExercise.chineseName,
            color = contentColor,
            fontSize = if (isRest) 22.sp else 30.sp,
            lineHeight = 36.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = displayExercise.englishName.uppercase(),
            color = contentColor.copy(alpha = 0.62f),
            fontSize = 11.sp,
            letterSpacing = 1.6.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(6.dp))

        // 倒计时
        val countdownText = if (isFinished) {
            "完成"
        } else {
            state.remainingInPhase.toString().padStart(2, '0')
        }
        val countdownCd = when {
            isFinished -> "训练已完成"
            else -> "剩余 ${state.remainingInPhase} 秒"
        }
        Text(
            text = countdownText,
            style = if (isFinished) CountdownTextStyle.copy(fontSize = 64.sp) else CountdownTextStyle,
            color = contentColor,
            maxLines = 1,
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics { contentDescription = countdownCd },
            textAlign = TextAlign.Center
        )

        Text(
            text = phaseHint(state, displayExercise),
            color = contentColor.copy(alpha = 0.78f),
            fontSize = 13.sp,
            lineHeight = 19.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 38.dp)
        )

        Spacer(Modifier.height(14.dp))

        when {
            isFinished -> FinishedControls(
                contentColor = contentColor,
                onShare = onShare,
                onStop = onStop
            )

            else -> Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SecondaryAction(
                    label = "跳过",
                    contentColor = contentColor,
                    onClick = onSkip
                )
                Spacer(Modifier.width(26.dp))
                CircleAction(
                    onClick = { if (state.isPaused) onResume() else onPause() },
                    container = contentColor,
                    content = contentColorFor(bg = contentColor),
                    description = if (state.isPaused) "继续训练" else "暂停训练"
                ) {
                    if (state.isPaused) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(34.dp)
                        )
                    } else {
                        PauseGlyph(color = contentColorFor(bg = contentColor), size = 30.dp)
                    }
                }
                Spacer(Modifier.width(26.dp))
                SecondaryAction(
                    label = "取消",
                    contentColor = contentColor,
                    onClick = { showStopConfirm = true }
                )
            }
        }

        Spacer(Modifier.height(22.dp))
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

@Composable
private fun phaseHint(state: WorkoutState, exercise: Exercise): String = when (state.phase) {
    WorkoutPhase.PRE_START -> "准备开始,调整呼吸"
    WorkoutPhase.EXERCISE -> exercise.tipText
    WorkoutPhase.REST -> if (state.phaseDurationSec >= 30) "Block 间休息,充分恢复" else "调整呼吸,准备下一个动作"
    WorkoutPhase.FINISHED -> "今天表现出色,记得补水"
    WorkoutPhase.IDLE -> ""
}

@Composable
private fun BlockChip(text: String, contentColor: Color) {
    Box(
        modifier = Modifier
            .background(contentColor.copy(alpha = 0.18f), RoundedCornerShape(50))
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
            color = contentColor.copy(alpha = 0.16f),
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
    contentBlock: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = container,
        contentColor = content,
        shadowElevation = 6.dp,
        modifier = Modifier
            .size(78.dp)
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
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        color = contentColor.copy(alpha = 0.18f),
        contentColor = contentColor.copy(alpha = if (enabled) 0.95f else 0.55f),
        modifier = Modifier
            .height(46.dp)
            .width(78.dp)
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
    accent: Color,
    onClick: () -> Unit,
    leading: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = contentColor,
        contentColor = contentColorFor(bg = contentColor),
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(62.dp)
            .semantics { contentDescription = label }
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            leading()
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
