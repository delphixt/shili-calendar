/*
 * DateComputeScreen.kt —— 日期推算窗体
 * 作用：起始日（日期选择器）+ 天数偏移（直接输入）→ 阳历/阴历/星期/公历日数/等效标准日数。
 * 等效标准日数口径（已确认）：儒略日差 ÷ 365.2425。
 */
package com.shili.calendar.ui.compute

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.core.ComputeResult
import com.shili.calendar.util.DatePickerField
import java.time.LocalDate

@Composable
fun DateComputeScreen(gateway: CalendarGateway) {
    var startDate by remember { mutableStateOf(gateway.today()) }
    var offsetText by remember { mutableStateOf("100") } // 数字直接输入
    var result by remember { mutableStateOf<ComputeResult?>(null) }
    var error by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Text("日期推算", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))

        DatePickerField("起始日期", startDate, { startDate = it }, Modifier.fillMaxWidth())

        OutlinedTextField(
            value = offsetText, onValueChange = { offsetText = it },
            label = { Text("偏移天数（可负，直接输入）") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        )

        Button(
            onClick = {
                val offset = offsetText.toLongOrNull()
                if (offset == null) {
                    error = "请输入合法的整数天数"; result = null
                } else {
                    error = ""
                    result = runCatching { gateway.computeFrom(startDate, offset) }
                        .getOrElse { error = "计算失败：${it.message}"; null }
                }
            },
            modifier = Modifier.padding(top = 12.dp)
        ) { Text("计算") }

        if (error.isNotBlank()) {
            Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
        }

        result?.let { r ->
            Card(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                Column(Modifier.padding(16.dp)) {
                    ResultRow("推算后阳历", r.solarDate.toString())
                    ResultRow("推算后阴历", r.lunarText)
                    ResultRow("星期", "周${r.weekName}")
                    ResultRow("公历日数", "${r.gregorianDays} 天")
                    ResultRow("等效标准日数", "%.4f 年".format(r.equivalentStandardDays))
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
        Text(value, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1.5f))
    }
}
