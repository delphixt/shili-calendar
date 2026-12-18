/*
 * EventEditorScreen.kt —— 添加/编辑倒计时事件（Dialog 弹窗）
 * 作用：输入标题、通过日期/时间控件选择公历日期与时刻，或用数字输入农历日期。
 * 教学注释（需求2）：
 *   - 公历日期用 DatePickerField（系统风格日期选择器），不再手打 yyyy-MM-dd。
 *   - 时刻用 TimePickerField（24 小时制），不再手打 HH:mm。
 *   - 农历日期没有系统选择器（涉及闰月），保留年/月/日数字输入 + 闰月开关。
 *   - 偏移天数等其他数字也保持直接输入。
 */
package com.shili.calendar.ui.editor

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.data.db.CountdownEvent
import com.shili.calendar.util.DatePickerField
import com.shili.calendar.util.TimePickerField
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun EventEditorScreen(
    event: CountdownEvent?,                 // null=新建，非 null=编辑
    gateway: CalendarGateway,
    onDismiss: () -> Unit,
    onSave: (CountdownEvent) -> Unit,
    onDelete: (CountdownEvent) -> Unit
) {
    var title by remember { mutableStateOf(event?.title ?: "") }
    var isLunar by remember { mutableStateOf(event?.isLunar ?: false) }

    // 公历日期与时间：用选择器控件（需求2）
    var solarDate by remember {
        mutableStateOf(runCatching { LocalDate.parse(event?.targetDate) }
            .getOrDefault(gateway.today().plusDays(1)))
    }
    var targetTime by remember {
        mutableStateOf(runCatching { LocalTime.parse(event?.targetTime) }
            .getOrDefault(LocalTime.MIDNIGHT))
    }

    // 农历日期：年/月/日为数字直接输入，闰月用开关
    var lunarYear by remember { mutableStateOf((event?.lunarYear ?: gateway.today().year).toString()) }
    var lunarMonth by remember { mutableStateOf((event?.lunarMonth ?: 1).toString().removePrefix("-")) }
    var lunarDay by remember { mutableStateOf((event?.lunarDay ?: 1).toString()) }
    var lunarLeap by remember { mutableStateOf((event?.lunarMonth ?: 1) < 0) }

    var note by remember { mutableStateOf(event?.note ?: "") }

    val presets = listOf(
        "高考" to gateway.today().year.plus(1).let { LocalDate.of(it, 6, 7) },
        "元旦" to LocalDate.of(gateway.today().year.plus(1), 1, 1)
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.large, tonalElevation = 6.dp) {
            Column(
                Modifier.padding(20.dp).fillMaxWidth().verticalScroll(rememberScrollState())
            ) {
                Text("倒计时事件", style = MaterialTheme.typography.headlineSmall)

                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text("事件名称") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                )

                Row(Modifier.padding(top = 8.dp)) {
                    FilterChip(selected = !isLunar, onClick = { isLunar = false }, label = { Text("公历") })
                    Spacer(Modifier.width(8.dp))
                    FilterChip(selected = isLunar, onClick = { isLunar = true }, label = { Text("农历") })
                }

                if (!isLunar) {
                    DatePickerField(
                        label = "公历日期", date = solarDate,
                        onDateChange = { solarDate = it },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                    TimePickerField(
                        label = "时刻", time = targetTime,
                        onTimeChange = { targetTime = it },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                } else {
                    Row(Modifier.padding(top = 8.dp)) {
                        OutlinedTextField(value = lunarYear, onValueChange = { lunarYear = it },
                            label = { Text("农历年") }, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(4.dp))
                        OutlinedTextField(value = lunarMonth, onValueChange = { lunarMonth = it },
                            label = { Text("农历月") }, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(4.dp))
                        OutlinedTextField(value = lunarDay, onValueChange = { lunarDay = it },
                            label = { Text("农历日") }, modifier = Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text("闰月", modifier = Modifier.weight(1f))
                        Switch(checked = lunarLeap, onCheckedChange = { lunarLeap = it })
                    }
                }

                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text("备注（可选）") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )

                Text("快捷模板", style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 12.dp))
                Row {
                    presets.forEach { (name, date) ->
                        AssistChip(
                            onClick = { title = name; solarDate = date; isLunar = false },
                            label = { Text(name) },
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    if (event != null && !event.isPreset) {
                        TextButton(onClick = { onDelete(event) }) { Text("删除") }
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("取消") }
                    Button(
                        onClick = {
                            val month = lunarMonth.toIntOrNull() ?: 1
                            onSave(
                                CountdownEvent(
                                    id = event?.id ?: 0,
                                    title = title.ifBlank { "未命名" },
                                    targetDate = solarDate.toString(),
                                    targetTime = targetTime.toString().take(5) + ":00",
                                    isLunar = isLunar,
                                    lunarYear = lunarYear.toIntOrNull() ?: 0,
                                    lunarMonth = if (lunarLeap) -month else month,
                                    lunarDay = lunarDay.toIntOrNull() ?: 1,
                                    colorHex = event?.colorHex ?: "#1565C0",
                                    note = note
                                )
                            )
                        },
                        enabled = title.isNotBlank()
                    ) { Text("保存") }
                }
            }
        }
    }
}
