package com.incitus.domain

import com.incitus.AppViewModel
import com.incitus.data.db.WorkoutPlanEntity
import com.incitus.data.repo.DateFormats
import com.incitus.ui.ShareCardStyle
import com.incitus.ui.computeStreak
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/**
 * 格式化区域无关性、连续打卡统计与分享卡片样式确定性单测。
 */
class WorkoutFormattingAndStreakTest {

    @Test
    fun format_duration_uses_ascii_digits_under_arabic_locale() {
        val prev = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag("ar-EG"))
        try {
            assertEquals("13:05", WorkoutTiming.formatDuration(785))
            assertEquals("00:05", WorkoutTiming.formatDuration(5))
        } finally {
            Locale.setDefault(prev)
        }
    }

    @Test
    fun date_formats_time_of_uses_ascii_digits_under_arabic_locale() {
        val prev = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag("ar-EG"))
        try {
            // 2026-10-22T09:05:00Z -> UTC 09:05
            val utc = ZoneId.of("UTC")
            val epochMs = 1792659900_000L
            val formatted = DateFormats.timeOf(epochMs, utc)
            assertEquals("09:05", formatted)
        } finally {
            Locale.setDefault(prev)
        }
    }

    @Test
    fun compute_streak_handles_empty_today_yesterday_and_gaps() {
        val today = LocalDate.of(2026, 11, 29)

        assertEquals(0, computeStreak(emptySet(), today))
        assertEquals(1, computeStreak(setOf(today), today))
        assertEquals(3, computeStreak(setOf(today, today.minusDays(1), today.minusDays(2)), today))
        // 今天尚未训练但昨天连续 2 天，仍计入连续打卡
        assertEquals(2, computeStreak(setOf(today.minusDays(1), today.minusDays(2)), today))
        // 中间断档 1 天后重置
        assertEquals(1, computeStreak(setOf(today, today.minusDays(2), today.minusDays(3)), today))
        // 不连续的历史日期，今天和昨天都没练，返回 0
        assertEquals(0, computeStreak(setOf(today.minusDays(2), today.minusDays(3)), today))
    }

    @Test
    fun share_card_style_is_deterministic_per_seed_and_varies_across_seeds() {
        assertEquals(ShareCardStyle.fromSeed(42), ShareCardStyle.fromSeed(42))
        val distinct = (0..19).map { ShareCardStyle.fromSeed(it) }.toSet()
        assertNotEquals(1, distinct.size)
    }

    @Test
    fun active_plan_resolver_tracks_edits_and_falls_back_on_deletion() {
        val customPlan = WorkoutPlanEntity(
            id = 10L,
            planName = "核心强化",
            exerciseIds = "[3,5,1]",
            totalSec = 110,
            updatedAt = 100L
        )
        val editedPlan = customPlan.copy(exerciseIds = "[16,17]", totalSec = 65, updatedAt = 200L)
        val emptyPlan = customPlan.copy(id = 11L, exerciseIds = "[]")

        assertEquals(Workout.DEFAULT_EXERCISES, AppViewModel.resolveActivePlan(-1L, listOf(customPlan)))
        assertEquals(
            listOf(3, 5, 1),
            AppViewModel.resolveActivePlan(10L, listOf(customPlan)).map { it.id }
        )
        assertEquals(
            listOf(16, 17),
            AppViewModel.resolveActivePlan(10L, listOf(editedPlan)).map { it.id }
        )
        assertEquals(Workout.DEFAULT_EXERCISES, AppViewModel.resolveActivePlan(11L, listOf(emptyPlan)))
        // 计划被删除后，回退至内置默认计划
        assertEquals(Workout.DEFAULT_EXERCISES, AppViewModel.resolveActivePlan(10L, emptyList()))
    }

    @Test
    fun date_formats_handles_timezone_midnight_rollover() {
        // 2026-10-22T16:30:00Z -> UTC 2026-10-22, Asia/Shanghai (+08:00) 2026-10-23 00:30
        val epochMs = java.time.Instant.parse("2026-10-22T16:30:00Z").toEpochMilli()
        assertEquals("2026-10-22", DateFormats.of(epochMs, ZoneId.of("UTC")))
        assertEquals("2026-10-23", DateFormats.of(epochMs, ZoneId.of("Asia/Shanghai")))
        assertEquals("00:30", DateFormats.timeOf(epochMs, ZoneId.of("Asia/Shanghai")))
    }
}
