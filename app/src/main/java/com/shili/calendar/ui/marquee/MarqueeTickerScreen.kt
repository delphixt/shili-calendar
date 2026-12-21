/*
 * MarqueeTickerScreen.kt —— 流光字幕（LED 全屏滚动字幕 / Marquee Ticker）V1.4
 * ============================================================================
 * V1.4 需求1：
 *   - 全色域多色渐变（文字/背景均支持 "色1|色2|色3..." 多色停，像极光一样流动）。
 *   - 文字与背景特效结合：新增全屏特效层（极光/星云/代码雨/炸裂/冲击波），
 *     与文字特效叠加；所有新主题启用"自适应描边 + 自适应底板"，
 *     依据背景亮度自动选黑/白描边，保证渐变到任意颜色文字都清晰可读。
 * V1.4 需求9：预置主题横向列表自动滚动到当前使用的主题/特效位置。
 * ============================================================================
 * V1.3 修复：文字位置、滚动速度、预置主题、真全屏（保留）。
 */
package com.shili.calendar.ui.marquee

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.text.style.Stroke
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke as CanvasStroke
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
    "HOLOGRAM" to "全息投影（Hologram）", "LASER" to "激光扫掠（Laser）",
    "AURORA" to "极光流动（全屏）", "NEBULA" to "星云爆发（全屏）",
    "MATRIX_RAIN" to "黑客代码雨（全屏）", "EXPLOSION" to "炸裂冲击（全屏）",
    "SHOCKWAVE" to "震撼波纹（全屏）"
)
private val POSITIONS = listOf("TOP" to "顶部", "CENTER" to "中部", "BOTTOM" to "底部")

/** 全屏特效：只有这些值才绘制全屏特效层 */
private val FULLSCREEN_EFFECTS = setOf("AURORA", "NEBULA", "MATRIX_RAIN", "EXPLOSION", "SHOCKWAVE")

private fun alignmentFor(position: String): Alignment = when (position) {
    "TOP" -> Alignment.TopStart
    "BOTTOM" -> Alignment.BottomStart
    else -> Alignment.CenterStart
}

/** "色1|色2|..." → 颜色列表（空/单色返回空列表，调用方回退旧逻辑） */
private fun parseGradient(value: String): List<Color> {
    val parts = value.split("|").map { it.trim() }.filter { it.isNotBlank() }
    if (parts.size < 2) return emptyList()
    return parts.map { hex -> parseColor(hex, Color.Transparent) }
}

/** 背景亮度（0~1）：用于自适应描边/底板配色 */
private fun luminance(value: String): Float {
    val c = parseColor(value, Color(0xFF0B1020))
    return 0.2126f * c.red + 0.7152f * c.green + 0.0722f * c.blue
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

    // 开启全屏时默认隐藏所有控件；点击屏幕可临时唤出
    LaunchedEffect(settings.marqueeFullscreen) {
        chromeVisible = !settings.marqueeFullscreen
    }

    // ---- 文字 / 背景：优先多色渐变，回退 2 色渐变，再回退纯色 ----
    val textColor = parseColor(settings.marqueeColor, Color(0xFF4FC3F7))
    val bgColor = parseColor(settings.marqueeBgColor, Color(0xFF0B1020))
    val textBrush = when {
        parseGradient(settings.marqueeTextGradient).isNotEmpty() ->
            Brush.linearGradient(parseGradient(settings.marqueeTextGradient))
        settings.marqueeColorEnd.isNotBlank() ->
            Brush.linearGradient(listOf(textColor, parseColor(settings.marqueeColorEnd, textColor)))
        else -> null
    }
    val bgBrush = when {
        parseGradient(settings.marqueeBgGradient).isNotEmpty() ->
            Brush.linearGradient(parseGradient(settings.marqueeBgGradient))
        settings.marqueeBgColorEnd.isNotBlank() ->
            Brush.linearGradient(listOf(bgColor, parseColor(settings.marqueeBgColorEnd, bgColor)))
        else -> null
    }
    val fontFamily = remember(settings.marqueeFontPath) { fontFamilyOf(settings.marqueeFontPath) }

    // 自适应可读性：依据背景亮度选描边/底板颜色（亮底用黑、暗底用白）
    val bgBrightness = run {
        val colors = if (settings.marqueeBgGradient.isNotBlank()) {
            settings.marqueeBgGradient.split("|").filter { it.isNotBlank() }
        } else {
            listOf(settings.marqueeBgColor, settings.marqueeBgColorEnd).filter { it.isNotBlank() }
        }
        if (colors.isEmpty()) 0f else colors.map(::luminance).average().toFloat()
    }
    val isLightBg = bgBrightness > 0.5f
    val outlineColor = if (isLightBg) Color.Black.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.9f)
    val plateColor = if (isLightBg) Color.White.copy(alpha = 0.38f) else Color.Black.copy(alpha = 0.38f)
    val useContrast = settings.marqueeContrastOutline

    // ---- 无缝滚动几何：间隔用 px，速度用 px/s ----
    val density = LocalDensity.current
    val gapDp = (settings.marqueeGap * 12).dp
    val gapPx = with(density) { gapDp.toPx() }
    var segmentWidth by remember { mutableIntStateOf(0) }
    val cyclePx = (segmentWidth.toFloat() + gapPx).coerceAtLeast(1f)
    val duration = (cyclePx / settings.marqueeSpeed.coerceAtLeast(1) * 1000f)
        .toInt().coerceAtLeast(200)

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

    // 全屏特效独立动画（4s 一轮），与文字滚动速度解耦
    val fxTransition = rememberInfiniteTransition(label = "fx")
    val fx by fxTransition.animateFloat(
        0f, 1f, infiniteRepeatable(tween<Float>(4000, easing = LinearEasing), RepeatMode.Restart),
        label = "fxp"
    )

    Box(
        Modifier.fillMaxSize()
            .then(if (bgBrush != null) Modifier.background(bgBrush) else Modifier.background(bgColor))
            .clickable { chromeVisible = !chromeVisible }
    ) {
        // V1.4 需求1：全屏特效层（在文字下方）
        if (settings.marqueeEffect in FULLSCREEN_EFFECTS) {
            FullscreenEffect(settings.marqueeEffect, fx, textColor, Modifier.matchParentSize())
        }

        Box(Modifier.fillMaxSize(), contentAlignment = alignmentFor(settings.marqueePosition)) {
            Row(
                modifier = Modifier
                    .wrapContentWidth(unbounded = true, align = Alignment.Start)
                    .graphicsLayer { translationX = -p * cyclePx },
                verticalAlignment = Alignment.CenterVertically
            ) {
                TickerText(
                    settings.marqueeText, settings.marqueeFontSize, textColor, textBrush, fontFamily,
                    settings.marqueeEffect, p, Modifier.onSizeChanged { segmentWidth = it.width },
                    if (useContrast) outlineColor else null,
                    if (useContrast) plateColor else null
                )
                Spacer(Modifier.width(gapDp))
                TickerText(
                    settings.marqueeText, settings.marqueeFontSize, textColor, textBrush, fontFamily,
                    settings.marqueeEffect, p, Modifier,
                    if (useContrast) outlineColor else null,
                    if (useContrast) plateColor else null
                )
                Spacer(Modifier.width(gapDp))
                TickerText(
                    settings.marqueeText, settings.marqueeFontSize, textColor, textBrush, fontFamily,
                    settings.marqueeEffect, p, Modifier,
                    if (useContrast) outlineColor else null,
                    if (useContrast) plateColor else null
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

/**
 * V1.4 需求1：全屏特效层（Canvas 绘制，全部使用稳定 API，避免实验性接口）。
 * 极光/星云：多层柔光团；代码雨：绿色下落光点；炸裂：中心放射线；冲击波：扩散圆环。
 */
@Composable
private fun FullscreenEffect(effect: String, progress: Float, accent: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        when (effect) {
            "AURORA", "NEBULA" -> {
                val palette = if (effect == "AURORA") {
                    listOf(Color(0xFF00E676), Color(0xFF00B0FF), Color(0xFFE040FB), Color(0xFF18FFFF))
                } else {
                    listOf(Color(0xFF7C4DFF), Color(0xFFFF4081), Color(0xFF00E5FF), Color(0xFFFFD180))
                }
                palette.forEachIndexed { i, c ->
                    val angle = progress * 2f * Math.PI.toFloat() + i * (Math.PI / 2).toFloat()
                    val cx = w * (0.5f + 0.32f * kotlin.math.cos(angle.toDouble()).toFloat())
                    val cy = h * (0.5f + 0.30f * kotlin.math.sin((angle * 0.8f).toDouble()).toFloat())
                    val r = w * 0.42f
                    // 用多层半透明圆模拟柔光渐变，规避 radialGradient 兼容性风险
                    for (k in 10 downTo 1) {
                        drawCircle(
                            color = c.copy(alpha = 0.05f),
                            radius = r * k / 10f,
                            center = Offset(cx, cy)
                        )
                    }
                }
            }
            "MATRIX_RAIN" -> {
                val cols = (w / 22).toInt().coerceAtLeast(1)
                for (c in 0 until cols) {
                    val seed = (c * 37) % 13
                    val speed = 0.5f + (seed % 5) * 0.15f
                    val y = ((progress * speed + seed / 13f) % 1f) * h
                    for (k in 0 until 8) {
                        val yy = y + k * 18f
                        if (yy in 0f..h) {
                            drawRect(
                                color = Color(0xFF39FF14).copy(alpha = 0.55f * (1f - k / 8f)),
                                topLeft = Offset(c * 22f, yy),
                                size = Size(12f, 12f)
                            )
                        }
                    }
                }
            }
            "EXPLOSION" -> {
                val cx = w * 0.5f
                val cy = h * 0.5f
                val rays = listOf(Color(0xFFFFD54F), Color(0xFFFF7043), Color(0xFFFF1744))
                repeat(48) { i ->
                    val a = (i * (2.0 * Math.PI / 48.0)).toFloat()
                    val inner = w * 0.06f + progress * w * 0.12f
                    val outer = inner + w * 0.16f
                    val dx = kotlin.math.cos(a.toDouble()).toFloat()
                    val dy = kotlin.math.sin(a.toDouble()).toFloat()
                    drawLine(
                        color = rays[i % 3].copy(alpha = 0.5f),
                        start = Offset(cx + dx * inner, cy + dy * inner),
                        end = Offset(cx + dx * outer, cy + dy * outer),
                        strokeWidth = 4f
                    )
                }
            }
            "SHOCKWAVE" -> {
                val cx = w * 0.5f
                val cy = h * 0.5f
                repeat(3) { i ->
                    val pr = (progress + i / 3f) % 1f
                    drawCircle(
                        color = Color(0xFF00E5FF).copy(alpha = 0.5f * (1f - pr)),
                        radius = pr * w * 0.6f,
                        center = Offset(cx, cy),
                        style = CanvasStroke(width = 6f)
                    )
                }
            }
        }
    }
}

/** 单段滚动文字：按特效切换 Text 样式；contrastColor/plateColor 不为空时启用自适应可读性层 */
@Composable
private fun TickerText(
    text: String,
    fontSize: Int,
    color: Color,
    brush: Brush?,
    fontFamily: FontFamily,
    effect: String,
    progress: Float,
    modifier: Modifier = Modifier,
    contrastColor: Color? = null,
    plateColor: Color? = null
) {
    val glow = when (effect) {
        "NEON", "MATRIX" -> color.copy(alpha = 0.9f)
        else -> Color.Transparent
    }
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
        base.copy(color = if (effect == "MATRIX" || effect == "MATRIX_RAIN") Color(0xFF39FF14) else color)
    }
    val noBrushBase = if (brush != null) base.copy(brush = null) else base

    // 自适应描边：与底色反差的颜色 + 半透明底板，保证任意渐变下可读
    val density = LocalDensity.current
    val strokeWidth = with(density) { 5.dp.toPx() }
    val strokeStyle: TextStyle? = if (contrastColor != null) {
        if (brush != null) {
            noBrushBase.copy(color = contrastColor, drawStyle = Stroke(strokeWidth))
        } else {
            base.copy(color = contrastColor, drawStyle = Stroke(strokeWidth))
        }
    } else null

    when (effect) {
        "BLINK" -> {
            val blink = rememberInfiniteTransition(label = "blink")
            val a by blink.animateFloat(
                0.3f, 1f, infiniteRepeatable(tween<Float>(700), RepeatMode.Reverse), label = "a"
            )
            ReadableText(text, baseStyle, strokeStyle, plateColor, modifier.alpha(a))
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
        "MATRIX", "MATRIX_RAIN" -> ReadableText(
            text, baseStyle, strokeStyle, plateColor,
            modifier.drawWithContent {
                drawContent()
                for (y in 0 until size.height.toInt() step 6) {
                    drawRect(
                        color = Color.Black.copy(alpha = 0.22f),
                        topLeft = Offset(0f, y.toFloat()), size = Size(size.width, 2f)
                    )
                }
            }
        )
        "HOLOGRAM" -> ReadableText(
            text, baseStyle, strokeStyle, plateColor,
            modifier.graphicsLayer {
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
        "LASER" -> ReadableText(
            text, baseStyle, strokeStyle, plateColor,
            modifier.drawWithContent {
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
        else -> ReadableText(text, baseStyle, strokeStyle, plateColor, modifier)
    }
}

/** 带自适应可读性层的文字：先画半透明底板，再画描边字，最后画主字 */
@Composable
private fun ReadableText(
    text: String,
    mainStyle: TextStyle,
    strokeStyle: TextStyle?,
    plateColor: Color?,
    modifier: Modifier = Modifier
) {
    Box(modifier.drawBehind {
        if (plateColor != null) {
            drawRoundRect(
                color = plateColor,
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = CornerRadius(14.dp.toPx())
            )
        }
    }) {
        if (strokeStyle != null) {
            Text(text, style = strokeStyle, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
        }
        Text(text, style = mainStyle, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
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
    val themeListState = rememberLazyListState()

    /** 手动改单项配置时，标记为自定义主题并清除渐变终点 */
    suspend fun markCustom() {
        store.setMarqueeTheme("")
        store.setMarqueeColorEnd("")
        store.setMarqueeBgColorEnd("")
        store.setMarqueeTextGradient("")
        store.setMarqueeBgGradient("")
        store.setMarqueeContrastOutline(false)
    }

    // V1.4 需求9：根据当前使用的主题/特效，自动定位预置主题列表
    val currentThemeIndex by remember(settings.marqueeTheme, settings.marqueeEffect) {
        derivedStateOf {
            val byId = MARQUEE_THEMES.indexOfFirst { it.id == settings.marqueeTheme }
            if (byId >= 0) byId else {
                val byEffect = MARQUEE_THEMES.indexOfFirst { it.effect == settings.marqueeEffect }
                if (byEffect >= 0) byEffect else 0
            }
        }
    }
    LaunchedEffect(currentThemeIndex) {
        themeListState.animateScrollToItem(currentThemeIndex)
    }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp).padding(bottom = 24.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("流光字幕设置", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "关闭") }
        }

        // ---- V1.4：预置主题一键套用（渐变色 + 字体 + 特效 + 位置 + 速度），自动定位当前项 ----
        Text("预置主题（全色域渐变 / 极光 / 代码雨 / 炸裂）",
            style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
        LazyRow(
            state = themeListState,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(MARQUEE_THEMES.size, key = { MARQUEE_THEMES[it].id }) { idx ->
                val theme = MARQUEE_THEMES[idx]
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
            "套用主题会同时设置文字/背景渐变色、字体、特效、位置、速度与字号；列表会自动定位到正在使用的主题。手动调整颜色即恢复纯色。",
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

        // V1.4 需求1：自适应可读性开关
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("自适应描边（推荐开启）", style = MaterialTheme.typography.bodyMedium)
                Text("底色亮用黑描边、底色暗用白描边，保证任意渐变下文字清晰",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = settings.marqueeContrastOutline,
                onCheckedChange = { scope.launch { store.setMarqueeContrastOutline(it) } })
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
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
