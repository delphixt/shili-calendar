/*
 * SolarTermScreen.kt —— 节气查询窗体
 * 作用：显示某公历年的 24 节气列表 + 精确交接时刻，支持上/下一年切换。
 * 教学注释：
 *   - 计算在 Dispatchers.Default 上做（纯 CPU），用 LaunchedEffect 把结果交给 UI。
 *   - 需求11：节气条目按"节/气"与所属季节配舒适且匹配的颜色：
 *     春=青绿、夏=橙金、秋=赭红、冬=靛蓝；"节"用深色强调，"气"用同色系浅色。
 */
package com.shili.calendar.ui.solarterm

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.core.TermInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 节气季节配色表：按节气名前缀/顺序归入四季（24 节气从小寒起每 6 个一季） */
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

    LaunchedEffect(year) {
        terms = withContext(Dispatchers.Default) { gateway.termList(year) }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("节气查询", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { year-- }) { Text("◀") }
            Text("$year 年", style = MaterialTheme.typography.titleMedium)
            IconButton(onClick = { year++ }) { Text("▶") }
        }

        val todayTerm = gateway.termOf(gateway.today())
        Text("今日节气：$todayTerm", style = MaterialTheme.typography.bodyLarge,
            color = termColor(todayTerm), modifier = Modifier.padding(vertical = 8.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(terms, key = { "${it.name}-${it.solarDate}" }) { term ->
                val accent = termColor(term.name)
                Card(
                    Modifier.fillMaxWidth(),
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
                            Text("公历：${term.solarDate}", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        AssistChip(
                            onClick = {},
                            label = { Text(if (term.isJie) "节" else "气") },
                            enabled = false,
                            colors = AssistChipDefaults.assistChipColors(labelColor = accent)
                        )
                    }
                }
            }
        }
    }
}
