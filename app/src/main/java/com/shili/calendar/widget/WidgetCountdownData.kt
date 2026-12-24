/*
 * WidgetCountdownData.kt —— 小部件与 App 共用的倒计时数据模型与读取器（V2.2 需求5）
 * ============================================================================
 * 教学注释：
 *   "与 APP 内的数据一致"的关键是：小部件不另建数据源，而是直接读取同一个
 *   AppContainer.eventRepository（Room）+ settingsDataStore（DataStore）+ CalendarGateway，
 *   并复用倒计时页的 sortEventModels / 农历换算口径。
 *   这样 App 里新增/修改/删除倒计时后，小部件下一次刷新立即同步，无需任何手动同步逻辑。
 * ============================================================================
 */
package com.shili.calendar.widget

import android.content.Context
import com.shili.calendar.ShiLiApp
import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.data.db.CountdownEvent
import com.shili.calendar.ui.countdown.CountdownSort
import com.shili.calendar.ui.countdown.EventUiModel
import com.shili.calendar.ui.countdown.sortEventModels
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** 小部件一行要显示的倒计时数据（纯值对象，便于预览与测试） */
data class WidgetCountdownRow(
    val id: Long,
    val title: String,
    val resolvedDate: LocalDate,
    val daysLeft: Long,
    /** 方案 A（分钟级）：如"还剩 3天 05时 20分" / "就是今天" / "已过去 2 天" */
    val remainingText: String,
    val colorHex: String,
    val expired: Boolean
)

/** 小部件顶部摘要（与 App 一致：今天 + 农历中文月日） */
data class WidgetSummary(
    val todayText: String,
    val rows: List<WidgetCountdownRow>,
    val hiddenExpired: Boolean
)

/** 把一条数据库事件解析为公历日期（与 CountdownViewModel.recompute 口径完全一致） */
internal fun resolveEventDate(event: CountdownEvent, gateway: CalendarGateway): LocalDate? =
    runCatching {
        if (event.isLunar && event.lunarYear > 0) {
            gateway.lunarToSolar(event.lunarYear, event.lunarMonth, event.lunarDay)
        } else {
            LocalDate.parse(event.targetDate)
        }
    }.getOrNull()

/** 方案 A：按天+时+分格式化剩余时间，刷新粒度 1 分钟 */
internal fun formatMinuteRemaining(targetDate: LocalDate, targetTime: LocalTime, now: LocalDateTime): String {
    val target = runCatching { LocalDateTime.of(targetDate, targetTime) }
        .getOrDefault(targetDate.atStartOfDay())
    val diffSec = java.time.Duration.between(now, target).toSeconds()
    if (diffSec >= 0) {
        val days = diffSec / 86400
        val hours = (diffSec % 86400) / 3600
        val minutes = (diffSec % 3600) / 60
        return when {
            days > 0 -> "还剩 ${days}天 ${hours.toString().padStart(2, '0')}时 ${minutes.toString().padStart(2, '0')}分"
            hours > 0 -> "还剩 ${hours}时 ${minutes.toString().padStart(2, '0')}分"
            minutes > 0 -> "还剩 ${minutes}分"
            else -> "即将到来"
        }
    }
    val pastDays = java.time.Duration.between(target.toLocalDate().atStartOfDay(), now.toLocalDate().atStartOfDay()).toDays()
    return "已过去 $pastDays 天"
}

/** 从 App 的 Room/DataStore 读取并计算小部件快照 */
internal suspend fun loadWidgetSummary(context: Context): WidgetSummary {
    val app = context.applicationContext as? ShiLiApp
        ?: return WidgetSummary("今天", emptyList(), false)
    val container = app.container
    val gateway = container.calendarGateway
    val events = container.eventRepository.allEvents().first()
    val settings = container.settingsDataStore.settings.first()
    val now = LocalDateTime.now()
    val today = gateway.today()

    val models = events.mapNotNull { event ->
        val date = resolveEventDate(event, gateway) ?: return@mapNotNull null
        EventUiModel(event, gateway.daysUntil(date), date)
    }
    val sort = when (settings.defaultSort) {
        "DAYS" -> CountdownSort.DAYS_LEFT_ASC
        "TITLE" -> CountdownSort.TITLE_ASC
        "CREATE" -> CountdownSort.ID_ASC
        else -> CountdownSort.DATE_ASC
    }
    val sorted = sortEventModels(models, sort, today, settings.showExpired)
    val rows = sorted.map { m ->
        val eventTime = runCatching { LocalTime.parse(m.event.targetTime) }.getOrDefault(LocalTime.MIDNIGHT)
        WidgetCountdownRow(
            id = m.event.id,
            title = m.event.title,
            resolvedDate = m.resolvedDate,
            daysLeft = m.daysLeft,
            remainingText = formatMinuteRemaining(m.resolvedDate, eventTime, now),
            colorHex = m.event.colorHex.ifBlank { "#1565C0" },
            expired = m.daysLeft < 0
        )
    }
    return WidgetSummary(
        todayText = "今天 $today 周${gateway.weekOf(today)} · ${gateway.solarToLunar(today)}",
        rows = rows,
        hiddenExpired = !settings.showExpired
    )
}
