package com.incitus.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.incitus.AppViewModel
import com.incitus.data.repo.IdListCodec
import com.incitus.domain.Exercise
import com.incitus.domain.Workout
import com.incitus.domain.WorkoutTiming
import com.incitus.ui.components.DragHandleGlyph
import com.incitus.ui.theme.LocalIncitusPalette
import com.incitus.ui.theme.LocalIsDarkTheme
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * 计划编辑路由:负责按 planId 预加载,再交给编辑器渲染。
 */
@Composable
fun PlanEditorRoute(
    vm: AppViewModel,
    planId: Long,
    onBack: () -> Unit
) {
    var loaded by remember(planId) { mutableStateOf(false) }
    var name by remember(planId) { mutableStateOf("") }
    var exercises by remember(planId) { mutableStateOf<List<Exercise>>(emptyList()) }
    var saveErrorSignal by remember(planId) { mutableIntStateOf(0) }

    LaunchedEffect(planId) {
        if (planId <= 0L) {
            name = "我的训练计划"
            exercises = Workout.DEFAULT_EXERCISES
        } else {
            val plan = vm.loadPlanForEdit(planId)
            name = plan?.planName ?: "训练计划"
            exercises = Workout.fromIds(IdListCodec.decode(plan?.exerciseIds))
                .distinctBy { it.id }
                .ifEmpty { Workout.DEFAULT_EXERCISES }
        }
        loaded = true
    }

    if (loaded) {
        PlanEditorScreen(
            planId = planId,
            initialName = name,
            initialExercises = exercises,
            onSave = { newName, ids ->
                vm.savePlan(
                    planId = planId,
                    name = newName,
                    exerciseIds = ids,
                    onSaved = { onBack() },
                    onError = { saveErrorSignal++ }
                )
            },
            onBack = onBack,
            saveErrorSignal = saveErrorSignal
        )
    } else {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("加载中…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * 计划编辑器(v3.0 F19 真拖拽排序 + 右滑删除)。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanEditorScreen(
    planId: Long,
    initialName: String,
    initialExercises: List<Exercise>,
    onSave: (String, List<Int>) -> Unit,
    onBack: () -> Unit,
    saveErrorSignal: Int = 0
) {
    val palette = LocalIncitusPalette.current
    val isDark = LocalIsDarkTheme.current
    val accent = palette.work(isDark)
    val context = LocalContext.current

    val initialEncodedIds = remember(planId, initialExercises) {
        IdListCodec.encode(initialExercises.map { it.id })
    }
    var name by rememberSaveable(planId) { mutableStateOf(initialName) }
    var encodedIds by rememberSaveable(planId) {
        mutableStateOf(initialEncodedIds)
    }
    val items = remember(encodedIds) { Workout.fromIds(IdListCodec.decode(encodedIds)) }
    val currentItems by rememberUpdatedState(items)
    var showRename by rememberSaveable(planId) { mutableStateOf(false) }
    var showAdd by rememberSaveable(planId) { mutableStateOf(false) }
    var showDiscardConfirm by rememberSaveable(planId) { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    // 保存失败时由 Route 递增信号:复位按钮并提示,避免永久卡在"保存中"
    LaunchedEffect(saveErrorSignal) {
        if (saveErrorSignal > 0) {
            isSaving = false
            Toast.makeText(context, "保存失败,请重试", Toast.LENGTH_SHORT).show()
        }
    }

    val hasUnsavedChanges = name.trim() != initialName.trim() || encodedIds != initialEncodedIds
    val handleBack: () -> Unit = {
        if (hasUnsavedChanges && !isSaving) {
            showDiscardConfirm = true
        } else {
            onBack()
        }
    }
    BackHandler(onBack = handleBack)

    val totalSec = remember(items) { WorkoutTiming.totalDurationSec(items) }
    val lazyListState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(lazyListState) { from, to ->
        val reordered = currentItems.toMutableList().apply {
            val target = to.index.coerceIn(0, (size - 1).coerceAtLeast(0))
            if (from.index in indices) add(target, removeAt(from.index))
        }
        encodedIds = IdListCodec.encode(reordered.map { it.id })
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showRename = true }
                            .semantics { contentDescription = "计划名称 $name,点击重命名" }
                    ) {
                        Text(
                            text = name,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${items.size} 个动作 · ${WorkoutTiming.formatDuration(totalSec)}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = handleBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    val canSave = items.isNotEmpty() && !isSaving
                    val saveColor = if (canSave) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    TextButton(
                        enabled = canSave,
                        onClick = {
                            if (canSave) {
                                isSaving = true
                                onSave(name.ifBlank { "训练计划" }, items.map { it.id })
                            }
                        },
                        modifier = Modifier.semantics { contentDescription = "保存计划" }
                    ) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = null,
                            tint = saveColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("保存", color = saveColor, fontWeight = FontWeight.SemiBold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.background,
                tonalElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { showAdd = true },
                        shape = RoundedCornerShape(16.dp),
                        color = accent.copy(alpha = 0.12f),
                        contentColor = accent,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .semantics { contentDescription = "添加动作" }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("添加动作", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Surface(
                        onClick = { showRename = true },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .height(50.dp)
                            .width(96.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("重命名", fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "请至少添加 1 个动作后才能保存计划",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 16.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(items, key = { _, ex -> ex.id }) { index, exercise ->
                    ReorderableItem(reorderState, key = exercise.id) { isDragging ->
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                if (value == SwipeToDismissBoxValue.EndToStart) {
                                    encodedIds = IdListCodec.encode(
                                        currentItems.filterNot { it.id == exercise.id }.map { it.id }
                                    )
                                    true
                                } else {
                                    false
                                }
                            }
                        )

                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromStartToEnd = false,
                            backgroundContent = {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(MaterialTheme.colorScheme.errorContainer)
                                        .padding(horizontal = 20.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = "删除该动作",
                                        tint = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        ) {
                            ExerciseEditRow(
                                index = index,
                                exercise = exercise,
                                accent = accent,
                                isDragging = isDragging,
                                dragHandle = {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .draggableHandle()
                                            .semantics { contentDescription = "拖动排序 ${exercise.chineseName}" },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        DragHandleGlyph(
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRename) {
        var draft by rememberSaveable(showRename) { mutableStateOf(name) }
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("计划名称") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    label = { Text("名称") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (draft.isNotBlank()) name = draft.trim()
                    showRename = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showRename = false }) { Text("取消") }
            }
        )
    }

    if (showAdd) {
        AddExerciseDialog(
            existingIds = items.map { it.id }.toSet(),
            accent = accent,
            onDismiss = { showAdd = false },
            onAdd = { exercise ->
                if (items.none { it.id == exercise.id }) {
                    encodedIds = IdListCodec.encode((items + exercise).map { it.id })
                }
            }
        )
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text("放弃未保存的修改?") },
            text = { Text("当前对计划的更改尚未保存，返回后将丢失。") },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardConfirm = false
                    onBack()
                }) { Text("放弃") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) { Text("继续编辑") }
            }
        )
    }
}

@Composable
private fun ExerciseEditRow(
    index: Int,
    exercise: Exercise,
    accent: Color,
    isDragging: Boolean,
    dragHandle: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isDragging) {
            MaterialTheme.colorScheme.surfaceVariant
        } else {
            MaterialTheme.colorScheme.surface
        },
        shadowElevation = if (isDragging) 8.dp else 0.dp,
        border = if (isDragging) BorderStroke(1.dp, accent.copy(alpha = 0.5f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "第 ${index + 1} 个动作,${exercise.chineseName},${exercise.durationSec} 秒"
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${index + 1}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = exercise.chineseName,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Block ${exercise.blockNo} · ${exercise.durationSec}s" +
                        if (exercise.hasSideSwitch) " · 换边" else "",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            dragHandle()
        }
    }
}

@Composable
private fun AddExerciseDialog(
    existingIds: Set<Int>,
    accent: Color,
    onDismiss: () -> Unit,
    onAdd: (Exercise) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加动作") },
        text = {
            LazyColumn(modifier = Modifier.height(360.dp)) {
                items(Workout.DEFAULT_EXERCISES.size) { i ->
                    val exercise = Workout.DEFAULT_EXERCISES[i]
                    val exists = existingIds.contains(exercise.id)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (exists) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                else Color.Transparent
                            )
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = exercise.chineseName,
                                fontSize = 14.sp,
                                color = if (exists) {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            Text(
                                text = exercise.englishName,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                        if (exists) {
                            Text(
                                text = "已添加",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            TextButton(onClick = { onAdd(exercise) }) {
                                Text("添加", color = accent, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("完成") }
        }
    )
}
