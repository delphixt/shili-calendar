/*
 * IntervalScreen.kt —— 天数 / 间隔计算窗体 V1.3
 * 作用：两个日期相减 → 年月日 / 月日 / 总天数 / 周数 / 期间节气数，附起止日历法信息。
 * V1.3 变更：删除"等效标准日数"（需求3），补充常用信息（需求4），所有结果可复制。
 * V3.6 变更：
 *   - 起始日/结束日的阳历日数/儒略日数从上方结果区移入各自"常用历法信息"
 *     （DateInfoSection 已原生支持 gregorianDays/julianDay 参数，需求3）。
 *   - 计算行增加"清空"按钮；按钮下一行固定显示复制说明（需求1）。
 *   - 计算结果提升到 ToolsResultsHolder：离开页面再回来不清空（需求7）。
 */
package com.shili.calendar.ui.interval

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.core.DayExtras
import com.shili.calendar.core.IntervalResult
import com.shili.calendar.ui.common.DateInfoSection
import com.shili.calendar.ui.navigation.ToolsResultsHolder
import com.shili.calendar.util.DatePickerField
import com.shili.calendar.util.rememberCopyText

@Composable
fun IntervalScreen(gateway: CalendarGateway, results: ToolsResultsHolder) {
    var from by remember { mutableStateOf(gateway.today()) }
    var to by remember { mutableStateOf(gateway.today().plusDays(100)) }
    val copy = rememberCopyText()

    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Text("天数 / 间隔计算", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))

        DatePickerField("起始日期", from, { from = it }, Modifier.fillMaxWidth())
        DatePickerField("结束日期", to, { to = it }, Modifier.fillMaxWidth().padding(top = 8.dp))

        Row(Modifier.padding(top = 12.dp)) {
            Button(onClick = {
                results.intervalResult.value = runCatching { gateway.intervalBreakdown(from, to) }.getOrNull()
            }) { Text("计算") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { val tmp = from; from = to; to = tmp }) { Text("交换") }
            results.intervalResult.value?.let {
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { copy("间隔计算全部结果", allResultText(it, from, to, gateway)) }) {
                    Text("复制全部")
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { results.intervalResult.value = null }) { Text("清空") }
            }
        }
        // V3.6 需求1：按钮下一行固定显示复制说明
        Text("点击任意结果行可复制该行单条结果",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp))

        results.intervalResult.value?.let { r ->
            Card(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("间隔结果（$from → $to）", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    ResultRow("按 年/月/日", r.yearsMonthsDays, copy)
                    ResultRow("按 月/日", r.monthsDays, copy)
                    ResultRow("总天数", "${r.totalDays} 天", copy)
                    ResultRow("相隔整周", "${r.wholeWeeks} 周余 ${r.remainderDays} 天", copy)
                    ResultRow("期间节气数", "${r.termCount} 个", copy)

                    // V3.6 需求3：起止日的阳历日数/儒略日数移入各自常用历法信息
                    Text("起始日历法信息", style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 12.dp))
                    DateInfoSection(
                        extras = r.fromExtras,
                        copy = copy,
                        gregorianDays = gateway.gregorianDaysSinceYearOne(from),
                        julianDay = gateway.julianDayOf(from)
                    )
                    Text("结束日历法信息", style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 12.dp))
                    DateInfoSection(
                        extras = r.toExtras,
                        copy = copy,
                        gregorianDays = gateway.gregorianDaysSinceYearOne(to),
                        julianDay = gateway.julianDayOf(to)
                    )
                }
            }
        }
    }
}

private fun extrasText(e: DayExtras, gregorianDays: String, julianDay: String): String = buildString {
    appendLine("星座：${e.constellation}座")
    e.solarFestival?.let { appendLine("阳历节日：$it") }
    e.lunarFestival?.let { appendLine("农历节日：$it") }
    e.legalHoliday?.let { appendLine("法定假日：$it") }
    appendLine("年内位置：第 ${e.dayOfYear} 天 / 剩 ${e.daysLeftInYear} 天")
    appendLine("月相：${e.phase}")
    appendLine("物候：${e.phenology}")
    e.seasonalNote?.let { appendLine("时令：$it") }
    appendLine("干支日：${e.ganzhiDay}（月 ${e.lunarMonthGanzhi}）")
    appendLine("二十八宿：${e.twentyEightStar} · 建除：${e.duty}")
    e.nextTerm?.let { appendLine("下一节气：${it.name} ${it.solarDate} ${it.exactTime}") }
    appendLine("阳历日数（起点：公元1年1月1日）：$gregorianDays")
    appendLine("儒略日数（起点：公元前4713年1月1日12:00）：$julianDay")
}

private fun allResultText(r: IntervalResult, from: java.time.LocalDate, to: java.time.LocalDate, g: CalendarGateway): String =
    buildString {
        appendLine("起始：$from")
        appendLine("结束：$to")
        appendLine("按年/月/日：${r.yearsMonthsDays}")
        appendLine("按月/日：${r.monthsDays}")
        appendLine("总天数：${r.totalDays} 天")
        appendLine("相隔整周：${r.wholeWeeks} 周余 ${r.remainderDays} 天")
        appendLine("期间节气数：${r.termCount} 个")
        appendLine("—— 起始日历法信息 ——")
        append(extrasText(r.fromExtras, "${g.gregorianDaysSinceYearOne(from)} 天", "${g.julianDayOf(from)}"))
        appendLine("—— 结束日历法信息 ——")
        append(extrasText(r.toExtras, "${g.gregorianDaysSinceYearOne(to)} 天", "${g.julianDayOf(to)}"))
    }

@Composable
private fun ResultRow(label: String, value: String, copy: (String, String) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { copy(label, value) }.padding(vertical = 5.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1.2f))
    }
}
