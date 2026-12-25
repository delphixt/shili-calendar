/*
 * WidgetPinHelper.kt —— 从 App 内请求把「时历倒计时」小部件添加到桌面（V2.6：回归标准原生路线）
 * ============================================================================
 * V2.5 真机回归（两项致命问题）：
 *   1) 设置页点「向桌面添加小部件」弹「正在努力适配中，请耐心等待」；
 *   2) 桌面小部件中心里完全搜索不到「时历」，无法添加任何尺寸。
 *
 * 根因（小米官方《小部件适配常见问题 Q&A》与《提交审核与上传操作指南》原文）：
 *   - <meta-data android:name="miuiWidget" android:value="true"/> 是「小米小部件」
 *     专有标识，只有已在小米小部件开放平台审核上架的小部件才应声明；
 *   - 官方明确：「小部件中心展示的都是已通过审核正式上线的小部件」，
 *     且「小米小部件展示在小部件中心以后，安卓原生组件池里就不会显示这个小部件」；
 *   - 因此本地安装的 App 一旦声明 miuiWidget=true，会被系统导向需要联网拉取
 *     上线配置的小部件详情页（表现为「正在努力适配中」），同时在原生组件池里被隐藏，
 *     于是从桌面完全找不到本 App；
 *   - V2.5 的 addType=appWidgetDetail + successCallback=null 正是这条「已上架详情页」路径。
 *
 * V2.6 修复：
 *   1) Manifest 全部 6 个 receiver 移除 miuiWidget 与 miui.appwidget.action.APPWIDGET_UPDATE，
 *      回归标准 Android 原生 AppWidget；原生入口为
 *      「桌面双指捏合 → 小部件 → 右上角搜索 → 应用列表底部『安卓原生小部件』→ 时历」。
 *   2) App 内添加改为标准 AOSP requestPinAppWidget(provider, null, callback)，
 *      由桌面弹出确认框，成功后回调刷新全部尺寸。
 *   3) 保留 HyperOS「创建桌面快捷方式」AppOps(10017) 检测与权限直达按钮：
 *      部分 Redmi / HyperOS 上未开启该权限时，桌面会静默拒绝 Pin 请求。
 *
 * 权限结论：
 *   应用内添加不需要申请任何运行时权限，也不使用系统签名级 BIND_APPWIDGET；
 *   「创建桌面快捷方式」为系统特殊权限，由用户在系统设置中手动开启。
 *
 * 教学注释：
 *   requestPinAppWidget 只负责向桌面发起请求，最终放置由桌面完成；
 *   successCallback 仅在用户确认添加成功后触发，失败时系统不会回调。
 * ============================================================================
 */
package com.shili.calendar.widget

import android.app.AppOpsManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.widget.Toast
import com.shili.calendar.R

/** 用户确认添加成功后，系统回调本 Receiver（仅用于提示 + 立即刷新一次） */
const val ACTION_PIN_SUCCESS = "com.shili.calendar.widget.PIN_SUCCESS"

/** 小米「创建桌面快捷方式」AppOps 操作码（社区与 MIUI 权限检测器实测值） */
private const val MIUI_OP_CREATE_SHORTCUT = 10017

/** 小部件添加请求结果：用于 App 内给出准确的引导文案 */
data class PinResult(
    val accepted: Boolean,
    val reason: String,
    /** 是否建议引导用户开启「创建桌面快捷方式」权限 */
    val suggestPermission: Boolean = false
)

object WidgetPinHelper {

    /** 当前桌面是否支持「请求添加小部件」 */
    fun isSupported(context: Context): Boolean =
        runCatching {
            AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported
        }.getOrDefault(false)

    /** 是否运行在小米 / Redmi / HyperOS 环境 */
    fun isXiaomi(): Boolean {
        val manufacturer = Build.MANUFACTURER.orEmpty()
        val miuiVersion = runCatching {
            System.getProperty("ro.miui.ui.version.name").orEmpty()
        }.getOrDefault("")
        return manufacturer.equals("xiaomi", ignoreCase = true) ||
            manufacturer.equals("redmi", ignoreCase = true) ||
            miuiVersion.isNotBlank()
    }

    /** 小米「创建桌面快捷方式」是否已授权；非小米设备返回 true */
    fun hasHomeShortcutPermission(context: Context): Boolean {
        if (!isXiaomi()) return true
        return runCatching {
            val ops = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                ?: return true
            // 小米自定义 AppOps 操作码 10017 仅存在于运行时，SDK stub 只暴露 String 重载，
            // 因此用反射调用 int 重载；反射失败时保守视为已授权，避免误拦截。
            val method = AppOpsManager::class.java.getMethod(
                "checkOpNoThrow",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                String::class.java
            )
            val mode = method.invoke(ops, MIUI_OP_CREATE_SHORTCUT, Process.myUid(), context.packageName) as? Int
            mode == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(true)
    }

    /** 直达小米「创建桌面快捷方式」特殊权限页；失败时退回应用详情页 */
    fun openShortcutPermissionSettings(ctx: Context) {
        val miui = Intent("miui.intent.action.APP_PERM_EDITOR").setClassName(
            "com.miui.securitycenter",
            "com.miui.permcenter.permissions.PermissionsEditorActivity"
        ).putExtra("extra_pkgname", ctx.packageName)
        val target = runCatching {
            if (ctx.packageManager.resolveActivity(miui, 0) != null) miui else null
        }.getOrDefault(null) ?: Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", ctx.packageName, null)
        )
        runCatching { ctx.startActivity(target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { Toast.makeText(ctx, "无法打开权限设置，请在系统设置中找到「桌面快捷方式」", Toast.LENGTH_LONG).show() }
    }

    /**
     * 向桌面请求添加小部件；返回 [PinResult] 描述请求是否被桌面接受。
     * 标准 AOSP 路径：requestPinAppWidget(provider, null, callback)，无 MIUI 专有 extras。
     */
    fun requestPin(context: Context): PinResult {
        val permissionOk = hasHomeShortcutPermission(context)
        if (!isSupported(context)) {
            return PinResult(
                false,
                "当前桌面不支持应用内一键添加，请在桌面双指捏合 → 小部件 → 安卓原生小部件 → 时历选择尺寸",
                suggestPermission = !permissionOk
            )
        }
        val manager = AppWidgetManager.getInstance(context)
        val provider = ComponentName(context, CountdownWidgetReceiver::class.java)
        val callback = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, WidgetPinSuccessReceiver::class.java).setAction(ACTION_PIN_SUCCESS),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val accepted = runCatching {
            manager.requestPinAppWidget(provider, null, callback)
        }.getOrDefault(false)

        return if (accepted) {
            PinResult(
                true,
                "已向桌面发起添加请求，请在系统弹窗中确认",
                suggestPermission = !permissionOk
            )
        } else {
            PinResult(
                false,
                "桌面未弹出确认框，请在桌面双指捏合 → 小部件 → 右上角搜索 → 底部「安卓原生小部件」→ 时历添加" +
                    (if (!permissionOk) "；也可先开启「创建桌面快捷方式」权限后重试" else ""),
                suggestPermission = !permissionOk
            )
        }
    }
}

/** 添加成功回调：提示用户并立即刷新全部尺寸，保证刚放上桌面就有真实数据 */
class WidgetPinSuccessReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_PIN_SUCCESS) return
        Toast.makeText(context, R.string.widget_pin_success, Toast.LENGTH_SHORT).show()
        requestWidgetRefresh(context)
    }
}
