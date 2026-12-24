/*
 * WidgetRefreshAlarm.kt —— 倒计时桌面小部件的分钟级刷新调度（V2.2 需求5 · 方案 A）
 * ============================================================================
 * 教学注释：
 *   Android 系统对 AppWidget 的 updatePeriodMillis 有最短 30 分钟限制，做不到分钟级刷新；
 *   因此采用 AlarmManager 每 60 秒发一次广播，由 CountdownWidgetReceiver 触发 Glance 重绘。
 *   选 ELAPSED_REALTIME（非 WAKEUP）：不强行唤醒 CPU，省电且 REDMI HyperOS 后台限制下更稳；
 *   屏幕亮起后的下一次 tick 会立刻刷新到最新分钟。
 *
 *   点击小部件的某一条倒计时会带 EXTRA_EVENT_ID 打开 MainActivity，
 *   AppNavHost 据此直接定位到对应倒计时详情（编辑弹窗）。
 * ============================================================================
 */
package com.shili.calendar.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock

/** 点击小部件条目时携带的事件 ID（Long，-1 表示没有指定） */
const val EXTRA_EVENT_ID = "com.shili.calendar.widget.EXTRA_EVENT_ID"

/** 自定义刷新广播 Action */
const val ACTION_WIDGET_REFRESH = "com.shili.calendar.widget.REFRESH"

/** 开机广播完成后补注册定时刷新 */
const val ACTION_WIDGET_BOOT = "com.shili.calendar.widget.BOOT"

/** 方案 A：分钟级刷新间隔（ms） */
const val WIDGET_REFRESH_INTERVAL_MS = 60_000L

/** 注册每 60 秒一次的闹钟；重复调用会覆盖同一个 PendingIntent，不会叠加 */
fun scheduleWidgetRefresh(context: Context) {
    val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    val pi = refreshPendingIntent(context)
    alarm.setInexactRepeating(
        AlarmManager.ELAPSED_REALTIME,
        SystemClock.elapsedRealtime() + WIDGET_REFRESH_INTERVAL_MS,
        WIDGET_REFRESH_INTERVAL_MS,
        pi
    )
}

/** 取消刷新（一般不需要调用，保留以便日后加"关闭小部件"开关） */
fun cancelWidgetRefresh(context: Context) {
    val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    alarm.cancel(refreshPendingIntent(context))
}

private fun refreshPendingIntent(context: Context): PendingIntent =
    PendingIntent.getBroadcast(
        context,
        1001,
        Intent(context, CountdownWidgetReceiver::class.java).setAction(ACTION_WIDGET_REFRESH),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

/**
 * 开机自启恢复：手机重启后 AlarmManager 的闹钟会被清空，
 * 监听 BOOT_COMPLETED 重新注册分钟级刷新并立即刷新一次小部件。
 * 基础功能无需用户手动授权；部分国产 ROM 需允许"自启动"才能开机恢复。
 */
class WidgetBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        // 重新注册后，最多 60 秒内即自动刷新；此处不额外做异步绘制，保证开机广播快速结束
        scheduleWidgetRefresh(context)
    }
}
