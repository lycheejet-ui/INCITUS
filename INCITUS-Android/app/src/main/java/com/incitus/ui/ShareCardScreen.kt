package com.incitus.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.incitus.ui.components.IncitusMark
import com.incitus.domain.ShareCardRenderer
import com.incitus.domain.ShareData
import com.incitus.ui.theme.IncitusPalette
import com.incitus.ui.theme.contentOn
import kotlinx.coroutines.launch

/**
 * 分享卡片预览(v3.0 F10)。
 *
 * 用 `GraphicsLayer` 抓取卡片像素(等价于 §9.5 的 Compose 离屏渲染),
 * 再经 [ShareCardRenderer] 落盘 + FileProvider + ACTION_SEND。
 */
@Composable
fun ShareCardScreen(
    data: ShareData,
    palette: IncitusPalette,
    isDark: Boolean,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val graphicsLayer = rememberGraphicsLayer()
    var isSaving by remember { mutableStateOf(false) }
    var isSharing by remember { mutableStateOf(false) }
    val busy = isSaving || isSharing
    var saveSignal by remember { mutableIntStateOf(0) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            saveSignal += 1
        } else {
            Toast.makeText(context, "需要存储权限才能保存到相册", Toast.LENGTH_SHORT).show()
        }
    }

    // 保存到相册(Android 10+ 无需权限)
    LaunchedEffect(saveSignal) {
        if (saveSignal == 0) return@LaunchedEffect
        isSaving = true
        try {
            val bitmap = runCatching {
                ShareCardRenderer.flattenOntoOpaqueBlack(
                    graphicsLayer.toImageBitmap().asAndroidBitmap()
                )
            }.getOrNull()
            val saved = bitmap != null && ShareCardRenderer.saveToGallery(context, bitmap)
            Toast.makeText(
                context,
                if (saved) "已保存到相册 · Pictures/INCITUS" else "保存失败,请重试",
                Toast.LENGTH_SHORT
            ).show()
        } finally {
            isSaving = false
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = maxHeight)
                    .verticalScroll(rememberScrollState())
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "训练卡片",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = onClose) {
                            Icon(Icons.Filled.Close, contentDescription = "关闭")
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.78f)
                            .drawWithContent {
                                graphicsLayer.record { this@drawWithContent.drawContent() }
                                drawLayer(graphicsLayer)
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(28.dp))
                        ) {
                            ShareCardContent(data = data)
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "图片仅在本地生成 · 可存相册或分享给好友",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            onClick = {
                                if (busy) return@Surface
                                val needPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                                    ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                                    ) != PackageManager.PERMISSION_GRANTED
                                if (needPermission) {
                                    permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                } else {
                                    saveSignal += 1
                                }
                            },
                            enabled = !busy,
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .weight(1f)
                                .height(58.dp)
                                .semantics { contentDescription = "保存卡片到本地相册" }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isSaving) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                } else {
                                    Icon(
                                        Icons.Filled.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(7.dp))
                                Text("保存到本地", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        val shareContentColor = contentOn(palette.work(isDark))
                        Surface(
                            onClick = {
                                if (busy) return@Surface
                                isSharing = true
                                scope.launch {
                                    try {
                                        runCatching {
                                            val bitmap = ShareCardRenderer.flattenOntoOpaqueBlack(
                                                graphicsLayer.toImageBitmap().asAndroidBitmap()
                                            )
                                            val uri = ShareCardRenderer.saveToCache(context, bitmap)
                                            context.startActivity(ShareCardRenderer.buildShareIntent(context, uri))
                                        }.onFailure {
                                            Toast.makeText(context, "生成卡片失败,请重试", Toast.LENGTH_SHORT).show()
                                        }
                                    } finally {
                                        isSharing = false
                                    }
                                }
                            },
                            enabled = !busy,
                            shape = RoundedCornerShape(20.dp),
                            color = palette.work(isDark),
                            contentColor = shareContentColor,
                            modifier = Modifier
                                .weight(1f)
                                .height(58.dp)
                                .semantics { contentDescription = "分享训练卡片" }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isSharing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = shareContentColor
                                    )
                                } else {
                                    Icon(
                                        Icons.Filled.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(7.dp))
                                Text("分享", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Surface(
                        onClick = onClose,
                        shape = RoundedCornerShape(20.dp),
                        color = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("返回训练", fontSize = 13.sp)
                        }
                    }

                    Spacer(Modifier.height(22.dp))
                }
            }
        }
    }
}

@Composable
private fun ShareCardContent(data: ShareData) {
    val style = remember(data.styleSeed) { ShareCardStyle.fromSeed(data.styleSeed) }
    val fg = Color(0xFFFDFCFA)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .shareCardBackground(style)
    ) {
        // 中部留白处放一枚随机水印,避免画面太空
        CardEmblemShape(
            emblem = style.emblem,
            color = style.accent.copy(alpha = 0.10f),
            size = 210.dp,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = 64.dp, y = (-8).dp)
        )

        Column(
            Modifier
                .fillMaxSize()
                .padding(26.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IncitusMark(
                    modifier = Modifier.size(34.dp),
                    circleColor = fg,
                    boltColor = style.accent
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    text = "INCITUS",
                    color = fg,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 4.sp
                )
                Spacer(Modifier.weight(1f))
                CardEmblemBadge(emblem = style.emblem, accent = style.accent)
            }

            Spacer(Modifier.height(26.dp))

            Text(
                text = "训练完成",
                color = fg.copy(alpha = 0.72f),
                fontSize = 13.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = data.durationFormatted,
                color = style.accent,
                fontSize = 66.sp,
                lineHeight = 72.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-2).sp
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = data.dateTimeLine,
                color = fg.copy(alpha = 0.82f),
                fontSize = 12.sp,
                letterSpacing = 0.5.sp
            )

            Spacer(Modifier.height(20.dp))

            Box(
                modifier = Modifier
                    .width(46.dp)
                    .height(3.dp)
                    .background(style.accent.copy(alpha = 0.8f), RoundedCornerShape(2.dp))
            )

            Spacer(Modifier.height(18.dp))

            Text(
                text = data.motivation,
                color = fg,
                fontSize = 19.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                CardStat("动作", "${data.exerciseCount}", fg, style.accent)
                CardStat("Block", "${data.blockCount}", fg, style.accent)
                CardStat("间歇", "${data.restCount}", fg, style.accent)
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = "高强度间歇 · 杠铃片训练",
                color = fg.copy(alpha = 0.58f),
                fontSize = 10.sp,
                letterSpacing = 1.sp
            )
        }
    }
}

@Composable
private fun CardStat(label: String, value: String, fg: Color, accent: Color) {
    Column(
        modifier = Modifier
            .background(accent.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(
            text = value,
            color = fg,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            color = fg.copy(alpha = 0.68f),
            fontSize = 10.sp
        )
    }
}
