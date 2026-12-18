package com.incitus.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 配色对比度回归测试(F17 无障碍)。
 *
 * 训练主屏以调色板铺底、正文与提示语直接压在上面,因此铺底色与自动前景色之间
 * 必须满足 WCAG 2.1 AA 对正文的 4.5:1 要求。此前 `contentOn` 使用固定阈值 0.32,
 * 导致 5 套配色的 9 个铺底组合只有 3.08–3.58:1,本测试用于锁定修复结果。
 */
class ThemeContrastTest {

    @Test
    fun app_text_and_action_colors_remain_readable_in_every_theme() {
        IncitusPalettes.all.forEach { palette ->
            listOf(false, true).forEach { dark ->
                val scheme = incitusColorScheme(dark, palette)
                val pairs = listOf(
                    scheme.onBackground to scheme.background,
                    scheme.onSurface to scheme.surface,
                    scheme.onSurfaceVariant to scheme.surface,
                    scheme.primary to scheme.surface,
                    scheme.secondary to scheme.surface,
                    scheme.onPrimary to scheme.primary,
                    scheme.onSecondary to scheme.secondary,
                    scheme.onPrimaryContainer to scheme.primaryContainer,
                    scheme.onSecondaryContainer to scheme.secondaryContainer
                )
                pairs.forEachIndexed { index, (foreground, background) ->
                    val value = contrastRatio(foreground.luminance(), background.luminance())
                    assertTrue(
                        palette.key + " dark=" + dark + " pair=" + index + " ratio=" + value,
                        value >= MIN_CONTRAST_RATIO
                    )
                }
            }
        }
    }

    private fun ratio(background: Color): Float =
        contrastRatio(background.luminance(), contentOn(background).luminance())

    @Test
    fun every_palette_background_meets_wcag_aa_for_body_text() {
        val failures = mutableListOf<String>()
        IncitusPalettes.all.forEach { palette ->
            listOf(false, true).forEach { isDark ->
                listOf(
                    "work" to palette.workBackground(isDark),
                    "rest" to palette.restBackground(isDark)
                ).forEach { (name, background) ->
                    val value = ratio(background)
                    if (value < 4.5f) {
                        failures += "${palette.key}/$name/isDark=$isDark -> %.2f:1".format(value)
                    }
                }
            }
        }
        assertTrue("以下铺底组合低于 WCAG AA 4.5:1: $failures", failures.isEmpty())
    }

    @Test
    fun default_clay_orange_background_uses_dark_foreground() {
        val background = IncitusPalettes.all[0].workBackground(isDark = false)
        assertEquals(Color(0xFF1A1817), contentOn(background))
        assertTrue(ratio(background) >= 4.8f)
    }

    @Test
    fun deep_dark_background_uses_light_foreground() {
        val background = IncitusPalettes.all[0].workBackground(isDark = true)
        assertEquals(Color(0xFFFDFCFA), contentOn(background))
        assertTrue(ratio(background) >= 4.5f)
    }
}
