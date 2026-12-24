/*
 * EventEditorScreen.kt —— 添加/编辑倒计时事件（Dialog 弹窗）V1.2
 * 作用：输入标题、用日期/时间控件选择阳历日期与时刻，或输入农历日期；
 *       提供固定节日/节气模板，检测"名称与日期冲突"，并给出闰月友好提示。
 *
 * 教学注释：
 *   - 日期/时间仍用 DatePickerField / TimePickerField；数字仍直接输入。
 *   - 需求6：模板由 FestivalTemplates 动态推算"下一次"日期，农历/节气不硬编码。
 *   - 需求6：若名称含"劳动节"但选了 3 月 3 日，显示冲突提示 + "使用标准日期"按钮。
 *   - 需求11：选了闰月但该农历年没有此闰月时，仅提示并自动按普通月保存，不抛异常。
 *   - 需求7：编辑已有事件时始终显示"删除"按钮。
 */
package com.shili.calendar.ui.editor

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.data.db.CountdownEvent
import com.shili.calendar.ui.theme.ShiLiTheme
import com.shili.calendar.util.DatePickerField
import com.shili.calendar.util.FestivalTemplates
import com.shili.calendar.util.LunarMonthDaySelectors
import com.shili.calendar.util.TimePickerField
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.abs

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

    var solarDate by remember {
        mutableStateOf(runCatching { LocalDate.parse(event?.targetDate) }
            .getOrDefault(gateway.today().plusDays(1)))
    }
    var targetTime by remember {
        mutableStateOf(runCatching { LocalTime.parse(event?.targetTime) }
            .getOrDefault(LocalTime.MIDNIGHT))
    }

    // V2.2 需求4：农历月/日改为下拉选择，闰月直接作为带"闰"字选项出现在月份下拉里。
    // 月份以带符号整数保存：1..12 为普通月，-6 表示闰六月（与 CountdownEvent / lunarToSolar 一致）。
    var lunarYear by remember { mutableStateOf((event?.lunarYear ?: gateway.today().year).toString()) }
    var lunarMonth by remember { mutableStateOf((event?.lunarMonth ?: 1).toString()) }
    var lunarDay by remember { mutableStateOf((event?.lunarDay ?: 1).toString()) }

    var note by remember { mutableStateOf(event?.note ?: "") }

    // ---- V2.2 需求3：错误/不存在的农历日期实时校验，给出明确提示而不是静默兜底 ----
    val lunarYearNum = lunarYear.toIntOrNull() ?: gateway.today().year
    val signedMonth = lunarMonth.toIntOrNull() ?: 1
    val lunarMonthNum = abs(signedMonth).coerceIn(1, 12)
    val lunarLeap = signedMonth < 0
    val lunarInputError: String = if (!isLunar) "" else {
        val y = lunarYear.toIntOrNull()
        val m = lunarMonth.toIntOrNull()
        val d = lunarDay.toIntOrNull()
        when {
            y == null || y !in 1900..2050 -> "请输入 1900-2050 年内的农历年"
            m == null || abs(m) !in 1..12 -> "请选择有效的农历月"
            abs(m) !in gateway.lunarMonthOptions(y) -> "$y 年没有${gateway.lunarMonthName(y, m)}，请重新选择"
            d == null || d < 1 -> "请选择农历日"
            d > gateway.lunarDayCount(y, m) ->
                "$y 年${gateway.lunarMonthName(y, m)}只有 ${gateway.lunarDayCount(y, m)} 天，请重新选择"
            else -> ""
        }
    }
    // 合法时顺带回显对应阳历，方便用户核对
    val lunarResolvedSolar = if (isLunar && lunarInputError.isEmpty()) {
        runCatching { gateway.lunarToSolar(lunarYearNum, signedMonth, lunarDay.toIntOrNull() ?: 1) }.getOrNull()
    } else null

    // ---- 名称与日期冲突检测（需求6）----
    val conflict = remember(title, solarDate, isLunar, lunarYear, lunarMonth, lunarDay, lunarLeap) {
        val suggestion = FestivalTemplates.suggest(title, gateway) ?: return@remember null
        val actual = if (isLunar) lunarResolvedSolar else solarDate
        if (actual != null && actual != suggestion.second) suggestion else null
    }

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
                    FilterChip(selected = !isLunar, onClick = { isLunar = false }, label = { Text("阳历") })
                    Spacer(Modifier.width(8.dp))
                    FilterChip(selected = isLunar, onClick = { isLunar = true }, label = { Text("农历") })
                }

                if (!isLunar) {
                    DatePickerField("阳历日期", solarDate, { solarDate = it },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                    TimePickerField("时刻", targetTime, { targetTime = it },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                } else {
                    // V2.2 需求4：农历年仍可输入，月/日改为下拉选择（含闰月，天数按当月实测）
                    OutlinedTextField(
                        value = lunarYear, onValueChange = { lunarYear = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("农历年") }, singleLine = true,
                        isError = lunarInputError.startsWith("请输入"),
                        supportingText = { Text("1900-2050") },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                    LunarMonthDaySelectors(
                        gateway = gateway,
                        year = lunarYearNum,
                        month = signedMonth,
                        day = lunarDay.toIntOrNull() ?: 1,
                        onMonthChange = { lunarMonth = it.toString() },
                        onDayChange = { lunarDay = it.toString() },
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    if (lunarInputError.isNotBlank()) {
                        Text(
                            lunarInputError,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    } else if (lunarResolvedSolar != null) {
                        Text(
                            "对应阳历：$lunarResolvedSolar ${targetTime.hour.toString().padStart(2, '0')}:" +
                                "${targetTime.minute.toString().padStart(2, '0')}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }

                conflict?.let { (template, standardDate) ->
                    Card(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text("日期可能不正确", style = MaterialTheme.typography.titleSmall)
                            Text("「${title}」的标准日期应为 $standardDate（${template.name}），当前选择的不一致。",
                                style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = {
                                title = template.name
                                solarDate = standardDate
                                isLunar = false
                                targetTime = LocalTime.MIDNIGHT
                            }) { Text("使用标准日期") }
                        }
                    }
                }

                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text("备注（可选）") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )

                Text("快捷模板（点击自动填好名称与下一次日期）",
                    style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                    FestivalTemplates.ALL.forEach { template ->
                        val date = FestivalTemplates.nextDate(template, gateway)
                        AssistChip(
                            onClick = {
                                title = template.name
                                date?.let { solarDate = it }
                                isLunar = false
                                targetTime = LocalTime.MIDNIGHT
                            },
                            label = { Text(template.name) },
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (event != null) {
                        TextButton(onClick = { onDelete(event) }) { Text("删除") }
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("取消") }
                    Button(
                        onClick = {
                            val month = lunarMonthNum
                            onSave(
                                CountdownEvent(
                                    id = event?.id ?: 0,
                                    title = title.ifBlank { "未命名" },
                                    targetDate = solarDate.toString(),
                                    targetTime = targetTime.toString().take(5) + ":00",
                                    isLunar = isLunar,
                                    lunarYear = lunarYearNum,
                                    lunarMonth = if (lunarLeap) -month else month,
                                    lunarDay = lunarDay.toIntOrNull() ?: 1,
                                    colorHex = event?.colorHex ?: "#1565C0",
                                    note = note
                                )
                            )
                        },
                        enabled = title.isNotBlank() && lunarInputError.isBlank()
                    ) { Text("保存") }
                }
            }
        }
    }
}

/**
 * 设计期预览：倒计时编辑器弹窗（Dialog 形式）。
 * 说明：Dialog 在静态预览中部分 IDE 不渲染对话框内容，如需查看完整表单请点预览右上角的
 * "交互模式"(Interactive Mode) 或运行到设备。修改表单字段/间距请改本文件 Dialog 内的 Column。
 */
@Preview(name = "倒计时编辑器（新建）", showBackground = true)
@Composable
private fun EventEditorPreview() {
    ShiLiTheme {
        EventEditorScreen(
            event = null,
            gateway = CalendarGateway(),
            onDismiss = {},
            onSave = {},
            onDelete = {}
        )
    }
}
