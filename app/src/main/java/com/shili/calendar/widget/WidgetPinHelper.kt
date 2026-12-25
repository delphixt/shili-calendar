/*
 * WidgetPinHelper.kt —— 从 App 内请求把「时历倒计时」小部件添加到桌面（V2.4 修复真机无弹窗）
 * ============================================================================
 * 需求背景（V2.3 真机实测）：
 *   在 REDMI / HyperOS 上点「向桌面添加倒计时小部件」没有任何系统弹窗，也没添加成功。
 * 根因（基于小米官方 HyperOS 小部件技术规范 + Android 官方文档）：
 *   1) V2.3 调用 requestPinAppWidget(component, null, null)，successCallback 传 null；
 *      部分 MIUI/HyperOS 版本要求传入有效的 successCallback PendingIntent，否则静默忽略。
 *   2) 小米桌面支持通过 extras 指定 addType="appWidgetDetail" + widgetName 打开
 *      小米小部件详情页，不传 extras 时可能不会展示确认弹窗。
 *   3) 少数桌面直接返回 isRequestPinAppWidgetSupported=false，此时只能引导用户长按添加。
 *
 * 权限结论：
 *   不需要任何运行时权限，也不申请系统签名级 BIND_APPWIDGET。
 *   若个别 MIUI 版本拦截，需在「手机管家 → 应用管理 → 时历 → 权限」中允许「创建桌面快捷方式」。
 *
 * 教学注释：
 *   requestPinAppWidget 只负责"请求桌面弹确认框"，最终放置由桌面完成；
 *   successCallback 只会在用户确认添加成功后触发，失败时系统不会回调。
 * ============================================================================
 */
package com.shili.calendar.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import com.shili.calendar.R

/** 用户确认添加成功后，系统回调本 Receiver（仅用于提示 + 立即刷新一次） */
const val ACTION_PIN_SUCCESS = "com.shili.calendar.widget.PIN_SUCCESS"

/** 小部件添加请求结果：用于 App 内给出准确的引导文案 */
data class PinResult(val accepted: Boolean, val reason: String)

object WidgetPinHelper {

    /** 当前桌面是否支持「请求添加小部件」弹窗 */
    fun isSupported(context: Context): Boolean =
        runCatching {
            AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported
        }.getOrDefault(false)

    /** 是否运行在小米 / Redmi / HyperOS 环境（用于附带小米官方 extras） */
    private fun isXiaomi(): Boolean {
        val manufacturer = Build.MANUFACTURER.orEmpty()
        val miuiVersion = runCatching {
            System.getProperty("ro.miui.ui.version.name").orEmpty()
        }.getOrDefault("")
        return manufacturer.equals("xiaomi", ignoreCase = true) ||
            manufacturer.equals("redmi", ignoreCase = true) ||
            miuiVersion.isNotBlank()
    }

    /**
     * 向系统请求添加小部件；返回 [PinResult] 描述请求是否被桌面接受。
     * 先按小米规范附 extras + successCallback；若失败再退回标准 AOSP 调用。
     */
    fun requestPin(context: Context): PinResult {
        if (!isSupported(context)) {
            return PinResult(false, "当前桌面不支持应用内一键添加，请长按桌面空白处添加")
        }
        val manager = AppWidgetManager.getInstance(context)
        val provider = ComponentName(context, CountdownWidgetReceiver::class.java)
        val callback = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, WidgetPinSuccessReceiver::class.java).setAction(ACTION_PIN_SUCCESS),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        // V2.4：小米官方 extras（文档：dev.mi.com/xiaomihyperos 小部件技术规范 1.2）
        val xiaomiExtras = Bundle().apply {
            putString("addType", "appWidgetDetail")
            putString("widgetName", "${context.packageName}/${provider.className}")
        }
        val accepted = runCatching {
            if (isXiaomi() && manager.requestPinAppWidget(provider, xiaomiExtras, callback)) {
                true
            } else {
                manager.requestPinAppWidget(provider, null, callback)
            }
        }.getOrDefault(false)

        return if (accepted) {
            PinResult(true, "请在系统弹窗中确认添加")
        } else {
            PinResult(false, "桌面未弹出确认框，请长按桌面空白处 → 小部件 → 时历添加")
        }
    }
}

/** 添加成功回调：提示用户并立即刷新一次，保证刚放上桌面就有真实数据 */
class WidgetPinSuccessReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_PIN_SUCCESS) return
        Toast.makeText(context, R.string.widget_pin_success, Toast.LENGTH_SHORT).show()
        requestWidgetRefresh(context)
    }
}
