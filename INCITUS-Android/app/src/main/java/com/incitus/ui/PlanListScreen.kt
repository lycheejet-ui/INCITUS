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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.incitus.data.db.WorkoutPlanEntity
import com.incitus.data.repo.IdListCodec
import com.incitus.domain.Workout
import com.incitus.domain.WorkoutTiming
import com.incitus.ui.theme.LocalIncitusPalette
import com.incitus.ui.theme.LocalIsDarkTheme

/**
 * 训练计划列表(v3.0 F14)。
 */
@Composable
fun PlanListScreen(
    plans: List<WorkoutPlanEntity>,
    preferredPlanId: Long,
    onSelectPlan: (Long) -> Unit,
    onEditPlan: (Long) -> Unit,
    onCreatePlan: () -> Unit,
    onDeletePlan: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalIncitusPalette.current
    val isDark = LocalIsDarkTheme.current
    val accent = palette.work(isDark)

    var pendingDeleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    val pendingDelete = pendingDeleteId?.let { id -> plans.firstOrNull { it.id == id } }

    // 内置计划的 785s 调度表是编译期常量,但 totalDurationSec() 每次都要分配
    // ArrayList + 30 余个 TimelineSegment;下方 Column 处于 verticalScroll 中,
    // 滚动时每帧重组都会重跑一遍。提到 remember 之后整页只在首次组合时构建一次。
    val defaultSubtitle = remember {
        "${Workout.DEFAULT_EXERCISES.size} 个动作 · " +
            WorkoutTiming.formatDuration(WorkoutTiming.totalDurationSec(Workout.DEFAULT_EXERCISES))
    }

    // 自定义计划同理:每个计划都要 JSON 解码出动作数、再走 Locale 格式化为字符串。
    // 结果只依赖 plans 的内容(Room 实体是 data class,结构相等),按索引与 plans 对齐,
    // 循环内 O(1) 取用,避免每帧解码 + String.format。
    val planSubtitles = remember(plans) {
        plans.map { plan ->
            val count = IdListCodec.decode(plan.exerciseIds).size
            "$count 个动作 · ${WorkoutTiming.formatDuration(plan.totalSec)}"
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = "训练计划",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "训练主屏使用当前选中的计划",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(18.dp))

            PlanCard(
                title = "内置默认计划",
                subtitle = defaultSubtitle,
                selected = preferredPlanId <= 0L,
                accent = accent,
                onClick = { onSelectPlan(-1L) },
                onEdit = null,
                onDelete = null
            )

            Spacer(Modifier.height(10.dp))

            // 下标与 plans 一一对应:planSubtitles 由同一个 plans 实例在 remember 内构建。
            plans.forEachIndexed { index, plan ->
                PlanCard(
                    title = plan.planName,
                    subtitle = planSubtitles[index],
                    selected = preferredPlanId == plan.id,
                    accent = accent,
                    onClick = { onSelectPlan(plan.id) },
                    onEdit = { onEditPlan(plan.id) },
                    onDelete = { pendingDeleteId = plan.id }
                )
                Spacer(Modifier.height(10.dp))
            }

            if (plans.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "还没有自定义计划",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "点右下角新建,可自由增删动作与排序",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
            }

            Spacer(Modifier.height(100.dp))
        }

        Surface(
            onClick = onCreatePlan,
            shape = CircleShape,
            color = accent,
            contentColor = androidx.compose.ui.graphics.Color.White,
            shadowElevation = 8.dp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 22.dp, bottom = 26.dp)
                .size(58.dp)
                .semantics { contentDescription = "新建训练计划" }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(26.dp))
            }
        }
    }

    pendingDelete?.let { plan ->
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text("删除计划") },
            text = { Text("确定删除「${plan.planName}」吗?此操作不可撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    onDeletePlan(plan.id)
                    pendingDeleteId = null
                }) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun PlanCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?
) {
    var menuOpen by remember { mutableStateOf(false) }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) accent.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surface,
        tonalElevation = if (selected) 0.dp else 1.dp,
        border = if (selected) {
            androidx.compose.foundation.BorderStroke(1.5.dp, accent.copy(alpha = 0.55f))
        } else null,
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "$title,$subtitle${if (selected) ",当前使用" else ""}"
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) accent else MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(
                        text = title.take(1),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onEdit != null && onDelete != null) {
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = "更多操作",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("编辑计划") },
                            leadingIcon = { Icon(Icons.Filled.Edit, null, Modifier.size(18.dp)) },
                            onClick = {
                                menuOpen = false
                                onEdit()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("删除计划") },
                            leadingIcon = { Icon(Icons.Filled.Delete, null, Modifier.size(18.dp)) },
                            onClick = {
                                menuOpen = false
                                onDelete()
                            }
                        )
                    }
                }
            }
        }
    }
}
