/*
 * ToolsHubScreen.kt —— 工具聚合页（V1.4）
 * 作用：把"日期推算/间隔计算/农历阳历互查/生肖年龄互查"四个工具集中在一个入口，点击卡片跳转。
 * V1.4 需求7：农历阳历互查、生肖年龄互查拆成两个独立条目（此前合并在 converter 一页的 Tab 中）。
 * V1.4 需求6：工具主界面左右滑切换主卡片（由 AppNavHost 统一处理）；本页不再单独处理。
 */
package com.shili.calendar.ui.navigation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.shili.calendar.ui.theme.ShiLiTheme

@Composable
fun ToolsHubScreen(navController: NavController) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("日期工具", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(16.dp))
        ToolCard("日期推算", "起始日 + 偏移 → 阳历/农历/星期/日数", Icons.Filled.DateRange) {
            navController.navigate("compute")
        }
        ToolCard("天数 / 间隔计算", "两日期相差：年月日 / 月日 / 日", Icons.Filled.Timer) {
            navController.navigate("interval")
        }
        // V1.5 需求4：拆成两个完全独立的工具页面（各自独立路由，不再共用 Tab）
        ToolCard("农历阳历互查", "阳历 ↔ 农历双向转换与详情", Icons.Filled.Translate) {
            navController.navigate("converter")
        }
        ToolCard("生肖年龄互查", "出生日期查生肖/周岁/虚岁与反查年份", Icons.Filled.CalendarMonth) {
            navController.navigate("zodiac")
        }
    }
}

@Composable
private fun ToolCard(title: String, desc: String, icon: ImageVector, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable(onClick = onClick)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(desc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** 设计期预览：工具卡片外观（纯 UI，不依赖导航；演示如何修改标题/描述/尺寸） */
@Preview(name = "工具卡片", showBackground = true)
@Composable
private fun ToolCardPreview() {
    ShiLiTheme {
        Column(Modifier.padding(16.dp)) {
            ToolCard("日期推算", "起始日 + 偏移 → 阳历/农历/星期/日数", Icons.Filled.DateRange) {}
            ToolCard("农历阳历互查", "阳历 ↔ 农历双向转换与详情", Icons.Filled.Translate) {}
        }
    }
}
