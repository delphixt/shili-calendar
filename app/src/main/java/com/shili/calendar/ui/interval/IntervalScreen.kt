/*
 * IntervalScreen.kt —— 天数 / 间隔计算窗体 V1.3
 * 作用：两个日期相减 → 年月日 / 月日 / 总天数 / 周数 / 期间节气数，附起止日历法信息。
 * V1.3 变更：删除"等效标准日数"（需求3），补充常用信息（需求4），所有结果可复制。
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
import com.shili.calendar.core.IntervalResult
import com.shili.calendar.ui.common.DateInfoSection
import com.shili.calendar.util.DatePickerField
import com.shili.calendar.util.rememberCopyText

@Composable
fun IntervalScreen(gateway: CalendarGateway) {
    var from by remember { mutableStateOf(gateway.today()) }
    var to by remember { mutableStateOf(gateway.today().plusDays(100)) }
    var result by remember { mutableStateOf<IntervalResult?>(null) }
    val copy = rememberCopyText()

    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Text("天数 / 间隔计算", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))

        DatePickerField("起始日期", from, { from = it }, Modifier.fillMaxWidth())
        DatePickerField("结束日期", to, { to = it }, Modifier.fillMaxWidth().padding(top = 8.dp))

        Row(Modifier.padding(top = 12.dp)) {
            Button(onClick = { result = runCatching { gateway.intervalBreakdown(from, to) }.getOrNull() }) {
                Text("计算")
            }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { val tmp = from; from = to; to = tmp }) { Text("交换") }
            result?.let {
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { copy("间隔计算全部结果", allResultText(it, from, to, gateway)) }) {
                    Text("复制全部")
                }
            }
        }

        result?.let { r ->
            Card(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("间隔结果（$from → $to）", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    ResultRow("按 年/月/日", r.yearsMonthsDays, copy)
                    ResultRow("按 月/日", r.monthsDays, copy)
                    ResultRow("总天数（天数计算）", "${r.totalDays} 天", copy)
                    ResultRow("相隔整周", "${r.wholeWeeks} 周余 ${r.remainderDays} 天", copy)
                    ResultRow("期间节气数", "${r.termCount} 个", copy)
                    ResultRow(
                        "起始日公历日数（起点：公元1年1月1日）",
                        "${gateway.gregorianDaysSinceYearOne(from)} 天", copy
                    )
                    ResultRow(
                        "结束日公历日数（起点：公元1年1月1日）",
                        "${gateway.gregorianDaysSinceYearOne(to)} 天", copy
                    )
                    ResultRow(
                        "起始日儒略日数（起点：公元前4713年1月1日12:00）",
                        "${gateway.julianDayOf(from)}", copy
                    )
                    ResultRow(
                        "结束日儒略日数（起点：公元前4713年1月1日12:00）",
                        "${gateway.julianDayOf(to)}", copy
                    )

                    Text("起始日历法信息", style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 12.dp))
                    DateInfoSection(r.fromExtras, copy)
                    Text("结束日历法信息", style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 12.dp))
                    DateInfoSection(r.toExtras, copy)

                    Text("点击任意结果即可复制", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
    }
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
        appendLine("起始日公历日数（起点：公元1年1月1日）：${g.gregorianDaysSinceYearOne(from)} 天")
        appendLine("结束日公历日数（起点：公元1年1月1日）：${g.gregorianDaysSinceYearOne(to)} 天")
        appendLine("起始日儒略日数（起点：公元前4713年1月1日12:00）：${g.julianDayOf(from)}")
        appendLine("结束日儒略日数（起点：公元前4713年1月1日12:00）：${g.julianDayOf(to)}")
    }

@Composable
private fun ResultRow(label: String, value: String, copy: (String, String) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { copy(label, value) }.padding(vertical = 5.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1.2f))
    }
}
