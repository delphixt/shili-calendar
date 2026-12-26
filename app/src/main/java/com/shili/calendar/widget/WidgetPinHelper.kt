/*
 * WidgetPinHelper.kt —— 从 App 内请求把「时历倒计时」小部件添加到桌面（V2.7：对齐可正常弹窗的参考实现）
 * ============================================================================
 * V2.6 真机问题：设置页点「向桌面添加倒计时小部件」仍无系统确认框。
 * 参考项目 anonfaded/FadCam 的 ShortcutsSettingsFragment.requestPinClockWidget()
 * 在同类国产 ROM 上可正常弹出系统确认框，逐项核对后确认三处关键差异：
 *
 *   1) 成功回调 PendingIntent 类型：
 *      FadCam 用 PendingIntent.getActivity(..., MainActivity, FLAG_IMMUTABLE)；
 *      我们 V2.6 用 getBroadcast(..., WidgetPinSuccessReceiver, ...)。
 *      标准 AOSP 虽允许任意 PendingIntent，但部分桌面只接受 Activity 类型回调，
 *      Broadcast 类型会被静默拒绝，导致连确认框都不弹。
 *   2) extras 必须为 null：FadCam 传 null，我们 V2.6 也是 null（保持一致）。
 *   3) 调用时机：FadCam 在界面弹层关闭后 postDelayed(300ms) 再发请求，
 *      避免本 App 的弹窗/状态切换与系统确认框抢焦点。V2.7 设置页同步采用。
 *   4) provider 资源：FadCam 同时提供 previewLayout 与 previewImage，
 *      V2.7 起为各档 provider 补充 previewImage，V2.8 提供四档尺寸。
 *
 * 权限结论：
 *   应用内添加不需要申请任何运行时权限，也不使用系统签名级 BIND_APPWIDGET；
 *   HyperOS「创建桌面快捷方式」为系统特殊权限，由用户在系统设置中手动开启。
 *
 * 教学注释：
 *   requestPinAppWidget 只负责向桌面发起请求，最终放置由桌面完成；
 *   successCallback 在用户确认添加成功后才触发，这里打开 MainActivity 并给出提示。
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
import com.shili.calendar.MainActivity

/** Pin 成功后打开 MainActivity 时携带的标记（用于 Toast 提示 + 立即刷新） */
const val EXTRA_WIDGET_PIN_SUCCESS = "com.shili.calendar.widget.PIN_SUCCESS"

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
     * 与 FadCam 正常实现保持一致：Activity 类型 successCallback + extras=null。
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
        val success = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_WIDGET_PIN_SUCCESS, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val accepted = runCatching {
            manager.requestPinAppWidget(provider, null, success)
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
