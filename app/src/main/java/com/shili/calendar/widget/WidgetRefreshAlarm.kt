/*
 * WidgetRefreshAlarm.kt —— 倒计时桌面小部件的刷新调度（V2.4：被动 Flow + 状态 tick 双保险）
 * ============================================================================
 * V2.3 真机问题（需求4）：
 *   改 App 主题后，点小部件 ↻ 没有同步；点小部件进 App 后主题才一致。
 * 根因：
 *   Glance 官方文档明确说明：update / updateAll 在 provideGlance 会话仍在运行
 *   （约 45 秒）时不会重新执行 provideGlance。V2.3 只在 provideGlance 里
 *   一次性 loadWidgetSummary() 快照，于是主题/数据都卡在旧快照，直到进程重启或会话过期。
 *
 * V2.4 修复（四通道 + 会话内实时重组）：
 *   1) 会话内实时：CountdownGlanceWidget.provideContent 直接 collectAsState 订阅
 *      settingsDataStore.settings 与 eventRepository.allEvents()，主题/数据一变即重组。
 *   2) 状态 tick：手动 ↻ 与 suspend 通道调用 forceUpdateAllWidgets()，
 *      给每个小实例的 Glance Preferences 写入 WIDGET_REFRESH_TICK + 1，
 *      并调用 GlanceAppWidget.update()；即使数据没变也会触发确定性的重绘。
 *   3) 系统兜底：updatePeriodMillis = 1800000（30 分钟）+ 每日零点 RTC_WAKEUP 闹钟。
 *   4) 同步广播：requestWidgetRefresh() 发标准 APPWIDGET_UPDATE，供 Activity/开机使用。
 *
 * 权限与常驻后台：
 *   无需常驻前台服务或通知；全部为短时广播/WorkManager 任务。
 * ============================================================================
 */
package com.shili.calendar.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.state.updateAppWidgetState
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** 点击小部件条目时携带的事件 ID（Long，-1 表示没有指定） */
const val EXTRA_EVENT_ID = "com.shili.calendar.widget.EXTRA_EVENT_ID"

/** V3.0：点击小部件任意位置都携带本标记，强制把 NavHost 切回倒计时页 */
const val EXTRA_WIDGET_NAVIGATE_COUNTDOWN = "com.shili.calendar.widget.EXTRA_WIDGET_NAVIGATE_COUNTDOWN"

/** 自定义刷新广播 Action（零点闹钟使用；实际重绘统一走标准 APPWIDGET_UPDATE） */
const val ACTION_WIDGET_REFRESH = "com.shili.calendar.widget.REFRESH"

/** 开机广播完成后补注册每日零点刷新 */
const val ACTION_WIDGET_BOOT = "com.shili.calendar.widget.BOOT"

/** Glance 每实例状态键：手动/数据变更刷新计数，用于强制触发会话内重组 */
val WIDGET_REFRESH_TICK = intPreferencesKey("widget_refresh_tick")

/** 每日零点后 5 秒刷新，保证跨天时「剩余 N 天」立即减 1 */
private const val DAILY_DELAY_SECONDS = 5L

/**
 * 立即请求重绘所有「时历」小部件：遍历 2×2 / 3×2 / 3×3 / 4×3 四档 Provider，
 * 逐个发送标准 APPWIDGET_UPDATE，由 Glance 接收器异步绘制。
 * V2.5 起遍历全部 Provider，避免只刷 2×2 一种尺寸。
 */
fun requestWidgetRefresh(context: Context) {
    val manager = AppWidgetManager.getInstance(context)
    WIDGET_RECEIVER_CLASSES.forEach { cls ->
        val ids = manager.getAppWidgetIds(ComponentName(context, cls))
        if (ids.isEmpty()) return@forEach
        val update = Intent(context, cls)
            .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        context.sendBroadcast(update)
    }
}

/**
 * 确定性刷新所有小部件实例：递增每实例 Glance 状态 tick + 调用 update()。
 * 供 suspend 调用方（主题/排序/过期开关、事件增删改）使用；
 * 会话内因状态变化与 Flow 订阅双重作用，必定立即重组。
 */
suspend fun forceUpdateAllWidgets(context: Context) {
    runCatching {
        val widget = CountdownGlanceWidget()
        val ids = GlanceAppWidgetManager(context).getGlanceIds(CountdownGlanceWidget::class.java)
        ids.forEach { id ->
            updateAppWidgetState(context, id) { prefs ->
                prefs[WIDGET_REFRESH_TICK] = (prefs[WIDGET_REFRESH_TICK] ?: 0) + 1
            }
            widget.update(context, id)
        }
    }
}

/** 注册/覆盖「每日零点」闹钟；重复调用会覆盖同一个 PendingIntent，不会叠加。 */
fun scheduleWidgetRefresh(context: Context) {
    val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    val now = LocalDateTime.now()
    var next = now.toLocalDate().plusDays(1).atTime(LocalTime.MIDNIGHT)
        .plusSeconds(DAILY_DELAY_SECONDS)
    if (now.isAfter(next.minusSeconds(1))) {
        next = next.plusDays(1)
    }
    val triggerAt = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    alarm.setInexactRepeating(
        AlarmManager.RTC_WAKEUP,
        triggerAt,
        AlarmManager.INTERVAL_DAY,
        dailyPendingIntent(context)
    )
}

/** 取消每日零点闹钟（保留以便日后加"关闭自动刷新"开关） */
fun cancelWidgetRefresh(context: Context) {
    val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    alarm.cancel(dailyPendingIntent(context))
}

private fun dailyPendingIntent(context: Context): PendingIntent =
    PendingIntent.getBroadcast(
        context,
        1001,
        Intent(context, CountdownWidgetReceiver::class.java).setAction(ACTION_WIDGET_REFRESH),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

/**
 * 小部件右上角 ↻ 手动刷新按钮的回调（Glance ActionCallback）。
 * 直接拿到 glanceId，递增状态 tick 并调用 update()，保证即使无数据变化也立即重绘。
 */
class RefreshWidgetActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        runCatching {
            updateAppWidgetState(context, glanceId) { prefs ->
                prefs[WIDGET_REFRESH_TICK] = (prefs[WIDGET_REFRESH_TICK] ?: 0) + 1
            }
            CountdownGlanceWidget().update(context, glanceId)
        }
    }
}

/**
 * 开机自启恢复：手机重启后 AlarmManager 的闹钟会被清空，
 * 监听 BOOT_COMPLETED 重新注册每日零点刷新并立即刷新一次。
 */
class WidgetBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        scheduleWidgetRefresh(context)
        requestWidgetRefresh(context)
    }
}
