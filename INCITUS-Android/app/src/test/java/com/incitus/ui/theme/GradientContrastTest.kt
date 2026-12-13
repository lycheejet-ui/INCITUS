package com.incitus.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 渐变背景对比度回归测试(F17 无障碍)。
 *
 * 训练主屏背景是三段垂直渐变,文字叠在其上。此前只对纯色铺底做过校验,
 * 渐变两端完全未覆盖,导致实际渲染存在两类结构性缺陷:
 *
 *  1. 浅色模式渐变末端用 `deepen(0.26)`,把 clay 的相对亮度从 0.243 压到 0.180,
 *     深色前景对比度从 4.94:1 跌到 **2.98:1**——低于 AA,且数学上不可能靠调前景救回;
 *  2. 次要文字用 `copy(alpha = 0.62…0.78)`,合成后对比度线性跌落至 **2.07:1**。
 *
 * 修复方式:浅色模式渐变改为纯提亮([phaseGradientStops]);前景色对**全部**停靠点
 * 取最差比值选色([contentOnGradient]);次要文字显式混色并夹取安全幅度([softContentOn])。
 * 本测试锁定该结果,并保证任何一端的停靠点被改动都会立即失败。
 */
class GradientContrastTest {

    private data class Combo(
        val palette: IncitusPalette,
        val isDark: Boolean,
        val phase: String,
        val stops: List<Color>
    )

    private fun combos(): List<Combo> = buildList {
        IncitusPalettes.all.forEach { palette ->
            listOf(false, true).forEach { isDark ->
                add(Combo(palette, isDark, "work", phaseGradientStops(palette.workBackground(isDark), isDark)))
                add(Combo(palette, isDark, "rest", phaseGradientStops(palette.restBackground(isDark), isDark)))
            }
        }
    }

    /** 前景色在**每一个**停靠点上的最差对比度。 */
    private fun worstRatio(foreground: Color, stops: List<Color>): Float {
        val fgLuminance = foreground.luminance()
        return stops.minOf { contrastRatio(it.luminance(), fgLuminance) }
    }

    @Test
    fun phase_gradient_always_has_three_stops() {
        combos().forEach { combo ->
            assertEquals(
                "${combo.palette.key}/${combo.phase}/isDark=${combo.isDark} 渐变停靠点数量异常",
                3,
                combo.stops.size
            )
        }
    }

    @Test
    fun primary_text_meets_wcag_aa_on_every_gradient_stop() {
        val failures = combos().mapNotNull { combo ->
            val ratio = worstRatio(contentOnGradient(combo.stops), combo.stops)
            if (ratio < MIN_CONTRAST_RATIO) {
                "${combo.palette.key}/${combo.phase}/isDark=${combo.isDark} -> %.2f:1".format(ratio)
            } else {
                null
            }
        }
        assertTrue("以下渐变组合的主文字低于 WCAG AA 4.5:1: $failures", failures.isEmpty())
    }

    @Test
    fun light_mode_gradient_never_darkens_below_threshold() {
        // 浅色模式若引入压暗停靠点,末端亮度会跌出 AA 可达范围,这里直接锁定"只提亮"。
        val failures = mutableListOf<String>()
        IncitusPalettes.all.forEach { palette ->
            listOf("work" to palette.workBackground(false), "rest" to palette.restBackground(false))
                .forEach { (name, base) ->
                    val stops = phaseGradientStops(base, isDark = false)
                    stops.forEachIndexed { index, stop ->
                        if (stop.luminance() < base.luminance()) {
                            failures += "${palette.key}/$name 停靠点 #$index 比铺底色更暗"
                        }
                    }
                }
        }
        assertTrue("浅色模式渐变不得压暗: $failures", failures.isEmpty())
    }

    @Test
    fun secondary_text_keeps_aa_after_blending() {
        val failures = combos().mapNotNull { combo ->
            val foreground = contentOnGradient(combo.stops)
            val muted = softContentOn(foreground, combo.stops, preferBlend = 0.38f)
            val ratio = worstRatio(muted, combo.stops)
            if (ratio < MIN_CONTRAST_RATIO) {
                "${combo.palette.key}/${combo.phase}/isDark=${combo.isDark} -> %.2f:1".format(ratio)
            } else {
                null
            }
        }
        assertTrue("以下渐变组合的次要文字低于 WCAG AA 4.5:1: $failures", failures.isEmpty())
    }

    @Test
    fun soft_content_never_breaks_contrast_even_when_blend_is_aggressive() {
        // 即使调用方要求混到 100%,也必须夹取回安全范围,不允许"参数越界即失去可读性"。
        combos().forEach { combo ->
            val foreground = contentOnGradient(combo.stops)
            val muted = softContentOn(foreground, combo.stops, preferBlend = 1f)
            val ratio = worstRatio(muted, combo.stops)
            assertTrue(
                "${combo.palette.key}/${combo.phase}/isDark=${combo.isDark} 混满仍跌破 AA: %.2f:1".format(ratio),
                ratio >= MIN_CONTRAST_RATIO
            )
        }
    }

    @Test
    fun tint_away_from_never_lowers_text_contrast() {
        // 容器底纹从背景朝远离前景的方向偏移,叠上后文字对比度必须单调上升。
        combos().forEach { combo ->
            val base = combo.stops.last()
            val foreground = contentOnGradient(combo.stops)
            val before = contrastRatio(base.luminance(), foreground.luminance())
            listOf(0.08f, 0.10f, 0.12f, 0.14f, 0.16f, 0.18f).forEach { amount ->
                val tinted = tintAwayFrom(base, foreground, amount)
                val after = contrastRatio(tinted.luminance(), foreground.luminance())
                assertTrue(
                    "${combo.palette.key}/${combo.phase}/isDark=${combo.isDark} amount=$amount " +
                        "底纹降低了对比度: %.2f:1 -> %.2f:1".format(before, after),
                    after >= before
                )
            }
        }
    }

    @Test
    fun content_on_gradient_picks_worst_stop_not_middle() {
        // clay 浅色 work:中间停靠点比两端更亮,只用中间点会选出与实际不符的前景色。
        val base = IncitusPalettes.all[0].workBackground(isDark = false)
        val stops = phaseGradientStops(base, isDark = false)
        val chosen = contentOnGradient(stops)
        assertEquals(Color(0xFF1A1817), chosen)
        assertTrue(
            "渐变选色必须覆盖最差端,当前最差仅 %.2f:1".format(worstRatio(chosen, stops)),
            worstRatio(chosen, stops) >= MIN_CONTRAST_RATIO
        )
    }

    @Test
    fun blend_endpoints_are_exact() {
        val from = Color(0xFF112233)
        val to = Color(0xFFAABBCC)
        assertEquals(from, blend(from, to, 0f))
        assertEquals(to, blend(from, to, 1f))
        // 越界参数被夹取,避免调用方传入负数 / 超界值产生非法颜色
        assertEquals(from, blend(from, to, -3f))
        assertEquals(to, blend(from, to, 7f))
    }
}
