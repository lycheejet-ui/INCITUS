package com.incitus.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * 训练相位配色(§6.2)。训练相位色独立于 Material ColorScheme,
 * 因此不受 Android 12+ Dynamic Color 影响。
 *
 * v3.1 起整体改为低饱和(莫兰迪 / 性冷淡)取向:主色仍是橙色,
 * 但明度与饱和度都压低,长时间盯着不刺眼。
 *
 * 每种配色提供三种用途:
 *  - [workColor] / [restColor]       浅色模式下的**铺底**色
 *  - [workColorDark] / [restColorDark] 深色模式下的**强调**色(文字、图标、按钮)
 *  - [workColorDeep] / [restColorDeep] 深色模式下的**铺底**色
 *
 * 强调色与铺底色分离,是因为深色模式下"整屏背景要够暗"和
 * "强调色要在深色底上看得清"这两个诉求方向相反。
 */
data class IncitusPalette(
    val key: String,
    val label: String,
    val workColor: Color,
    val restColor: Color,
    val workColorDark: Color,
    val restColorDark: Color,
    val workColorDeep: Color,
    val restColorDeep: Color,
    val scene: String
) {
    /** 强调色:用于文字、图标、按钮 */
    fun work(isDark: Boolean): Color = if (isDark) workColorDark else workColor
    fun rest(isDark: Boolean): Color = if (isDark) restColorDark else restColor

    /** 铺底色:用于训练屏整屏背景 */
    fun workBackground(isDark: Boolean): Color = if (isDark) workColorDeep else workColor
    fun restBackground(isDark: Boolean): Color = if (isDark) restColorDeep else restColor
}

object IncitusPalettes {

    val all: List<IncitusPalette> = listOf(
        IncitusPalette(
            key = "clay_orange",
            label = "陶土橙",
            workColor = Color(0xFFD2694A),
            restColor = Color(0xFF7C8FA3),
            workColorDark = Color(0xFFDF8A6C),
            restColorDark = Color(0xFF9DB0C2),
            workColorDeep = Color(0xFF8E4A34),
            restColorDeep = Color(0xFF3E4A57),
            scene = "主色调,低饱和橙,克制但有温度"
        ),
        IncitusPalette(
            key = "haze_blue",
            label = "雾霾蓝",
            workColor = Color(0xFF6F8AA6),
            restColor = Color(0xFF8E9E8B),
            workColorDark = Color(0xFF93AAC2),
            restColorDark = Color(0xFFA9B8A5),
            workColorDeep = Color(0xFF3C4E60),
            restColorDeep = Color(0xFF45503F),
            scene = "冷静,长时间训练不刺眼"
        ),
        IncitusPalette(
            key = "sage",
            label = "鼠尾草绿",
            workColor = Color(0xFF7E9478),
            restColor = Color(0xFFA98E76),
            workColorDark = Color(0xFFA0B69A),
            restColorDark = Color(0xFFC3A98F),
            workColorDeep = Color(0xFF47543F),
            restColorDeep = Color(0xFF5C4A3A),
            scene = "自然,有呼吸感"
        ),
        IncitusPalette(
            key = "dusty_violet",
            label = "灰紫",
            workColor = Color(0xFF96839A),
            restColor = Color(0xFF7C8FA3),
            workColorDark = Color(0xFFB5A2B8),
            restColorDark = Color(0xFF9DB0C2),
            workColorDeep = Color(0xFF4F4253),
            restColorDeep = Color(0xFF3E4A57),
            scene = "安静的高级灰"
        ),
        IncitusPalette(
            key = "oat",
            label = "燕麦",
            workColor = Color(0xFFA98A66),
            restColor = Color(0xFF7E9478),
            workColorDark = Color(0xFFC4A582),
            restColorDark = Color(0xFFA0B69A),
            workColorDeep = Color(0xFF5E4B36),
            restColorDeep = Color(0xFF47543F),
            scene = "温暖的米色基调"
        )
    )

    fun of(index: Int): IncitusPalette = all.getOrElse(index) { all[0] }
}

/**
 * 依据背景亮度选择前景色。阈值取 0.32:
 * 浅色模式铺底(如陶土橙 0.24)用白字,深色模式铺底(0.08 左右)用白字,
 * 深色模式强调色(0.35 左右)用深字,都能拿到足够对比度。
 */
fun contentOn(background: Color): Color =
    if (background.luminance() > 0.32f) Color(0xFF1A1817) else Color(0xFFFDFCFA)

/** 同色系更深一档,用于渐变收尾。 */
fun Color.deepen(factor: Float = 0.22f): Color = Color(
    red = red * (1f - factor),
    green = green * (1f - factor),
    blue = blue * (1f - factor),
    alpha = alpha
)

/** 同色系更浅一档,用于渐变起手。 */
fun Color.lighten(factor: Float = 0.18f): Color = Color(
    red = red + (1f - red) * factor,
    green = green + (1f - green) * factor,
    blue = blue + (1f - blue) * factor,
    alpha = alpha
)
