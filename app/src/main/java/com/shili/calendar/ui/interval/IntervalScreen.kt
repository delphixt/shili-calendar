/*
 * IntervalScreen.kt —— 天数计算 / 间隔计算窗体 V1.2
 * 作用：两个日期（均用日期选择器）相减，用三种粒度展示：年月日 / 月日 / 总天数。
 * 需求9：等效标准日数单位为"天"；需求10：结果可复制。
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
import com.shili.calendar.util.DatePickerField
import com.shili.calendar.util.rememberCopyText
import java.time.LocalDate

@Composable
fun IntervalScreen(gateway: CalendarGateway) {
    var from by remember { mutableStateOf(gateway.today()) }
    var to by remember { mutableStateOf(gateway.today().plusDays(100)) }
    var result by remember { mutableStateOf<Triple<String, String, Long>?>(null) }
    val copy = rememberCopyText()

    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Text("天数 / 间隔计算", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))

        DatePickerField("起始日期", from, { from = it }, Modifier.fillMaxWidth())
        DatePickerField("结束日期", to, { to = it }, Modifier.fillMaxWidth().padding(top = 8.dp))

        Row(Modifier.padding(top = 12.dp)) {
            Button(onClick = { result = gateway.intervalBreakdown(from, to) }) { Text("计算") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { val tmp = from; from = to; to = tmp }) { Text("交换") }
            result?.let {
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = {
                    copy("间隔计算全部结果", "起始：$from\n结束：$to\n按年/月/日：${it.first}\n按月/日：${it.second}\n总天数：${it.third} 天\n等效标准日数：%.4f 天".format(gateway.equivalentStandardDays(it.third)))
                }) { Text("复制全部") }
            }
        }

        result?.let { (ym, md, days) ->
            Card(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("间隔结果（$from → $to）", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    ResultRow("按 年/月/日", ym, copy)
                    ResultRow("按 月/日", md, copy)
                    ResultRow("总天数（天数计算）", "$days 天", copy)
                    ResultRow("等效标准日数", "%.4f 天".format(gateway.equivalentStandardDays(days)), copy)
                    Text("点击任意结果即可复制", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun ResultRow(label: String, value: String, copy: (String, String) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { copy(label, value) }.padding(vertical = 5.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1.2f))
    }
}
