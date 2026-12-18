package com.incitus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.incitus.data.db.WorkoutHistoryEntity
import com.incitus.data.repo.DateFormats
import com.incitus.ui.components.PageHeader
import com.incitus.ui.theme.contentOn
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

/** "今天"的刷新粒度:60s 足够覆盖跨零点,又不会造成无谓重组。 */
private const val TODAY_REFRESH_INTERVAL_MS = 60_000L

/** 训练备注最大长度,避免历史行被长文本撑开。 */
internal const val MAX_NOTE_LENGTH = 80

/**
 * 训练历史 + 打卡日历(F08 / F15 入口)。
 */
@Composable
fun HistoryScreen(
    history: List<WorkoutHistoryEntity>,
    onOpenDetail: (String) -> Unit,
    modifier: Modifier = Modifier,
    onDeleteRecord: (WorkoutHistoryEntity) -> Unit = {},
    onRestoreRecord: (WorkoutHistoryEntity) -> Unit = {},
    onUpdateNote: (Long, String?) -> Unit = { _, _ -> }
) {
    val accent = MaterialTheme.colorScheme.primary
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingDelete by remember { mutableStateOf<WorkoutHistoryEntity?>(null) }
    var noteTarget by remember { mutableStateOf<WorkoutHistoryEntity?>(null) }

    val trainedDates = remember(history) {
        history.mapNotNull { DateFormats.parse(it.date) }.toSet()
    }

    // 应用常驻跨零点时,"今天"高亮与连续天数必须跟着走,否则会滞后一整天
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(TODAY_REFRESH_INTERVAL_MS)
            val now = LocalDate.now()
            if (now != today) today = now
        }
    }

    val streak = remember(trainedDates, today) { computeStreak(trainedDates, today) }
    val totalMinutes = remember(history) { history.sumOf { it.durationSec } / 60 }

    val monthState = rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    val month = remember(monthState.value) { YearMonth.parse(monthState.value) }

    val monthRecords = remember(history, month) {
        history.filter { record ->
            val d = DateFormats.parse(record.date)
            d != null && YearMonth.from(d) == month
        }
    }
    val monthDates = remember(monthRecords) {
        monthRecords.mapNotNull { DateFormats.parse(it.date) }.toSet()
    }

    Box(modifier = modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
    ) {
        PageHeader(
            eyebrow = "TRAINING JOURNAL",
            title = "训练历史",
            subtitle = "每一次坚持，都有迹可循。",
            modifier = Modifier.padding(top = 24.dp)
        )
        Spacer(Modifier.height(24.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryTile("连续打卡", "$streak", "天", Modifier.weight(1f))
            SummaryTile("累计训练", "$totalMinutes", "分钟", Modifier.weight(1f))
            SummaryTile("总次数", "${history.size}", "次", Modifier.weight(1f))
        }

        Spacer(Modifier.height(24.dp))

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${month.year} 年 ${month.monthValue} 月",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(
                        onClick = { monthState.value = month.minusMonths(1).toString() },
                        modifier = Modifier.semantics { contentDescription = "上一个月" }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null)
                    }
                    IconButton(
                        onClick = { monthState.value = month.plusMonths(1).toString() },
                        modifier = Modifier.semantics { contentDescription = "下一个月" }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(Modifier.fillMaxWidth()) {
                    listOf("一", "二", "三", "四", "五", "六", "日").forEach { label ->
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                val firstDay = month.atDay(1)
                val offset = firstDay.dayOfWeek.value - 1
                val days = month.lengthOfMonth()
                val cells = buildList<Int?> {
                    repeat(offset) { add(null) }
                    for (d in 1..days) add(d)
                    while (size % 7 != 0) add(null)
                }

                cells.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth()) {
                        week.forEach { day ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (day != null) {
                                    val date = month.atDay(day)
                                    val trained = monthDates.contains(date)
                                    val isToday = date == today
                                    DayCell(
                                        day = day,
                                        trained = trained,
                                        isToday = isToday,
                                        accent = accent,
                                        onClick = {
                                            if (trained) onOpenDetail(date.toString())
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        Text(
            text = "本月记录 · ${monthRecords.size} 次",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(10.dp))

        if (monthRecords.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 30.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "本月还没有训练记录",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "完成一次训练后会自动打卡",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            monthRecords.forEach { record ->
                HistoryRow(
                    record = record,
                    accent = accent,
                    onClick = { onOpenDetail(record.date) },
                    onDelete = { pendingDelete = record },
                    onEditNote = { noteTarget = record }
                )
                Spacer(Modifier.height(8.dp))
            }
        }

        Spacer(Modifier.height(32.dp))
    }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }

    pendingDelete?.let { record ->
        HistoryDeleteDialog(
            record = record,
            onDismiss = { pendingDelete = null },
            onConfirm = {
                pendingDelete = null
                onDeleteRecord(record)
                scope.launch {
                    val result = snackbarHostState.showSnackbar(
                        message = "已删除 ${DateFormats.displayMonthDay(record.date)} 的训练记录",
                        actionLabel = "撤销",
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        onRestoreRecord(record)
                    }
                }
            }
        )
    }

    noteTarget?.let { record ->
        HistoryNoteDialog(
            record = record,
            onDismiss = { noteTarget = null },
            onSave = { note ->
                onUpdateNote(record.id, note)
                noteTarget = null
            }
        )
    }
}

/** 删除前的二次确认;真正的删除由调用方执行,便于展示撤销条。 */
@Composable
internal fun HistoryDeleteDialog(
    record: WorkoutHistoryEntity,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("删除这条训练记录?") },
        text = {
            Text(
                "${DateFormats.displayMonthDay(record.date)} · " +
                    "${record.durationSec / 60}分${record.durationSec % 60}秒\n" +
                    "删除后可在底部提示条中撤销。"
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.semantics { contentDescription = "确认删除记录" }
            ) {
                Text("删除", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

/** 训练备注编辑对话框:留空保存即清除备注。 */
@Composable
internal fun HistoryNoteDialog(
    record: WorkoutHistoryEntity,
    onDismiss: () -> Unit,
    onSave: (String?) -> Unit
) {
    var draft by rememberSaveable(record.id) { mutableStateOf(record.noteText ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("训练备注") },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it.take(MAX_NOTE_LENGTH) },
                singleLine = false,
                maxLines = 3,
                label = { Text("备注（最多 $MAX_NOTE_LENGTH 字）") },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "训练备注输入" }
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(draft.trim().ifEmpty { null }) },
                modifier = Modifier.semantics { contentDescription = "保存备注" }
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun DayCell(
    day: Int,
    trained: Boolean,
    isToday: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val bg = when {
        trained -> accent
        isToday -> MaterialTheme.colorScheme.surfaceVariant
        else -> Color.Transparent
    }
    val fg = when {
        trained -> contentOn(accent)
        isToday -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .then(if (trained) Modifier.clickable(onClick = onClick) else Modifier)
            .semantics {
                contentDescription = buildString {
                    append("$day 日")
                    if (trained) append(",已训练")
                    if (isToday) append(",今天")
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(bg),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "$day",
                fontSize = 12.sp,
                fontWeight = if (trained || isToday) FontWeight.Bold else FontWeight.Normal,
                color = fg
            )
        }
    }
}

@Composable
private fun SummaryTile(
    title: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(Modifier.padding(vertical = 18.dp, horizontal = 12.dp)) {
            Text(
                text = title,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = value,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-1).sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = unit,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun HistoryRow(
    record: WorkoutHistoryEntity,
    accent: Color,
    onClick: () -> Unit,
    onDelete: () -> Unit = {},
    onEditNote: () -> Unit = {}
) {
    val dateLabel = DateFormats.displayMonthDay(record.date)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "$dateLabel,时长 ${record.durationSec / 60} 分 ${record.durationSec % 60} 秒"
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accent),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = DateFormats.parse(record.date)?.dayOfMonth?.toString() ?: "--",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = contentOn(accent)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (record.completedAll) "完整完成" else "含跳过",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append(dateLabel)
                        append(" · ")
                        append("${record.durationSec / 60}分${record.durationSec % 60}秒")
                    },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                record.noteText?.takeIf { it.isNotBlank() }?.let { note ->
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "备注：$note",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onEditNote,
                modifier = Modifier.semantics {
                    contentDescription = "编辑备注 $dateLabel"
                }
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.semantics {
                    contentDescription = "删除记录 $dateLabel"
                }
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/** 连续打卡天数:今天或昨天为起点向前数。 */
internal fun computeStreak(dates: Set<LocalDate>, today: LocalDate = LocalDate.now()): Int {
    if (dates.isEmpty()) return 0
    var cursor = if (dates.contains(today)) today else today.minusDays(1)
    var streak = 0
    while (dates.contains(cursor)) {
        streak++
        cursor = cursor.minusDays(1)
    }
    return streak
}
