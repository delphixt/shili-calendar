/*
 * DateComputeScreen.kt —— 日期推算窗体 V1.3
 * 作用：起始日 + 天数偏移（默认 0）→ 阳历 / 农历 / 干支 / 星期 / 常用历法信息。
 *
 * V1.3 口径变更（需求3/4）：
 *   - 偏移天数默认 0（此前误填 100）。
 *   - 删除自行折算的"等效标准日数"，改为 tyme4j 的儒略日数（JD）。
 *   - 阳历日数改为"自公元 1 年 1 月 1 日起的整日数"，由 java.time 前置格里高利历给出。
 *   - 结果中注明两个历元起点，并补充星座、节日、节气倒计时等常用信息。
 *   - 每个结果行可点击复制，另有"复制全部"。
 * V3.6 变更：
 *   - 计算行增加"清空"按钮；按钮下一行固定显示"点击结果行可复制单行结果"说明。
 *   - 阳历日数/儒略日数与"常用历法信息"重复，已并入 DateInfoSection（不再单独列行）。
 *   - 计算结果提升到 ToolsResultsHolder：离开页面再回来不清空（回工具首页才清空）。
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
import com.shili.calendar.ui.common.DateInfoSection
import com.shili.calendar.ui.navigation.ToolsResultsHolder
import com.shili.calendar.util.DatePickerField
import com.shili.calendar.util.rememberCopyText

@Composable
fun DateComputeScreen(gateway: CalendarGateway, results: ToolsResultsHolder) {
    var startDate by remember { mutableStateOf(gateway.today()) }
    var offsetText by remember { mutableStateOf("0") } // V1.3：默认偏移 0 天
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
                    results.computeError.value = "请输入合法的整数天数"; results.computeResult.value = null
                } else {
                    results.computeError.value = ""
                    results.computeResult.value = runCatching { gateway.computeFrom(startDate, offset) }
                        .getOrElse { results.computeError.value = "计算失败：${it.message}"; null }
                }
            }) { Text("计算") }
            Spacer(Modifier.width(8.dp))
            results.computeResult.value?.let { r ->
                OutlinedButton(onClick = { copy("日期推算全部结果", allResultText(r)) }) {
                    Text("复制全部")
                }
            }
            if (results.computeResult.value != null || results.computeError.value.isNotBlank()) {
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = {
                    results.computeResult.value = null
                    results.computeError.value = ""
                }) { Text("清空") }
            }
        }
        // V3.6 需求1：按钮下一行固定显示复制说明
        Text("点击任意结果行可复制该行单条结果",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp))

        if (results.computeError.value.isNotBlank()) {
            Text(results.computeError.value, color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp))
        }

        results.computeResult.value?.let { r ->
            Card(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                Column(Modifier.padding(16.dp)) {
                    ResultRow("推算后阳历", r.solarDate.toString(), copy)
                    ResultRow("推算后农历", r.lunarText, copy)
                    ResultRow("农历数字纪年", r.lunarNumeric, copy)
                    ResultRow("干支纪年", r.ganzhiYear, copy)
                    ResultRow("星期", "周${r.weekName}", copy)

                    // V3.6 需求2：阳历日数/儒略日数与常用历法信息重复，统一并入 DateInfoSection 显示
                    DateInfoSection(
                        extras = r.extras,
                        copy = copy,
                        gregorianDays = r.gregorianDays,
                        julianDay = r.julianDay
                    )
                }
            }
        }
    }
}

private fun allResultText(r: ComputeResult): String = buildString {
    appendLine("推算后阳历：${r.solarDate}")
    appendLine("推算后农历：${r.lunarText}")
    appendLine("农历数字纪年：${r.lunarNumeric}")
    appendLine("干支纪年：${r.ganzhiYear}")
    appendLine("星期：周${r.weekName}")
    val e = r.extras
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
    appendLine("阳历日数（起点：公元1年1月1日）：${r.gregorianDays} 天")
    appendLine("儒略日数（起点：公元前4713年1月1日12:00）：${r.julianDay}")
}

@Composable
private fun ResultRow(label: String, value: String, copy: (String, String) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { copy(label, value) }.padding(vertical = 6.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1.5f))
    }
}
