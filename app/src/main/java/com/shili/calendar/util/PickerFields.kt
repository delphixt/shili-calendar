/*
 * PickerFields.kt —— 通用日期/时间选择控件（需求2）
 * 作用：把 Material3 的 DatePickerDialog / TimePickerDialog 封装成"点击即弹出"的字段，
 *       供倒计时编辑、日期推算、间隔计算、互查等所有页面复用。
 * 教学注释：
 *   - OutlinedButton 只读展示当前值，点击后把 showDialog 置 true 弹出系统风格选择器。
 *   - DatePickerDialog 的 onDateChange 返回的是 LocalDate（0-based month 由库内部处理）。
 *   - TimePickerDialog 用 24 小时制（is24Hour = true），返回 LocalTime。
 *   - 数字（偏移天数等）仍直接输入，不用选择器，符合用户反馈。
 */
package com.shili.calendar.util

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.ui.theme.ShiLiTheme
import java.time.LocalDate
import java.time.LocalTime

/**
 * 日期选择字段：显示 yyyy-MM-dd，点击弹出日期选择器。
 * @param label 字段标签
 * @param date 当前选中的日期
 * @param onDateChange 选中新日期后的回调
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerField(
    label: String,
    date: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDialog by remember { mutableStateOf(false) }

    OutlinedButton(onClick = { showDialog = true }, modifier = modifier) {
        Text("$label：$date")
    }

    if (showDialog) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(java.time.ZoneId.systemDefault())
                .toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        onDateChange(
                            java.time.Instant.ofEpochMilli(millis)
                                .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                        )
                    }
                    showDialog = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("取消") } }
        ) {
            DatePicker(state = state)
        }
    }
}

/**
 * 时间选择字段：显示 HH:mm:ss（秒恒为 00，倒计时以 0 点为日界），点击弹出时间选择器。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerField(
    label: String,
    time: LocalTime,
    onTimeChange: (LocalTime) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDialog by remember { mutableStateOf(false) }

    OutlinedButton(onClick = { showDialog = true }, modifier = modifier) {
        Text("$label：${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}")
    }

    if (showDialog) {
        val state = rememberTimePickerState(
            initialHour = time.hour,
            initialMinute = time.minute,
            is24Hour = true
        )
        TimePickerDialog(
            title = { Text("选择时间") },
            onDismissRequest = { showDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    onTimeChange(LocalTime.of(state.hour, state.minute))
                    showDialog = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("取消") } }
        ) {
            TimePicker(state = state)
        }
    }
}

/**
 * V2.2 需求4：农历月 / 日下拉选择控件（可选项全部由 tyme4j 实测生成）。
 *
 * 教学注释：
 *   - 闰月用负数表示（如 -6 = 闰六月），因此"月份"下拉里直接出现"闰六月"选项，
 *     不必再单独配一个闰月开关，彻底杜绝"选了不存在的闰月"这类非法输入。
 *   - 天数不是固定 1..30：切换月份后按该月真实天数（29 或 30）重建"日"选项，
 *     并把已选日期夹到合法范围，避免出现"某月三十"不存在的日期。
 *   - ExposedDropdownMenuBox 是 Material3 的下拉菜单容器：expanded 控制展开，
 *     menuAnchor 负责把菜单锚定在输入框下方。
 *
 * @param year 农历年（决定当年是否有闰月）
 * @param month 当前选中月份（1..12 或 -闰月）
 * @param day 当前选中日（1..29/30）
 * @param onMonthChange 月份变化回调，回传带符号月份
 * @param onDayChange 日期变化回调
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LunarMonthDaySelectors(
    gateway: CalendarGateway,
    year: Int,
    month: Int,
    day: Int,
    onMonthChange: (Int) -> Unit,
    onDayChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val monthOptions = remember(year) { gateway.lunarMonthOptions(year) }
    val effectiveMonth = if (month in monthOptions) month else (monthOptions.firstOrNull() ?: 1)
    val dayCount = remember(year, effectiveMonth) { gateway.lunarDayCount(year, effectiveMonth) }
    val effectiveDay = day.coerceIn(1, dayCount)
    var monthExpanded by remember { mutableStateOf(false) }
    var dayExpanded by remember { mutableStateOf(false) }

    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ExposedDropdownMenuBox(
            expanded = monthExpanded,
            onExpandedChange = { monthExpanded = it },
            modifier = Modifier.weight(1f)
        ) {
            OutlinedTextField(
                value = gateway.lunarMonthName(year, effectiveMonth),
                onValueChange = {},
                readOnly = true,
                label = { Text("农历月") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = monthExpanded) },
                modifier = Modifier.menuAnchor().fillMaxWidth(),
                singleLine = true
            )
            ExposedDropdownMenu(expanded = monthExpanded, onDismissRequest = { monthExpanded = false }) {
                monthOptions.forEach { m ->
                    DropdownMenuItem(
                        text = { Text(gateway.lunarMonthName(year, m)) },
                        onClick = {
                            onMonthChange(m)
                            onDayChange(effectiveDay.coerceAtMost(gateway.lunarDayCount(year, m)))
                            monthExpanded = false
                        }
                    )
                }
            }
        }
        ExposedDropdownMenuBox(
            expanded = dayExpanded,
            onExpandedChange = { dayExpanded = it },
            modifier = Modifier.weight(1f)
        ) {
            OutlinedTextField(
                value = gateway.lunarDayName(year, effectiveMonth, effectiveDay),
                onValueChange = {},
                readOnly = true,
                label = { Text("农历日") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dayExpanded) },
                modifier = Modifier.menuAnchor().fillMaxWidth(),
                singleLine = true
            )
            ExposedDropdownMenu(expanded = dayExpanded, onDismissRequest = { dayExpanded = false }) {
                (1..dayCount).forEach { d ->
                    DropdownMenuItem(
                        text = { Text(gateway.lunarDayName(year, effectiveMonth, d)) },
                        onClick = { onDayChange(d); dayExpanded = false }
                    )
                }
            }
        }
    }
}

/** 设计期预览：农历月日选择控件（2025 年有闰六月，下拉可选"闰六月"且天数自动变为 29）。 */
@Preview(name = "农历月日选择控件", showBackground = true, widthDp = 360)
@Composable
private fun LunarMonthDaySelectorsPreview() {
    val gateway = CalendarGateway()
    var month by remember { mutableIntStateOf(-6) }
    var day by remember { mutableIntStateOf(1) }
    ShiLiTheme {
        Column(Modifier.padding(16.dp)) {
            Text("2025 年（含闰六月）", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            LunarMonthDaySelectors(
                gateway = gateway, year = 2025, month = month, day = day,
                onMonthChange = { month = it }, onDayChange = { day = it }
            )
        }
    }
}
