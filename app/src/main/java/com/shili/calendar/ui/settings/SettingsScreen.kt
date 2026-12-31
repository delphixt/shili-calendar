/*
 * SettingsScreen.kt —— 设置页（V3.5：增「字幕页左右滑」选项）
 * 作用：主题模式、农历显示开关、字幕页左右滑行为、桌面小部件入口、帮助与关于入口。
 * 教学注释（需求9/13/14 + V2.3 需求3/4/8）：
 *   - 已移除所有快捷键/手势绑定配置（用户明确不需要）。
 *   - 字幕设置已迁移到流光字幕本页（见 MarqueeTickerScreen）。
 *   - 主题模式写回 DataStore 后，MainActivity 订阅配置流即时切换配色，
 *     SettingsDataStore 同时通知桌面小部件重绘，实现「小部件主题跟随 App」。
 *   - 「向桌面添加小部件」调用系统 requestPinAppWidget()：发请求弹窗，不直接放置，
 *     不需要任何权限；桌面不支持时给出长按添加指引。
 *   - 为便于设计期预览，把纯 UI 拆成 SettingsBody，预览无需 ViewModel / DataStore。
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shili.calendar.data.settings.AppSettings
import com.shili.calendar.ui.theme.ShiLiTheme
import com.shili.calendar.util.SettingsVmFactory
import com.shili.calendar.widget.DEFAULT_WIDGET_SIZE
import com.shili.calendar.widget.PinResult
import com.shili.calendar.widget.WidgetPinHelper
import com.shili.calendar.widget.WidgetSize
import com.shili.calendar.widget.requestWidgetRefresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton

@Composable
fun SettingsScreen(
    vmFactory: () -> SettingsVmFactory,
    onHelp: () -> Unit,
    onAbout: () -> Unit
) {
    val vm: SettingsViewModel = viewModel(factory = vmFactory())
    val settings by vm.settings.collectAsState()
    val context = LocalContext.current
    // V3.1：权限预引导 → 尺寸选择（默认 3×3）→ 系统 Pin 请求 → 结果引导框
    var pinResult by remember { mutableStateOf<PinResult?>(null) }
    var showPreGuide by remember { mutableStateOf(false) }
    var showSizePicker by remember { mutableStateOf(false) }
    var selectedSize by remember { mutableStateOf(DEFAULT_WIDGET_SIZE) }

    val firePinRequest: (WidgetSize) -> Unit = { size ->
        // V2.7 对齐 FadCam：延迟 300ms 再发系统请求，避免界面切换与系统确认框抢焦点。
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            pinResult = WidgetPinHelper.requestPin(context, size)
        }, 300L)
    }

    SettingsBody(
        settings = settings,
        onTheme = { vm.setTheme(it) },
        onShowLunar = { vm.setShowLunar(it) },
        onDefaultSort = { vm.setDefaultSort(it) },
        onShowExpired = { vm.setShowExpired(it) },
        onSwipeTheme = { vm.setMarqueeSwipeTheme(it) },
        onAddWidget = {
            // HyperOS 实机证据：AppOps 10017（桌面快捷方式）被拒绝时，requestPinAppWidget 静默失败。
            // 若未读到明确「已允许」，先弹权限预引导，用户开启后进入尺寸选择。
            if (WidgetPinHelper.isXiaomi() && !WidgetPinHelper.hasHomeShortcutPermission(context)) {
                showPreGuide = true
            } else {
                showSizePicker = true
            }
        },
        onRefreshWidget = { requestWidgetRefresh(context) },
        onHelp = onHelp,
        onAbout = onAbout
    )

    if (showPreGuide) {
        WidgetPinPreGuideDialog(
            diagnostics = WidgetPinHelper.diagnostics(context),
            onDismiss = { showPreGuide = false },
            onOpenPermission = { WidgetPinHelper.openShortcutPermissionSettings(context) },
            onContinue = {
                showPreGuide = false
                showSizePicker = true
            }
        )
    }

    if (showSizePicker) {
        WidgetSizePickerDialog(
            selected = selectedSize,
            onSelect = { selectedSize = it },
            onDismiss = { showSizePicker = false },
            onConfirm = {
                showSizePicker = false
                firePinRequest(selectedSize)
            }
        )
    }

    pinResult?.let { result ->
        WidgetPinGuideDialog(
            result = result,
            onDismiss = { pinResult = null },
            onOpenPermission = { WidgetPinHelper.openShortcutPermissionSettings(context) }
        )
    }
}

/**
 * V3.1 小部件尺寸选择弹窗：默认选中 3×3。
 * Android 的 requestPinAppWidget 不能直接传宽高，这里切换目标 AppWidgetProvider，
 * 由对应 provider XML 的 targetCellWidth/Height 决定桌面初始格数。
 */
@Composable
private fun WidgetSizePickerDialog(
    selected: WidgetSize,
    onSelect: (WidgetSize) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择小部件尺寸") },
        text = {
            Column {
                Text(
                    "默认 3×3；点确认后由系统弹出添加确认框。放置后仍可拖动边角缩放。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                WidgetSize.entries.forEach { size ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onSelect(size) }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selected == size, onClick = { onSelect(size) })
                        Column(Modifier.padding(start = 6.dp)) {
                            Text(size.label, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                size.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("添加到桌面") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

/** V3.0 小米 / HyperOS 权限预引导：AppOps 10017 被拒时 requestPinAppWidget 会静默失败 */
@Composable
private fun WidgetPinPreGuideDialog(
    diagnostics: String,
    onDismiss: () -> Unit,
    onOpenPermission: () -> Unit,
    onContinue: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("先开启「桌面快捷方式」权限") },
        text = {
            Text(
                "小米 / HyperOS 会拦截应用内添加小部件的系统确认框，直到开启本应用的「桌面快捷方式」权限。\n\n" +
                    "操作路径：点「打开权限设置」→ 权限管理 → 其他权限 → 桌面快捷方式 → 选择「始终允许」→ " +
                    "返回本页点「继续添加」。\n\n" +
                    "已开启过的可直接点「继续添加」。\n\n" +
                    "真机诊断：$diagnostics"
            )
        },
        confirmButton = { TextButton(onClick = onContinue) { Text("继续添加") } },
        dismissButton = {
            TextButton(onClick = { onOpenPermission(); onDismiss() }) { Text("打开权限设置") }
        }
    )
}

/** V2.8 / V3.0：小部件添加结果引导弹窗（原生入口路径 + 四档尺寸名称 + 权限直达 + 诊断） */
@Composable
private fun WidgetPinGuideDialog(
    result: PinResult,
    onDismiss: () -> Unit,
    onOpenPermission: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加桌面小部件") },
        text = {
            Text(
                "${result.reason}\n\n" +
                    "手动添加（小米 / Redmi）：桌面双指捏合 → 小部件 → 右上角搜索「时历」" +
                    "→ 应用列表底部「安卓原生小部件」→ 选尺寸添加。\n\n" +
                    "默认尺寸（放置后拖动边角可继续缩放）：\n" +
                    "· 倒计时 2×2（正方形）· 倒计时 3×2（横向）\n" +
                    "· 倒计时 3×3（正方形）· 倒计时 4×3（横向大）\n\n" +
                    "若应用内始终无弹窗：在「设置 → 应用设置 → 应用管理 → 时历 → " +
                    "权限管理 → 其他权限 → 桌面快捷方式」中设为「始终允许」后重试。\n\n" +
                    "真机诊断：${result.diagnostics}"
            )
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("知道了") } },
        dismissButton = if (result.suggestPermission) {
            { TextButton(onClick = { onOpenPermission(); onDismiss() }) { Text("开启快捷方式权限") } }
        } else null
    )
}

/** 设计期预览：小部件尺寸选择弹窗（默认 3×3） */
@Preview(name = "小部件尺寸选择弹窗", showBackground = true)
@Composable
private fun WidgetSizePickerDialogPreview() {
    ShiLiTheme {
        WidgetSizePickerDialog(
            selected = DEFAULT_WIDGET_SIZE,
            onSelect = {},
            onDismiss = {},
            onConfirm = {}
        )
    }
}

/** 设计期预览：添加小部件引导弹窗（HyperOS 权限引导态） */
@Preview(name = "添加小部件引导弹窗", showBackground = true)
@Composable
private fun WidgetPinGuideDialogPreview() {
    ShiLiTheme {
        WidgetPinGuideDialog(
            result = PinResult(false, "桌面未弹出确认框", suggestPermission = true),
            onDismiss = {},
            onOpenPermission = {}
        )
    }
}

/** 纯 UI 设置页：Preview 与运行时共用，保证设计期所见即运行时所得 */
@Composable
private fun SettingsBody(
    settings: AppSettings,
    onTheme: (String) -> Unit,
    onShowLunar: (Boolean) -> Unit,
    onDefaultSort: (String) -> Unit,
    onShowExpired: (Boolean) -> Unit,
    onSwipeTheme: (Boolean) -> Unit,
    onAddWidget: () -> Unit,
    onRefreshWidget: () -> Unit,
    onHelp: () -> Unit,
    onAbout: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Text("设置", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))

        // 主题模式（写回 DataStore 后 MainActivity 与小部件同步重组主题）
        Text("主题模式", style = MaterialTheme.typography.titleMedium)
        Row {
            listOf("SYSTEM" to "跟随系统", "LIGHT" to "浅色", "DARK" to "深色").forEach { (value, label) ->
                FilterChip(
                    selected = settings.themeMode == value,
                    onClick = { onTheme(value) },
                    label = { Text(label) },
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }
        Text(
            "小部件主题跟随此选项变化。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )

        Divider(Modifier.padding(vertical = 16.dp))

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("倒计时卡片显示农历", modifier = Modifier.weight(1f))
            Switch(checked = settings.showLunar, onCheckedChange = onShowLunar)
        }

        Divider(Modifier.padding(vertical = 16.dp))

        Text("必要设置", style = MaterialTheme.typography.titleMedium)
        Text("倒计时默认排序", style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 8.dp))
        Row {
            listOf("DATE" to "日期", "DAYS" to "剩余", "TITLE" to "名称", "CREATE" to "创建").forEach { (value, label) ->
                FilterChip(
                    selected = settings.defaultSort == value,
                    onClick = { onDefaultSort(value) },
                    label = { Text(label) },
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("显示已过期倒计时（始终排在列表末尾）", modifier = Modifier.weight(1f))
            Switch(checked = settings.showExpired, onCheckedChange = onShowExpired)
        }

        Divider(Modifier.padding(vertical = 16.dp))

        // V3.5 需求2：字幕页左右滑选项由字幕设置面板迁移至全局设置页
        Text("字幕页左右滑", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = settings.marqueeSwipeTheme,
                onClick = { onSwipeTheme(true) },
                label = { Text("切换预置主题（默认）") }
            )
            FilterChip(
                selected = !settings.marqueeSwipeTheme,
                onClick = { onSwipeTheme(false) },
                label = { Text("切换页面") }
            )
        }
        Text(
            "默认在字幕页左右滑循环切换预置主题并轻提示主题名；选「切换页面」则恢复全局左右滑换页。上下滑打开设置不受影响。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )

        Divider(Modifier.padding(vertical = 16.dp))

        // V2.3 需求3/4/8：桌面小部件入口、主题跟随与刷新机制说明
        Text("桌面小部件", style = MaterialTheme.typography.titleMedium)
        SettingsEntry(
            title = "向桌面添加倒计时小部件",
            subtitle = "可选 2×2 / 3×2 / 3×3 / 4×3（默认 3×3）；小米/HyperOS 先引导权限",
            onClick = onAddWidget
        )
        SettingsRowDivider()
        Text(
            "· 主题跟随APP实时变化。\n" +
                "· 点上方入口可先选尺寸（默认 3×3），再由系统弹确认框；四档「倒计时 2×2 / 3×2 / 3×3 / 4×3」放置后也可拖动边角缩放。\n" +
                "· 自动刷新：系统每 30 分钟 + 每日零点 + App 内改动即时同步，无需常驻后台服务。\n" +
                "· 手动刷新：点小部件右上角「↻」立即更新（国产 ROM 冻结后台时可用）。\n" +
                "· 点小部件空白处打开倒计时首页；点某一条会在APP定位并高亮该条目。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )
        TextButton(onClick = onRefreshWidget) { Text("立即刷新已添加的小部件") }

        Divider(Modifier.padding(vertical = 16.dp))

        Text("其他", style = MaterialTheme.typography.titleMedium)
        SettingsEntry("帮助", "常见问题与口径说明", onHelp)
        SettingsRowDivider()
        SettingsEntry("关于", "版本信息与历法内核说明", onAbout)

        Spacer(Modifier.height(24.dp))
        Text("其余流光字幕设置已移至字幕页右上角齿轮中。",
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

/** 设计期预览：整个设置页（含桌面小部件入口与刷新说明） */
@Preview(name = "设置页（含桌面小部件入口）", showBackground = true, showSystemUi = true)
@Composable
private fun SettingsScreenPreview() {
    ShiLiTheme {
        SettingsBody(
            settings = AppSettings(),
            onTheme = {}, onShowLunar = {}, onDefaultSort = {}, onShowExpired = {}, onSwipeTheme = {},
            onAddWidget = {}, onRefreshWidget = {}, onHelp = {}, onAbout = {}
        )
    }
}

/** 设计期预览：设置条目外观（纯 UI，不依赖 ViewModel；演示如何修改文字/间距/箭头） */
@Preview(name = "设置条目", showBackground = true)
@Composable
private fun SettingsEntryPreview() {
    ShiLiTheme {
        Column(Modifier.padding(16.dp)) {
            SettingsEntry("主题模式", "跟随系统 / 浅色 / 深色") {}
            SettingsRowDivider()
            SettingsEntry("向桌面添加倒计时小部件", "可选尺寸，默认 3×3") {}
            SettingsRowDivider()
            SettingsEntry("帮助与说明", "查看各功能用法与历法口径") {}
        }
    }
}
