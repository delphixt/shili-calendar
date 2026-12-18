/*
 * DateComputeScreen.kt —— 日期推算窗体 V1.2
 * 作用：起始日（日期选择器）+ 天数偏移（直接输入）→ 阳历/阴历数字纪年/干支纪年/星期/公历日数/等效标准日数。
 * 等效标准日数口径：公历日数 × 365 ÷ 365.2425，单位为"天"（需求9）。
 * 需求10：每个结果行可点击复制，另有"复制全部结果"按钮。
 */
package com.shili.calendar.ui.compute

import androidx.compose.foundation.clickable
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
import com.shili.calendar.util.rememberCopyText
import java.time.LocalDate

@Composable
fun DateComputeScreen(gateway: CalendarGateway) {
    var startDate by remember { mutableStateOf(gateway.today()) }
    var offsetText by remember { mutableStateOf("100") } // 数字直接输入
    var result by remember { mutableStateOf<ComputeResult?>(null) }
    var error by remember { mutableStateOf("") }
    val copy = rememberCopyText()

    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Text("日期推算", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))

        DatePickerField("起始日期", startDate, { startDate = it }, Modifier.fillMaxWidth())

        OutlinedTextField(
            value = offsetText, onValueChange = { offsetText = it },
            label = { Text("偏移天数（可负，直接输入）") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        )

        Row(Modifier.padding(top = 12.dp)) {
            Button(onClick = {
                val offset = offsetText.toLongOrNull()
                if (offset == null) {
                    error = "请输入合法的整数天数"; result = null
                } else {
                    error = ""
                    result = runCatching { gateway.computeFrom(startDate, offset) }
                        .getOrElse { error = "计算失败：${it.message}"; null }
                }
            }) { Text("计算") }
            Spacer(Modifier.width(8.dp))
            result?.let { r ->
                OutlinedButton(onClick = {
                    copy("日期推算全部结果", allResultText(r))
                }) { Text("复制全部") }
            }
        }

        if (error.isNotBlank()) {
            Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
        }

        result?.let { r ->
            Card(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                Column(Modifier.padding(16.dp)) {
                    ResultRow("推算后阳历", r.solarDate.toString(), copy)
                    ResultRow("推算后农历（文字）", r.lunarText, copy)
                    ResultRow("阴历数字纪年", r.lunarNumeric, copy)
                    ResultRow("干支纪年", r.ganzhiYear, copy)
                    ResultRow("星期", "周${r.weekName}", copy)
                    ResultRow("公历日数", "${r.gregorianDays} 天", copy)
                    ResultRow("等效标准日数", "%.4f 天".format(r.equivalentStandardDays), copy)
                    Text("点击任意结果即可复制", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
    }
}

private fun allResultText(r: ComputeResult): String = buildString {
    appendLine("推算后阳历：${r.solarDate}")
    appendLine("推算后农历：${r.lunarText}")
    appendLine("阴历数字纪年：${r.lunarNumeric}")
    appendLine("干支纪年：${r.ganzhiYear}")
    appendLine("星期：周${r.weekName}")
    appendLine("公历日数：${r.gregorianDays} 天")
    append("等效标准日数：%.4f 天".format(r.equivalentStandardDays))
}

@Composable
private fun ResultRow(label: String, value: String, copy: (String, String) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { copy(label, value) }.padding(vertical = 6.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1.5f))
    }
}
