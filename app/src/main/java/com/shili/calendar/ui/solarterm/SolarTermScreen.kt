/*
 * SolarTermScreen.kt —— 节气查询窗体 V1.2
 * 作用：显示某阳历年的 24 节气列表 + 精确交接时刻，支持上/下一年切换。
 * 教学注释：
 *   - 计算在 Dispatchers.Default 上做（纯 CPU），用 LaunchedEffect 把结果交给 UI。
 *   - 需求11：按四季配舒适色；需求5：长按条目弹出菜单，可复制节气名称与交接时刻。
 */
package com.shili.calendar.ui.solarterm

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.core.TermInfo
import com.shili.calendar.util.rememberCopyText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 节气季节配色表：24 节气从小寒起每 6 个一季 */
private val SPRING = setOf("立春", "雨水", "惊蛰", "春分", "清明", "谷雨")
private val SUMMER = setOf("立夏", "小满", "芒种", "夏至", "小暑", "大暑")
private val AUTUMN = setOf("立秋", "处暑", "白露", "秋分", "寒露", "霜降")
private val WINTER = setOf("立冬", "小雪", "大雪", "冬至", "小寒", "大寒")

private fun termColor(name: String): Color = when (name) {
    in SPRING -> Color(0xFF2E7D5B)   // 春·青绿
    in SUMMER -> Color(0xFFE08A1E)   // 夏·暖金
    in AUTUMN -> Color(0xFFB4543A)   // 秋·赭红
    in WINTER -> Color(0xFF3D6FB4)   // 冬·靛蓝
    else -> Color(0xFF607D8B)
}

@Composable
fun SolarTermScreen(gateway: CalendarGateway) {
    var year by remember { mutableStateOf(gateway.today().year) }
    var terms by remember { mutableStateOf<List<TermInfo>>(emptyList()) }
    val copy = rememberCopyText()

    LaunchedEffect(year) {
        terms = withContext(Dispatchers.Default) { gateway.termList(year) }
    }

    // V1.5 需求5：年份"原地输入"——点击年份就地变输入框，回车/失焦确认，Esc 取消
    // V1.6 需求2 修复"点击后闪一下无法输入"：
    //   根因是 OutlinedTextField 刚进入组合时 onFocusChanged 会先回调一次 isFocused=false，
    //   旧代码立即 commitYear() 把 editingYear 关掉，输入框一帧即消失。
    //   修复：加 hasFocused 守卫——只有"真正拿到过焦点"之后的失焦才算确认。
    var editingYear by remember { mutableStateOf(false) }
    var yearInput by remember { mutableStateOf("") }
    var hasFocused by remember { mutableStateOf(false) }
    val yearFocus = remember { FocusRequester() }

    LaunchedEffect(editingYear) {
        if (editingYear) {
            hasFocused = false
            yearFocus.requestFocus()
        }
    }
    fun commitYear(cancel: Boolean = false) {
        if (!editingYear) return          // 防止重复提交 / 失焦回调二次触发
        if (!cancel) {
            val parsed = yearInput.toIntOrNull()
            if (parsed != null && parsed in 1..9999) year = parsed
        }
        editingYear = false
        hasFocused = false
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("节气查询", style = MaterialTheme.typography.headlineMedium)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { year-- }) { Text("上一年") }
            if (editingYear) {
                // 原地输入框：宽度固定、居中、纯数字键盘，回车确认，失焦确认
                OutlinedTextField(
                    value = yearInput,
                    onValueChange = { yearInput = it.filter { ch -> ch.isDigit() }.take(4) },
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(yearFocus)
                        .onFocusChanged { state ->
                            if (state.isFocused) {
                                hasFocused = true
                            } else if (hasFocused && editingYear) {
                                commitYear()   // 曾聚焦过再失焦，才是真正的"点空白处确认"
                            }
                        }
                        .onKeyEvent { e ->
                            when (e.key) {
                                Key.Enter -> { commitYear(); true }
                                Key.Escape -> { commitYear(cancel = true); true }
                                else -> false
                            }
                        },
                    label = { Text("年份") },
                    singleLine = true,
                    textStyle = TextStyle(textAlign = TextAlign.Center, fontSize = MaterialTheme.typography.titleLarge.fontSize),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { commitYear() })
                )
            } else {
                Text(
                    "  $year 年  ",
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = {
                                    yearInput = year.toString()
                                    editingYear = true
                                },
                                onDoubleTap = { year = gateway.today().year }
                            )
                        }
                )
            }
            Button(onClick = { year++ }) { Text("下一年") }
        }
        Text(
            "用法：点击中间年份可就地输入（回车或点空白处确认，Esc 取消）；双击年份返回今年；也可用上/下一年按钮。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp)
        )
        val today = gateway.today()
        val todayTerm = gateway.termOf(today)
        Text("今日节气：$todayTerm", style = MaterialTheme.typography.bodyLarge,
            color = termColor(todayTerm), modifier = Modifier.padding(vertical = 4.dp))

        // V1.3 需求4：下一节气倒计时（含精确交接时刻）
        val next = remember(today) { gateway.nextTermAfter(today) }
        next?.let { t ->
            val left = java.time.temporal.ChronoUnit.DAYS.between(today, t.solarDate)
            Text(
                "距下一节气：${t.name} · ${t.solarDate} " +
                    "${t.exactTime.hour.toString().padStart(2, '0')}:${t.exactTime.minute.toString().padStart(2, '0')}" +
                    " · 还有 $left 天",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
        Text("长按条目可复制", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)

        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(terms.size, key = { i -> "${terms[i].name}-${terms[i].solarDate}" }) { i ->
                TermRow(terms[i], terms.getOrNull(i + 1)?.solarDate, gateway, copy)
            }
        }
    }
}

@Composable
private fun TermRow(
    term: TermInfo,
    nextDate: java.time.LocalDate?,
    gateway: CalendarGateway,
    copy: (String, String) -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val accent = termColor(term.name)
    Box(Modifier.fillMaxWidth().wrapContentSize(Alignment.TopStart)) {
        Card(
            Modifier.fillMaxWidth().pointerInput(term.name + term.solarDate.toString()) {
                detectTapGestures(onLongPress = { menuExpanded = true })
            },
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(
                containerColor = accent.copy(alpha = if (term.isJie) 0.12f else 0.06f)
            )
        ) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(52.dp).background(accent, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(term.name, color = Color.White, style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("交接：${term.exactTime}", style = MaterialTheme.typography.bodyMedium)
                    Text("阳历：${term.solarDate}", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val duration = nextDate?.let {
                        java.time.temporal.ChronoUnit.DAYS.between(term.solarDate, it)
                    }
                    Text(
                        if (duration != null) "本节气持续：$duration 天" else "本节气持续：见下一年",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "儒略日数（起点：公元前4713年1月1日12:00）：${gateway.julianDayOf(term.solarDate)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                AssistChip(
                    onClick = {},
                    label = { Text(if (term.isJie) "节" else "气") },
                    enabled = false,
                    colors = AssistChipDefaults.assistChipColors(labelColor = accent)
                )
            }
        }
        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
            DropdownMenuItem(
                text = { Text("复制") },
                leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                onClick = {
                    menuExpanded = false
                    copy(
                        "节气：${term.name}",
                        "${term.name}｜交接：${term.exactTime}｜阳历：${term.solarDate}｜儒略日数：${gateway.julianDayOf(term.solarDate)}"
                    )
                }
            )
        }
    }
}
