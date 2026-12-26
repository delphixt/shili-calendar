/*
 * WidgetCountdownData.kt —— 小部件与 App 共用的倒计时数据模型与读取器（V2.3）
 * ============================================================================
 * 教学注释：
 *   "与 APP 内的数据一致"的关键是：小部件不另建数据源，而是直接读取同一个
 *   AppContainer.eventRepository（Room）+ settingsDataStore（DataStore）+ CalendarGateway，
 *   并复用倒计时页的 sortEventModels / 农历换算口径。
 *   App 内增删改后，EventRepository 会立即调用 requestWidgetRefresh() 触发重绘。
 *
 * V2.3 需求9：倒计时统一以「天」为单位，去掉时分秒；小部件同步改为「还剩 N 天」。
 * V2.3 需求3：小部件主题跟随 App 的 themeMode（SYSTEM / LIGHT / DARK）。
 * ============================================================================
 */
package com.shili.calendar.widget

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.graphics.Color
import com.shili.calendar.ShiLiApp
import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.data.db.CountdownEvent
import com.shili.calendar.data.settings.AppSettings
import com.shili.calendar.ui.countdown.CountdownSort
import com.shili.calendar.ui.countdown.EventUiModel
import com.shili.calendar.ui.countdown.sortEventModels
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/** 小部件一行要显示的倒计时数据（纯值对象，便于预览与测试） */
data class WidgetCountdownRow(
    val id: Long,
    val title: String,
    val resolvedDate: LocalDate,
    val daysLeft: Long,
    /** 以天为单位：如"还剩 44 天" / "就是今天" / "已过去 2 天" */
    val remainingText: String,
    val colorHex: String,
    val expired: Boolean
)

/** 小部件主题配色（V2.3 需求3：跟随 App 主题模式） */
data class WidgetPalette(
    val bg: Color,
    val header: Color,
    val today: Color,
    val title: Color,
    val secondary: Color,
    val refreshBg: Color,
    val refreshIcon: Color,
    val divider: Color
) {
    companion object {
        /** 深色：与 V2.2 一致的深蓝夜色 */
        val DARK = WidgetPalette(
            bg = Color(0xFF0F162B),
            header = Color(0xFF9EC4FF),
            today = Color(0xFFB8C9E8),
            title = Color(0xFFF3F7FF),
            secondary = Color(0xFF8FA3C8),
            refreshBg = Color(0xFF1E2C50),
            refreshIcon = Color(0xFFBFD6FF),
            divider = Color(0xFF2A3A60)
        )

        /** 浅色：与 Material3 浅色主题协调的纸白蓝灰 */
        val LIGHT = WidgetPalette(
            bg = Color(0xFFF7F9FF),
            header = Color(0xFF2455B8),
            today = Color(0xFF53668A),
            title = Color(0xFF141C2E),
            secondary = Color(0xFF6A7C9E),
            refreshBg = Color(0xFFE3EBFF),
            refreshIcon = Color(0xFF2455B8),
            divider = Color(0xFFD8E2F8)
        )

        fun of(darkTheme: Boolean): WidgetPalette = if (darkTheme) DARK else LIGHT
    }
}

/** 小部件顶部摘要（与 App 一致：今天 + 农历中文月日；darkTheme 决定配色） */
data class WidgetSummary(
    val todayText: String,
    val rows: List<WidgetCountdownRow>,
    val hiddenExpired: Boolean,
    val darkTheme: Boolean = true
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

/** V2.3 需求9：纯按「天」计算，不再显示时分秒；与 App 卡片 formatDays 口径一致 */
internal fun formatDayRemaining(daysLeft: Long): String = when {
    daysLeft > 0 -> "还剩 $daysLeft 天"
    daysLeft == 0L -> "就是今天"
    else -> "已过去 ${-daysLeft} 天"
}

/**
 * V2.8.1：把顶部今日摘要拆成「阳历 + 星期」与「农历」两段。
 * 窄尺寸小部件（如 3×3）单行放不下完整摘要时，分两行显示，避免被 RemotViews 截断。
 * 例如 "今天 2026-12-26 周六 · 农历丙午年十一月十八"
 *   -> ("今天 2026-12-26 周六", "农历丙午年十一月十八")
 */
internal fun splitTodayText(text: String): Pair<String, String> {
    val marker = " · "
    val index = text.indexOf(marker)
    return if (index > 0) {
        text.substring(0, index) to text.substring(index + marker.length)
    } else {
        text to ""
    }
}

/** 根据 App 配置 + 系统深色模式解析小部件是否用深色配色（V2.3 需求3） */
internal fun resolveWidgetDarkTheme(context: Context, themeMode: String): Boolean = when (themeMode) {
    "DARK" -> true
    "LIGHT" -> false
    else -> {
        val uiMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        uiMode == Configuration.UI_MODE_NIGHT_YES
    }
}

/**
 * 纯函数：把已经订阅到的「事件列表 + 配置快照」转换为小部件显示数据。
 * V2.4 重构：Glance 官方要求 widget 被动化——在 provideContent 内订阅 Flow 并重组，
 * 否则 Glance 会话存活期间（约 45 秒）不会重新执行 provideGlance，
 * 就会出现「App 改主题、点刷新都没用，点小部件进 App 后才一致」的假象。
 */
internal fun buildWidgetSummary(
    context: Context,
    gateway: CalendarGateway,
    events: List<CountdownEvent>,
    settings: AppSettings
): WidgetSummary {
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
        WidgetCountdownRow(
            id = m.event.id,
            title = m.event.title,
            resolvedDate = m.resolvedDate,
            daysLeft = m.daysLeft,
            remainingText = formatDayRemaining(m.daysLeft),
            colorHex = m.event.colorHex.ifBlank { "#1565C0" },
            expired = m.daysLeft < 0
        )
    }
    return WidgetSummary(
        todayText = "今天 $today 周${gateway.weekOf(today)} · ${gateway.solarToLunar(today)}",
        rows = rows,
        hiddenExpired = !settings.showExpired,
        darkTheme = resolveWidgetDarkTheme(context, settings.themeMode)
    )
}

/** 一次性读取 Room/DataStore 快照（用于进程未运行时的兜底刷新） */
internal suspend fun loadWidgetSummary(context: Context): WidgetSummary {
    val app = context.applicationContext as? ShiLiApp
        ?: return WidgetSummary("今天", emptyList(), false, resolveWidgetDarkTheme(context, "SYSTEM"))
    val container = app.container
    return buildWidgetSummary(
        context,
        container.calendarGateway,
        container.eventRepository.allEvents().first(),
        container.settingsDataStore.settings.first()
    )
}
