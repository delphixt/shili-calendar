/*
 * WidgetPinHelper.kt —— 从 App 内请求把「时历倒计时」小部件添加到桌面（V3.1：尺寸可选，默认 3×3）
 * ============================================================================
 * V3.1 真机反馈与方案：
 *   V3.0 已能弹出系统确认框，但 requestPinAppWidget 固定指向 2×2 的
 *   CountdownWidgetReceiver，且 Android API 没有「Pin 时传尺寸」的参数。
 *   V2.8 起本 App 已为四档尺寸各注册一个独立 AppWidgetProvider（各自声明
 *   targetCellWidth/Height），因此把目标 ComponentName 切到对应 Provider，
 *   即可真正「按所选尺寸发起 Pin」；默认选中 3×3（用户要求不能选尺寸时默认 3×3）。
 *
 * 真机证据链（V2.6 ~ V2.9 逐轮收敛）：
 *   V2.5  miuiWidget=true → 「正在努力适配中」/ 桌面找不到 App，已废弃。
 *   V2.6  去掉 MIUI 专有路线，改回标准原生 AppWidget；Pin 仍无确认框。
 *   V2.9  逐字对齐 anonfaded/FadCam 的 requestPinClockWidget()：
 *        PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), FLAG_IMMUTABLE)
 *        + extras=null + 300ms 延迟；真机仍无确认框。
 *   对照 FadCam 的 provider XML / Manifest / PendingIntent 已无差异，
 *   因此差异不在 API 写法，而在 HyperOS 的「桌面快捷方式」特殊权限：
 *     · 社区实机（Xiaomi 17 Ultra / HyperOS OS4.0.4.0 / API 37，Quodex alpha26）
 *       复现：AppOps 10017 = OP_INSTALL_SHORTCUT 被拒绝时，requestPinAppWidget
 *       无确认框且静默失败；系统设置改为「始终允许」后立即弹出确认框。
 *     · Redmi 同类报告：该权限关闭时 requestPinAppWidget 静默失败或跳过确认框。
 *   结论：V3.0 在小米 / Redmi / POCO 上先给出「权限预引导」（开启后点继续添加），
 *   并在结果弹窗里显示真实的 API / AppOps / 返回值诊断，便于真机复测定位。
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

/** 小米 / HyperOS 的 OP_INSTALL_SHORTCUT（权限管理显示为「桌面快捷方式」） */
private const val MIUI_OP_CREATE_SHORTCUT = 10017

/**
 * 可添加的四档小部件尺寸。每档对应一个独立 AppWidgetProvider，
 * provider XML 中的 targetCellWidth / targetCellHeight 决定桌面默认放置格数。
 * 教学注释：requestPinAppWidget 本身不能传宽高，切换 Provider 是选择初始尺寸的标准做法。
 */
enum class WidgetSize(
    val label: String,
    val description: String,
    val receiverClass: Class<*>
) {
    SIZE_3X3("3×3 正方形（推荐）", "信息最多，默认推荐", CountdownWidget3x3Receiver::class.java),
    SIZE_2X2("2×2 正方形", "最省桌面空间", CountdownWidgetReceiver::class.java),
    SIZE_3X2("3×2 横向", "单行横向布局", CountdownWidget3x2Receiver::class.java),
    SIZE_4X3("4×3 横向大", "宽屏显示更多条目", CountdownWidget4x3Receiver::class.java)
}

/** V3.1：默认添加 3×3（用户要求：若无法选择尺寸则默认 3×3） */
val DEFAULT_WIDGET_SIZE: WidgetSize = WidgetSize.SIZE_3X3

/** 小部件添加请求结果：用于 App 内给出准确的引导与真机诊断 */
data class PinResult(
    val accepted: Boolean,
    val reason: String,
    /** 是否建议引导用户开启「创建桌面快捷方式」权限 */
    val suggestPermission: Boolean = false,
    /** 一行式真机诊断信息，便于复测时反馈 */
    val diagnostics: String = ""
)

object WidgetPinHelper {

    /** 当前桌面是否支持「请求添加小部件」 */
    fun isSupported(context: Context): Boolean =
        runCatching {
            AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported
        }.getOrDefault(false)

    /** 读取 Android 系统属性（System.getProperty 读不到 ro.* 属性，必须用 SystemProperties 反射） */
    private fun systemProperty(key: String): String = runCatching {
        val clazz = Class.forName("android.os.SystemProperties")
        val method = clazz.getMethod("get", String::class.java)
        method.invoke(null, key) as? String ?: ""
    }.getOrDefault("")

    /** 是否运行在小米 / Redmi / POCO / HyperOS 环境 */
    fun isXiaomi(): Boolean {
        val manufacturer = Build.MANUFACTURER.orEmpty()
        val brand = Build.BRAND.orEmpty()
        val miuiVersion = systemProperty("ro.miui.ui.version.name")
        val hyperOsVersion = systemProperty("ro.mi.os.version.name")
        return manufacturer.equals("xiaomi", ignoreCase = true) ||
            manufacturer.equals("redmi", ignoreCase = true) ||
            brand.equals("xiaomi", ignoreCase = true) ||
            brand.equals("redmi", ignoreCase = true) ||
            miuiVersion.isNotBlank() ||
            hyperOsVersion.isNotBlank()
    }

    /**
     * 小米「创建桌面快捷方式」AppOps 模式；非小米或反射失败返回 null（不臆断权限状态）。
     * MODE_ALLOWED = 0 表示已授权，其余（MODE_IGNORED=1 / MODE_DEFAULT=3 / MODE_ERRORED=2）视为未授权。
     */
    fun shortcutPermissionMode(context: Context): Int? {
        if (!isXiaomi()) return null
        return runCatching {
            val ops = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                ?: return null
            // 小米自定义 AppOps 操作码 10017 仅存在于运行时，SDK stub 只暴露 String 重载，
            // 因此用反射调用 int 重载；反射失败返回 null，由预引导兜底。
            val method = AppOpsManager::class.java.getMethod(
                "checkOpNoThrow",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                String::class.java
            )
            method.invoke(ops, MIUI_OP_CREATE_SHORTCUT, Process.myUid(), context.packageName) as? Int
        }.getOrNull()
    }

    /** 小米「创建桌面快捷方式」是否已授权；读不到时保守视为未授权，走预引导 */
    fun hasHomeShortcutPermission(context: Context): Boolean {
        val mode = shortcutPermissionMode(context) ?: return false
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** 组装一行真机诊断，便于用户复测反馈具体卡点 */
    fun diagnostics(context: Context): String {
        val mode = shortcutPermissionMode(context)
        val modeText = when (mode) {
            null -> "未读到(非小米或反射不可用)"
            AppOpsManager.MODE_ALLOWED -> "已允许"
            else -> "未允许($mode)"
        }
        return "Android ${Build.VERSION.RELEASE}/API ${Build.VERSION.SDK_INT} · " +
            "${Build.MANUFACTURER} ${Build.MODEL} · " +
            "支持Pin=${isSupported(context)} · 桌面快捷方式=$modeText"
    }

    /** 统计当前已放置在桌面的四档小部件总数（用于判断静默失败） */
    fun countPlacedWidgets(context: Context): Int = runCatching {
        val manager = AppWidgetManager.getInstance(context)
        WIDGET_RECEIVER_CLASSES.sumOf { manager.getAppWidgetIds(ComponentName(context, it)).size }
    }.getOrDefault(0)

    /** 直达小米「创建桌面快捷方式」特殊权限页；失败时退回应用详情页 */
    fun openShortcutPermissionSettings(ctx: Context) {
        val candidates = listOf(
            Intent("miui.intent.action.APP_PERM_EDITOR").setClassName(
                "com.miui.securitycenter",
                "com.miui.permcenter.permissions.PermissionsEditorActivity"
            ).putExtra("extra_pkgname", ctx.packageName),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.fromParts("package", ctx.packageName, null))
        )
        for (target in candidates) {
            val resolved = runCatching { ctx.packageManager.resolveActivity(target, 0) != null }
                .getOrDefault(false)
            if (resolved) {
                runCatching { ctx.startActivity(target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                return
            }
        }
        Toast.makeText(ctx, "无法打开权限设置，请在系统设置中找到「桌面快捷方式」", Toast.LENGTH_LONG).show()
    }

    /**
     * 向桌面请求添加指定尺寸的小部件；返回 [PinResult] 描述请求是否被桌面接受。
     * V3.1：size 映射到对应 Provider 的 ComponentName（默认 3×3）；
     * 与 FadCam 可正常弹窗的实现逐字对齐：
     * Activity 类型 successCallback（无 extra、无启动 flag）+ extras=null。
     */
    fun requestPin(
        context: Context,
        size: WidgetSize = DEFAULT_WIDGET_SIZE
    ): PinResult {
        val permissionOk = hasHomeShortcutPermission(context)
        val diag = diagnostics(context) + " · 目标尺寸=${size.label}"
        if (!isSupported(context)) {
            return PinResult(
                false,
                "当前桌面不支持应用内一键添加，请在桌面双指捏合 → 小部件 → 安卓原生小部件 → 时历选择尺寸",
                suggestPermission = !permissionOk,
                diagnostics = diag
            )
        }
        val manager = AppWidgetManager.getInstance(context)
        val provider = ComponentName(context, size.receiverClass)
        // V3.0：保持与 FadCam 逐字一致的 PendingIntent 构造，避免 HyperOS 回调校验失败
        val success = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val accepted = runCatching {
            manager.requestPinAppWidget(provider, null, success)
        }.getOrDefault(false)

        return if (accepted) {
            PinResult(
                true,
                "已向桌面发起「${size.label}」添加请求，请在系统弹窗中确认",
                suggestPermission = !permissionOk,
                diagnostics = "$diag · requestPinAppWidget=true"
            )
        } else {
            PinResult(
                false,
                "桌面未弹出确认框，请在桌面双指捏合 → 小部件 → 右上角搜索 → 底部「安卓原生小部件」→ 时历添加" +
                    (if (!permissionOk) "；也可先开启「创建桌面快捷方式」权限后重试" else ""),
                suggestPermission = !permissionOk,
                diagnostics = "$diag · requestPinAppWidget=false"
            )
        }
    }
}
