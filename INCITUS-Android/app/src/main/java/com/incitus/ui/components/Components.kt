package com.incitus.ui.components

import android.content.Context
import android.graphics.drawable.Animatable
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.ImageView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.incitus.domain.Exercise

/**
 * 按 v3.0 命名契约 `name_<audioPrefix>.webp` 解析配图(§17.3)。
 * 支持静态与动态 WebP/GIF 动图 (API 28+ 原生硬件加速 AnimatedImageDrawable)。
 */
@Composable
fun ExerciseImage(
    exercise: Exercise,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    isPlaying: Boolean = true
) {
    val context = LocalContext.current
    val resId = remember(exercise.audioPrefix, context) {
        context.resources.getIdentifier(
            "name_${exercise.audioPrefix}",
            "drawable",
            context.packageName
        )
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (resId != 0) {
            AndroidView(
                factory = { ctx ->
                    ImageView(ctx).apply {
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        adjustViewBounds = true
                    }
                },
                update = { imageView ->
                    val drawable = ContextCompat.getDrawable(imageView.context, resId)
                    imageView.setImageDrawable(drawable)
                    imageView.contentDescription = contentDescription
                    if (isPlaying) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && drawable is AnimatedImageDrawable) {
                            drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                            drawable.start()
                        } else if (drawable is Animatable) {
                            drawable.start()
                        }
                    } else {
                        if (drawable is Animatable) {
                            drawable.stop()
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                painter = painterResource(android.R.drawable.ic_menu_gallery),
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(72.dp)
            )
        }
    }
}

/**
 * 品牌标记:深色圆盘 + 贯穿它的黄色闪电,与启动图标同一套几何。
 * 传入尺寸对应 108×108 的图标画布。
 */
@Composable
fun IncitusMark(
    modifier: Modifier = Modifier,
    circleColor: Color = Color(0xFF0D0D0D),
    boltColor: Color = Color(0xFFFFD600)
) {
    Canvas(modifier = modifier) {
        val scale = size.minDimension / 108f
        val c = center
        drawCircle(color = circleColor, radius = 27f * scale, center = c)

        val points = listOf(
            12f to -34f,
            -16f to 3f,
            -2f to 3f,
            -11f to 34f,
            18f to -8f,
            4f to -8f
        )
        val path = Path().apply {
            moveTo(c.x + points[0].first * scale, c.y + points[0].second * scale)
            for (i in 1 until points.size) {
                lineTo(c.x + points[i].first * scale, c.y + points[i].second * scale)
            }
            close()
        }
        drawPath(path, boltColor)
    }
}

/**
 * 暂停图标(两条圆角竖条)。自绘以避免引入 material-icons-extended 增加包体。
 */
@Composable
fun PauseGlyph(color: Color, size: Dp = 26.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val barWidth = this.size.width * 0.26f
        val radius = barWidth / 2f
        val top = this.size.height * 0.12f
        val height = this.size.height * 0.76f
        drawRoundRect(
            color = color,
            topLeft = Offset(this.size.width * 0.16f, top),
            size = androidx.compose.ui.geometry.Size(barWidth, height),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius)
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(this.size.width * 0.58f, top),
            size = androidx.compose.ui.geometry.Size(barWidth, height),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius)
        )
    }
}

/** 拖拽把手图标(三条横线)。 */
@Composable
fun DragHandleGlyph(color: Color, size: Dp = 22.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val stroke = this.size.height * 0.09f
        val inset = this.size.width * 0.12f
        listOf(0.28f, 0.5f, 0.72f).forEach { y ->
            drawLine(
                color = color,
                start = Offset(inset, this.size.height * y),
                end = Offset(this.size.width - inset, this.size.height * y),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * 震动工具。换边动作在相位第 15s 触发(F12 / §5.1)。
 */
object Haptics {

    fun sideSwitch(context: Context, level: Int) {
        if (level <= 0) return
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator == null || !vibrator.hasVibrator()) return
        val durationMs = if (level >= 2) 140L else 60L
        val amplitude = if (level >= 2) VibrationEffect.DEFAULT_AMPLITUDE else 90
        runCatching {
            vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
        }
    }

    fun tap(context: Context, level: Int) {
        if (level <= 0) return
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return
        if (!vibrator.hasVibrator()) return
        runCatching {
            vibrator.vibrate(VibrationEffect.createOneShot(20L, if (level >= 2) 120 else 60))
        }
    }
}
