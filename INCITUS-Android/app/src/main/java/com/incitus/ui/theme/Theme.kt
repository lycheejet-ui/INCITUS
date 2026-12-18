package com.incitus.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp

val LocalIncitusPalette = staticCompositionLocalOf { IncitusPalettes.all[0] }
val LocalIsDarkTheme = staticCompositionLocalOf { false }

private val LightBackground = Color(0xFFF5F3F0)
private val LightSurface = Color(0xFFFCFBF9)
private val DarkBackground = Color(0xFF151413)
private val DarkSurface = Color(0xFF1E1C1B)

private val IncitusTypography = Typography().let { base ->
    base.copy(
        displayLarge = base.displayLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
        headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp),
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        bodyMedium = base.bodyMedium.copy(fontSize = 13.sp, lineHeight = 21.sp),
        labelSmall = base.labelSmall.copy(fontWeight = FontWeight.SemiBold)
    )
}

private val IncitusShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/** 超大倒计时数字专用样式(§6.3:110sp)。 */
val CountdownTextStyle = TextStyle(
    fontSize = 110.sp,
    lineHeight = 116.sp,
    fontWeight = FontWeight.Black,
    letterSpacing = (-4).sp,
    fontFeatureSettings = "tnum"
)

/** Accent inks are separate from phase backgrounds so small text remains readable. */
internal fun incitusColorScheme(darkTheme: Boolean, palette: IncitusPalette): ColorScheme =
    if (darkTheme) {
        val work = palette.workColorDark
        darkColorScheme(
            primary = work,
            onPrimary = contentOn(work),
            primaryContainer = lerp(work, DarkSurface, 0.76f),
            onPrimaryContainer = lerp(work, Color.White, 0.55f),
            secondary = palette.restColorDark,
            onSecondary = contentOn(palette.restColorDark),
            secondaryContainer = lerp(palette.restColorDark, DarkSurface, 0.72f),
            onSecondaryContainer = lerp(palette.restColorDark, Color.White, 0.55f),
            background = DarkBackground,
            onBackground = Color(0xFFEDEAE6),
            surface = DarkSurface,
            onSurface = Color(0xFFEDEAE6),
            surfaceVariant = Color(0xFF2A2725),
            onSurfaceVariant = Color(0xFFA8A29B),
            surfaceContainer = Color(0xFF1B1918),
            surfaceContainerHigh = Color(0xFF262322),
            outline = Color(0xFF5E5854),
            outlineVariant = Color(0xFF383432)
        )
    } else {
        val work = palette.workColorDeep
        lightColorScheme(
            primary = work,
            onPrimary = contentOn(work),
            primaryContainer = lerp(palette.workColor, LightBackground, 0.88f),
            onPrimaryContainer = work,
            secondary = palette.restColorDeep,
            onSecondary = contentOn(palette.restColorDeep),
            secondaryContainer = lerp(palette.restColor, LightBackground, 0.88f),
            onSecondaryContainer = palette.restColorDeep,
            background = LightBackground,
            onBackground = Color(0xFF1E1C1A),
            surface = LightSurface,
            onSurface = Color(0xFF1E1C1A),
            surfaceVariant = Color(0xFFECE8E3),
            onSurfaceVariant = Color(0xFF6A645E),
            surfaceContainer = Color(0xFFFCFBF9),
            surfaceContainerHigh = Color(0xFFF0EDE8),
            outline = Color(0xFFA9A29B),
            outlineVariant = Color(0xFFDED8D1)
        )
    }

@Composable
fun IncitusTheme(
    darkTheme: Boolean,
    dynamicColor: Boolean,
    paletteIndex: Int,
    content: @Composable () -> Unit
) {
    val palette = IncitusPalettes.of(paletteIndex)
    val context = LocalContext.current
    val baseScheme = remember(darkTheme, palette) { incitusColorScheme(darkTheme, palette) }
    val scheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        baseScheme
    }

    CompositionLocalProvider(
        LocalIncitusPalette provides palette,
        LocalIsDarkTheme provides darkTheme
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = IncitusTypography,
            shapes = IncitusShapes,
            content = content
        )
    }
}
