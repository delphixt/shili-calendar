/*
 * ConverterScreen.kt —— 农历阳历互查 / 生肖年龄互查（V1.5 彻底拆分为两个独立工具）
 * ============================================================================
 * V1.5 需求4：用户明确要求"这是两个工具，不是互查工具！分开！"——
 *   本文件对外暴露两个完全独立、无 Tab 的页面：
 *     · LunarSolarScreen —— 农历阳历互查（独立路由 "converter"）
 *     · ZodiacAgeScreen  —— 生肖年龄互查（独立路由 "zodiac"）
 *   二者不再共用"互查工具"标题与 TabRow，各自是一个完整工具。
 * V1.5 需求2：农历查阳历，输入日期不存在/非法时给出友好提示，绝不崩溃。
 * V1.5 需求3：所选农历月不是闰月时，闰月开关自动关闭（LaunchedEffect 监听年月）。
 * V1.4 需求2：生肖结果同时给出对应阳历与农历日期。
 * V1.4 需求3：全 App 统一叫法——"公历"→"阳历"，"阴历"→"农历"。
 * ============================================================================
 * 教学注释：
 *   - 两个 Screen 共享底部的 DetailCard/DetailRow 私有辅助函数，但对外是独立入口。
 *   - LaunchedEffect(key) 在 key 变化时执行副作用（此处用于自动纠正闰月开关）。
 */
package com.shili.calendar.ui.converter

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.core.DateDetail
import com.shili.calendar.core.ZodiacResult
import com.shili.calendar.ui.common.DateInfoSection
import com.shili.calendar.ui.navigation.ToolsResultsHolder
import com.shili.calendar.util.DatePickerField
import com.shili.calendar.util.LunarMonthDaySelectors
import com.shili.calendar.util.rememberCopyText
import java.time.LocalDate

private val ZODIACS = listOf("鼠", "牛", "虎", "兔", "龙", "蛇", "马", "羊", "猴", "鸡", "狗", "猪")
private const val YEAR_FROM = 1900
private const val YEAR_TO = 2050

/* ==========================================================================
 * 工具一：农历阳历互查（独立页面）
 * ========================================================================== */

/**
 * 农历阳历互查工具——独立入口，无 Tab。
 * 支持阳历→农历、农历→阳历双向转换，结果含星期/闰月/干支/生肖/节气等增强字段。
 * V3.6：结果提升到 ToolsResultsHolder（返回页面不清空），查询行增加"清空"按钮与复制说明。
 */
@Composable
fun LunarSolarScreen(gateway: CalendarGateway, results: ToolsResultsHolder) {
    val copy = rememberCopyText()
    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Text("农历阳历互查", style = MaterialTheme.typography.headlineMedium)

        // ---- 阳历 → 农历 ----
        Text("阳历 → 农历", style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 12.dp))
        var solarDate by remember { mutableStateOf(gateway.today()) }
        DatePickerField("阳历日期", solarDate, { solarDate = it }, Modifier.fillMaxWidth().padding(top = 8.dp))
        Row(Modifier.padding(top = 8.dp)) {
            Button(onClick = { results.solarDetail.value = gateway.detailOf(solarDate) }) {
                Text("查农历")
            }
            results.solarDetail.value?.let {
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { results.solarDetail.value = null }) { Text("清空") }
            }
        }
        Text("点击任意结果行可复制该行单条结果",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp))
        results.solarDetail.value?.let { DetailCard("农历结果", it, copy) }

        Spacer(Modifier.height(24.dp))

        // ---- 农历 → 阳历（年/月/日数字直接输入 + 闰月开关）----
        Text("农历 → 阳历", style = MaterialTheme.typography.titleMedium)
        var ly by remember { mutableStateOf(gateway.today().year.toString()) }
        var lm by remember { mutableStateOf("1") }
        var ld by remember { mutableStateOf("1") }
        var leap by remember { mutableStateOf(false) }
        var lunarError by results.lunarError
        // V2.2 需求4：月/日默认下拉选择，也保留手动输入模式
        var useLunarPicker by remember { mutableStateOf(true) }

        // V1.6 需求1：闰月开关"立即"自动关闭——
        // 关键：开关的显示状态不再是裸 leap，而是 leap && leapAllowed（派生状态）。
        // 只要所选年/月无闰月，leapAllowed=false，开关当帧即为关闭，用户点开也立刻弹回；
        // 不依赖 LaunchedEffect 的异步时机（那一帧延迟正是用户看到的"还要等"）。
        val lunarYearInt = ly.toIntOrNull()
        val lunarMonthInt = lm.toIntOrNull()?.let { kotlin.math.abs(it) }
        val leapAllowed = lunarYearInt != null && lunarYearInt in YEAR_FROM..YEAR_TO &&
            lunarMonthInt != null && lunarMonthInt in 1..12 &&
            gateway.hasLeapMonth(lunarYearInt, lunarMonthInt)
        val leapEffective = leap && leapAllowed
        // 兜底：一旦不允许闰月，把内部状态也归零，避免日后月份变合法时开关"突然自己打开"
        LaunchedEffect(leapAllowed) { if (!leapAllowed) leap = false }

        Row(Modifier.padding(top = 8.dp)) {
            FilterChip(selected = useLunarPicker, onClick = { useLunarPicker = true }, label = { Text("选择月日") })
            Spacer(Modifier.width(8.dp))
            FilterChip(selected = !useLunarPicker, onClick = { useLunarPicker = false }, label = { Text("手动输入") })
        }
        if (useLunarPicker) {
            OutlinedTextField(
                value = ly, onValueChange = { ly = it.filter { c -> c.isDigit() }.take(4) },
                label = { Text("农历年") }, singleLine = true,
                supportingText = { Text("$YEAR_FROM-$YEAR_TO") },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
            // 月份下拉自带"闰X月"，与手动模式的闰月开关等价，避免非法闰月
            LunarMonthDaySelectors(
                gateway = gateway,
                year = lunarYearInt ?: gateway.today().year,
                month = if (leapEffective) -(lunarMonthInt ?: 1) else (lunarMonthInt ?: 1),
                day = ld.toIntOrNull() ?: 1,
                onMonthChange = { signed ->
                    leap = signed < 0
                    lm = kotlin.math.abs(signed).toString()
                    lunarError = ""
                },
                onDayChange = { ld = it.toString() },
                modifier = Modifier.padding(top = 4.dp)
            )
        } else {
            Row(Modifier.padding(top = 8.dp)) {
                OutlinedTextField(value = ly, onValueChange = { ly = it },
                    label = { Text("农历年") }, modifier = Modifier.weight(1f),
                    supportingText = { Text("$YEAR_FROM-$YEAR_TO") })
                Spacer(Modifier.width(4.dp))
                OutlinedTextField(value = lm, onValueChange = { lm = it },
                    label = { Text("农历月") }, modifier = Modifier.weight(1f),
                    supportingText = { Text("1-12") })
                Spacer(Modifier.width(4.dp))
                OutlinedTextField(value = ld, onValueChange = { ld = it },
                    label = { Text("农历日") }, modifier = Modifier.weight(1f),
                    supportingText = { Text("1-30") })
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (leapAllowed) "闰月（该年该月有闰月，可开启）"
                    else "闰月（该年该月无闰月 · 已自动关闭）",
                    modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                    color = if (leapAllowed) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Switch(checked = leapEffective, onCheckedChange = { want ->
                    // 用户试图打开但无闰月：立即回弹关闭并给出原因，绝不让无效开关停留
                    if (want && !leapAllowed) {
                        leap = false
                        lunarError = "$lunarYearInt 年${lunarMonthInt ?: "?"}月没有闰月，闰月开关已自动关闭"
                    } else {
                        leap = want
                        lunarError = ""
                    }
                }, enabled = true)
            }
        }
        Row(Modifier.padding(top = 8.dp)) {
            Button(onClick = {
                val y = ly.toIntOrNull()
                val m = lm.toIntOrNull()
                val d = ld.toIntOrNull()
                when {
                    y == null || y !in YEAR_FROM..YEAR_TO ->
                        { lunarError = "请输入 $YEAR_FROM-$YEAR_TO 年内的农历年"; results.lunarDetail.value = null }
                    m == null || m !in 1..12 ->
                        { lunarError = "农历月须为 1-12 的整数"; results.lunarDetail.value = null }
                    d == null || d !in 1..30 ->
                        { lunarError = "农历日须为 1-30 的整数"; results.lunarDetail.value = null }
                    else -> {
                        // 需求2：日期不存在（如某月无 30 号、闰月非法）时捕获异常并友好提示，绝不崩溃
                        val month = if (leapEffective) -m else m
                        val result = runCatching { gateway.lunarToSolar(y, month, d) }
                        result.onSuccess { solar ->
                            lunarError = ""
                            results.lunarDetail.value = gateway.detailOf(solar)
                        }.onFailure { e ->
                            results.lunarDetail.value = null
                            lunarError = when {
                                leap -> "该农历年没有闰${m}月，或该月无第 ${d} 天，请检查输入"
                                else -> "该农历日期不存在（${y}年${m}月可能无第 ${d} 天），请检查输入"
                            }
                        }
                    }
                }
            }) { Text("查阳历") }
            results.lunarDetail.value?.let {
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { results.lunarDetail.value = null; lunarError = "" }) { Text("清空") }
            }
        }
        Text("点击任意结果行可复制该行单条结果",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp))

        if (lunarError.isNotBlank()) {
            Text(lunarError, color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
        }
        results.lunarDetail.value?.let { DetailCard("阳历结果", it, copy) }

        Spacer(Modifier.height(24.dp))
    }
}

/* ==========================================================================
 * 工具二：生肖年龄互查（独立页面）
 * ========================================================================== */

/**
 * 生肖年龄互查工具——独立入口，无 Tab。
 * 出生日期可切换阳历/农历；生肖下拉选择；年份区间 1900~2050 反查年份。
 * V3.6：结果提升到 ToolsResultsHolder（返回页面不清空），查询行增加"清空"按钮与复制说明；
 *       生肖→年份结果字体加大（bodyLarge）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZodiacAgeScreen(gateway: CalendarGateway, results: ToolsResultsHolder) {
    val copy = rememberCopyText()
    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Text("生肖年龄互查", style = MaterialTheme.typography.headlineMedium)

        var useLunarBirth by remember { mutableStateOf(false) }
        var birthSolar by remember { mutableStateOf(LocalDate.of(1990, 1, 1)) }
        var ly by remember { mutableStateOf("1990") }
        var lm by remember { mutableStateOf("1") }
        var ld by remember { mutableStateOf("1") }
        var leap by remember { mutableStateOf(false) }
        var error by results.zodiacError
        var useBirthPicker by remember { mutableStateOf(true) }

        // V1.6 需求1（生肖页同样）：派生 leapAllowed，开关显示状态当帧即受约束
        val birthYearInt = ly.toIntOrNull()
        val birthMonthInt = lm.toIntOrNull()?.let { kotlin.math.abs(it) }
        val leapAllowed = birthYearInt != null && birthYearInt in YEAR_FROM..YEAR_TO &&
            birthMonthInt != null && birthMonthInt in 1..12 &&
            gateway.hasLeapMonth(birthYearInt, birthMonthInt)
        val leapEffective = leap && leapAllowed
        LaunchedEffect(leapAllowed) { if (!leapAllowed) leap = false }

        Text("出生日期查询", style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 12.dp))
        Row(Modifier.padding(top = 8.dp)) {
            FilterChip(selected = !useLunarBirth, onClick = { useLunarBirth = false }, label = { Text("阳历出生") })
            Spacer(Modifier.width(8.dp))
            FilterChip(selected = useLunarBirth, onClick = { useLunarBirth = true }, label = { Text("农历出生") })
        }

        if (!useLunarBirth) {
            DatePickerField("出生阳历日期", birthSolar, { birthSolar = it },
                Modifier.fillMaxWidth().padding(top = 8.dp))
        } else {
            Row(Modifier.padding(top = 8.dp)) {
                FilterChip(selected = useBirthPicker, onClick = { useBirthPicker = true }, label = { Text("选择月日") })
                Spacer(Modifier.width(8.dp))
                FilterChip(selected = !useBirthPicker, onClick = { useBirthPicker = false }, label = { Text("手动输入") })
            }
            if (useBirthPicker) {
                OutlinedTextField(
                    value = ly, onValueChange = { ly = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("农历年") }, singleLine = true,
                    supportingText = { Text("$YEAR_FROM-$YEAR_TO") },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
                LunarMonthDaySelectors(
                    gateway = gateway,
                    year = birthYearInt ?: gateway.today().year,
                    month = if (leapEffective) -(birthMonthInt ?: 1) else (birthMonthInt ?: 1),
                    day = ld.toIntOrNull() ?: 1,
                    onMonthChange = { signed ->
                        leap = signed < 0
                        lm = kotlin.math.abs(signed).toString()
                        error = ""
                    },
                    onDayChange = { ld = it.toString() },
                    modifier = Modifier.padding(top = 4.dp)
                )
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
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (leapAllowed) "闰月（该年该月有闰月，可开启）"
                        else "闰月（该年该月无闰月 · 已自动关闭）",
                        modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                        color = if (leapAllowed) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Switch(checked = leapEffective, onCheckedChange = { want ->
                        if (want && !leapAllowed) {
                            leap = false
                            error = "$birthYearInt 年${birthMonthInt ?: "?"}月没有闰月，闰月开关已自动关闭"
                        } else {
                            leap = want
                            error = ""
                        }
                    })
                }
            }
        }

        Row(Modifier.padding(top = 12.dp)) {
            Button(onClick = {
                if (!useLunarBirth) {
                    error = ""; results.zodiacResult.value = gateway.zodiacOf(birthSolar)
                } else {
                    val y = ly.toIntOrNull(); val m = lm.toIntOrNull(); val d = ld.toIntOrNull()
                    when {
                        y == null || y !in YEAR_FROM..YEAR_TO -> { error = "请输入 $YEAR_FROM-$YEAR_TO 年内的农历年"; results.zodiacResult.value = null }
                        m == null || m !in 1..12 -> { error = "农历月须为 1-12 的整数"; results.zodiacResult.value = null }
                        d == null || d !in 1..30 -> { error = "农历日须为 1-30 的整数"; results.zodiacResult.value = null }
                        else -> {
                            val birth = runCatching {
                                gateway.lunarToSolar(y, if (leapEffective) -m else m, d)
                            }.getOrNull()
                            if (birth == null) {
                                error = "该农历出生日期不存在（${y}年${m}月可能无第 ${d} 天），请检查输入"
                                results.zodiacResult.value = null
                            } else {
                                error = ""; results.zodiacResult.value = gateway.zodiacOf(birth)
                            }
                        }
                    }
                }
            }) { Text("查生肖与年龄") }
            results.zodiacResult.value?.let {
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { results.zodiacResult.value = null; error = "" }) { Text("清空") }
            }
        }
        Text("点击任意结果行可复制该行单条结果",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp))

        if (error.isNotBlank()) {
            Text(error, color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
        }

        results.zodiacResult.value?.let { r ->
            Card(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("生肖：${r.zodiac}", style = MaterialTheme.typography.titleLarge)
                    Text("干支年：${r.ganzhiYear}", style = MaterialTheme.typography.bodyLarge)
                    // V1.4 需求2：无论按农历还是阳历查，都同时给出对应的阳历与农历日期
                    Text("对应阳历：${r.birthSolar}", style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary)
                    Text("对应农历：${r.birthLunarText}", style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary)
                    Text("周岁：${r.exactAge}  虚岁：${r.nominalAge}", style = MaterialTheme.typography.bodyLarge)
                    Text("分界标准：农历正月初一 · 范围 $YEAR_FROM-$YEAR_TO",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = {
                        copy("生肖年龄结果",
                            "生肖：${r.zodiac}\n干支年：${r.ganzhiYear}\n" +
                            "对应阳历：${r.birthSolar}\n对应农历：${r.birthLunarText}\n" +
                            "周岁：${r.exactAge}\n虚岁：${r.nominalAge}")
                    }) { Text("复制结果") }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Text("生肖 → 年份（$YEAR_FROM-$YEAR_TO）", style = MaterialTheme.typography.titleMedium)

        var expanded by remember { mutableStateOf(false) }
        var selectedZodiac by remember { mutableStateOf(ZODIACS[6]) } // 默认"马"
        var years by results.zodiacYears

        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
            OutlinedTextField(
                value = selectedZodiac, onValueChange = {},
                readOnly = true, label = { Text("生肖（选择）") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                modifier = Modifier.menuAnchor().fillMaxWidth().padding(top = 8.dp)
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                ZODIACS.forEach { z ->
                    DropdownMenuItem(text = { Text(z) }, onClick = { selectedZodiac = z; expanded = false })
                }
            }
        }
        Row(Modifier.padding(top = 8.dp)) {
            Button(onClick = {
                years = gateway.yearsOfZodiac(selectedZodiac, YEAR_FROM, YEAR_TO).joinToString("、")
            }) { Text("查年份") }
            if (years.isNotBlank()) {
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { years = "" }) { Text("清空") }
            }
        }
        Text("点击结果行可复制全部年份",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp))
        // V3.6 需求5：年份结果字体加大（bodyMedium → bodyLarge）
        Text(years, style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = 8.dp).clickable(enabled = years.isNotBlank()) {
                copy("生肖年份结果", years)
            })

        Spacer(Modifier.height(24.dp))
    }
}

/* ==========================================================================
 * 共享辅助函数（两个工具复用）
 * ========================================================================== */

/** 统一的结果详情卡片：展示互查增强字段 */
@Composable
private fun DetailCard(title: String, detail: DateDetail, copy: (String, String) -> Unit) {
    Card(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                TextButton(onClick = { copy(title, detailText(detail)) }) { Text("复制全部") }
            }
            Spacer(Modifier.height(8.dp))
            DetailRow("阳历日期", detail.solarDate.toString(), copy)
            DetailRow("农历日期", detail.lunarText, copy)
            DetailRow("星期", "周${detail.weekName}", copy)
            DetailRow("农历月天数", "${detail.lunarMonthDays} 天（${detail.lunarMonthName}）", copy)
            DetailRow("是否闰月", if (detail.isLeapMonth) "是 · ${detail.lunarMonthName}" else "否", copy)
            DetailRow("干支纪年", detail.ganzhiYear, copy)
            DetailRow("生肖", detail.zodiac, copy)
            DetailRow("当前节气", detail.todayTerm, copy)
            Spacer(Modifier.height(6.dp))
            Text("本月节气及交接时刻", style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (detail.monthTerms.isEmpty()) {
                Text("本月无节气交接", style = MaterialTheme.typography.bodySmall)
            } else {
                detail.monthTerms.forEach { t ->
                    val value = "${t.solarDate} ${t.exactTime.hour.toString().padStart(2, '0')}:${t.exactTime.minute.toString().padStart(2, '0')}"
                    DetailRow(t.name, value, copy)
                }
            }
            DateInfoSection(detail.extras, copy)
        }
    }
}

private fun detailText(d: DateDetail): String = buildString {
    appendLine("阳历日期：${d.solarDate}")
    appendLine("农历日期：${d.lunarText}")
    appendLine("星期：周${d.weekName}")
    appendLine("农历月天数：${d.lunarMonthDays} 天（${d.lunarMonthName}）")
    appendLine("是否闰月：${if (d.isLeapMonth) "是" else "否"}")
    appendLine("干支纪年：${d.ganzhiYear}")
    appendLine("生肖：${d.zodiac}")
    appendLine("当前节气：${d.todayTerm}")
    d.monthTerms.forEach { appendLine("${it.name}：${it.solarDate} ${it.exactTime}") }
    val e = d.extras
    appendLine("星座：${e.constellation}座")
    e.solarFestival?.let { appendLine("阳历节日：$it") }
    e.lunarFestival?.let { appendLine("农历节日：$it") }
    e.legalHoliday?.let { appendLine("法定假日：$it") }
    appendLine("年内位置：第 ${e.dayOfYear} 天 / 剩 ${e.daysLeftInYear} 天")
    appendLine("月相：${e.phase}")
    appendLine("物候：${e.phenology}")
    e.seasonalNote?.let { appendLine("时令：$it") }
    appendLine("干支日：${e.ganzhiDay}（月 ${e.lunarMonthGanzhi}）")
    e.nextTerm?.let { appendLine("下一节气：${it.name} ${it.solarDate} ${it.exactTime}") }
}

@Composable
private fun DetailRow(label: String, value: String, copy: (String, String) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { copy(label, value) }.padding(vertical = 3.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1.5f))
    }
}
