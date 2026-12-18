package com.incitus.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.incitus.ui.components.IncitusMark
import kotlinx.coroutines.launch

private data class OnboardingPage(
    val icon: ImageVector,
    val title: String,
    val body: String,
    val bullets: List<String>
)

private val pages = listOf(
    OnboardingPage(
        icon = Icons.Filled.PlayArrow,
        title = "欢迎使用 INCITUS",
        body = "13 分 05 秒,一套完整的杠铃片 HIIT。打开即练,不需要注册,也没有广告。",
        bullets = listOf("4 个 Block,共 17 个动作", "全程本地语音与配图,离线可用")
    ),
    OnboardingPage(
        icon = Icons.AutoMirrored.Filled.List,
        title = "训练节奏",
        body = "每个动作 30 秒,跟随倒计时与语音提示,专注完成每一次发力。",
        bullets = listOf("5 秒准备 → 30 秒训练", "动作间休息 15 秒,Block 间休息 30 秒", "倒数 3 秒有语音提醒")
    ),
    OnboardingPage(
        icon = Icons.Filled.Info,
        title = "杠铃片准备",
        body = "整套动作以单片杠铃片完成,建议 10 kg。徒手动作无需器械。",
        bullets = listOf("13 个动作使用杠铃片", "4 个动作为徒手", "开始前确认地面防滑")
    ),
    OnboardingPage(
        icon = Icons.Filled.Star,
        title = "换边机制",
        body = "有 4 个动作需要左右(或双向)各做 15 秒。中途换边时不会有语音打断你。",
        bullets = listOf("第 15 秒配图卡片闪烁", "同时按设置强度震动提醒", "看屏幕或感受震动即可换边")
    ),
    OnboardingPage(
        icon = Icons.Filled.DateRange,
        title = "完成之后",
        body = "训练结束会自动打卡,可以在历史里查看连续天数,也可以生成分享卡片。",
        bullets = listOf("打卡日历与连续天数统计", "一键生成训练卡片分享到微信")
    )
)

/**
 * 首次安全引导(v3.0 F11):5 页 HorizontalPager,跳过按钮常驻。
 */
@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val accent = colors.primary
    val contentColor = colors.onBackground

    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val isLast = pagerState.currentPage == pages.lastIndex

    BackHandler(enabled = true) {
        if (pagerState.currentPage > 0) {
            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
        }
    }

    Surface(color = colors.background, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IncitusMark(Modifier.size(34.dp), boltColor = com.incitus.ui.theme.LocalIncitusPalette.current.workColorDark)
                Spacer(Modifier.width(6.dp))
                Text("INCITUS", color = contentColor, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = onFinish,
                    modifier = Modifier.semantics { contentDescription = "跳过引导" }
                ) {
                    Text("跳过", color = colors.onSurfaceVariant, fontSize = 13.sp)
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { page ->
                val item = pages[page]
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = maxHeight)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 32.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .background(colors.primaryContainer, RoundedCornerShape(28.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = colors.onPrimaryContainer,
                            modifier = Modifier.size(42.dp)
                        )
                    }

                    Spacer(Modifier.height(34.dp))

                    Text(
                        text = item.title,
                        fontSize = 27.sp,
                        fontWeight = FontWeight.Black,
                        color = contentColor,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(14.dp))

                    Text(
                        text = item.body,
                        fontSize = 14.sp,
                        lineHeight = 23.sp,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(26.dp))

                    item.bullets.forEach { bullet ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .background(colors.primaryContainer, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = colors.onPrimaryContainer,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = bullet,
                                fontSize = 13.sp,
                                color = contentColor
                            )
                        }
                    }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                repeat(pages.size) { index ->
                    val active = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(7.dp)
                            .width(if (active) 22.dp else 7.dp)
                            .background(
                                color = if (active) accent else colors.outlineVariant,
                                shape = CircleShape
                            )
                    )
                }
            }

            Surface(
                onClick = {
                    if (isLast) {
                        onFinish()
                    } else {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    }
                },
                shape = RoundedCornerShape(20.dp),
                color = accent,
                contentColor = colors.onPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp)
                    .height(58.dp)
                    .semantics { contentDescription = if (isLast) "开始训练" else "下一页" }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (isLast) "开始训练" else "下一页",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(30.dp))
        }
    }
}
