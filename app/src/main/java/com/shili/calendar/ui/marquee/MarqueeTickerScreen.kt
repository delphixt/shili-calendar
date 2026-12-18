/*
 * MarqueeTickerScreen.kt —— 流光字幕（LED 全屏滚动字幕 / Marquee Ticker）
 * 作用：像 LED 走字屏一样无缝滚动，设置面板内嵌在本页面（需求8）。
 *
 * 命名说明：影视新闻业叫 Ticker，LED 行业叫 Running Text Display，UI 动效叫 Marquee。
 * 本项目产品名"流光字幕"，类名 MarqueeTickerScreen。
 *
 * 教学注释（需求8）：
 *   - 设置项（速度/字体/字号/文字色/背景色/特效/全屏/间隔）全部放在本页底部面板，
 *     改完即时写回 DataStore，重启保留。
 *   - 真全屏：关闭 DecorFitsSystemWindows + 隐藏 systemBars + 刘海策略 SHORT_EDGES，
 *     内容覆盖状态栏、导航栏与刘海；离开页面时恢复。
 *   - 无缝滚动：rememberInfiniteTransition 驱动 0→1 进度，位移一个"文本+间隔"周期，
 *     配合两份相同文本实现首尾相接。
 *   - 特效：NORMAL / NEON(发光) / BLINK(闪烁) / MIRROR(倒影) / FADE(渐隐) / SHADOW(阴影)。
 */
package com.shili.calendar.ui.marquee

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.shili.calendar.data.settings.AppSettings
import com.shili.calendar.data.settings.SettingsDataStore
import com.shili.calendar.util.SystemFonts
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** 将系统字体路径安全地转换为 Compose FontFamily（Typeface → FontFamily 构造器，失败回退默认字体） */
private fun fontFamilyOf(path: String): FontFamily = FontFamily(SystemFonts.typefaceOf(path))

private val TEXT_COLORS = listOf(
    "#FFFFFF" to "珍珠白", "#FFD54F" to "暖阳黄", "#4FC3F7" to "晴空蓝",
    "#81C784" to "青竹绿", "#FF8A80" to "珊瑚红", "#E1BEE7" to "浅藤紫", "#FFB74D" to "蜜柑橙"
)
private val BG_COLORS = listOf(
    "#0B1020" to "深空蓝", "#000000" to "纯黑", "#12332F" to "墨绿",
    "#2A1F33" to "紫灰", "#263238" to "石板灰", "#F5F5F5" to "浅雾白", "#FFFFFF" to "纯白"
)
private val EFFECTS = listOf(
    "NORMAL" to "标准滚动", "NEON" to "霓虹发光", "BLINK" to "呼吸闪烁",
    "MIRROR" to "镜面倒影", "FADE" to "两端渐隐", "SHADOW" to "立体阴影"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarqueeTickerScreen(settingsFlow: Flow<AppSettings>, store: SettingsDataStore) {
    val settings by settingsFlow.collectAsState(initial = AppSettings())
    var text by remember { mutableStateOf("距 2027 高考还有 171 天 · 时历提醒你珍惜每一天") }
    var showSettings by remember { mutableStateOf(false) }

    // ---- 真全屏控制（需求8）----
    val view = LocalView.current
    val activity = view.context as? Activity
    DisposableEffect(settings.marqueeFullscreen, activity) {
        val window = activity?.window
        if (window != null) {
            val controller = WindowInsetsControllerCompat(window, view)
            if (settings.marqueeFullscreen) {
                WindowCompat.setDecorFitsSystemWindows(window, false)
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                WindowCompat.setDecorFitsSystemWindows(window, true)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (window != null) {
                WindowCompat.setDecorFitsSystemWindows(window, true)
                WindowInsetsControllerCompat(window, view).show(WindowInsetsCompat.Type.systemBars())
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
                }
            }
        }
    }

    val textColor = parseColor(settings.marqueeColor, Color(0xFF4FC3F7))
    val bgColor = parseColor(settings.marqueeBgColor, Color(0xFF0B1020))
    val fontFamily = remember(settings.marqueeFontPath) {
        fontFamilyOf(settings.marqueeFontPath)
    }

    // ---- 无缝滚动：进度 0→1 对应移动一个"文本+间隔"周期 ----
    val infinite = rememberInfiniteTransition(label = "marquee")
    val gapPx = settings.marqueeFontSize * settings.marqueeGap * 0.6f
    val duration = ((600f + gapPx) / settings.marqueeSpeed.coerceAtLeast(1) * 1000)
        .toInt().coerceAtLeast(1000)
    val progress by infinite.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = duration, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "progress"
    )

    Box(Modifier.fillMaxSize().background(bgColor)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
            var segmentWidth by remember { mutableIntStateOf(0) }
            val cyclePx = (segmentWidth + gapPx).coerceAtLeast(1f)

            Row(
                modifier = Modifier.graphicsLayer { translationX = -progress * cyclePx },
                verticalAlignment = Alignment.CenterVertically
            ) {
                TickerText(text, settings.marqueeFontSize, textColor, fontFamily, settings.marqueeEffect,
                    Modifier.onSizeChanged { segmentWidth = it.width })
                Spacer(Modifier.width(gapPx.dp))
                TickerText(text, settings.marqueeFontSize, textColor, fontFamily, settings.marqueeEffect, Modifier)
                Spacer(Modifier.width(gapPx.dp))
                TickerText(text, settings.marqueeFontSize, textColor, fontFamily, settings.marqueeEffect, Modifier)
            }

            // FADE 特效：两端叠加背景色渐变遮罩，形成渐隐效果
            if (settings.marqueeEffect == "FADE") {
                Box(Modifier.matchParentSize().drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.horizontalGradient(
                            listOf(bgColor, Color.Transparent, Color.Transparent, bgColor)
                        ),
                        size = size
                    )
                })
            }
        }

        IconButton(
            onClick = { showSettings = true },
            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
                .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(50))
        ) {
            Icon(Icons.Filled.Settings, "字幕设置", tint = Color.White)
        }

        if (settings.marqueeFullscreen) {
            Text(
                "全屏模式 · 滑动屏幕边缘显示系统栏，点右上角齿轮设置",
                color = Color.White.copy(alpha = 0.5f), fontSize = 11.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp)
            )
        }
    }

    if (showSettings) {
        ModalBottomSheet(onDismissRequest = { showSettings = false }) {
            MarqueeSettingsPanel(settings, store, onClose = { showSettings = false })
        }
    }
}

/** 单段滚动文字：按特效切换 Text 样式 */
@Composable
private fun TickerText(
    text: String,
    fontSize: Int,
    color: Color,
    fontFamily: FontFamily,
    effect: String,
    modifier: Modifier = Modifier
) {
    val baseStyle = TextStyle(
        fontFamily = fontFamily,
        fontSize = fontSize.sp,
        fontWeight = FontWeight.Bold,
        color = color,
        shadow = when (effect) {
            "NEON" -> Shadow(blurRadius = 18f, color = color)
            "SHADOW" -> Shadow(blurRadius = 4f, color = Color.Black)
            else -> Shadow(blurRadius = 0f)
        }
    )
    when (effect) {
        "BLINK" -> {
            val blink = rememberInfiniteTransition(label = "blink")
            val a by blink.animateFloat(0.35f, 1f,
                infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "a")
            Text(text, style = baseStyle, maxLines = 1, softWrap = false, modifier = modifier.alpha(a))
        }
        "MIRROR" -> Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text, style = baseStyle, maxLines = 1, softWrap = false)
            Text(text, style = baseStyle.copy(color = color.copy(alpha = 0.28f)),
                maxLines = 1, softWrap = false, modifier = Modifier.scale(1f, -1f))
        }
        else -> Text(text, style = baseStyle, maxLines = 1, softWrap = false, modifier = modifier)
    }
}

/** 字幕设置面板：内嵌 Marquee 页面（需求8） */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MarqueeSettingsPanel(
    settings: AppSettings,
    store: SettingsDataStore,
    onClose: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val fonts = remember { SystemFonts.available() }
    var fontExpanded by remember { mutableStateOf(false) }
    var effectExpanded by remember { mutableStateOf(false) }
    var customTextColor by remember { mutableStateOf(settings.marqueeColor) }
    var customBgColor by remember { mutableStateOf(settings.marqueeBgColor) }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp).padding(bottom = 24.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("流光字幕设置", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "关闭") }
        }

        SettingSlider("滚动速度：${settings.marqueeSpeed}（越大越快）",
            settings.marqueeSpeed.toFloat(), 10f..160f) {
            scope.launch { store.setMarqueeSpeed(it.toInt()) }
        }
        SettingSlider("字号：${settings.marqueeFontSize} sp",
            settings.marqueeFontSize.toFloat(), 16f..96f) {
            scope.launch { store.setMarqueeFontSize(it.toInt()) }
        }
        SettingSlider("两遍文字间隔：${settings.marqueeGap} 格",
            settings.marqueeGap.toFloat(), 0f..20f) {
            scope.launch { store.setMarqueeGap(it.toInt()) }
        }

        Text("字体", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
        ExposedDropdownMenuBox(expanded = fontExpanded, onExpandedChange = { fontExpanded = it }) {
            val current = fonts.firstOrNull { it.path == settings.marqueeFontPath }?.displayName ?: "系统默认"
            OutlinedTextField(
                value = current, onValueChange = {}, readOnly = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(fontExpanded) },
                modifier = Modifier.menuAnchor().fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = fontExpanded, onDismissRequest = { fontExpanded = false }) {
                fonts.forEach { f ->
                    DropdownMenuItem(
                        text = { Text(f.displayName, fontFamily = fontFamilyOf(f.path)) },
                        onClick = { scope.launch { store.setMarqueeFontPath(f.path) }; fontExpanded = false }
                    )
                }
            }
        }

        Text("特效", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
        ExposedDropdownMenuBox(expanded = effectExpanded, onExpandedChange = { effectExpanded = it }) {
            val current = EFFECTS.firstOrNull { it.first == settings.marqueeEffect }?.second ?: "标准滚动"
            OutlinedTextField(
                value = current, onValueChange = {}, readOnly = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(effectExpanded) },
                modifier = Modifier.menuAnchor().fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = effectExpanded, onDismissRequest = { effectExpanded = false }) {
                EFFECTS.forEach { (value, label) ->
                    DropdownMenuItem(text = { Text(label) },
                        onClick = { scope.launch { store.setMarqueeEffect(value) }; effectExpanded = false })
                }
            }
        }

        Text("文字颜色", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
        ColorSwatches(settings.marqueeColor, TEXT_COLORS) {
            scope.launch { store.setMarqueeColor(it) }; customTextColor = it
        }
        HexColorField(customTextColor) {
            customTextColor = it
            if (isHexColor(it)) scope.launch { store.setMarqueeColor(it) }
        }

        Text("背景颜色", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
        ColorSwatches(settings.marqueeBgColor, BG_COLORS) {
            scope.launch { store.setMarqueeBgColor(it) }; customBgColor = it
        }
        HexColorField(customBgColor) {
            customBgColor = it
            if (isHexColor(it)) scope.launch { store.setMarqueeBgColor(it) }
        }

        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("真全屏（覆盖刘海/状态栏/导航栏）", style = MaterialTheme.typography.bodyMedium)
                Text("开启后内容铺满整块屏幕", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = settings.marqueeFullscreen,
                onCheckedChange = { scope.launch { store.setMarqueeFullscreen(it) } })
        }
    }
}

@Composable
private fun SettingSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
    Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun ColorSwatches(current: String, palette: List<Pair<String, String>>, onPick: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        palette.forEach { (hex, _) ->
            Box(
                Modifier.size(36.dp).background(parseColor(hex, Color.Gray), RoundedCornerShape(8.dp))
                    .border(2.dp, if (current.equals(hex, true)) MaterialTheme.colorScheme.primary else Color.Transparent,
                        RoundedCornerShape(8.dp))
                    .clickable { onPick(hex) }
            )
        }
    }
}

@Composable
private fun HexColorField(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = onChange, singleLine = true,
        label = { Text("颜色 HEX（如 #4FC3F7）") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
}

private fun parseColor(hex: String, fallback: Color): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)

private fun isHexColor(s: String): Boolean =
    s.matches(Regex("^#([0-9a-fA-F]{6}|[0-9a-fA-F]{8})$"))
