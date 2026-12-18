package com.incitus.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.incitus.data.datastore.SettingsData
import com.incitus.data.db.WorkoutHistoryEntity
import com.incitus.data.repo.DateFormats
import com.incitus.domain.ExerciseTiming
import com.incitus.domain.Workout
import com.incitus.domain.WorkoutPhase
import com.incitus.domain.WorkoutState
import com.incitus.ui.theme.IncitusPalettes
import com.incitus.ui.theme.IncitusTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Jetpack Compose 关键页面与交互 UI 自动化测试。
 */
@RunWith(AndroidJUnit4::class)
class IncitusUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun idle_overview_compact_large_text_keeps_start_visible_and_duration_on_one_line() {
        var started = false
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                IncitusTheme(darkTheme = false, dynamicColor = false, paletteIndex = 0) {
                    Box(Modifier.size(320.dp, 480.dp)) {
                        WorkoutScreen(
                            state = WorkoutState(),
                            plan = Workout.DEFAULT_EXERCISES,
                            planName = "内置默认计划",
                            palette = IncitusPalettes.all[0],
                            isDark = false,
                            vibrationLevel = 0,
                            onStart = { started = true },
                            onPause = {}, onResume = {}, onSkip = {}, onStop = {}, onShare = {}
                        )
                    }
                }
            }
        }
        composeRule.onNodeWithText("开始训练").assertIsDisplayed().assertIsEnabled()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("13:05"))
        val duration = composeRule.onNodeWithText("13:05").assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        duration.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        assertEquals(1, layout.lineCount)
        // Compose 1.7 String Text rebuilds its semantic paragraph at maxWidth, even when
        // its rendered node wraps to the intrinsic width. Check glyph bounds directly.
        assertEquals(2f, layout.layoutInput.density.fontScale)
        assertEquals("13:05".length, layout.getLineEnd(0, visibleEnd = true))
        assertTrue(
            "Duration glyphs must fit within the rendered text node",
            layout.getLineLeft(0) >= 0f && layout.getLineRight(0) <= layout.size.width &&
                !layout.didOverflowHeight
        )
        composeRule.onNodeWithText("开始训练").assertIsDisplayed().performClick()
        assertTrue(started)
    }

    @Test
    fun idle_overview_empty_plan_cannot_start() {
        composeRule.setContent {
            IncitusTheme(darkTheme = true, dynamicColor = false, paletteIndex = 4) {
                WorkoutScreen(
                    state = WorkoutState(), plan = emptyList(), planName = "空计划",
                    palette = IncitusPalettes.all[4], isDark = true, vibrationLevel = 0,
                    onStart = { error("An empty workout must not start") },
                    onPause = {}, onResume = {}, onSkip = {}, onStop = {}, onShare = {}
                )
            }
        }
        composeRule.onNodeWithText("00:00").assertIsDisplayed()
        composeRule.onNodeWithText("开始训练").assertIsNotEnabled()
    }

    @Test
    fun plan_list_retains_selection_and_create_action() {
        var selectedId: Long? = null
        var created = false
        composeRule.setContent {
            IncitusTheme(darkTheme = false, dynamicColor = false, paletteIndex = 2) {
                PlanListScreen(
                    plans = emptyList(), preferredPlanId = -1L,
                    onSelectPlan = { selectedId = it }, onEditPlan = {},
                    onCreatePlan = { created = true }, onDeletePlan = {}
                )
            }
        }
        composeRule.onNodeWithText("内置默认计划").assertIsSelected().performClick()
        assertEquals(-1L, selectedId)
        composeRule.onNodeWithContentDescription("新建训练计划").assertIsDisplayed().performClick()
        assertTrue(created)
    }

    @Test
    fun compact_settings_scrolls_to_every_palette_and_preserves_selection_semantics() {
        var selectedIndex = -1
        composeRule.setContent {
            IncitusTheme(darkTheme = true, dynamicColor = false, paletteIndex = 0) {
                Box(Modifier.size(320.dp, 480.dp)) {
                    SettingsScreen(
                        settings = SettingsData(colorTheme = 0),
                        onColorTheme = { selectedIndex = it }, onDarkTheme = {},
                        onVibration = {}, onAudio = {}, onDynamicColor = {}
                    )
                }
            }
        }
        composeRule.onNodeWithContentDescription("陶土橙,已选中").assertIsSelected()
        composeRule.onNodeWithContentDescription("燕麦").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(4, selectedIndex)
    }

    @Test
    fun onboarding_navigates_pages_and_skip_finishes() {
        var finishCount = 0
        composeRule.setContent {
            IncitusTheme(darkTheme = false, dynamicColor = false, paletteIndex = 0) {
                OnboardingScreen(onFinish = { finishCount++ })
            }
        }

        composeRule.onNodeWithText("欢迎使用 INCITUS").assertIsDisplayed()
        repeat(4) {
            composeRule.onNodeWithText("下一页").performClick()
        }
        composeRule.onNodeWithText("完成之后").assertIsDisplayed()
        composeRule.onNodeWithText("开始训练").performClick()
        assertEquals(1, finishCount)

        composeRule.onNodeWithText("跳过").performClick()
        assertEquals(2, finishCount)
    }

    @Test
    fun workout_screen_idle_active_stop_confirm_and_finished() {
        var started = false
        var paused = false
        var skipped = false
        var stopped = false

        composeRule.setContent {
            IncitusTheme(darkTheme = false, dynamicColor = false, paletteIndex = 0) {
                WorkoutScreen(
                    state = WorkoutState(
                        phase = WorkoutPhase.EXERCISE,
                        currentExercise = Workout.DEFAULT_EXERCISES[0],
                        currentExerciseIndex = 0,
                        elapsedInPhase = 3,
                        phaseDurationSec = 30,
                        totalElapsed = 8,
                        isRunning = true,
                        isPaused = false,
                        currentBlock = 1
                    ),
                    plan = Workout.DEFAULT_EXERCISES,
                    planName = "内置默认计划",
                    palette = IncitusPalettes.all[0],
                    isDark = false,
                    vibrationLevel = 2,
                    onStart = { started = true },
                    onPause = { paused = true },
                    onResume = {},
                    onSkip = { skipped = true },
                    onStop = { stopped = true },
                    onShare = {}
                )
            }
        }

        composeRule.onNodeWithText("开合跳").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("剩余 27 秒").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("暂停训练").performClick()
        assertTrue(paused)

        composeRule.onNodeWithText("跳过").performClick()
        assertTrue(skipped)

        composeRule.onNodeWithText("取消").performClick()
        composeRule.onNodeWithText("放弃本次训练?").assertIsDisplayed()
        composeRule.onNodeWithText("放弃").performClick()
        assertTrue(stopped)
    }

    @Test
    fun workout_screen_idle_starts_and_finished_renders_share_controls() {
        var phase by mutableStateOf(WorkoutPhase.IDLE)
        var started = false
        var shared = false
        var restarted = false

        composeRule.setContent {
            IncitusTheme(darkTheme = false, dynamicColor = false, paletteIndex = 0) {
                WorkoutScreen(
                    state = WorkoutState(
                        phase = phase,
                        totalElapsed = if (phase == WorkoutPhase.FINISHED) 785 else 0
                    ),
                    plan = Workout.DEFAULT_EXERCISES,
                    planName = "内置默认计划",
                    palette = IncitusPalettes.all[0],
                    isDark = false,
                    vibrationLevel = 2,
                    onStart = {
                        started = true
                        phase = WorkoutPhase.FINISHED
                    },
                    onPause = {},
                    onResume = {},
                    onSkip = {},
                    onStop = { restarted = true },
                    onShare = { shared = true }
                )
            }
        }

        composeRule.onNodeWithText("13:05").assertIsDisplayed()
        composeRule.onNodeWithText("开始训练").performClick()
        assertTrue(started)

        composeRule.onNodeWithContentDescription("训练已完成").assertIsDisplayed()
        composeRule.onNodeWithText("分享卡片").performClick()
        assertTrue(shared)

        composeRule.onNodeWithText("重新开始").performClick()
        assertTrue(restarted)
    }

    @Test
    fun workout_screen_landscape_keeps_controls_reachable() {
        var paused = false
        var skipped = false
        composeRule.setContent {
            IncitusTheme(darkTheme = false, dynamicColor = false, paletteIndex = 0) {
                // 640×360dp 模拟横屏:修复前固定列布局会把底部按钮裁出屏幕
                Box(modifier = Modifier.size(640.dp, 360.dp)) {
                    WorkoutScreen(
                        state = WorkoutState(
                            phase = WorkoutPhase.EXERCISE,
                            currentExercise = Workout.DEFAULT_EXERCISES[0],
                            currentExerciseIndex = 0,
                            elapsedInPhase = 3,
                            phaseDurationSec = 30,
                            totalElapsed = 8,
                            isRunning = true,
                            currentBlock = 1
                        ),
                        plan = Workout.DEFAULT_EXERCISES,
                        planName = "内置默认计划",
                        palette = IncitusPalettes.all[0],
                        isDark = false,
                        vibrationLevel = 2,
                        onStart = {},
                        onPause = { paused = true },
                        onResume = {},
                        onSkip = { skipped = true },
                        onStop = {},
                        onShare = {}
                    )
                }
            }
        }

        composeRule.onNodeWithContentDescription("暂停训练").assertIsDisplayed()
        composeRule.onNodeWithText("跳过").assertIsDisplayed()
        composeRule.onNodeWithText("取消").assertIsDisplayed()
        composeRule.onNodeWithText("开合跳").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("暂停训练").performClick()
        composeRule.onNodeWithText("跳过").performClick()
        assertTrue(paused)
        assertTrue(skipped)
        composeRule.onNodeWithText("取消").performClick()
        composeRule.onNodeWithText("放弃本次训练?").assertIsDisplayed()
    }

    @Test
    fun plan_editor_empty_state_add_rename_and_save() {
        var savedName: String? = null
        var savedIds: List<Int> = emptyList()

        composeRule.setContent {
            IncitusTheme(darkTheme = false, dynamicColor = false, paletteIndex = 0) {
                PlanEditorScreen(
                    planId = -1L,
                    initialName = "我的训练",
                    initialExercises = emptyList(),
                    onSave = { name, ids, _ ->
                        savedName = name
                        savedIds = ids
                    },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithText("请至少添加 1 个动作后才能保存计划").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("保存计划").assertIsNotEnabled()

        composeRule.onNodeWithContentDescription("添加动作").performClick()
        composeRule.onAllNodesWithText("添加").onFirst().performClick()
        composeRule.onNodeWithText("完成").performClick()

        composeRule.onNodeWithContentDescription("保存计划").assertIsEnabled()

        composeRule.onNodeWithContentDescription("计划名称 我的训练,点击重命名").performClick()
        composeRule.onNode(hasSetTextAction()).performTextReplacement("清晨核心")
        composeRule.onNodeWithText("确定").performClick()

        composeRule.onNodeWithContentDescription("保存计划").performClick()
        assertEquals("清晨核心", savedName)
        assertEquals(listOf(Workout.DEFAULT_EXERCISES.first().id), savedIds)
    }

    @Test
    fun settings_screen_toggles_audio_and_renders_version() {
        var latestAudio: Boolean? = null

        composeRule.setContent {
            IncitusTheme(darkTheme = false, dynamicColor = false, paletteIndex = 0) {
                SettingsScreen(
                    settings = SettingsData(audioEnabled = true),
                    onColorTheme = {},
                    onDarkTheme = {},
                    onVibration = {},
                    onAudio = { latestAudio = it },
                    onDynamicColor = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("语音提示").performScrollTo().performClick()
        assertEquals(false, latestAudio)
        composeRule.onNodeWithText("INCITUS").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Jethro Lai").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun plan_editor_double_save_guard_and_state_restoration() {
        val restorationTester = StateRestorationTester(composeRule)
        var saveCount = 0
        var lastSavedName: String? = null
        var lastSavedIds: List<Int> = emptyList()

        restorationTester.setContent {
            IncitusTheme(darkTheme = false, dynamicColor = false, paletteIndex = 0) {
                PlanEditorScreen(
                    planId = -1L,
                    initialName = "原始计划",
                    initialExercises = emptyList(),
                    onSave = { name, ids, _ ->
                        saveCount++
                        lastSavedName = name
                        lastSavedIds = ids
                    },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("添加动作").performClick()
        composeRule.onAllNodesWithText("添加").onFirst().performClick()
        composeRule.onNodeWithText("完成").performClick()

        composeRule.onNodeWithContentDescription("计划名称 原始计划,点击重命名").performClick()
        composeRule.onNode(hasSetTextAction()).performTextReplacement("耐力强化")
        composeRule.onNodeWithText("确定").performClick()

        restorationTester.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithText("耐力强化").assertIsDisplayed()
        composeRule.onNodeWithText("1 个动作 · 00:35").assertIsDisplayed()

        val saveBtn = composeRule.onNodeWithContentDescription("保存计划")
        saveBtn.assertIsEnabled()
        saveBtn.performClick()
        saveBtn.assertIsNotEnabled()
        assertEquals(1, saveCount)
        assertEquals("耐力强化", lastSavedName)
        assertEquals(listOf(Workout.DEFAULT_EXERCISES.first().id), lastSavedIds)
    }

    @Test
    fun onboarding_renders_on_compact_viewport_without_clipping() {
        composeRule.setContent {
            IncitusTheme(darkTheme = false, dynamicColor = false, paletteIndex = 0) {
                Box(modifier = Modifier.size(320.dp, 480.dp)) {
                    OnboardingScreen(onFinish = {})
                }
            }
        }

        composeRule.onNodeWithText("欢迎使用 INCITUS").assertIsDisplayed()
        composeRule.onNodeWithText("跳过").assertIsDisplayed()
        composeRule.onNodeWithText("下一页").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("训练节奏").assertIsDisplayed()
    }

    @Test
    fun plan_editor_add_then_swipe_delete_preserves_new_item() {
        val initial = Workout.DEFAULT_EXERCISES.take(2)
        val third = Workout.DEFAULT_EXERCISES[2]
        var savedIds: List<Int> = emptyList()

        composeRule.setContent {
            IncitusTheme(darkTheme = false, dynamicColor = false, paletteIndex = 0) {
                PlanEditorScreen(
                    planId = 1L,
                    initialName = "回归计划",
                    initialExercises = initial,
                    onSave = { _, ids, _ -> savedIds = ids },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("添加动作").performClick()
        composeRule.onAllNodesWithText("添加").onFirst().performClick()
        composeRule.onNodeWithText("完成").performClick()
        composeRule.waitForIdle()

        composeRule.onNode(
            hasContentDescription("第 1 个动作,", substring = true)
        ).performTouchInput {
            swipeLeft()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("保存计划").performClick()
        assertEquals(listOf(initial[1].id, third.id), savedIds)
    }

    @Test
    fun plan_editor_dirty_back_prompts_and_respects_cancel_and_discard() {
        var backCount = 0

        composeRule.setContent {
            IncitusTheme(darkTheme = false, dynamicColor = false, paletteIndex = 0) {
                PlanEditorScreen(
                    planId = 2L,
                    initialName = "原始计划",
                    initialExercises = Workout.DEFAULT_EXERCISES.take(1),
                    onSave = { _, _, _ -> },
                    onBack = { backCount++ }
                )
            }
        }

        composeRule.onNodeWithContentDescription("计划名称 原始计划,点击重命名").performClick()
        composeRule.onNode(hasSetTextAction()).performTextReplacement("修改后计划")
        composeRule.onNodeWithText("确定").performClick()

        composeRule.onNodeWithContentDescription("返回").performClick()
        composeRule.onNodeWithText("放弃未保存的修改?").assertIsDisplayed()
        composeRule.onNodeWithText("继续编辑").performClick()
        composeRule.onNodeWithText("修改后计划").assertIsDisplayed()
        assertEquals(0, backCount)

        composeRule.onNodeWithContentDescription("返回").performClick()
        composeRule.onNodeWithText("放弃").performClick()
        assertEquals(1, backCount)
    }

    @Test
    fun history_day_cell_opens_detail_with_accessible_touch_target() {
        val today = LocalDate.now()
        var openedDate: String? = null

        composeRule.setContent {
            IncitusTheme(darkTheme = false, dynamicColor = false, paletteIndex = 0) {
                HistoryScreen(
                    history = listOf(
                        WorkoutHistoryEntity(
                            id = 1L,
                            date = today.toString(),
                            startedAt = 1_792_650_000_000L,
                            durationSec = 785,
                            completedAll = true
                        )
                    ),
                    onOpenDetail = { openedDate = it }
                )
            }
        }

        val todayNode = composeRule.onNodeWithContentDescription("${today.dayOfMonth} 日,已训练,今天")
        todayNode.assertIsDisplayed()
        val bounds = todayNode.getUnclippedBoundsInRoot()
        assertTrue(
            "Expected DayCell height >= 48.dp, got ${bounds.bottom - bounds.top}",
            (bounds.bottom - bounds.top) >= 48.dp
        )

        todayNode.performClick()
        assertEquals(today.toString(), openedDate)
    }

    @Test
    fun history_delete_requires_confirmation_and_can_be_undone() {
        val today = LocalDate.now()
        val record = WorkoutHistoryEntity(
            id = 1L,
            date = today.toString(),
            startedAt = 1_792_650_000_000L,
            durationSec = 785,
            completedAll = true,
            noteText = "旧备注"
        )
        var records by mutableStateOf(listOf(record))
        val deleted = mutableListOf<Long>()
        val restored = mutableListOf<Long>()

        composeRule.setContent {
            IncitusTheme(darkTheme = false, dynamicColor = false, paletteIndex = 0) {
                HistoryScreen(
                    history = records,
                    onOpenDetail = {},
                    onDeleteRecord = { target ->
                        deleted += target.id
                        records = records.filterNot { it.id == target.id }
                    },
                    onRestoreRecord = { target ->
                        restored += target.id
                        records = records + target
                    },
                    onUpdateNote = { _, _ -> }
                )
            }
        }

        val dateLabel = DateFormats.displayMonthDay(record.date)
        composeRule.onNodeWithContentDescription("删除记录 $dateLabel").performClick()
        composeRule.onNodeWithText("删除这条训练记录?").assertIsDisplayed()
        composeRule.onNodeWithText("取消").performClick()
        assertTrue(deleted.isEmpty())

        composeRule.onNodeWithContentDescription("删除记录 $dateLabel").performClick()
        composeRule.onNodeWithContentDescription("确认删除记录").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(1L), deleted)

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("撤销").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("撤销").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(1L), restored)
    }

    @Test
    fun history_detail_edits_note_and_deletes_record_with_undo() {
        val today = LocalDate.now()
        val record = WorkoutHistoryEntity(
            id = 9L,
            date = today.toString(),
            startedAt = 1_792_650_000_000L,
            durationSec = 785,
            completedAll = true
        )
        var records by mutableStateOf(listOf(record))
        var savedNote: Pair<Long, String?>? = null
        val deleted = mutableListOf<Long>()
        val restored = mutableListOf<Long>()

        composeRule.setContent {
            IncitusTheme(darkTheme = false, dynamicColor = false, paletteIndex = 0) {
                HistoryDetailScreen(
                    date = today.toString(),
                    records = records,
                    onBack = {},
                    onDeleteRecord = { target ->
                        deleted += target.id
                        records = records.filterNot { it.id == target.id }
                    },
                    onRestoreRecord = { target ->
                        restored += target.id
                        records = records + target
                    },
                    onUpdateNote = { id, note ->
                        savedNote = id to note
                        records = records.map { if (it.id == id) it.copy(noteText = note) else it }
                    }
                )
            }
        }

        composeRule.onNodeWithContentDescription("编辑备注 第 1 条").performClick()
        composeRule.onNode(hasSetTextAction()).performTextReplacement("晚间训练")
        composeRule.onNodeWithContentDescription("保存备注").performClick()
        composeRule.waitForIdle()
        assertEquals(9L to "晚间训练", savedNote)
        composeRule.onNodeWithText("时长 13分5秒 · 晚间训练").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("删除记录 第 1 条").performClick()
        composeRule.onNodeWithContentDescription("确认删除记录").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(9L), deleted)
        composeRule.onNodeWithText("当天暂无训练记录").assertIsDisplayed()

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("撤销").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("撤销").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(9L), restored)
    }

    @Test
    fun plan_editor_custom_timing_updates_total_and_saves_overrides() {
        val initial = Workout.DEFAULT_EXERCISES.take(2)
        var savedTimings: Map<Int, ExerciseTiming> = emptyMap()
        var savedIds: List<Int> = emptyList()

        composeRule.setContent {
            IncitusTheme(darkTheme = false, dynamicColor = false, paletteIndex = 0) {
                PlanEditorScreen(
                    planId = 3L,
                    initialName = "节奏计划",
                    initialExercises = initial,
                    onSave = { _, ids, timings ->
                        savedIds = ids
                        savedTimings = timings
                    },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithText("2 个动作 · 01:05").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("调整 ${initial[0].chineseName} 时长").performClick()
        val fields = composeRule.onAllNodes(hasSetTextAction())
        fields[0].performTextReplacement("45")
        fields[1].performTextReplacement("20")
        composeRule.onNodeWithContentDescription("确认调整时长").performClick()
        composeRule.waitForIdle()

        // 5 + 45 + 20 + 30 = 100s -> 01:40
        composeRule.onNodeWithText("2 个动作 · 01:40").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("保存计划").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(1, 2), savedIds)
        assertEquals(mapOf(1 to ExerciseTiming(45, 20)), savedTimings)
    }
}
