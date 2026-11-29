package com.incitus.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** 卡片底纹 */
enum class CardPattern { DOTS, RINGS, STRIPES, ARCS }

/** 卡片角落的小徽标 */
enum class CardEmblem { BOLT, PLATE, FLAME, SPARKLE }

/**
 * 分享卡片的随机外观。
 *
 * 由 [ShareData.styleSeed] 单次派生:同一张卡片反复重组结果稳定,
 * 但每次训练完成得到的卡片配色、纹理、徽标都不同。
 */
data class ShareCardStyle(
    val gradient: List<Color>,
    val accent: Color,
    val pattern: CardPattern,
    val emblem: CardEmblem,
    val flipGradient: Boolean
) {
    companion object {
        /** 全部低饱和,保证白字对比度足够 */
        private val gradients = listOf(
            listOf(Color(0xFFD2694A), Color(0xFF7E3E2B)),
            listOf(Color(0xFF6F8AA6), Color(0xFF31424F)),
            listOf(Color(0xFF7E9478), Color(0xFF3B4634)),
            listOf(Color(0xFF96839A), Color(0xFF42374A)),
            listOf(Color(0xFFA98A66), Color(0xFF4F3E2C)),
            listOf(Color(0xFFB07A6E), Color(0xFF5A342E)),
            listOf(Color(0xFF8C8F7A), Color(0xFF3D4034))
        )

        /** 点缀色:只用于徽标、数字与统计块,面积小 */
        private val accents = listOf(
            Color(0xFFF2C14E),
            Color(0xFFE8A87C),
            Color(0xFFC9D6A3),
            Color(0xFFA8C0D6),
            Color(0xFFD9B8C4),
            Color(0xFFF0D9A8)
        )

        fun fromSeed(seed: Int): ShareCardStyle {
            val random = Random(seed)
            return ShareCardStyle(
                gradient = gradients[random.nextInt(gradients.size)],
                accent = accents[random.nextInt(accents.size)],
                pattern = CardPattern.entries[random.nextInt(CardPattern.entries.size)],
                emblem = CardEmblem.entries[random.nextInt(CardEmblem.entries.size)],
                flipGradient = random.nextBoolean()
            )
        }
    }
}

/** 卡片背景:渐变 + 纹理,一次画完,方便被抓帧 */
fun Modifier.shareCardBackground(style: ShareCardStyle): Modifier = drawBehind {
    val brush = if (style.flipGradient) {
        Brush.linearGradient(
            colors = style.gradient,
            start = Offset(size.width, 0f),
            end = Offset(0f, size.height)
        )
    } else {
        Brush.linearGradient(
            colors = style.gradient,
            start = Offset(0f, 0f),
            end = Offset(size.width, size.height)
        )
    }
    drawRect(brush)
    drawCardPattern(style.pattern)
}

private fun DrawScope.drawCardPattern(pattern: CardPattern) {
    val ink = Color.White
    when (pattern) {
        CardPattern.DOTS -> {
            val step = size.width / 9f
            val radius = size.width * 0.006f
            var y = step * 0.5f
            while (y < size.height) {
                var x = step * 0.5f
                while (x < size.width) {
                    drawCircle(ink.copy(alpha = 0.11f), radius, Offset(x, y))
                    x += step
                }
                y += step
            }
        }

        CardPattern.RINGS -> {
            val origin = Offset(size.width * 0.98f, size.height * 0.04f)
            val base = size.width * 0.26f
            for (i in 1..3) {
                drawCircle(
                    color = ink.copy(alpha = 0.10f),
                    radius = base * i,
                    center = origin,
                    style = Stroke(width = size.width * 0.014f)
                )
            }
        }

        CardPattern.STRIPES -> {
            val strokeWidth = size.width * 0.13f
            var x = -size.height
            while (x < size.width + size.height) {
                drawLine(
                    color = ink.copy(alpha = 0.07f),
                    start = Offset(x, size.height),
                    end = Offset(x + size.height * 0.55f, 0f),
                    strokeWidth = strokeWidth
                )
                x += size.width * 0.30f
            }
        }

        CardPattern.ARCS -> {
            val d = size.width * 1.05f
            drawArc(
                color = ink.copy(alpha = 0.10f),
                startAngle = 180f,
                sweepAngle = 90f,
                useCenter = true,
                topLeft = Offset(size.width - d * 0.62f, size.height - d * 0.42f),
                size = Size(d, d)
            )
            drawArc(
                color = ink.copy(alpha = 0.07f),
                startAngle = 180f,
                sweepAngle = 90f,
                useCenter = true,
                topLeft = Offset(size.width - d * 0.30f, size.height - d * 0.20f),
                size = Size(d * 0.7f, d * 0.7f)
            )
        }
    }
}

/** 右上角小徽标 */
@Composable
fun CardEmblemBadge(
    emblem: CardEmblem,
    accent: Color,
    size: Dp = 42.dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .background(accent.copy(alpha = 0.18f), CircleShape)
            .border(1.dp, accent.copy(alpha = 0.40f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(size * 0.52f)) {
            drawEmblem(emblem, accent, this.size.minDimension)
        }
    }
}

/** 不带底盘的纯图形,用作卡片中部的低透明度水印 */
@Composable
fun CardEmblemShape(
    emblem: CardEmblem,
    color: Color,
    size: Dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier.size(size)) {
        drawEmblem(emblem, color, this.size.minDimension)
    }
}

private fun DrawScope.drawEmblem(emblem: CardEmblem, color: Color, box: Float) {
    when (emblem) {
        CardEmblem.BOLT -> drawPath(boltPath(box), color)
        CardEmblem.PLATE -> {
            drawCircle(color, radius = box * 0.46f, style = Stroke(width = box * 0.15f))
            drawCircle(color, radius = box * 0.12f)
        }

        CardEmblem.FLAME -> drawPath(flamePath(box), color)
        CardEmblem.SPARKLE -> drawPath(sparklePath(box), color)
    }
}

/** 闪电:与启动图标同一套坐标(纵向跨度 68 单位) */
private fun DrawScope.boltPath(box: Float): Path {
    val c = center
    val s = box / 68f
    val points = listOf(
        12f to -34f,
        -16f to 3f,
        -2f to 3f,
        -11f to 34f,
        18f to -8f,
        4f to -8f
    )
    return Path().apply {
        moveTo(c.x + points[0].first * s, c.y + points[0].second * s)
        for (i in 1 until points.size) {
            lineTo(c.x + points[i].first * s, c.y + points[i].second * s)
        }
        close()
    }
}

private fun DrawScope.flamePath(box: Float): Path {
    val w = box
    val h = box
    val left = center.x - w / 2f
    val top = center.y - h / 2f
    fun x(p: Float) = left + w * p
    fun y(p: Float) = top + h * p
    return Path().apply {
        moveTo(x(0.50f), y(0.04f))
        cubicTo(x(0.72f), y(0.30f), x(0.88f), y(0.46f), x(0.88f), y(0.64f))
        cubicTo(x(0.88f), y(0.84f), x(0.71f), y(0.96f), x(0.50f), y(0.96f))
        cubicTo(x(0.29f), y(0.96f), x(0.12f), y(0.84f), x(0.12f), y(0.64f))
        cubicTo(x(0.12f), y(0.46f), x(0.28f), y(0.30f), x(0.50f), y(0.04f))
        close()
    }
}

private fun DrawScope.sparklePath(box: Float): Path {
    val c = center
    val r = box / 2f
    val inner = r * 0.22f
    return Path().apply {
        moveTo(c.x, c.y - r)
        lineTo(c.x + inner, c.y - inner)
        lineTo(c.x + r, c.y)
        lineTo(c.x + inner, c.y + inner)
        lineTo(c.x, c.y + r)
        lineTo(c.x - inner, c.y + inner)
        lineTo(c.x - r, c.y)
        lineTo(c.x - inner, c.y - inner)
        close()
    }
}
