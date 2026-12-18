/*
 * SolarTermScreen.kt —— 节气查询窗体
 * 作用：显示某公历年的 24 节气列表 + 精确交接时刻，支持上/下一年切换。
 * 教学注释：计算在 Dispatchers.Default 上做（纯 CPU），用 produceState 把结果交给 UI。
 */
package com.shili.calendar.ui.solarterm

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.core.TermInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SolarTermScreen(gateway: CalendarGateway) {
    var year by remember { mutableStateOf(gateway.today().year) }
    var terms by remember { mutableStateOf<List<TermInfo>>(emptyList()) }

    // 年份变化时重算 24 节气（后台线程算，避免卡 UI）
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
            color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 8.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(terms, key = { it.name }) { term ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            term.name,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.width(56.dp)
                        )
                        Column(Modifier.weight(1f)) {
                            Text("交接：${term.exactTime}", style = MaterialTheme.typography.bodyMedium)
                            Text("公历：${term.solarDate}", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        AssistChip(
                            onClick = {},
                            label = { Text(if (term.isJie) "节" else "气") },
                            enabled = false
                        )
                    }
                }
            }
        }
    }
}
