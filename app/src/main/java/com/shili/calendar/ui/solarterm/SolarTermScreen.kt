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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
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

    // V1.7 需求1：年份"原地输入"——点击年份就地变输入框，确认/取消均可退出编辑态。
    // 历史问题回顾：
    //   V1.6 用 hasFocused 守卫修复"闪一下"，但仍只靠 onKeyEvent(Enter/Esc) + onDone 提交。
    //   真机上软键盘的 Done/Esc 不产生硬件 KeyEvent，onFocusChanged 失焦又可能与按钮点击竞态，
    //   导致"进入输入后回车/Done/Esc 都退不出"。
    // V1.7 彻底改法：
    //   1) 增加显式"确定/取消"两个 IconButton，点击必然退出（100% 可靠，不依赖任何键盘/焦点事件）；
    //   2) 移除 onFocusChanged 失焦自动提交（竞态根源），改为只有点按钮/键盘才提交；
    //   3) commitYear 去掉 editingYear 守卫，重复调用幂等；
    //   4) 仍保留 Enter/Done 提交、Esc 取消，作为键盘快捷方式。
    var editingYear by remember { mutableStateOf(false) }
    var yearInput by remember { mutableStateOf("") }
    var yearError by remember { mutableStateOf("") }   // V2.2 需求3：非法年份给出明确提示
    val yearFocus = remember { FocusRequester() }

    LaunchedEffect(editingYear) {
        if (editingYear) yearFocus.requestFocus()
    }
    fun commitYear(cancel: Boolean = false) {
        if (!cancel) {
            val parsed = yearInput.toIntOrNull()
            if (parsed != null && parsed in 1..9999) {
                year = parsed
                yearError = ""
            } else {
                // V2.2：不再静默忽略非法输入，提示 1-9999 范围且不退出编辑，便于修正
                yearError = "请输入 1-9999 之间的有效年份"
                return
            }
        } else {
            yearError = ""
        }
        editingYear = false   // 无条件退出，幂等
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("节气查询", style = MaterialTheme.typography.headlineMedium)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            // V1.8 需求1：编辑态隐藏"上一年/下一年"两个宽按钮，把水平空间全部让给输入框，
            // 保证 4 位年份（如 2026）完整显示。非编辑态才显示翻页按钮。
            if (!editingYear) {
                Button(onClick = { year-- }) { Text("上一年") }
            }
            if (editingYear) {
                // 原地输入框 + 显式确定/取消按钮（不依赖任何键盘/焦点事件即可退出）
                // 宽度用 weight(1f) 占满中间；去掉 label（label 会在窄空间把文字挤到只显示一位），
                // 改用 placeholder，并给输入框一个最小宽度 132.dp 兜底。
                OutlinedTextField(
                    value = yearInput,
                    onValueChange = { yearInput = it.filter { ch -> ch.isDigit() }.take(4); yearError = "" },
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(min = 132.dp)
                        .focusRequester(yearFocus)
                        .onKeyEvent { e ->
                            when (e.key) {
                                Key.Enter -> { commitYear(); true }
                                Key.Escape -> { commitYear(cancel = true); true }
                                else -> false
                            }
                        },
                    placeholder = { Text("年份") },
                    isError = yearError.isNotBlank(),
                    supportingText = if (yearError.isNotBlank()) ({ Text(yearError) }) else null,
                    singleLine = true,
                    textStyle = TextStyle(
                        textAlign = TextAlign.Center,
                        fontSize = MaterialTheme.typography.titleLarge.fontSize
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { commitYear() })
                )
                IconButton(onClick = { commitYear() }) {
                    Icon(Icons.Filled.Check, contentDescription = "确定年份")
                }
                IconButton(onClick = { commitYear(cancel = true) }) {
                    Icon(Icons.Filled.Close, contentDescription = "取消输入")
                }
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
            if (!editingYear) {
                Button(onClick = { year++ }) { Text("下一年") }
            }
        }
        Text(
            "用法：点击中间年份可输入；双击年份返回今年。", //"用法：点击中间年份可就地输入，点右侧 ✓ 确定 / ✗ 取消（或键盘回车/Done 提交、Esc 取消）；双击年份返回今年；也可用上/下一年按钮。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp)
        )
        // V3.6 需求8 / V3.6.1：当前节气与数九/三伏同行；无数九/三伏时不留分隔符与占位文案
        val today = gateway.today()
        val todayTerm = gateway.termOf(today)
        val seasonalNote = remember(today) { gateway.extrasOf(today).seasonalNote }
        val currentLine = buildAnnotatedString {
            append("当前节气：$todayTerm")
            if (!seasonalNote.isNullOrBlank()) {
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                    append("  ·  ")
                }
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) {
                    append(seasonalNote)
                }
            }
        }
        Text(currentLine, style = MaterialTheme.typography.bodyLarge,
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
                    // 阳历下方显示农历：solarToLunar 返回"农历丙午年十一月初十"（自带"农历"前缀），不再加标签
                    Text(gateway.solarToLunar(term.solarDate), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        if (duration != null) "本节气持续：$duration 天" else "本节气持续：见下一年",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
//                    Text(
//                        "儒略日数（起点：公元前4713年1月1日12:00）：${gateway.julianDayOf(term.solarDate)}",
//                        style = MaterialTheme.typography.bodySmall,
//                        color = MaterialTheme.colorScheme.onSurfaceVariant
//                    )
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
                        "${term.name}｜交接：${term.exactTime}｜阳历：${term.solarDate}｜${gateway.solarToLunar(term.solarDate)}｜儒略日数：${gateway.julianDayOf(term.solarDate)}"
                    )
                }
            )
        }
    }
}

/**
 * 设计期预览：节气查询（V1.8 年份输入框修复后可直观看到 4 位年份完整显示）。
 * 纯计算网关无参构造，预览稳定；如需验证编辑态，可在 Android Studio 交互模式点击年份。
 */
@Preview(name = "节气查询（年份输入）", showBackground = true, showSystemUi = true)
@Composable
private fun SolarTermLocalPreview() {
    MaterialTheme {
        SolarTermScreen(gateway = CalendarGateway())
    }
}
