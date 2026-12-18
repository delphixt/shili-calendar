/*
 * ConverterScreen.kt —— 农历阳历互查 + 生肖年龄互查窗体
 * 作用：
 *   1) 公历 ↔ 农历双向转换，展示增强详情（星期/农历月天数/闰月/干支/生肖/当日节气/本月节气）
 *   2) 按出生公历日期或农历日期查生肖/周岁/虚岁（生肖按农历正月初一分界）
 *   3) 生肖下拉选择 + 年份区间 1900~2050 反查年份
 *
 * 教学注释：
 *   - 需求3（底部文字被截断）：根 Column 加 verticalScroll(rememberScrollState())，
 *     内容超出屏幕时可滚动，卡片不再被裁切。
 *   - 需求5/6：生肖用 ExposedDropdownMenuBox 下拉选择；出生日期可切换公历/农历。
 *   - 需求7：结果卡片复用 DetailCard，统一渲染 DateDetail 的全部字段。
 */
package com.shili.calendar.ui.converter

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.core.DateDetail
import com.shili.calendar.core.ZodiacResult
import com.shili.calendar.util.DatePickerField
import java.time.LocalDate

private val ZODIACS = listOf("鼠", "牛", "虎", "兔", "龙", "蛇", "马", "羊", "猴", "鸡", "狗", "猪")
private const val YEAR_FROM = 1900
private const val YEAR_TO = 2050

@Composable
fun ConverterScreen(gateway: CalendarGateway) {
    var tab by remember { mutableStateOf(0) }

    // 需求3：整页可滚动，避免结果卡片底部文字被截断
    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Text("互查工具", style = MaterialTheme.typography.headlineMedium)
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("农历阳历") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("生肖年龄") })
        }
        Spacer(Modifier.height(16.dp))
        if (tab == 0) SolarLunarPane(gateway) else ZodiacPane(gateway)
        Spacer(Modifier.height(24.dp)) // 底部留白，确保末行文字完整可见
    }
}

/** 公历 ↔ 农历互查面板（结果含增强字段） */
@Composable
private fun SolarLunarPane(gateway: CalendarGateway) {
    // ---- 公历 → 农历 ----
    var solarDate by remember { mutableStateOf(gateway.today()) }
    var solarDetail by remember { mutableStateOf<DateDetail?>(null) }

    Text("公历 → 农历", style = MaterialTheme.typography.titleMedium)
    DatePickerField("公历日期", solarDate, { solarDate = it }, Modifier.fillMaxWidth().padding(top = 8.dp))
    Button(onClick = { solarDetail = gateway.detailOf(solarDate) }, modifier = Modifier.padding(top = 8.dp)) {
        Text("查农历")
    }
    solarDetail?.let { DetailCard("农历结果", it) }

    Spacer(Modifier.height(24.dp))

    // ---- 农历 → 公历（年/月/日数字直接输入 + 闰月开关）----
    Text("农历 → 公历", style = MaterialTheme.typography.titleMedium)
    var ly by remember { mutableStateOf(gateway.today().year.toString()) }
    var lm by remember { mutableStateOf("1") }
    var ld by remember { mutableStateOf("1") }
    var leap by remember { mutableStateOf(false) }
    var lunarDetail by remember { mutableStateOf<DateDetail?>(null) }
    var lunarError by remember { mutableStateOf("") }

    Row(Modifier.padding(top = 8.dp)) {
        OutlinedTextField(value = ly, onValueChange = { ly = it },
            label = { Text("农历年") }, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(4.dp))
        OutlinedTextField(value = lm, onValueChange = { lm = it },
            label = { Text("农历月") }, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(4.dp))
        OutlinedTextField(value = ld, onValueChange = { ld = it },
            label = { Text("农历日") }, modifier = Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text("闰月", modifier = Modifier.weight(1f))
        Switch(checked = leap, onCheckedChange = { leap = it })
    }
    Button(onClick = {
        val y = ly.toIntOrNull()
        val m = lm.toIntOrNull()
        val d = ld.toIntOrNull()
        if (y == null || m == null || d == null || y !in YEAR_FROM..YEAR_TO) {
            lunarError = "请输入 $YEAR_FROM-$YEAR_TO 年内的合法农历日期"; lunarDetail = null
        } else {
            lunarError = ""
            val month = if (leap) -m else m
            lunarDetail = runCatching {
                gateway.detailOf(gateway.lunarToSolar(y, month, d))
            }.getOrElse {
                lunarError = "日期不存在：${it.message ?: "请检查闰月"}"; null
            }
        }
    }, modifier = Modifier.padding(top = 8.dp)) { Text("查公历") }

    if (lunarError.isNotBlank()) {
        Text(lunarError, color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
    }
    lunarDetail?.let { DetailCard("公历结果", it) }
}

/** 生肖年龄互查面板：出生日期可切换公历/农历；生肖下拉选择；年份区间 1900-2050 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ZodiacPane(gateway: CalendarGateway) {
    var useLunarBirth by remember { mutableStateOf(false) }
    var birthSolar by remember { mutableStateOf(LocalDate.of(1990, 1, 1)) }
    var ly by remember { mutableStateOf("1990") }
    var lm by remember { mutableStateOf("1") }
    var ld by remember { mutableStateOf("1") }
    var leap by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<ZodiacResult?>(null) }
    var error by remember { mutableStateOf("") }

    Text("出生日期查询", style = MaterialTheme.typography.titleMedium)
    Row(Modifier.padding(top = 8.dp)) {
        FilterChip(selected = !useLunarBirth, onClick = { useLunarBirth = false }, label = { Text("公历出生") })
        Spacer(Modifier.width(8.dp))
        FilterChip(selected = useLunarBirth, onClick = { useLunarBirth = true }, label = { Text("农历出生") })
    }

    if (!useLunarBirth) {
        DatePickerField("出生公历日期", birthSolar, { birthSolar = it },
            Modifier.fillMaxWidth().padding(top = 8.dp))
    } else {
        Row(Modifier.padding(top = 8.dp)) {
            OutlinedTextField(value = ly, onValueChange = { ly = it },
                label = { Text("农历年") }, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(4.dp))
            OutlinedTextField(value = lm, onValueChange = { lm = it },
                label = { Text("农历月") }, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(4.dp))
            OutlinedTextField(value = ld, onValueChange = { ld = it },
                label = { Text("农历日") }, modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text("闰月", modifier = Modifier.weight(1f))
            Switch(checked = leap, onCheckedChange = { leap = it })
        }
    }

    Button(onClick = {
        val birth: LocalDate? = if (!useLunarBirth) birthSolar else {
            val y = ly.toIntOrNull(); val m = lm.toIntOrNull(); val d = ld.toIntOrNull()
            if (y == null || m == null || d == null || y !in YEAR_FROM..YEAR_TO) null
            else runCatching {
                gateway.lunarToSolar(y, if (leap) -m else m, d)
            }.getOrNull()
        }
        if (birth == null) { error = "请输入 $YEAR_FROM-$YEAR_TO 年内的合法出生日期"; result = null }
        else { error = ""; result = gateway.zodiacOf(birth) }
    }, modifier = Modifier.padding(top = 12.dp)) { Text("查生肖与年龄") }

    if (error.isNotBlank()) {
        Text(error, color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
    }

    result?.let { r ->
        Card(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("生肖：${r.zodiac}", style = MaterialTheme.typography.titleLarge)
                Text("干支年：${r.ganzhiYear}", style = MaterialTheme.typography.bodyLarge)
                Text("周岁：${r.exactAge}  虚岁：${r.nominalAge}", style = MaterialTheme.typography.bodyLarge)
                Text("分界标准：农历正月初一 · 范围 $YEAR_FROM-$YEAR_TO",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    Spacer(Modifier.height(24.dp))
    Text("生肖 → 年份（$YEAR_FROM-$YEAR_TO）", style = MaterialTheme.typography.titleMedium)

    // 需求5：生肖改为下拉选择，不再手输
    var expanded by remember { mutableStateOf(false) }
    var selectedZodiac by remember { mutableStateOf(ZODIACS[6]) } // 默认"马"
    var years by remember { mutableStateOf("") }

    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selectedZodiac, onValueChange = {},
            readOnly = true, label = { Text("生肖（选择）") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth().padding(top = 8.dp)
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ZODIACS.forEach { z ->
                DropdownMenuItem(
                    text = { Text(z) },
                    onClick = { selectedZodiac = z; expanded = false }
                )
            }
        }
    }
    Button(onClick = {
        years = gateway.yearsOfZodiac(selectedZodiac, YEAR_FROM, YEAR_TO).joinToString("、")
    }, modifier = Modifier.padding(top = 8.dp)) { Text("查年份") }
    Text(years, style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(top = 8.dp))
}

/** 统一的结果详情卡片：展示互查增强字段（需求7） */
@Composable
private fun DetailCard(title: String, detail: DateDetail) {
    Card(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            DetailRow("公历日期", detail.solarDate.toString())
            DetailRow("农历日期", detail.lunarText)
            DetailRow("星期", "周${detail.weekName}")
            DetailRow("农历月天数", "${detail.lunarMonthDays} 天（${detail.lunarMonthName}）")
            DetailRow("是否闰月", if (detail.isLeapMonth) "是 · ${detail.lunarMonthName}" else "否")
            DetailRow("干支纪年", detail.ganzhiYear)
            DetailRow("生肖", detail.zodiac)
            DetailRow("当日节气", detail.todayTerm)
            Spacer(Modifier.height(6.dp))
            Text("本月节气及交接时刻", style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (detail.monthTerms.isEmpty()) {
                Text("本月无节气交接", style = MaterialTheme.typography.bodySmall)
            } else {
                detail.monthTerms.forEach { t ->
                    DetailRow(
                        t.name,
                        "${t.solarDate} ${t.exactTime.hour.toString().padStart(2, '0')}:${t.exactTime.minute.toString().padStart(2, '0')}"
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1.5f))
    }
}
