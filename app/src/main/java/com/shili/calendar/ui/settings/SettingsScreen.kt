/*
 * SettingsScreen.kt —— 设置页（V2.3：桌面小部件入口 + 刷新/主题说明）
 * 作用：主题模式、农历显示开关、桌面小部件入口、帮助与关于入口。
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
import com.shili.calendar.widget.PinResult
import com.shili.calendar.widget.WidgetPinHelper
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
    // V2.6：每次点「添加」都弹出明确的引导框，含「安卓原生小部件」入口路径与权限直达按钮
    var pinResult by remember { mutableStateOf<PinResult?>(null) }

    SettingsBody(
        settings = settings,
        onTheme = { vm.setTheme(it) },
        onShowLunar = { vm.setShowLunar(it) },
        onDefaultSort = { vm.setDefaultSort(it) },
        onShowExpired = { vm.setShowExpired(it) },
        onAddWidget = {
            // V2.7 对齐 FadCam：延迟 300ms 再发系统请求，避免界面切换与系统确认框抢焦点。
            // 仅当桌面拒绝时才弹出 App 内引导框；成功时让系统确认框独占显示。
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                val result = WidgetPinHelper.requestPin(context)
                if (!result.accepted) pinResult = result
            }, 300L)
        },
        onRefreshWidget = { requestWidgetRefresh(context) },
        onHelp = onHelp,
        onAbout = onAbout
    )

    pinResult?.let { result ->
        WidgetPinGuideDialog(
            result = result,
            onDismiss = { pinResult = null },
            onOpenPermission = { WidgetPinHelper.openShortcutPermissionSettings(context) }
        )
    }
}

/** V2.8：小部件添加引导弹窗（原生入口路径 + 四档尺寸名称 + 权限直达） */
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
                    "可用尺寸（四种固定尺寸）：\n" +
                    "· 倒计时 2×2（正方形）· 倒计时 3×2（横向）\n" +
                    "· 倒计时 3×3（正方形）· 倒计时 4×3（横向大）\n\n" +
                    "若应用内始终无弹窗：在「手机管家 → 应用管理 → 时历 → 权限」中" +
                    "允许「创建桌面快捷方式」后重试。"
            )
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("知道了") } },
        dismissButton = if (result.suggestPermission) {
            { TextButton(onClick = { onOpenPermission(); onDismiss() }) { Text("开启快捷方式权限") } }
        } else null
    )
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

        // V2.3 需求3/4/8：桌面小部件入口、主题跟随与刷新机制说明
        Text("桌面小部件", style = MaterialTheme.typography.titleMedium)
        SettingsEntry(
            title = "向桌面添加倒计时小部件",
            subtitle = "点击弹出桌面系统确认框；附「创建桌面快捷方式」权限直达",
            onClick = onAddWidget
        )
        SettingsRowDivider()
        Text(
            "· 主题跟随上方「主题模式」实时变化（跟随系统 / 浅色 / 深色）。\n" +
                "· 提供「倒计时 2×2 / 3×2 / 3×3 / 4×3」四种固定尺寸，不提供其他尺寸。\n" +
                "· 自动刷新：系统每 30 分钟 + 每日零点 + App 内改动即时同步，无需常驻后台服务。\n" +
                "· 手动刷新：点小部件右上角「↻」立即更新（国产 ROM 冻结后台时可用）。\n" +
                "· 点小部件空白处打开倒计时首页；点某一条会定位并高亮该条目。",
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

/** 设计期预览：整个设置页（含桌面小部件入口与刷新说明） */
@Preview(name = "设置页（含桌面小部件入口）", showBackground = true, showSystemUi = true)
@Composable
private fun SettingsScreenPreview() {
    ShiLiTheme {
        SettingsBody(
            settings = AppSettings(),
            onTheme = {}, onShowLunar = {}, onDefaultSort = {}, onShowExpired = {},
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
            SettingsEntry("向桌面添加倒计时小部件", "系统确认框，无需权限") {}
            SettingsRowDivider()
            SettingsEntry("帮助与说明", "查看各功能用法与历法口径") {}
        }
    }
}
