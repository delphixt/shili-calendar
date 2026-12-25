/*
 * CountdownWidgetReceiver.kt —— 桌面小部件的广播接收器（V2.3 刷新链路）
 * 作用：
 *   1) 作为 GlanceAppWidgetReceiver，响应系统添加/更新/删除小部件；
 *   2) 首次添加时注册「每日零点」刷新闹钟（另有系统 30 分钟兜底）；
 *   3) 收到自定义 REFRESH 广播时，转发标准 APPWIDGET_UPDATE 让 Glance 内部异步重绘。
 * 教学注释：Glance 的 goAsync / updateAll 属于实验性 API；这里转发系统标准
 * APPWIDGET_UPDATE 广播，由 GlanceAppWidgetReceiver 自带 SessionManager 完成异步绘制，
 * 既稳定又无需额外 OptIn。
 */
package com.shili.calendar.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

class CountdownWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CountdownGlanceWidget()

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        // 用户把小部件加到桌面时立即注册每日零点刷新
        scheduleWidgetRefresh(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_WIDGET_REFRESH) {
            requestWidgetRefresh(context)
        }
    }
}
