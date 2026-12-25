/*
 * WidgetPinHelper.kt —— 从 App 内请求添加小部件（V2.5：按小米官方文档修复无弹窗）
 * ============================================================================
 * V2.3 / V2.4 真机问题：
 *   REDMI / HyperOS 点「向桌面添加倒计时小部件」既无系统弹窗，也未添加成功。
 *
 * 根因（依据小米澎湃OS开发者平台《小部件技术规范与系统能力说明》）：
 *   1) 小米「小部件详情页」要求 receiver 声明 <meta-data android:name="miuiWidget"
 *      android:value="true"/>；V2.3/V2.4 未声明，所以 addType=appWidgetDetail 被忽略。
 *   2) 小米官方示例调用 requestPinAppWidget(provider, extras, null) —— successCallback
 *      必须为 null；V2.4 传了自定义 PendingIntent，触发 AOSP 分支而非详情页分支。
 *   3) 在 Redmi 上，AOSP 的一键添加受「创建桌面快捷方式」特殊权限（MIUI AppOps 10017）
 *      约束；未开启时会静默失败或跳过确认弹窗。
 *   4) 同功能多尺寸需要用相同 android:label 的多个 receiver 在小部件中心聚合展示。
 *
 * 权限结论：
 *   不需要任何运行时权限，也不申请系统签名级 BIND_APPWIDGET；
 *   「创建桌面快捷方式」由用户在系统特殊权限页手动开启，App 提供直达按钮。
 *
 * 教学注释：
 *   requestPinAppWidget 只负责向桌面发起请求，最终放置由桌面/小部件中心完成；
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

/** 小米桌面「创建桌面快捷方式」AppOps 操作码（社区与 MIUI 权限检测器实测值） */
private const val MIUI_OP_CREATE_SHORTCUT = 10017

/** 小米小部件系统能力查询 URI */
private const val MIUI_WIDGET_CAPABILITY_URI = "content://com.miui.personalassistant.widget.external"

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

    /** 是否支持小米「小部件详情页」（官方 ContentProvider 查询，需在工作线程调用） */
    fun isMiuiWidgetDetailPageSupported(context: Context): Boolean = runCatching {
        val bundle = context.contentResolver.call(
            Uri.parse(MIUI_WIDGET_CAPABILITY_URI),
            "isMiuiWidgetDetailPageSupported", null, null
        )
        bundle?.getBoolean("isMiuiWidgetDetailPageSupported") == true
    }.getOrDefault(false)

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
     * 小米路径：先按官方文档带 addType=appWidgetDetail + successCallback=null 打开小部件详情页；
     * 标准路径：requestPinAppWidget(provider, null, callback)。
     */
    fun requestPin(context: Context): PinResult {
        val permissionOk = hasHomeShortcutPermission(context)
        if (!isSupported(context)) {
            return PinResult(
                false,
                "当前桌面不支持应用内一键添加，请在桌面双指捏合 → 小部件 → 时历选择尺寸",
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
            // 小米官方规范：详情页调用必须传 successCallback = null，且 provider 已声明 miuiWidget=true
            if (isXiaomi() && isMiuiWidgetDetailPageSupported(context)) {
                val xiaomiExtras = android.os.Bundle().apply {
                    putString("addType", "appWidgetDetail")
                    putString("widgetName", "${context.packageName}/${provider.className}")
                }
                manager.requestPinAppWidget(provider, xiaomiExtras, null)
            } else {
                manager.requestPinAppWidget(provider, null, callback)
            }
        }.getOrDefault(false)

        return if (accepted) {
            PinResult(
                true,
                if (isXiaomi() && !permissionOk)
                    "已向小部件中心发起请求；若无弹窗，请先开启「创建桌面快捷方式」权限"
                else
                    "已向桌面发起添加，请在系统弹窗或小部件中心确认",
                suggestPermission = !permissionOk
            )
        } else {
            PinResult(
                false,
                "桌面未弹出确认框，请开启「创建桌面快捷方式」权限，或在桌面双指捏合 → 小部件 → 时历添加",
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
