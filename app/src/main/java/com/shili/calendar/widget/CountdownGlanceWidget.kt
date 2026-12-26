/*
 * CountdownGlanceWidget.kt —— 桌面小部件显示倒计时（V2.4：被动订阅 / 消除底部空白 / 多尺寸）
 * ============================================================================
 * V2.3 需求落地对照：
 *   1 字号放大：标题 14sp、剩余 13sp、日期 10sp、顶部 13sp（V2.2 为 10/9/8/11sp）。
 *   2 多尺寸：V2.8 按用户真机要求提供 2×2 / 3×2 / 3×3 / 4×3 四档固定尺寸（SizeMode.Exact），
 *     按系统给出的真实尺寸反推条目数与行权重。
 *   3 主题跟随：summary.darkTheme 由 App 的 themeMode 决定，切换 LIGHT/DARK 即变色。
 *   5 点击空白处/标题：直接打开 App 倒计时界面（无事件 ID）。
 *   6 点击条目：打开 App 倒计时界面并高亮/滚动定位到对应条目，不直接进编辑弹窗，
 *     避免误触修改；用户点到高亮卡片后再点一次即可编辑（与 App 内交互一致）。
 *   8 右上角 ↻：手动刷新按钮，actionRunCallback<RefreshWidgetActionCallback>。
 *   9 以天为单位：显示「还剩 N 天 / 就是今天 / 已过去 N 天」，无时分秒。
 *
 * V2.4 真机修复：
 *   · 主题/数据不同步：provideContent 内直接 collectAsState 订阅 Room/DataStore，
 *     并读取 Glance 状态 tick；会话存活期间改主题或点 ↻ 也会立即重组。
 * V2.5 真机修复（需求4 底部空白）：
 *   · SizeMode.Responsive 只按预设档位构造 RemoteViews，系统选「不超过实际尺寸的最大档」，
 *     实际高度落在两档之间时必然留下大片空白。改为 SizeMode.Exact 让 LocalSize 拿到真实尺寸，
 *     再用 defaultWeight() 让所有条目均匀撑满剩余高度，彻底消除底部留白。
 *
 * 教学注释：
 *   Android 桌面小部件不能直接用 Jetpack Compose 渲染，系统只认 RemoteViews。
 *   Jetpack Glance 用与 Compose 几乎相同的 DSL 编写界面，底层自动转换成 RemoteViews。
 *   本文件同时引入 Compose 与 Glance 两套同名组件，因此用 import as 别名显式区分。
 *   文件末尾的 @Preview 用标准 Compose 复现相同视觉，供 Android Studio 设计期检视。
 * ============================================================================
 */
package com.shili.calendar.widget

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.background as glanceBackground
import androidx.glance.LocalSize
import androidx.glance.currentState
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment as GlanceAlignment
import androidx.glance.layout.Box as GlanceBox
import androidx.glance.layout.Column as GlanceColumn
import androidx.glance.layout.Row as GlanceRow
import androidx.glance.layout.Spacer as GlanceSpacer
import androidx.glance.layout.fillMaxSize as glanceFillMaxSize
import androidx.glance.layout.fillMaxWidth as glanceFillMaxWidth
import androidx.glance.layout.height as glanceHeight
import androidx.glance.layout.padding as glancePadding
import androidx.glance.layout.size as glanceSize
import androidx.glance.text.FontWeight as GlanceFontWeight
import androidx.glance.text.Text as GlanceText
import androidx.glance.text.TextStyle as GlanceTextStyle
import androidx.glance.unit.ColorProvider
import com.shili.calendar.MainActivity
import com.shili.calendar.ShiLiApp
import com.shili.calendar.data.settings.AppSettings
import com.shili.calendar.widget.EXTRA_WIDGET_NAVIGATE_COUNTDOWN
import java.time.LocalDate

/**
 * V2.5：尺寸档位改为由 Android 系统 OPTION_APPWIDGET_SIZES 提供的实际尺寸决定
 * （SizeMode.Exact），不再用硬编码档位集合，避免「真实高度落在两档之间 → 底部留白」。
 * 多尺寸入口由 AndroidManifest 中 2 个带尺寸名称的 appwidget-provider 提供。
 */

/** 点击行时传入 MainActivity 的事件 ID 键 */
private val EVENT_ID_KEY = ActionParameters.Key<Long>(EXTRA_EVENT_ID)

/** V3.0：所有小部件点击都携带此标记，确保 App 从任意页面/后台切回倒计时页 */
private val NAVIGATE_COUNTDOWN_KEY = ActionParameters.Key<Boolean>(EXTRA_WIDGET_NAVIGATE_COUNTDOWN)

/** Glance 的 Text/background 需要 ColorProvider 而非直接 Color */
private fun cp(color: Color): ColorProvider = ColorProvider(color)

/**
 * 根据可用宽高推导当前档位的展示策略（纯函数，便于预览与验证）。
 * · showToday：高度/宽度足够时显示第二行「今天 + 农历」。
 * · todaySingleLine / todayFontSizeSp：按估算文字宽度决定整行显示还是拆两行、是否微降字号，
 *   彻底解决「今天 2026-12-26 周六 · 农历丙午年十一月十八」在 3×3 等窄尺寸下显示不全。
 * · showDate：空间足够 → 每条下方显示解析后的阳历日期。
 * · maxRows：按真实高度反推行数；剩余高度由 defaultWeight() 均摊，不留底部空白。
 */
private data class WidgetLayoutPlan(
    val showToday: Boolean,
    val todaySingleLine: Boolean,
    val todayFontSizeSp: Float,
    val showDate: Boolean,
    val maxRows: Int,
    val padding: androidx.compose.ui.unit.Dp
)

/** 用于宽度预算的最长预期文本（含闰月 10 字农历，保证各类日期都不截断） */
private const val WORST_TODAY_TEXT = "今天 2026-12-26 周六 · 农历丙午年闰十一月十八"
private const val WORST_TODAY_PRIMARY = "今天 2026-12-26 周六"
private const val WORST_TODAY_LUNAR = "农历丙午年闰十一月十八"

/**
 * Glance/RemoteViews 无法在组合期测量文字宽度，按字形宽度做保守估算（dp）：
 * 全角汉字 ≈ 1.02×字号，数字/字母 ≈ 0.58×字号，空格 ≈ 0.30×字号，间隔号 ≈ 0.45×字号。
 */
private fun estimateTextWidthDp(text: String, fontSizeSp: Float): Float {
    var width = 0f
    for (ch in text) {
        width += when {
            ch == ' ' -> fontSizeSp * 0.30f
            ch == '·' -> fontSizeSp * 0.45f
            ch.code > 0x2E80 -> fontSizeSp * 1.02f
            else -> fontSizeSp * 0.58f
        }
    }
    return width
}

private fun planFor(size: DpSize): WidgetLayoutPlan {
    val h = size.height
    val w = size.width
    val padding = if (h < 140.dp) 6.dp else 9.dp
    val availableW = (w - padding * 2).value
    val showToday = h >= 170.dp && w >= 220.dp
    val showDate = h >= 195.dp && w >= 220.dp

    // 优先 11sp 单行；放不下则拆成「阳历星期 / 农历」两行；仍放不下再依次降到 10sp、9sp
    var todaySingleLine = estimateTextWidthDp(WORST_TODAY_TEXT, 11f) <= availableW
    var todayFontSizeSp = 11f
    if (!todaySingleLine) {
        for (candidate in listOf(11f, 10f, 9f)) {
            todayFontSizeSp = candidate
            val primaryW = estimateTextWidthDp(WORST_TODAY_PRIMARY, candidate)
            val lunarW = estimateTextWidthDp(WORST_TODAY_LUNAR, candidate)
            if (maxOf(primaryW, lunarW) <= availableW) break
        }
    }
    val todayHeight = if (!showToday) 0.dp else (if (todaySingleLine) 16.dp else 32.dp)
    // 按真实可用高度反推行数；剩余高度由 defaultWeight() 均摊到每一行，不留底部空白
    val headerAndGap = 24.dp + 3.dp + todayHeight
    val rowHeight = if (showDate) 34.dp else 21.dp
    val usable = h - padding * 2 - headerAndGap
    val maxRows = (usable / rowHeight).toInt().coerceIn(2, 9)
    return WidgetLayoutPlan(showToday, todaySingleLine, todayFontSizeSp, showDate, maxRows, padding)
}

class CountdownGlanceWidget : GlanceAppWidget() {
    // V2.5 需求4：Exact 让 LocalSize.current 等于真实尺寸，而不是 Responsive 的固定档位
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as? ShiLiApp
        if (app == null) {
            val fallback = runCatching { loadWidgetSummary(context) }
                .getOrDefault(WidgetSummary("今天", emptyList(), false, resolveWidgetDarkTheme(context, "SYSTEM")))
            provideContent { CountdownWidgetContent(fallback) }
            return
        }
        val container = app.container
        // V2.4 需求4：被动订阅 App 的 Room/DataStore，并读取 Glance 刷新 tick。
        // Glance 会话存活期间主题/数据一变就自动重组，不再依赖 provideGlance 重新执行。
        provideContent {
            val settings by container.settingsDataStore.settings.collectAsState(initial = AppSettings())
            val events by container.eventRepository.allEvents().collectAsState(initial = emptyList())
            val tick = currentState(WIDGET_REFRESH_TICK) ?: 0
            val summary = remember(settings, events, tick) {
                buildWidgetSummary(context, container.calendarGateway, events, settings)
            }
            CountdownWidgetContent(summary)
        }
    }
}

/**
 * Glance 实际渲染的桌面小部件内容（RemoteViews 目标）。
 * 根节点 clickable → 点击非条目区域直接打开 App 倒计时界面（需求5）。
 */
@Composable
private fun CountdownWidgetContent(summary: WidgetSummary) {
    val size = LocalSize.current
    val plan = planFor(size)
    val palette = WidgetPalette.of(summary.darkTheme)
    // V3.0：点击整个小部件（非条目/非刷新按钮）→ 打开 App 并强制切回倒计时页
    val openCountdown = actionStartActivity(
        MainActivity::class.java,
        actionParametersOf(NAVIGATE_COUNTDOWN_KEY to true)
    )
    val manualRefresh = actionRunCallback<RefreshWidgetActionCallback>()

    GlanceColumn(
        modifier = GlanceModifier
            .glanceFillMaxSize()
            .glancePadding(plan.padding)
            .glanceBackground(cp(palette.bg))
            .cornerRadius(14.dp)
            .clickable(openCountdown)
    ) {
        GlanceRow(
            modifier = GlanceModifier.glanceFillMaxWidth(),
            verticalAlignment = GlanceAlignment.CenterVertically
        ) {
            GlanceText(
                text = "时历 · 倒计时",
                style = GlanceTextStyle(
                    color = cp(palette.header), fontSize = 13.sp, fontWeight = GlanceFontWeight.Bold
                ),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight()
            )
            // V2.3 需求8：手动刷新按钮（点一下立即重绘，不受后台冻结影响）
            GlanceBox(
                modifier = GlanceModifier
                    .glanceSize(24.dp, 24.dp)
                    .cornerRadius(8.dp)
                    .glanceBackground(cp(palette.refreshBg))
                    .clickable(manualRefresh),
                contentAlignment = GlanceAlignment.Center
            ) {
                GlanceText(
                    text = "↻",
                    style = GlanceTextStyle(
                        color = cp(palette.refreshIcon),
                        fontSize = 15.sp,
                        fontWeight = GlanceFontWeight.Bold
                    ),
                    maxLines = 1
                )
            }
        }
        if (plan.showToday) {
            val (primary, lunar) = splitTodayText(summary.todayText)
            val todayStyle = GlanceTextStyle(
                color = cp(palette.today),
                fontSize = plan.todayFontSizeSp.sp
            )
            if (plan.todaySingleLine || lunar.isBlank()) {
                GlanceText(text = summary.todayText, style = todayStyle, maxLines = 1)
            } else {
                // 窄尺寸：拆两行完整显示，避免「农历…」被系统省略号截断
                GlanceText(text = primary, style = todayStyle, maxLines = 1)
                GlanceText(text = lunar, style = todayStyle, maxLines = 1)
            }
        }
        GlanceSpacer(GlanceModifier.glanceHeight(3.dp))
        val rows = summary.rows.take(plan.maxRows)
        // V2.5 需求4：把剩余高度交给可加权的条目容器，每行 defaultWeight() 均匀撑满，
        // 实际高度与行数计算略有偏差时也不会在底部留下大片空白。
        GlanceColumn(modifier = GlanceModifier.defaultWeight().glanceFillMaxWidth()) {
            if (rows.isEmpty()) {
                GlanceText(
                    text = "暂无倒计时，打开 App 添加",
                    style = GlanceTextStyle(color = cp(palette.secondary), fontSize = 12.sp)
                )
            } else {
                rows.forEach { row ->
                    WidgetRow(
                        row = row,
                        palette = palette,
                        showDate = plan.showDate,
                        rowModifier = GlanceModifier.defaultWeight()
                    )
                }
            }
        }
    }
}

/** 单条倒计时行：点击进入 App 倒计时页并定位高亮该条目（不直接进编辑弹窗） */
@Composable
private fun WidgetRow(
    row: WidgetCountdownRow,
    palette: WidgetPalette,
    showDate: Boolean,
    rowModifier: GlanceModifier = GlanceModifier
) {
    val accent = runCatching { Color(android.graphics.Color.parseColor(row.colorHex)) }
        .getOrDefault(Color(0xFF4F8BFF))
        .let { if (row.expired) it.copy(alpha = 0.45f) else it }
    val clickAction = actionStartActivity(
        MainActivity::class.java,
        actionParametersOf(EVENT_ID_KEY to row.id, NAVIGATE_COUNTDOWN_KEY to true)
    )
    GlanceRow(
        modifier = GlanceModifier
            .glanceFillMaxWidth()
            .glancePadding(vertical = 1.dp)
            .then(rowModifier)
            .clickable(clickAction),
        verticalAlignment = GlanceAlignment.CenterVertically
    ) {
        GlanceBox(
            modifier = GlanceModifier
                .defaultWeight()
                .glancePadding(end = 4.dp)
        ) {
            GlanceText(
                text = row.title,
                style = GlanceTextStyle(
                    color = cp(palette.title),
                    fontSize = 14.sp,
                    fontWeight = GlanceFontWeight.Bold
                ),
                maxLines = 1
            )
        }
        GlanceColumn(horizontalAlignment = GlanceAlignment.End) {
            GlanceText(
                text = row.remainingText,
                style = GlanceTextStyle(
                    color = cp(accent),
                    fontSize = 13.sp,
                    fontWeight = GlanceFontWeight.Bold
                ),
                maxLines = 1
            )
            if (showDate) {
                GlanceText(
                    text = row.resolvedDate.toString(),
                    style = GlanceTextStyle(color = cp(palette.secondary), fontSize = 10.sp),
                    maxLines = 1
                )
            }
        }
    }
}

// ============================================================================
// 设计期预览：用标准 Compose 复现 Glance 视觉（Glance 运行时由 RemoteViews 绘制）
// 修改字号/配色/间距时，请同时改 CountdownWidgetContent / WidgetRow 与本预览。
// ============================================================================

private fun sampleWidgetSummary(darkTheme: Boolean) = WidgetSummary(
    todayText = "今天 2026-12-26 周六 · 农历丙午年十一月十八",
    rows = listOf(
        WidgetCountdownRow(1, "春节", LocalDate.of(2027, 2, 6), 43, "还剩 43 天", "#E53935", false),
        WidgetCountdownRow(2, "高考", LocalDate.of(2027, 6, 7), 164, "还剩 164 天", "#1565C0", false),
        WidgetCountdownRow(3, "生日", LocalDate.of(2027, 1, 10), 16, "还剩 16 天", "#00897B", false),
        WidgetCountdownRow(4, "演唱会", LocalDate.of(2027, 3, 20), 85, "还剩 85 天", "#6A1B9A", false),
        WidgetCountdownRow(5, "纪念日", LocalDate.of(2026, 12, 28), 3, "还剩 3 天", "#D32F2F", false),
        WidgetCountdownRow(6, "体检", LocalDate.of(2027, 1, 2), 8, "还剩 8 天", "#0288D1", false),
        WidgetCountdownRow(7, "年假", LocalDate.of(2027, 2, 1), 38, "还剩 38 天", "#00897B", false),
        WidgetCountdownRow(8, "考试", LocalDate.of(2027, 4, 12), 108, "还剩 108 天", "#D32F2F", false),
        WidgetCountdownRow(9, "旅行", LocalDate.of(2027, 5, 1), 127, "还剩 127 天", "#1565C0", false)
    ),
    hiddenExpired = false,
    darkTheme = darkTheme
)

/** 通用预览框：按给定的实际 DpSize 复现 planFor() 的展示策略 */
@Composable
private fun WidgetPreviewFrame(widthDp: Int, heightDp: Int, darkTheme: Boolean) {
    val plan = planFor(DpSize(widthDp.dp, heightDp.dp))
    val palette = WidgetPalette.of(darkTheme)
    val sample = sampleWidgetSummary(darkTheme)
    Column(
        Modifier
            .fillMaxSize()
            .background(palette.bg, RoundedCornerShape(14.dp))
            .padding(plan.padding)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "时历 · 倒计时",
                color = palette.header,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
                maxLines = 1
            )
            Row(
                Modifier
                    .size(24.dp)
                    .background(palette.refreshBg, RoundedCornerShape(8.dp)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center
            ) {
                Text("↻", color = palette.refreshIcon, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (plan.showToday) {
            val (primary, lunar) = splitTodayText(sample.todayText)
            val todaySize = plan.todayFontSizeSp.sp
            if (plan.todaySingleLine || lunar.isBlank()) {
                Text(sample.todayText, color = palette.today, fontSize = todaySize, maxLines = 1)
            } else {
                Text(primary, color = palette.today, fontSize = todaySize, maxLines = 1)
                Text(lunar, color = palette.today, fontSize = todaySize, maxLines = 1)
            }
        }
        Spacer(Modifier.height(3.dp))
        Column(Modifier.weight(1f).fillMaxWidth()) {
            sample.rows.take(plan.maxRows).forEach { row ->
                val accent = runCatching { Color(android.graphics.Color.parseColor(row.colorHex)) }
                    .getOrDefault(Color(0xFF4F8BFF))
                    .let { if (row.expired) it.copy(alpha = 0.45f) else it }
                Row(
                    Modifier.fillMaxWidth().weight(1f).padding(vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        row.title,
                        color = palette.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1
                    )
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            row.remainingText,
                            color = accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        if (plan.showDate) {
                            Text(
                                row.resolvedDate.toString(),
                                color = palette.secondary,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "小部件 2×2 深色", showBackground = true, widthDp = 150, heightDp = 110)
@Composable
private fun WidgetPreview2x2Dark() = WidgetPreviewFrame(150, 110, darkTheme = true)

@Preview(name = "小部件 2×2 浅色", showBackground = true, widthDp = 150, heightDp = 110)
@Composable
private fun WidgetPreview2x2Light() = WidgetPreviewFrame(150, 110, darkTheme = false)

@Preview(name = "小部件 3×2 横向", showBackground = true, widthDp = 220, heightDp = 110)
@Composable
private fun WidgetPreview3x2() = WidgetPreviewFrame(220, 110, darkTheme = true)

@Preview(name = "小部件 3×2 浅色", showBackground = true, widthDp = 220, heightDp = 110)
@Composable
private fun WidgetPreview3x2Light() = WidgetPreviewFrame(220, 110, darkTheme = false)

@Preview(name = "小部件 3×3 正方形", showBackground = true, widthDp = 220, heightDp = 180)
@Composable
private fun WidgetPreview3x3() = WidgetPreviewFrame(220, 180, darkTheme = true)

@Preview(name = "小部件 4×3 横向大", showBackground = true, widthDp = 300, heightDp = 180)
@Composable
private fun WidgetPreview4x3() = WidgetPreviewFrame(300, 180, darkTheme = false)
