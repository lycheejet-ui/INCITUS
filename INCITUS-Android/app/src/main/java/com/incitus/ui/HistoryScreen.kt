package com.incitus.ui

import androidx.compose.foundation.background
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.incitus.data.db.WorkoutHistoryEntity
import com.incitus.data.repo.DateFormats
import com.incitus.ui.theme.LocalIncitusPalette
import com.incitus.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.YearMonth

/** "今天"的刷新粒度:60s 足够覆盖跨零点,又不会造成无谓重组。 */
private const val TODAY_REFRESH_INTERVAL_MS = 60_000L

/**
 * 训练历史 + 打卡日历(F08 / F15 入口)。
 */
@Composable
fun HistoryScreen(
    history: List<WorkoutHistoryEntity>,
    onOpenDetail: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalIncitusPalette.current
    val isDark = LocalIsDarkTheme.current
    val accent = palette.work(isDark)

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

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        Text(
            text = "训练历史",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryTile("连续打卡", "$streak", "天", accent, Modifier.weight(1f))
            SummaryTile("累计训练", "$totalMinutes", "分钟", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
            SummaryTile("总次数", "${history.size}", "次", MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
        }

        Spacer(Modifier.height(20.dp))

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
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

        Spacer(Modifier.height(20.dp))

        Text(
            text = "本月记录 · ${monthRecords.size} 次",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(10.dp))

        if (monthRecords.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
        } else {
            monthRecords.forEach { record ->
                HistoryRow(record = record, accent = accent, onClick = { onOpenDetail(record.date) })
                Spacer(Modifier.height(8.dp))
            }
        }

        Spacer(Modifier.height(100.dp))
    }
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
        trained -> Color.White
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
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
    ) {
        Column(Modifier.padding(vertical = 14.dp, horizontal = 12.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    text = unit,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = title,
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
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "${DateFormats.displayMonthDay(record.date)},时长 ${record.durationSec / 60} 分 ${record.durationSec % 60} 秒"
            }
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = DateFormats.parse(record.date)?.dayOfMonth?.toString() ?: "--",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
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
                        append(DateFormats.displayMonthDay(record.date))
                        append(" · ")
                        append("${record.durationSec / 60}分${record.durationSec % 60}秒")
                    },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "详情",
                fontSize = 12.sp,
                color = accent,
                fontWeight = FontWeight.Medium
            )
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
