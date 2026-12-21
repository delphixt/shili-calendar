/*
 * SettingsScreen.kt —— 设置页
 * 作用：主题模式、农历显示开关、帮助与关于入口。
 * 教学注释（需求9/13/14）：
 *   - 已移除所有快捷键/手势绑定配置（用户明确不需要）。
 *   - 字幕设置已迁移到流光字幕本页（见 MarqueeTickerScreen）。
 *   - 主题模式写回 DataStore 后，MainActivity 订阅配置流即时切换配色（见 Theme.kt）。
 */
package com.shili.calendar.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shili.calendar.ui.theme.ShiLiTheme
import com.shili.calendar.util.SettingsVmFactory

@Composable
fun SettingsScreen(
    vmFactory: () -> SettingsVmFactory,
    onHelp: () -> Unit,
    onAbout: () -> Unit
) {
    val vm: SettingsViewModel = viewModel(factory = vmFactory())
    val settings by vm.settings.collectAsState()

    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Text("设置", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))

        // 主题模式（修复：写回 DataStore 后 MainActivity 会重组主题）
        Text("主题模式", style = MaterialTheme.typography.titleMedium)
        Row {
            listOf("SYSTEM" to "跟随系统", "LIGHT" to "浅色", "DARK" to "深色").forEach { (value, label) ->
                FilterChip(
                    selected = settings.themeMode == value,
                    onClick = { vm.setTheme(value) },
                    label = { Text(label) },
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }

        Divider(Modifier.padding(vertical = 16.dp))

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("倒计时卡片显示农历", modifier = Modifier.weight(1f))
            Switch(checked = settings.showLunar, onCheckedChange = { vm.setShowLunar(it) })
        }

        Divider(Modifier.padding(vertical = 16.dp))

        Text("必要设置", style = MaterialTheme.typography.titleMedium)
        Text("倒计时默认排序", style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 8.dp))
        Row {
            listOf("DATE" to "日期", "DAYS" to "剩余", "TITLE" to "名称", "CREATE" to "创建").forEach { (value, label) ->
                FilterChip(
                    selected = settings.defaultSort == value,
                    onClick = { vm.setDefaultSort(value) },
                    label = { Text(label) },
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("显示已过期倒计时（始终排在列表末尾）", modifier = Modifier.weight(1f))
            Switch(checked = settings.showExpired, onCheckedChange = { vm.setShowExpired(it) })
        }

        Divider(Modifier.padding(vertical = 16.dp))

        Text("其他", style = MaterialTheme.typography.titleMedium)
        SettingsEntry("帮助", "常见问题与口径说明", onHelp)
        SettingsRowDivider()
        SettingsEntry("关于", "版本信息与历法内核说明", onAbout)

        Spacer(Modifier.height(24.dp))
        Text("流光字幕的设置已移至字幕页右上角齿轮中。",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("配置文件位置：/data/data/com.shili.calendar/files/datastore/app_config.pb",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsEntry(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("›", style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun SettingsRowDivider() = HorizontalDivider(Modifier.padding(vertical = 4.dp))

/** 设计期预览：设置条目外观（纯 UI，不依赖 ViewModel；演示如何修改文字/间距/箭头） */
@Preview(name = "设置条目", showBackground = true)
@Composable
private fun SettingsEntryPreview() {
    ShiLiTheme {
        Column(Modifier.padding(16.dp)) {
            SettingsEntry("主题模式", "跟随系统 / 浅色 / 深色") {}
            SettingsRowDivider()
            SettingsEntry("帮助与说明", "查看各功能用法与历法口径") {}
        }
    }
}
