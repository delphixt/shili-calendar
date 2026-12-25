/*
 * WidgetPinHelper.kt —— 从 App 内请求把「时历倒计时」小部件添加到桌面（V2.3 需求4）
 * ============================================================================
 * 能否实现？
 *   可以，但 App 不能直接"偷偷"往桌面塞小部件：
 *   Android 把桌面视为启动器（Launcher）的私有空间，直接添加需要系统签名级权限
 *   android.permission.BIND_APPWIDGET，普通 App 拿不到。
 *   官方提供的合法入口是 API 26+ 的 AppWidgetManager.requestPinAppWidget()：
 *   App 发起请求 → 系统/启动器弹出"是否添加"确认框 → 用户点确认后由启动器放置。
 *
 * 是否需要权限？
 *   不需要任何运行时权限，也不需要声明 BIND_APPWIDGET；
 *   只需要先用 isRequestPinAppWidgetSupported 判断当前桌面是否支持该流程。
 *   部分国产 ROM / 第三方桌面不支持请求弹窗，此时返回 false，
 *   UI 会提示用户「在桌面空白处长按 → 小部件 → 时历」手动添加。
 *
 * 教学注释：
 *   requestPinAppWidget 只是"请求系统弹窗"，不是"直接添加"，
 *   因此点击后用户仍需在系统弹窗里确认一次，这是 Android 的安全设计。
 * ============================================================================
 */
package com.shili.calendar.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context

object WidgetPinHelper {
    /** 当前桌面是否支持「请求添加小部件」弹窗 */
    fun isSupported(context: Context): Boolean =
        AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported

    /**
     * 向系统请求添加小部件；返回 true 表示已弹出系统确认框（非已添加成功）。
     * 用户确认后系统会触发 CountdownWidgetReceiver.onUpdate，自动注册刷新并绘制。
     */
    fun requestPin(context: Context): Boolean {
        if (!isSupported(context)) return false
        val component = ComponentName(context, CountdownWidgetReceiver::class.java)
        return runCatching {
            AppWidgetManager.getInstance(context).requestPinAppWidget(component, null, null)
        }.getOrDefault(false)
    }
}
