package com.incitus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.incitus.domain.ShareCardRenderer
import com.incitus.ui.theme.IncitusTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 分享卡片导出的端到端像素测试。
 *
 * [ShareCardStorageTest] 只验证 `flattenOntoOpaqueBlack` 对全透明位图的效果，属于
 * 合成逻辑本身。本测试补上前提:用与 `ShareCardScreen` 相同的 `graphicsLayer.record`
 * 加 `clip(RoundedCornerShape)` 结构真实抓帧,确认四角确实是透明像素(这正是导出图
 * 在部分查看器里露白的原因),再确认导出后四角变为不透明黑。
 */
@RunWith(AndroidJUnit4::class)
class ShareCardExportTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun clipped_capture_leaves_transparent_corners_that_export_fills_black() {
        var layer: GraphicsLayer? = null

        composeRule.setContent {
            val graphicsLayer = rememberGraphicsLayer()
            SideEffect { layer = graphicsLayer }
            IncitusTheme(darkTheme = false, dynamicColor = false, paletteIndex = 0) {
                Box(
                    modifier = Modifier
                        .testTag(CARD_TAG)
                        .size(220.dp)
                        .drawWithContent {
                            graphicsLayer.record { this@drawWithContent.drawContent() }
                            drawLayer(graphicsLayer)
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(28.dp))
                            .background(Color(0xFF6F8AA6))
                    )
                }
            }
        }
        composeRule.onNodeWithTag(CARD_TAG).assertExists()
        composeRule.waitForIdle()

        val captured = runBlocking { requireNotNull(layer).toImageBitmap().asAndroidBitmap() }
        try {
            // 真实抓帧返回 Config#HARDWARE,像素读取必须先降级;这也正是
            // flattenOntoOpaqueBlack 里 HARDWARE 分支存在的理由。
            val readable = captured.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
                ?: error("unable to obtain a software copy of the capture")
            try {
                // 抓帧尺寸是像素,220.dp 在 x2.625 密度下约为 578 px。
                assertTrue(
                    "capture must cover the card, got ${readable.width}x${readable.height}",
                    readable.width >= 220 && readable.height >= 220
                )
                for (corner in corners(readable.width, readable.height)) {
                    assertEquals(
                        "corner $corner of the clipped capture must be transparent, " +
                            "otherwise no viewer could ever show white there",
                        0,
                        readable.getPixel(corner.first, corner.second) ushr 24
                    )
                }

                val exported = ShareCardRenderer.flattenOntoOpaqueBlack(captured)
                try {
                    for (corner in corners(exported.width, exported.height)) {
                        val pixel = exported.getPixel(corner.first, corner.second)
                        assertEquals("corner $corner must be opaque after export", 0xFF, pixel ushr 24)
                        assertEquals("corner $corner must be black after export", 0x000000, pixel and 0xFFFFFF)
                    }
                    // 卡片本体必须原样保留,不能被底板整片盖掉。
                    val center = exported.getPixel(exported.width / 2, exported.height / 2)
                    assertEquals("card body must stay opaque", 0xFF, center ushr 24)
                    assertEquals("card body colour must survive export", 0x6F8AA6, center and 0xFFFFFF)
                } finally {
                    exported.recycle()
                }
            } finally {
                readable.recycle()
            }
        } finally {
            captured.recycle()
        }
    }

    private fun corners(width: Int, height: Int) =
        listOf(0 to 0, width - 1 to 0, 0 to height - 1, width - 1 to height - 1)

    private companion object {
        const val CARD_TAG = "share_card_capture_probe"
    }
}
