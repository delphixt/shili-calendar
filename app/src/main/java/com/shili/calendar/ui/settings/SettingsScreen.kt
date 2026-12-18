/*
 * SettingsScreen.kt —— 设置页（配置可视化）
 * 作用：修改主题、农历显示、字幕速度/颜色、三个手势绑定，写回 DataStore 配置文件。
 * 教学注释：所有配置改完立即通过 ViewModel 写入 DataStore，重启 App 仍保留。
 */
package com.shili.calendar.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shili.calendar.util.SettingsVmFactory

/** 手势可绑定的动作列表（快捷键自定义选项） */
private val shortcutActions = listOf("ADD_EVENT", "OPEN_MARQUEE", "REFRESH", "OPEN_SOLAR_TERM", "NONE")

@Composable
fun SettingsScreen(vmFactory: () -> SettingsVmFactory) {
    val vm: SettingsViewModel = viewModel(factory = vmFactory())
    val settings by vm.settings.collectAsState()

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("设置", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))

        // 主题模式
        Text("主题模式", style = MaterialTheme.typography.titleMedium)
        Row {
            listOf("SYSTEM", "LIGHT", "DARK").forEach { mode ->
                FilterChip(
                    selected = settings.themeMode == mode,
                    onClick = { vm.setTheme(mode) },
                    label = { Text(mode) },
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }

        Divider(Modifier.padding(vertical = 16.dp))

        // 农历显示开关
        Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text("倒计时卡片显示农历", modifier = Modifier.weight(1f))
            Switch(checked = settings.showLunar, onCheckedChange = { vm.setShowLunar(it) })
        }

        Divider(Modifier.padding(vertical = 16.dp))

        // 字幕速度
        Text("字幕滚动速度：${settings.marqueeSpeed}", style = MaterialTheme.typography.titleMedium)
        Slider(
            value = settings.marqueeSpeed.toFloat(),
            onValueChange = { vm.setMarqueeSpeed(it.toInt()) },
            valueRange = 10f..120f,
            modifier = Modifier.fillMaxWidth()
        )

        // 字幕颜色
        Text("字幕颜色", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        Row {
            listOf("#FF0000" to "红", "#00FF00" to "绿", "#FFFF00" to "黄", "#00B0FF" to "蓝").forEach { (hex, name) ->
                FilterChip(
                    selected = settings.marqueeColor == hex,
                    onClick = { vm.setMarqueeColor(hex) },
                    label = { Text(name) },
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }

        Divider(Modifier.padding(vertical = 16.dp))

        // 快捷键（手势）自定义
        Text("手势快捷键自定义", style = MaterialTheme.typography.titleMedium)
        ShortcutRow("双击", settings.shortcutDoubleTap) { vm.setDoubleTap(it) }
        ShortcutRow("长按", settings.shortcutLongPress) { vm.setLongPress(it) }
        ShortcutRow("下滑", settings.shortcutSwipeDown) { vm.setSwipeDown(it) }

        Spacer(Modifier.height(24.dp))
        Text("配置文件位置：/data/data/com.shili.calendar/files/datastore/app_config.pb",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 单个快捷键绑定行：下拉选择动作 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShortcutRow(label: String, current: String, onChange: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
            TextField(
                value = current, onValueChange = {},
                readOnly = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                modifier = Modifier.menuAnchor()
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                shortcutActions.forEach { action ->
                    DropdownMenuItem(text = { Text(action) }, onClick = { onChange(action); expanded = false })
                }
            }
        }
    }
}
