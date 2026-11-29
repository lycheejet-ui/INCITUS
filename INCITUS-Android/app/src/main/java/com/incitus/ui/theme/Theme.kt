package com.incitus.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val LocalIncitusPalette = staticCompositionLocalOf { IncitusPalettes.all[0] }
val LocalIsDarkTheme = staticCompositionLocalOf { false }

private val LightBackground = Color(0xFFF5F3F0)
private val LightSurface = Color(0xFFFCFBF9)
private val DarkBackground = Color(0xFF151413)
private val DarkSurface = Color(0xFF1E1C1B)

private val IncitusTypography = Typography().let { base ->
    base.copy(
        displayLarge = base.displayLarge.copy(fontWeight = FontWeight.Bold),
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold)
    )
}

/** 超大倒计时数字专用样式(§6.3:110sp)。 */
val CountdownTextStyle = TextStyle(
    fontSize = 110.sp,
    lineHeight = 116.sp,
    fontWeight = FontWeight.Black,
    letterSpacing = (-4).sp,
    fontFeatureSettings = "tnum"
)

@Composable
fun IncitusTheme(
    darkTheme: Boolean,
    dynamicColor: Boolean,
    paletteIndex: Int,
    content: @Composable () -> Unit
) {
    val palette = IncitusPalettes.of(paletteIndex)
    val context = LocalContext.current

    val baseScheme = if (darkTheme) {
        val work = palette.workColorDark
        darkColorScheme(
            primary = work,
            onPrimary = contentOn(work),
            primaryContainer = lerp(work, DarkSurface, 0.76f),
            onPrimaryContainer = lerp(work, Color.White, 0.55f),
            secondary = palette.restColorDark,
            onSecondary = contentOn(palette.restColorDark),
            secondaryContainer = lerp(work, DarkSurface, 0.72f),
            onSecondaryContainer = lerp(work, Color.White, 0.55f),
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
        val work = palette.workColor
        lightColorScheme(
            primary = work,
            onPrimary = contentOn(work),
            primaryContainer = lerp(work, LightBackground, 0.84f),
            onPrimaryContainer = lerp(work, Color.Black, 0.28f),
            secondary = palette.restColor,
            onSecondary = contentOn(palette.restColor),
            secondaryContainer = lerp(work, LightBackground, 0.84f),
            onSecondaryContainer = lerp(work, Color.Black, 0.28f),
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
            content = content
        )
    }
}
