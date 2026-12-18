/*
 * EventEditorScreen.kt —— 添加/编辑倒计时事件（Dialog 弹窗）
 * 作用：输入标题、选择公历/农历日期、选预设模板、保存/删除。
 * 教学注释：这是纯 Compose 的无状态设计：状态用 remember 保存，保存时回调 onSave 把数据交给 ViewModel。
 */
package com.shili.calendar.ui.editor

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.data.db.CountdownEvent
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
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
    var dateText by remember { mutableStateOf(event?.targetDate ?: gateway.today().plusDays(1).toString()) }
    var note by remember { mutableStateOf(event?.note ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }

    // 预设模板：高考/春节等，点击后自动填入标题与日期
    val presets = listOf(
        "高考" to gateway.today().year.plus(1).let { "${it}-06-07" },
        "元旦" to "${gateway.today().year.plus(1)}-01-01"
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.large, tonalElevation = 6.dp) {
            Column(Modifier.padding(20.dp).fillMaxWidth()) {
                Text("倒计时事件", style = MaterialTheme.typography.headlineSmall)

                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text("事件名称") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                )

                // 公历 / 农历切换
                Row(Modifier.padding(top = 8.dp)) {
                    FilterChip(selected = !isLunar, onClick = { isLunar = false }, label = { Text("公历") })
                    Spacer(Modifier.width(8.dp))
                    FilterChip(selected = isLunar, onClick = { isLunar = true }, label = { Text("农历") })
                }

                OutlinedTextField(
                    value = dateText, onValueChange = { dateText = it },
                    label = { Text(if (isLunar) "农历日期 (yyyy-m-d，闰月用负数)" else "公历日期 (yyyy-MM-dd)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )

                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text("备注（可选）") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )

                // 预设模板快捷填入
                Text("快捷模板", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp))
                Row {
                    presets.forEach { (name, date) ->
                        AssistChip(
                            onClick = { title = name; dateText = date; isLunar = false },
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
                            val e = CountdownEvent(
                                id = event?.id ?: 0,
                                title = title.ifBlank { "未命名" },
                                targetDate = if (isLunar) gateway.today().toString() else dateText,
                                isLunar = isLunar,
                                lunarYear = if (isLunar) dateText.substringBefore("-").toIntOrNull() ?: 0 else 0,
                                lunarMonth = if (isLunar) dateText.split("-").getOrNull(1)?.toIntOrNull() ?: 0 else 0,
                                lunarDay = if (isLunar) dateText.split("-").getOrNull(2)?.toIntOrNull() ?: 0 else 0,
                                colorHex = event?.colorHex ?: "#D32F2F",
                                note = note
                            )
                            onSave(e)
                        },
                        enabled = title.isNotBlank()
                    ) { Text("保存") }
                }
            }
        }
    }
}
