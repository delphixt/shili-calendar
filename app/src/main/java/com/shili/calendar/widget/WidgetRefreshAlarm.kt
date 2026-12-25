/*
 * WidgetRefreshAlarm.kt —— 倒计时桌面小部件的刷新调度（V2.3 需求8：自动 + 手动双通道）
 * ============================================================================
 * 为什么 V2.2 会出现"小部件数据没有更新"？
 *   1) V2.2 只靠 AlarmManager.setInexactRepeating(ELAPSED_REALTIME, 60s) 且非 WAKEUP；
 *      在 REDMI / HyperOS 等国产 ROM 上，App 进入后台后闹钟会被冻结，息屏期间更不会触发。
 *   2) V2.2 在 App 内增删改倒计时或改主题时，没有主动通知桌面小部件，只能等闹钟。
 *   3) 旧版显示到「时/分」，所以每分钟不刷新一眼就能看出来。
 *
 * V2.3 解决方案（无需常驻后台服务、无需前台通知）：
 *   · 自动-系统通道：countdown_widget_info.xml 的 updatePeriodMillis = 1800000（30 分钟），
 *     由系统 AppWidgetManager 定时发标准 APPWIDGET_UPDATE，不受 App 进程是否存活影响。
 *   · 自动-零点通道：AlarmManager 每天 00:00:05 用 RTC_WAKEUP 发一次刷新，保证跨天第一时间更新天数。
 *   · 自动-数据变更通道：EventRepository / SettingsDataStore 写入后立即调 requestWidgetRefresh()，
 *     只要 App 在前台改数据，桌面立刻同步。
 *   · 手动通道：小部件右上角 ↻ 按钮（actionRunCallback<RefreshWidgetActionCallback>），
 *     点一下立即重绘，不受 ROM 后台冻结影响。
 *
 * 教学注释：
 *   Android 系统不允许 App 常驻后台随意刷新桌面；合理做法是「系统定时广播 + 轻量闹钟 +
 *   数据变更即时推送 + 用户手动刷新」组合。广播接收器被拉起后读取 Room 并绘制，
 *   几毫秒即结束，不需要常驻前台服务。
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
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** 点击小部件条目时携带的事件 ID（Long，-1 表示没有指定） */
const val EXTRA_EVENT_ID = "com.shili.calendar.widget.EXTRA_EVENT_ID"

/** 自定义刷新广播 Action（保留兼容；实际重绘统一走标准 APPWIDGET_UPDATE） */
const val ACTION_WIDGET_REFRESH = "com.shili.calendar.widget.REFRESH"

/** 开机广播完成后补注册每日零点刷新 */
const val ACTION_WIDGET_BOOT = "com.shili.calendar.widget.BOOT"

/** 每日零点后 5 秒刷新，保证跨天时「剩余 N 天」立即减 1 */
private const val DAILY_DELAY_SECONDS = 5L

/** 立即请求重绘所有「时历」小部件：发标准 APPWIDGET_UPDATE，由 Glance 接收器异步绘制 */
fun requestWidgetRefresh(context: Context) {
    val ids = AppWidgetManager.getInstance(context)
        .getAppWidgetIds(ComponentName(context, CountdownWidgetReceiver::class.java))
    if (ids.isEmpty()) return
    val update = Intent(context, CountdownWidgetReceiver::class.java)
        .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
    context.sendBroadcast(update)
}

/**
 * 注册/覆盖「每日零点」闹钟；重复调用会覆盖同一个 PendingIntent，不会叠加。
 * 选 RTC_WAKEUP 是为了跨天瞬间能唤醒系统补一次刷新；配合系统 30 分钟兜底，
 * 即使国产 ROM 延迟了零点闹钟，最多 30 分钟后也会自动纠正。
 */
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
 * 点击时系统会把这个回调拉起，我们直接发标准 APPWIDGET_UPDATE 让 Glance 重绘。
 * 教学注释：相比 actionSendBroadcast，ActionCallback 在 Glance 各版本行为更稳定，
 * 且无需在 RemoteViews 里拼装隐式广播。
 */
class RefreshWidgetActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        requestWidgetRefresh(context)
    }
}

/**
 * 开机自启恢复：手机重启后 AlarmManager 的闹钟会被清空，
 * 监听 BOOT_COMPLETED 重新注册每日零点刷新并立即刷新一次。
 * 基础功能无需用户手动授权；部分国产 ROM 需允许"自启动"才能开机恢复。
 */
class WidgetBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        scheduleWidgetRefresh(context)
        requestWidgetRefresh(context)
    }
}
