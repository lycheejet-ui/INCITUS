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
 * 依据背景亮度选择前景色:显式比较深/浅两种候选色的 WCAG 对比度并取更优者。
 *
 * 早期实现用固定阈值 0.32 判定,但黑白文字对比度的理论交叉点在相对亮度 ≈ 0.1791。
 * 阈值偏高会让亮度落在 0.18–0.32 区间的铺底色(默认陶土橙为 0.243)选中对比度更低的
 * 白色文字(3.50:1),而同一背景上的深色文字可达 4.94:1。改为取优后,5 套配色的
 * 浅色铺底与深色铺底全部满足 WCAG AA 4.5:1,最差组合为 4.94:1(见 `ThemeContrastTest`)。
 */
fun contentOn(background: Color): Color {
    val bgLuminance = background.luminance()
    val darkCandidate = Color(0xFF1A1817)
    val lightCandidate = Color(0xFFFDFCFA)
    val darkRatio = contrastRatio(bgLuminance, darkCandidate.luminance())
    val lightRatio = contrastRatio(bgLuminance, lightCandidate.luminance())
    return if (darkRatio >= lightRatio) darkCandidate else lightCandidate
}

/** WCAG AA 正文最小对比度。 */
const val MIN_CONTRAST_RATIO = 4.5f

/**
 * 在**渐变**背景上求解可读前景色。
 *
 * [contentOn] 只考虑单个背景色,而训练屏的背景是三段垂直渐变。
 * 若只用中间停靠点选色,渐变两端(尤其被 [deepen] 压暗的一端)可能远低于
 * AA 阈值——实测 clay 配色浅色模式的渐变末端仅 2.98:1。
 * 因此这里对所有 [backgrounds] 逐一计算,取对比度**最差**的那个作为选色依据,
 * 使前景色在整个渐变范围内都达标。
 */
fun contentOnGradient(backgrounds: List<Color>): Color {
    require(backgrounds.isNotEmpty()) { "渐变至少需要一个停靠点" }
    val darkCandidate = Color(0xFF1A1817)
    val lightCandidate = Color(0xFFFDFCFA)
    fun worstRatio(candidate: Color): Float {
        val candidateLuminance = candidate.luminance()
        return backgrounds.minOf { contrastRatio(it.luminance(), candidateLuminance) }
    }
    return if (worstRatio(darkCandidate) >= worstRatio(lightCandidate)) darkCandidate else lightCandidate
}

/**
 * 生成"退后一档"的次要文字色:与主前景同色相,但向渐变最差背景靠拢有限幅度,
 * 保证合成后的实际对比度仍不低于 [minimumRatio]。
 *
 * 直接使用 `foreground.copy(alpha = 0.62f)` 会让文字与背景混色,实际对比度
 * 从 4.94:1 跌到 2.07:1(WCAG 计算的是合成后的颜色,不是 alpha 本身)。
 * 这里改为显式混合并夹取安全幅度,视觉上仍有层次,但可读性受保证。
 */
fun softContentOn(
    foreground: Color,
    backgrounds: List<Color>,
    preferBlend: Float,
    minimumRatio: Float = MIN_CONTRAST_RATIO
): Color {
    if (backgrounds.isEmpty()) return foreground
    val foregroundLuminance = foreground.luminance()
    val worstBackground = backgrounds.minByOrNull { contrastRatio(it.luminance(), foregroundLuminance) }
        ?: return foreground
    val worstLuminance = worstBackground.luminance()

    fun ratioAt(t: Float): Float =
        contrastRatio(blend(foreground, worstBackground, t).luminance(), worstLuminance)

    val upper = preferBlend.coerceIn(0f, 1f)
    // 对比度随混色量单调下降;若连 upper 都安全则直接采用,否则二分求最大安全值。
    if (ratioAt(upper) >= minimumRatio) return blend(foreground, worstBackground, upper)

    var low = 0f
    var high = upper
    repeat(10) {
        val mid = (low + high) / 2f
        if (ratioAt(mid) >= minimumRatio) low = mid else high = mid
    }
    return blend(foreground, worstBackground, low)
}

/** 线性插值混色:`t=0` 取 [from],`t=1` 取 [to](alpha 保持 [from] 的不透明度)。 */
internal fun blend(from: Color, to: Color, t: Float): Color {
    val clamped = t.coerceIn(0f, 1f)
    return Color(
        red = from.red + (to.red - from.red) * clamped,
        green = from.green + (to.green - from.green) * clamped,
        blue = from.blue + (to.blue - from.blue) * clamped,
        alpha = from.alpha
    )
}

/**
 * 生成胶囊 / 卡片等容器的浅色底纹:从 [background] 朝**远离** [foreground] 的方向偏移。
 *
 * 早期用 `foreground.copy(alpha = 0.12f)` 铺底,合成后底色会被拉向文字色,
 * 反而压低文字对比度。远离偏移则让容器与文字对比度单调上升,
 * 既有层次感又不牺牲可读性。
 */
internal fun tintAwayFrom(background: Color, foreground: Color, amount: Float): Color =
    if (foreground.luminance() < background.luminance()) {
        blend(background, Color.White, amount)
    } else {
        blend(background, Color.Black, amount)
    }

/**
 * 训练屏用的三段渐变停靠点。
 *
 * 浅色模式**只提亮、不压暗**:[deepen] 会把铺底色的相对亮度从 0.243 拉到 0.180,
 * 深色前景的对比度随之从 4.94:1 跌到 2.98:1,低于 AA 阈值。
 * 深色模式铺底本就足够暗,保留压暗以维持层次。
 */
fun phaseGradientStops(base: Color, isDark: Boolean): List<Color> =
    if (isDark) {
        listOf(base.lighten(0.05f), base, base.deepen(0.26f))
    } else {
        listOf(base.lighten(0.22f), base.lighten(0.17f), base.lighten(0.12f))
    }

/** WCAG 2.1 相对对比度:(L1 + 0.05) / (L2 + 0.05)。 */
fun contrastRatio(luminanceA: Float, luminanceB: Float): Float {
    val lighter = maxOf(luminanceA, luminanceB)
    val darker = minOf(luminanceA, luminanceB)
    return (lighter + 0.05f) / (darker + 0.05f)
}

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
