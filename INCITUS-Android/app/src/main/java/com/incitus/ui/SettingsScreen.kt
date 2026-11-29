package com.incitus.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.incitus.BuildConfig
import com.incitus.data.datastore.SettingsData
import com.incitus.ui.theme.IncitusPalettes
import com.incitus.ui.theme.LocalIsDarkTheme

/**
 * 设置页(F05 / F12 / F16)。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: SettingsData,
    onColorTheme: (Int) -> Unit,
    onDarkTheme: (Int) -> Unit,
    onVibration: (Int) -> Unit,
    onAudio: (Boolean) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        Text(
            text = "设置",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(18.dp))

        // 主题配色
        SettingsCard {
            SectionTitle("主题配色", "训练相位色独立于系统取色,不受 Dynamic Color 影响")
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IncitusPalettes.all.forEachIndexed { index, palette ->
                    val selected = settings.colorTheme == index
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(palette.workBackground(isDark))
                                .then(
                                    if (selected) {
                                        Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else Modifier
                                )
                                .clickable { onColorTheme(index) }
                                .semantics {
                                    contentDescription = "${palette.label}${if (selected) ",已选中" else ""}"
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = palette.label,
                            fontSize = 10.sp,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = IncitusPalettes.of(settings.colorTheme).scene,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(12.dp))

        // 深色模式
        SettingsCard {
            SectionTitle("主题模式", "深色变体为 5 套配色分别调校")
            Spacer(Modifier.height(12.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                val labels = listOf("跟随系统", "浅色", "深色")
                labels.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = settings.useDarkTheme == index,
                        onClick = { onDarkTheme(index) },
                        shape = SegmentedButtonDefaults.itemShape(index, labels.size),
                        label = { Text(label, fontSize = 12.sp) }
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // 震动强度
        SettingsCard {
            SectionTitle("震动强度", "换边动作第 15 秒触发震动提醒")
            Spacer(Modifier.height(12.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                val labels = listOf("关闭", "弱", "强")
                labels.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = settings.vibrationLevel == index,
                        onClick = { onVibration(index) },
                        shape = SegmentedButtonDefaults.itemShape(index, labels.size),
                        label = { Text(label, fontSize = 12.sp) }
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // 语音与取色
        SettingsCard {
            ToggleRow(
                title = "语音提示",
                subtitle = "动作名 + 要点 + 系统提示(共 49 条本地音频)",
                checked = settings.audioEnabled,
                onCheckedChange = onAudio
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                ToggleRow(
                    title = "动态取色",
                    subtitle = "Android 12+ 跟随壁纸取色(仅影响界面,不影响训练相位色)",
                    checked = settings.useDynamicColor,
                    onCheckedChange = onDynamicColor
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        SettingsCard {
            SectionTitle("关于", null)
            Spacer(Modifier.height(10.dp))
            InfoRow("应用", "INCITUS")
            InfoRow("版本", BuildConfig.VERSION_NAME)
            InfoRow("作者", "Jethro Lai")
            InfoRow("总时长", "13 分 05 秒(785s)")
            InfoRow("结构", "4 Block · 17 动作 · 49 条语音 · 17 张配图")
            InfoRow("数据", "全部本地存储,无网络请求")
        }

        Spacer(Modifier.height(100.dp))
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String?) {
    Text(
        text = title,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface
    )
    if (subtitle != null) {
        Spacer(Modifier.height(3.dp))
        Text(
            text = subtitle,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.size(12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(64.dp)
        )
        Text(
            text = value,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
