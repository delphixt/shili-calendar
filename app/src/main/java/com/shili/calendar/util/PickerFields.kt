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

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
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
