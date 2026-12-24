/*
 * CountdownWidgetReceiver.kt —— 桌面小部件的广播接收器（V2.2 需求5）
 * 作用：
 *   1) 作为 GlanceAppWidgetReceiver，响应系统添加/更新/删除小部件；
 *   2) 首次添加时注册 60 秒分钟级刷新闹钟（方案 A）；
 *   3) 收到自定义 REFRESH 广播时异步重绘所有小部件实例。
 * 教学注释：BroadcastReceiver 的 onReceive 主线必须在几秒内结束，
 * 因此耗时的数据读取 + RemoteViews 重绘放到 goAsync 协程中执行。
 */
package com.shili.calendar.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import kotlinx.coroutines.Dispatchers

class CountdownWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CountdownGlanceWidget()

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        // 用户把小部件加到桌面时立即注册分钟级刷新
        scheduleWidgetRefresh(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_WIDGET_REFRESH) {
            // 显式使用 Glance 的挂起版本 goAsync（而非 BroadcastReceiver.goAsync()）
            androidx.glance.appwidget.goAsync(this, Dispatchers.Default) {
                CountdownGlanceWidget().updateAll(context.applicationContext)
            }
        }
    }
}
