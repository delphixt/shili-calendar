/*
 * IntervalScreen.kt —— 天数计算 / 间隔计算窗体
 * 作用：两个日期相减，用三种粒度展示：年月日 / 月日 / 总天数。
 * 与"天数计算"的区别：天数计算只看总天数；间隔计算拆成人类可读的年月日组合。
 */
package com.shili.calendar.ui.interval

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shili.calendar.core.CalendarGateway
import java.time.LocalDate

@Composable
fun IntervalScreen(gateway: CalendarGateway) {
    var fromText by remember { mutableStateOf(gateway.today().toString()) }
    var toText by remember { mutableStateOf(gateway.today().plusDays(100).toString()) }
    var result by remember { mutableStateOf<Triple<String, String, Long>?>(null) }
    var error by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("天数 / 间隔计算", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = fromText, onValueChange = { fromText = it },
            label = { Text("起始日期 (yyyy-MM-dd)") }, singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = toText, onValueChange = { toText = it },
            label = { Text("结束日期 (yyyy-MM-dd)") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        )

        Row(Modifier.padding(top = 12.dp)) {
            Button(onClick = {
                val from = runCatching { LocalDate.parse(fromText) }.getOrNull()
                val to = runCatching { LocalDate.parse(toText) }.getOrNull()
                if (from == null || to == null) { error = "日期格式不正确"; result = null }
                else { error = ""; result = gateway.intervalBreakdown(from, to) }
            }) { Text("计算") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = {
                val tmp = fromText; fromText = toText; toText = tmp
            }) { Text("交换") }
        }

        if (error.isNotBlank()) {
            Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
        }

        result?.let { (ym, md, days) ->
            Card(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("间隔结果", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    ResultRow("按 年/月/日", ym)
                    ResultRow("按 月/日", md)
                    ResultRow("总天数（天数计算）", "$days 天")
                    ResultRow("等效标准日数", "%.4f 年".format(days / 365.2425))
                }
            }
        }
    }
}

@Composable
private fun ResultRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1.2f))
    }
}
