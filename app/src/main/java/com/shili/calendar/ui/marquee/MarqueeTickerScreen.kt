/*
 * MarqueeTickerScreen.kt —— 流光字幕（LED 全屏滚动字幕 / Marquee Ticker）V1.3
 * ============================================================================
 * V1.3 修复（用户第 2 条反馈）：
 *   1. 新增"文字位置"选项：顶部 / 中部 / 底部。
 *   2. 滚动速度真正生效：改用 Animatable + LaunchedEffect(speed, cyclePx)，
 *      参数变化时重启动画；旧版 InfiniteTransition 不会响应 duration 变化。
 *   3. 新增 8 套预置主题（黑客/赛博/全息/极光/薄荷/暖沙/鎏金/冰川），
 *      一次性写入文字渐变色、背景渐变色、字体、特效、位置、速度、字号、间隔。
 *   4. 真全屏：AppNavHost 同步隐藏底部导航栏并去掉内容区边距；本页点击隐藏全部控件。
 * ============================================================================
 */
package com.shili.calendar.ui.marquee

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.shili.calendar.data.settings.AppSettings
import com.shili.calendar.data.settings.SettingsDataStore
import com.shili.calendar.util.MARQUEE_THEMES
import com.shili.calendar.util.SystemFonts
import com.shili.calendar.util.fontPathFor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** 系统字体路径 → Compose FontFamily（失败回退默认字体） */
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
    "MIRROR" to "镜面倒影", "FADE" to "两端渐隐", "SHADOW" to "立体阴影",
    "GLITCH" to "故障色差（Glitch）", "MATRIX" to "数字雨（Matrix）",
    "HOLOGRAM" to "全息投影（Hologram）", "LASER" to "激光扫掠（Laser）"
)
private val POSITIONS = listOf("TOP" to "顶部", "CENTER" to "中部", "BOTTOM" to "底部")

private fun alignmentFor(position: String): Alignment = when (position) {
    "TOP" -> Alignment.TopStart
    "BOTTOM" -> Alignment.BottomStart
    else -> Alignment.CenterStart
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarqueeTickerScreen(
    settingsFlow: Flow<AppSettings>,
    store: SettingsDataStore,
    onBack: () -> Unit
) {
    val settings by settingsFlow.collectAsState(initial = AppSettings())
    var showSettings by remember { mutableStateOf(false) }
    var chromeVisible by remember { mutableStateOf(true) }

    // 真全屏覆盖刘海、状态栏、导航栏；退出本页时自动恢复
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

    // V1.3：开启全屏时默认隐藏所有控件；点击屏幕可临时唤出
    LaunchedEffect(settings.marqueeFullscreen) {
        chromeVisible = !settings.marqueeFullscreen
    }

    val textColor = parseColor(settings.marqueeColor, Color(0xFF4FC3F7))
    val bgColor = parseColor(settings.marqueeBgColor, Color(0xFF0B1020))
    val textBrush = if (settings.marqueeColorEnd.isNotBlank()) {
        Brush.linearGradient(listOf(textColor, parseColor(settings.marqueeColorEnd, textColor)))
    } else null
    val bgBrush = if (settings.marqueeBgColorEnd.isNotBlank()) {
        Brush.linearGradient(listOf(bgColor, parseColor(settings.marqueeBgColorEnd, bgColor)))
    } else null
    val fontFamily = remember(settings.marqueeFontPath) { fontFamilyOf(settings.marqueeFontPath) }

    // ---- 无缝滚动几何：间隔用 px，速度用 px/s ----
    val density = LocalDensity.current
    val gapDp = (settings.marqueeGap * 12).dp
    val gapPx = with(density) { gapDp.toPx() }
    var segmentWidth by remember { mutableIntStateOf(0) }
    val cyclePx = (segmentWidth.toFloat() + gapPx).coerceAtLeast(1f)
    val duration = (cyclePx / settings.marqueeSpeed.coerceAtLeast(1) * 1000f)
        .toInt().coerceAtLeast(200)

    // V1.3 关键修复：duration 变化时重启动画，速度滑块立即生效
    val progress = remember { Animatable(0f) }
    LaunchedEffect(duration) {
        progress.snapTo(0f)
        while (isActive) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = duration, easing = LinearEasing)
            )
            progress.snapTo(0f)
        }
    }
    val p = progress.value

    Box(
        Modifier.fillMaxSize()
            .then(if (bgBrush != null) Modifier.background(bgBrush) else Modifier.background(bgColor))
            .clickable { chromeVisible = !chromeVisible }
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = alignmentFor(settings.marqueePosition)) {
            Row(
                modifier = Modifier
                    .wrapContentWidth(unbounded = true, align = Alignment.Start)
                    .graphicsLayer { translationX = -p * cyclePx },
                verticalAlignment = Alignment.CenterVertically
            ) {
                TickerText(
                    settings.marqueeText, settings.marqueeFontSize, textColor, textBrush, fontFamily,
                    settings.marqueeEffect, p, Modifier.onSizeChanged { segmentWidth = it.width }
                )
                Spacer(Modifier.width(gapDp))
                TickerText(
                    settings.marqueeText, settings.marqueeFontSize, textColor, textBrush, fontFamily,
                    settings.marqueeEffect, p, Modifier
                )
                Spacer(Modifier.width(gapDp))
                TickerText(
                    settings.marqueeText, settings.marqueeFontSize, textColor, textBrush, fontFamily,
                    settings.marqueeEffect, p, Modifier
                )
                Spacer(Modifier.width(gapDp))
            }

            if (settings.marqueeEffect == "FADE") {
                Box(Modifier.matchParentSize().drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.horizontalGradient(
                            listOf(bgColor, Color.Transparent, Color.Transparent, bgColor)
                        ), size = size
                    )
                })
            }
        }

        if (chromeVisible) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.align(Alignment.TopStart).padding(12.dp)
                    .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(50))
            ) {
                Icon(Icons.Filled.ArrowBack, "返回", tint = Color.White)
            }
            IconButton(
                onClick = { showSettings = true },
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
                    .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(50))
            ) {
                Icon(Icons.Filled.Settings, "字幕设置", tint = Color.White)
            }
            Text(
                "点击字幕区域可隐藏界面 · 再点击显示",
                color = Color.White.copy(alpha = 0.45f), fontSize = 11.sp,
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
    brush: Brush?,
    fontFamily: FontFamily,
    effect: String,
    progress: Float,
    modifier: Modifier = Modifier
) {
    val glow = when (effect) {
        "NEON", "MATRIX" -> color.copy(alpha = 0.9f)
        else -> Color.Transparent
    }
    // Compose 新版 TextStyle 主构造器只收 SpanStyle/ParagraphStyle，
    // 扁平参数需通过 TextStyle.Default.copy(...) 设置（copy 同时提供 color / brush 两个重载，不能混传）。
    val base = TextStyle.Default.copy(
        fontFamily = fontFamily,
        fontSize = fontSize.sp,
        fontWeight = FontWeight.Bold,
        shadow = when (effect) {
            "NEON" -> Shadow(blurRadius = 20f, color = glow)
            "MATRIX" -> Shadow(blurRadius = 14f, color = Color(0xFF39FF14))
            "SHADOW" -> Shadow(
                blurRadius = 8f, offset = Offset(8f, 8f),
                color = Color.Black.copy(alpha = 0.85f)
            )
            else -> Shadow(blurRadius = 0f)
        }
    )
    val baseStyle = if (brush != null) {
        base.copy(brush = brush)
    } else {
        base.copy(color = if (effect == "MATRIX") Color(0xFF39FF14) else color)
    }
    // 故障色差、镜面倒影需要纯色副本
    val noBrushBase = if (brush != null) base.copy(brush = null) else base

    when (effect) {
        "BLINK" -> {
            val blink = rememberInfiniteTransition(label = "blink")
            val a by blink.animateFloat(
                0.3f, 1f, infiniteRepeatable(tween<Float>(700), RepeatMode.Reverse), label = "a"
            )
            Text(
                text, style = baseStyle, maxLines = 1, softWrap = false,
                overflow = TextOverflow.Visible, modifier = modifier.alpha(a)
            )
        }
        "MIRROR" -> Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text, style = baseStyle, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
            Text(
                text,
                style = noBrushBase.copy(color = color.copy(alpha = 0.25f)),
                maxLines = 1, softWrap = false, overflow = TextOverflow.Visible,
                modifier = Modifier.scale(1f, -1f)
            )
        }
        "GLITCH" -> Box(modifier) {
            Text(
                text, style = noBrushBase.copy(color = Color.Red.copy(alpha = 0.7f)),
                maxLines = 1, softWrap = false, overflow = TextOverflow.Visible,
                modifier = Modifier.offset(x = (-3).dp, y = 1.dp)
            )
            Text(
                text, style = noBrushBase.copy(color = Color.Cyan.copy(alpha = 0.7f)),
                maxLines = 1, softWrap = false, overflow = TextOverflow.Visible,
                modifier = Modifier.offset(x = 3.dp, y = (-1).dp)
            )
            Text(text, style = baseStyle, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
        }
        "MATRIX" -> Text(
            text, style = baseStyle, maxLines = 1, softWrap = false,
            overflow = TextOverflow.Visible,
            modifier = modifier.drawWithContent {
                drawContent()
                for (y in 0 until size.height.toInt() step 6) {
                    drawRect(
                        color = Color.Black.copy(alpha = 0.22f),
                        topLeft = Offset(0f, y.toFloat()), size = Size(size.width, 2f)
                    )
                }
            }
        )
        "HOLOGRAM" -> Text(
            text, style = baseStyle, maxLines = 1, softWrap = false,
            overflow = TextOverflow.Visible,
            modifier = modifier.graphicsLayer {
                val t = progress * 2 * Math.PI
                rotationY = 14f * kotlin.math.sin(t).toFloat()
                rotationX = 5f * kotlin.math.cos(t).toFloat()
            }.drawWithContent {
                drawContent()
                val sweep = progress * size.width
                drawRect(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.32f), Color.Transparent)
                    ),
                    topLeft = Offset(sweep - size.width * 0.25f, 0f),
                    size = Size(size.width * 0.5f, size.height)
                )
            }
        )
        "LASER" -> Text(
            text, style = baseStyle, maxLines = 1, softWrap = false,
            overflow = TextOverflow.Visible,
            modifier = modifier.drawWithContent {
                drawContent()
                val x = progress * size.width * 1.3f - size.width * 0.15f
                drawRect(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent)
                    ),
                    topLeft = Offset(x, 0f), size = Size(size.width * 0.16f, size.height)
                )
            }
        )
        else -> Text(
            text, style = baseStyle, maxLines = 1, softWrap = false,
            overflow = TextOverflow.Visible, modifier = modifier
        )
    }
}

/** 字幕设置面板：主题、文字、位置、速度、字体、字号、颜色、特效、全屏、间隔 */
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

    /** 手动改单项配置时，标记为自定义主题并清除渐变终点 */
    suspend fun markCustom() {
        store.setMarqueeTheme("")
        store.setMarqueeColorEnd("")
        store.setMarqueeBgColorEnd("")
    }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp).padding(bottom = 24.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("流光字幕设置", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "关闭") }
        }

        // ---- V1.3：预置主题一键套用（渐变色 + 字体 + 特效 + 位置 + 速度）----
        Text("预置主题（渐变 / 黑客 / 赛博 / 清新）",
            style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MARQUEE_THEMES.forEach { theme ->
                FilterChip(
                    selected = settings.marqueeTheme == theme.id,
                    onClick = {
                        scope.launch {
                            store.applyMarqueeTheme(theme, fontPathFor(theme.fontKeyword))
                        }
                    },
                    label = { Text(theme.label) }
                )
            }
        }
        Text(
            "套用主题会同时设置文字/背景渐变色、字体、特效、位置、速度与字号；手动调整任一颜色即恢复纯色。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )

        OutlinedTextField(
            value = settings.marqueeText,
            onValueChange = { scope.launch { store.setMarqueeText(it) } },
            label = { Text("字幕文字（支持表情符号）") },
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            minLines = 2
        )

        // ---- V1.3：文字在屏幕中的位置 ----
        Text("文字位置", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            POSITIONS.forEach { (value, label) ->
                FilterChip(
                    selected = settings.marqueePosition == value,
                    onClick = { scope.launch { store.setMarqueePosition(value) } },
                    label = { Text(label) }
                )
            }
        }

        SettingSlider("滚动速度：${settings.marqueeSpeed} px/s（越大越快）",
            settings.marqueeSpeed.toFloat(), 10f..300f) {
            scope.launch { store.setMarqueeSpeed(it.toInt()) }
        }
        SettingSlider("字号：${settings.marqueeFontSize} sp",
            settings.marqueeFontSize.toFloat(), 16f..120f) {
            scope.launch { store.setMarqueeFontSize(it.toInt()) }
        }
        SettingSlider("两遍文字间隔：${settings.marqueeGap} 格",
            settings.marqueeGap.toFloat(), 0f..30f) {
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
            val current = effectLabel(settings.marqueeEffect)
            OutlinedTextField(
                value = current, onValueChange = {}, readOnly = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(effectExpanded) },
                modifier = Modifier.menuAnchor().fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = effectExpanded, onDismissRequest = { effectExpanded = false }) {
                EFFECTS.forEach { (value, label) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = { scope.launch { store.setMarqueeEffect(value) }; effectExpanded = false }
                    )
                }
            }
        }

        Text("文字颜色", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
        ColorSwatches(settings.marqueeColor, TEXT_COLORS) {
            scope.launch { store.setMarqueeColor(it); markCustom() }
        }

        Text("背景颜色", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
        ColorSwatches(settings.marqueeBgColor, BG_COLORS) {
            scope.launch { store.setMarqueeBgColor(it); markCustom() }
        }

        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("真全屏（覆盖刘海/状态栏/导航栏）", style = MaterialTheme.typography.bodyMedium)
                Text("开启后隐藏本程序底部栏与所有控件", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = settings.marqueeFullscreen,
                onCheckedChange = { scope.launch { store.setMarqueeFullscreen(it) } })
        }
    }
}

private fun effectLabel(value: String): String =
    EFFECTS.firstOrNull { it.first == value }?.second ?: "标准滚动"

@Composable
private fun SettingSlider(
    label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit
) {
    Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
    Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun ColorSwatches(current: String, palette: List<Pair<String, String>>, onPick: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        palette.forEach { (hex, name) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(36.dp).background(parseColor(hex, Color.Gray), RoundedCornerShape(8.dp))
                        .border(
                            2.dp,
                            if (current.equals(hex, true)) MaterialTheme.colorScheme.primary else Color.Transparent,
                            RoundedCornerShape(8.dp)
                        )
                        .clickable { onPick(hex) }
                )
                Text(name, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private fun parseColor(hex: String, fallback: Color): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)
