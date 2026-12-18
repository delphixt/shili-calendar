/*
 * ConverterScreen.kt —— 农历阳历互查 + 生肖年龄互查窗体
 * 作用：
 *   1) 公历 ↔ 农历双向转换
 *   2) 输入出生日期查生肖/周岁/虚岁（生肖按农历正月初一分界，已与你确认）
 *   3) 输入生肖名反查年份
 */
package com.shili.calendar.ui.converter

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.core.ZodiacResult
import java.time.LocalDate

@Composable
fun ConverterScreen(gateway: CalendarGateway) {
    var tab by remember { mutableStateOf(0) }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("互查工具", style = MaterialTheme.typography.headlineMedium)
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("农历阳历") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("生肖年龄") })
        }
        Spacer(Modifier.height(16.dp))
        if (tab == 0) SolarLunarPane(gateway) else ZodiacPane(gateway)
    }
}

/** 农历阳历互查面板 */
@Composable
private fun SolarLunarPane(gateway: CalendarGateway) {
    var solarText by remember { mutableStateOf(gateway.today().toString()) }
    var lunarText by remember { mutableStateOf("") }

    Column {
        OutlinedTextField(
            value = solarText, onValueChange = { solarText = it },
            label = { Text("公历日期 (yyyy-MM-dd)") }, singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = {
            lunarText = runCatching { LocalDate.parse(solarText) }
                .map { gateway.solarToLunar(it) }
                .getOrElse { "日期格式不正确" }
        }, modifier = Modifier.padding(top = 12.dp)) { Text("查农历") }

        Card(Modifier.fillMaxWidth().padding(top = 16.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("农历结果", style = MaterialTheme.typography.titleMedium)
                Text(lunarText.ifBlank { "—" }, style = MaterialTheme.typography.bodyLarge)
            }
        }

        Spacer(Modifier.height(20.dp))
        Text("农历 → 公历", style = MaterialTheme.typography.titleMedium)
        var y by remember { mutableStateOf(gateway.today().year.toString()) }
        var m by remember { mutableStateOf("1") }
        var d by remember { mutableStateOf("1") }
        var solarResult by remember { mutableStateOf("") }
        Row(Modifier.padding(top = 8.dp)) {
            OutlinedTextField(value = y, onValueChange = { y = it }, label = { Text("年") }, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(4.dp))
            OutlinedTextField(value = m, onValueChange = { m = it }, label = { Text("月") }, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(4.dp))
            OutlinedTextField(value = d, onValueChange = { d = it }, label = { Text("日") }, modifier = Modifier.weight(1f))
        }
        Button(onClick = {
            solarResult = runCatching {
                gateway.lunarToSolar(y.toInt(), m.toInt(), d.toInt()).toString()
            }.getOrElse { "输入不正确（闰月用负数）" }
        }, modifier = Modifier.padding(top = 8.dp)) { Text("查公历") }
        Text(solarResult, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 8.dp))
    }
}

/** 生肖年龄互查面板 */
@Composable
private fun ZodiacPane(gateway: CalendarGateway) {
    var birthText by remember { mutableStateOf("1990-01-01") }
    var result by remember { mutableStateOf<ZodiacResult?>(null) }
    var error by remember { mutableStateOf("") }

    Column {
        OutlinedTextField(
            value = birthText, onValueChange = { birthText = it },
            label = { Text("出生公历日期 (yyyy-MM-dd)") }, singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = {
            val birth = runCatching { LocalDate.parse(birthText) }.getOrNull()
            if (birth == null) { error = "日期格式不正确"; result = null }
            else { error = ""; result = gateway.zodiacOf(birth) }
        }, modifier = Modifier.padding(top = 12.dp)) { Text("查生肖与年龄") }

        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)

        result?.let { r ->
            Card(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("生肖：${r.zodiac}", style = MaterialTheme.typography.titleLarge)
                    Text("干支年：${r.ganzhiYear}", style = MaterialTheme.typography.bodyLarge)
                    Text("周岁：${r.exactAge}  虚岁：${r.nominalAge}", style = MaterialTheme.typography.bodyLarge)
                    Text("分界标准：农历正月初一", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        Text("生肖 → 年份（互查）", style = MaterialTheme.typography.titleMedium)
        var zodiacQuery by remember { mutableStateOf("马") }
        var years by remember { mutableStateOf("") }
        OutlinedTextField(value = zodiacQuery, onValueChange = { zodiacQuery = it },
            label = { Text("生肖名") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        Button(onClick = {
            years = gateway.yearsOfZodiac(zodiacQuery, 2000, 2030).joinToString("、")
        }, modifier = Modifier.padding(top = 8.dp)) { Text("查年份") }
        Text(years, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
    }
}
