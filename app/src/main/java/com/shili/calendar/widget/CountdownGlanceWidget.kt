/*
 * CountdownGlanceWidget.kt —— 桌面小部件显示倒计时（V2.2 需求5 · 方案 A 分钟级）
 * ============================================================================
 * 设计要点：
 *   · 最小 2×2（180×110dp），override sizeMode 使用 Glance 的 SizeMode.Responsive
 *     适配 2×2 / 4×2 / 4×4；2×2 显示 3 条，更大尺寸最多 7 条（"尽量多显示几条"）。
 *   · 数据与 App 内完全同源：loadWidgetSummary() 直接读 Room/DataStore/日历内核，
 *     复用倒计时页的排序与农历换算口径，不另建数据库。
 *   · 方案 A：AlarmManager 每 60 秒刷新一次，显示"还剩 X天 HH时 MM分"；
 *     无需精确闹钟权限，省电、国产 ROM 后台不易被杀。
 *   · 点击任意一条：actionStartActivity 带 EXTRA_EVENT_ID 打开 MainActivity，
 *     由 AppNavHost 直接定位到对应倒计时详情（编辑弹窗）。
 *
 * 教学注释：
 *   Android 桌面小部件不能直接用 Jetpack Compose 渲染，系统只认 RemoteViews。
 *   Jetpack Glance 用与 Compose 几乎相同的 DSL 编写界面，底层自动转换成 RemoteViews，
 *   因此无需手写复杂的 RemoteViews / PendingIntent 样板代码。
 *   本文件同时引入 Compose 与 Glance 两套同名组件，因此用 import as 别名显式区分。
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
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
import androidx.glance.text.FontWeight as GlanceFontWeight
import androidx.glance.text.Text as GlanceText
import androidx.glance.text.TextStyle as GlanceTextStyle
import androidx.glance.unit.ColorProvider
import com.shili.calendar.MainActivity
import java.time.LocalDate

/** 2×2 起步，支持中/大尺寸展开更多条目 */
private val WIDGET_SIZES = setOf(
    DpSize(180.dp, 110.dp),   // 2×2
    DpSize(300.dp, 130.dp),   // 4×2
    DpSize(300.dp, 260.dp),   // 4×4
    DpSize(380.dp, 260.dp)    // 5×4
)

/** 点击行时传入 MainActivity 的事件 ID 键 */
private val EVENT_ID_KEY = ActionParameters.Key<Long>(EXTRA_EVENT_ID)

/** Glance 的 Text/background 需要 ColorProvider 而非直接 Color（支持深浅色主题） */
private fun cp(color: Color): ColorProvider = ColorProvider(color)

class CountdownGlanceWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(WIDGET_SIZES)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val summary = runCatching { loadWidgetSummary(context) }
            .getOrDefault(WidgetSummary("今天", emptyList(), false))
        provideContent {
            CountdownWidgetContent(summary)
        }
    }
}

/** Glance 实际渲染的桌面小部件内容（RemoteViews 目标） */
@Composable
private fun CountdownWidgetContent(summary: WidgetSummary) {
    val size = LocalSize.current
    // 2×2 至少 3 条；高度越大显示越多，最多 7 条
    val maxRows = when {
        size.height >= 240.dp -> 7
        size.height >= 160.dp -> 5
        else -> 3
    }
    GlanceColumn(
        modifier = GlanceModifier
            .glanceFillMaxSize()
            .glancePadding(10.dp)
            .glanceBackground(cp(Color(0xFF0F162B)))
            .cornerRadius(14.dp)
    ) {
        GlanceText(
            text = "时历 · 倒计时",
            style = GlanceTextStyle(color = cp(Color(0xFF9EC4FF)), fontSize = 11.sp, fontWeight = GlanceFontWeight.Bold),
            maxLines = 1
        )
        GlanceText(
            text = summary.todayText,
            style = GlanceTextStyle(color = cp(Color(0xFFB8C9E8)), fontSize = 9.sp),
            maxLines = 1
        )
        GlanceSpacer(GlanceModifier.glanceHeight(4.dp))
        val rows = summary.rows.take(maxRows)
        if (rows.isEmpty()) {
            GlanceText(
                text = "暂无倒计时，打开 App 添加",
                style = GlanceTextStyle(color = cp(Color(0xFF93A6CB)), fontSize = 10.sp)
            )
        } else {
            rows.forEach { row -> WidgetRow(row) }
        }
    }
}

/** 单条倒计时行：点击直接跳到对应倒计时的详情页 */
@Composable
private fun WidgetRow(row: WidgetCountdownRow) {
    val accent = runCatching { Color(android.graphics.Color.parseColor(row.colorHex)) }
        .getOrDefault(Color(0xFF4F8BFF))
        .let { if (row.expired) it.copy(alpha = 0.45f) else it }
    val clickAction = actionStartActivity(
        MainActivity::class.java,
        actionParametersOf(EVENT_ID_KEY to row.id)
    )
    GlanceRow(
        modifier = GlanceModifier
            .glanceFillMaxWidth()
            .glancePadding(vertical = 3.dp)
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
                    color = cp(Color(0xFFF3F7FF)),
                    fontSize = 10.sp,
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
                    fontSize = 9.sp,
                    fontWeight = GlanceFontWeight.Bold
                ),
                maxLines = 1
            )
            GlanceText(
                text = row.resolvedDate.toString(),
                style = GlanceTextStyle(
                    color = cp(Color(0xFF8FA3C8)),
                    fontSize = 8.sp
                ),
                maxLines = 1
            )
        }
    }
}

/**
 * 设计期预览：2×2 小部件外观（标准 Compose @Preview，Android Studio 中直接可见）。
 * 说明：Glance 运行时通过 RemoteViews 渲染到桌面；此预览用相同的配色/字号/间距复现视觉，
 * 修改尺寸或颜色请同步改 CountdownWidgetContent / WidgetRow（小部件）与本预览函数。
 */
@Preview(name = "倒计时桌面小部件 2x2", showBackground = true, widthDp = 180, heightDp = 110)
@Composable
private fun CountdownWidgetPreview() {
    val sample = WidgetSummary(
        todayText = "今天 2026-12-24 周四 · 农历十一月十六",
        rows = listOf(
            WidgetCountdownRow(1, "春节", LocalDate.of(2027, 2, 6), 44, "还剩 44天 08时 20分", "#E53935", false),
            WidgetCountdownRow(2, "高考", LocalDate.of(2027, 6, 7), 165, "还剩 165天 08时 20分", "#1565C0", false),
            WidgetCountdownRow(3, "生日", LocalDate.of(2027, 1, 10), 17, "还剩 17天 08时 20分", "#00897B", false)
        ),
        hiddenExpired = false
    )
    Column(
        Modifier.fillMaxSize().background(Color(0xFF0F162B)).padding(10.dp)
    ) {
        Text("时历 · 倒计时", color = Color(0xFF9EC4FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Text(sample.todayText, color = Color(0xFFB8C9E8), fontSize = 9.sp, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        sample.rows.forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(row.title, color = Color(0xFFF3F7FF), fontSize = 10.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f), maxLines = 1)
                Column(horizontalAlignment = Alignment.End) {
                    Text(row.remainingText, color = Color(0xFF64B5F6), fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(row.resolvedDate.toString(), color = Color(0xFF8FA3C8), fontSize = 8.sp, maxLines = 1)
                }
            }
        }
    }
}
