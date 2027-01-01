/*
 * Clipboard.kt —— 全局复制工具（需求5/10）
 * 作用：所有计算结果、倒计时条目、节气条目都可以一键复制到系统剪贴板。
 * 教学注释：
 *   - ClipboardManager 是系统服务，通过 Context.getSystemService 获取。
 *   - ClipData.newPlainText 创建一个纯文本剪贴项；setPrimaryClip 写入剪贴板。
 *   - 用 @Composable 的 rememberCopyText() 返回 lambda，UI 层无需关心 Context 获取细节。
 *   - 复制成功用 Snackbar 轻提示（V3.6 需求6：Android 11+ 的系统 Toast 自带应用图标且
 *     遮挡底部导航栏；Snackbar 无图标，且 Scaffold 中默认显示在底部导航栏上方）。
 *   - 仅有 Compose 环境时优先走 Snackbar；未提供（如非 Scaffold 场景）回退 Toast。
 */
package com.shili.calendar.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch

/**
 * 宿主 Scaffold 提供的 SnackbarHostState。
 * AppNavHost 在 Scaffold.snackbarHost 注入，轻提示自动显示在底部选项卡上方、无图标。
 */
val LocalSnackbarHost = compositionLocalOf<SnackbarHostState?> { null }

/**
 * 返回一个可直接调用的复制函数：(标签, 文本) -> Unit
 * 标签用于轻提示与剪贴板条目名称，文本为实际复制内容。
 */
@Composable
fun rememberCopyText(): (String, String) -> Unit {
    val context = LocalContext.current
    val snackbarHost = LocalSnackbarHost.current
    val scope = rememberCoroutineScope()
    return { label: String, text: String ->
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (manager != null) {
            manager.setPrimaryClip(ClipData.newPlainText(label, text))
            val message = "已复制：$label"
            if (snackbarHost != null) {
                scope.launch { snackbarHost.showSnackbar(message) }
            } else {
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "复制失败：系统剪贴板不可用", Toast.LENGTH_SHORT).show()
        }
    }
}

/** 非 Compose 环境（如 ViewModel）也可调用的纯函数版本 */
fun copyPlainText(context: Context, label: String, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        ?: return
    manager.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "已复制：$label", Toast.LENGTH_SHORT).show()
}
