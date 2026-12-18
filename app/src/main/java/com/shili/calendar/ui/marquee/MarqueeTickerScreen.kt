/*
 * MarqueeTickerScreen.kt —— 流光字幕（LED 全屏滚动字幕 / Marquee Ticker）
 * 作用：像 LED 走字屏一样，文字从右向左无限滚动，可设置速度/颜色/文本。
 *
 * 命名说明（回答你的问题"这叫跑马灯还是什么"）：
 *   - 影视新闻业：Ticker（滚动资讯条）
 *   - LED 行业：Running Text Display / LED Ticker
 *   - UI 动效：Marquee（跑马灯）
 *   本项目产品名"流光字幕"，代码类名 MarqueeTickerScreen。
 *
 * 教学注释：
 *   - 用 Animatable 做位移动画，infiniteRepeatable 无限循环；速度从配置文件读取。
 *   - 用 Text + offset 实现（不用实验性的 Canvas drawText），兼容性更好。
 */
package com.shili.calendar.ui.marquee

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shili.calendar.data.settings.AppSettings
import kotlinx.coroutines.flow.Flow

@Composable
fun MarqueeTickerScreen(settingsFlow: Flow<AppSettings>) {
    val settings by settingsFlow.collectAsState(initial = AppSettings())
    var text by remember { mutableStateOf("距 2027 高考还有 171 天 · 时历提醒你珍惜每一天") }

    // 用 Animatable 驱动位移（单位 px），速度=配置值，无限循环
    val phase = remember { Animatable(0f) }
    LaunchedEffect(settings.marqueeSpeed) {
        phase.animateTo(
            targetValue = 100_000f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = (100_000f / settings.marqueeSpeed * 1000).toInt().coerceAtLeast(1000),
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            )
        )
    }

    // 位移取模，让文字循环出现，避免无限增大
    val xPx = (-(phase.value) % 800f)

    val tickerColor = runCatching { Color(android.graphics.Color.parseColor(settings.marqueeColor)) }
        .getOrDefault(Color.Red)

    Column(Modifier.fillMaxSize()) {
        // 上半：LED 风格字幕显示区（黑底）
        Box(Modifier.fillMaxWidth().weight(1f).background(Color.Black)) {
            Box(modifier = Modifier.align(Alignment.CenterStart).offset(x = xPx.dp)) {
                Text(
                    text = text + "　　" + text,
                    color = tickerColor,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        // 下半：控制面板
        Column(Modifier.padding(16.dp)) {
            Text("流光字幕 · Marquee Ticker", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = text, onValueChange = { text = it },
                label = { Text("滚动内容") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
            Text("滚动速度：${settings.marqueeSpeed}（在设置页调整）",
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
        }
    }
}
