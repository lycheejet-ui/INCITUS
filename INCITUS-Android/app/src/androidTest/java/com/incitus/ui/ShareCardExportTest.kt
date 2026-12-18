package com.incitus.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.incitus.domain.ShareCardRenderer
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 分享卡片导出的像素级测试。
 *
 * [com.incitus.domain.ShareCardStorageTest] 只验证 `flattenOntoOpaqueBlack` 对全透明位图的效果。
 * 本测试用与 `ShareCardScreen` 相同的 28dp 圆角几何绘制一张卡片位图,确认圆角外的像素
 * 在导出前是透明(这正是部分查看器把它渲染成白色的原因),导出后变为不透明黑色,而
 * 卡片本体颜色保持不变。
 *
 * 不使用 `GraphicsLayer.toImageBitmap()`:API 34 的 `aosp_atd` 无窗口模拟器上
 * `Bitmap.createBitmap(Picture)` 可能返回 null,导致与实现无关的环境差异。
 */
@RunWith(AndroidJUnit4::class)
class ShareCardExportTest {

    @Test
    fun rounded_card_with_transparent_corners_exports_opaque_black_corners() {
        val size = 220
        val cardColor = 0xFF6F8AA6.toInt()
        val card = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        try {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardColor }
            val radius = 28f
            Canvas(card).drawRoundRect(
                RectF(0f, 0f, size.toFloat(), size.toFloat()),
                radius,
                radius,
                paint
            )

            for (corner in corners(size, size)) {
                assertEquals(
                    "corner $corner of the rounded card must start transparent",
                    0,
                    card.getPixel(corner.first, corner.second) ushr 24
                )
            }

            val exported = ShareCardRenderer.flattenOntoOpaqueBlack(card)
            try {
                for (corner in corners(exported.width, exported.height)) {
                    val pixel = exported.getPixel(corner.first, corner.second)
                    assertEquals("corner $corner must be opaque after export", 0xFF, pixel ushr 24)
                    assertEquals("corner $corner must be black after export", 0x000000, pixel and 0xFFFFFF)
                }
                val center = exported.getPixel(exported.width / 2, exported.height / 2)
                assertEquals("card body must stay opaque", 0xFF, center ushr 24)
                assertEquals("card body colour must survive export", 0x6F8AA6, center and 0xFFFFFF)
            } finally {
                exported.recycle()
            }
        } finally {
            card.recycle()
        }
    }

    private fun corners(width: Int, height: Int) =
        listOf(0 to 0, width - 1 to 0, 0 to height - 1, width - 1 to height - 1)
}
