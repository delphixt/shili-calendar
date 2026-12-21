/*
 * MarqueeTickerScreen.kt —— 流光字幕（LED 全屏滚动字幕）V1.6
 * ============================================================================
 * V1.6 需求1：黑客代码雨推倒重做——纯黑底、ASCII 字母数字雨滴、文字动态色相渐变、黑客绿。
 * V1.6 需求2：（年份输入闪退修复在 SolarTermScreen.kt）
 * V1.6 需求3：四种背景彻底差异化、无任何"条状传送带"：
 *   · 极光 AURORA → 多层径向光斑 + screen 混合 + 漂移（参考 yuemiu 极光组件）
 *   · 星云 NEBULA → 线性渐变 LinearGradient（参考掘金渐变总结）+ 星点
 *   · 碧海 OCEAN  → 扫描渐变 SweepGradient，绕中心旋转
 *   · 余晖 SUNSET → 径向渐变 RadialGradient，中心亮向外晕开
 *   以上特效文字统一带阴影。
 * V1.6 需求4：文字色相周期 textHuePeriod 与背景色相周期 bgHuePeriod 独立，默认不同值。
 * V1.6 需求5：粒子星爆 PARTICLE（参考 Particle 库的爆炸思路，自研 Canvas 粒子系统）；
 *             补间律动 TWEEN（alpha/scale/rotate/translate 四类补间，周期各异）。
 * V1.5 保留：动态色相 HSV 恒差 180°、真全屏、预置主题自动定位、多色渐变。
 * ============================================================================
 * 教学注释：
 *   - 背景绘制与特效纹理分成两层 BackdropLayer / FullscreenEffect，互不干扰。
 *   - 色相动画用两个独立 rememberInfiniteTransition，周期不同→同一文字颜色变化明显。
 *   - 粒子系统用"黄金角分布 + 阻尼 + 重力 + 拖尾"，全部在 Canvas 中逐帧计算。
 */
package com.shili.calendar.ui.marquee

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke as CanvasStroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.shili.calendar.data.settings.AppSettings
import com.shili.calendar.data.settings.SettingsDataStore
import com.shili.calendar.ui.theme.ShiLiTheme
import com.shili.calendar.util.MARQUEE_THEMES
import com.shili.calendar.util.SystemFonts
import com.shili.calendar.util.fontPathFor
import com.shili.calendar.util.hueBaseForEffect
import com.shili.calendar.util.hueSpanForEffect
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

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
    "HUE_CYCLE" to "动态色相渐变（桌面时钟风格）",
    "AURORA" to "极光全色域（光斑）", "NEBULA" to "深空星云（线性渐变）",
    "OCEAN" to "碧海流光（扫描渐变）", "SUNSET" to "落日余晖（径向渐变）",
    "MATRIX_RAIN" to "黑客代码雨（全屏）", "NEON_GRID" to "霓虹矩阵光晕（全屏）",
    "PARTICLE" to "粒子星爆（全屏）", "TWEEN" to "补间律动（全屏）",
    // V1.7 新增 6 个参考 yuemiu 组件的全屏背景特效
    "MESH_GRADIENT" to "动态网格渐变（全屏）", "AURORA_BG" to "极光背景（全屏）",
    "BUBBLE_BG" to "气泡背景（全屏）", "PARTICLES_BG" to "Canvas 粒子（全屏）",
    "FLOW_BG" to "渐变流动背景（全屏）", "MATRIX_RAIN_BG" to "矩阵雨背景（全屏）"
)

/** 需要全屏特效层的效果 */
private val FULLSCREEN_EFFECTS = setOf(
    "AURORA", "NEBULA", "OCEAN", "SUNSET", "MATRIX_RAIN", "NEON_GRID", "PARTICLE", "TWEEN", "HUE_CYCLE",
    "MESH_GRADIENT", "AURORA_BG", "BUBBLE_BG", "PARTICLES_BG", "FLOW_BG", "MATRIX_RAIN_BG"
)
/** 四种渐变背景 + 粒子/补间/代码雨 + V1.7 六个：文字强制带阴影 */
private val SHADOW_EFFECTS = setOf(
    "AURORA", "NEBULA", "OCEAN", "SUNSET", "PARTICLE", "TWEEN", "MATRIX_RAIN", "NEON_GRID",
    "MESH_GRADIENT", "AURORA_BG", "BUBBLE_BG", "PARTICLES_BG", "FLOW_BG", "MATRIX_RAIN_BG"
)
/** V1.7 矩阵雨背景：纯 ASCII 字符集，禁止日文及类似日文 */
private const val MATRIX_CHARS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz<>{}[]()/\\|=+-*\$%&@!?:;."
/** 代码雨专用：背景纯黑，绝不使用互补浅色 */
private const val EFFECT_MATRIX_RAIN = "MATRIX_RAIN"

/**
 * HSV → Compose Color。色相 h 取任意实数（内部对 360 取模），s/v 为 0~1。
 * 文字高饱和 s=0.85/v=0.95，背景互补色相 + 低饱和 + 高明度，恒差 180° 保证可读。
 */
private fun hsv(h: Float, s: Float, v: Float): Color {
    val hue = ((h % 360f) + 360f) % 360f
    val c = v * s
    val x = c * (1f - abs((hue / 60f) % 2f - 1f))
    val m = v - c
    val (r, g, b) = when {
        hue < 60f -> Triple(c, x, 0f)
        hue < 120f -> Triple(x, c, 0f)
        hue < 180f -> Triple(0f, c, x)
        hue < 240f -> Triple(0f, x, c)
        hue < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(r + m, g + m, b + m)
}

/** 从当前色相生成 N 个色停的渐变色列表 */
private fun hueGradient(base: Float, count: Int, step: Float, s: Float, v: Float): List<Color> =
    (0 until count).map { i -> hsv(base + i * step, s, v) }

private fun alignmentFor(position: String): Alignment = when (position) {
    "TOP" -> Alignment.TopStart
    "BOTTOM" -> Alignment.BottomStart
    else -> Alignment.CenterStart
}

private fun parseGradient(value: String): List<Color> {
    val parts = value.split("|").map { it.trim() }.filter { it.isNotBlank() }
    if (parts.size < 2) return emptyList()
    return parts.map { hex -> parseColor(hex, Color.Transparent) }
}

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

    // 真全屏（刘海/状态栏/导航栏），退出自动恢复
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

    LaunchedEffect(settings.marqueeFullscreen) { chromeVisible = !settings.marqueeFullscreen }

    // ---- 主题色相参数 ----
    val theme = MARQUEE_THEMES.firstOrNull { it.id == settings.marqueeTheme }
    val dynBase = theme?.hueBase?.takeIf { it >= 0f } ?: hueBaseForEffect(settings.marqueeEffect)
    val dynSpan = if (theme != null && theme.hueBase >= 0f) theme.hueSpan else hueSpanForEffect(settings.marqueeEffect)
    val isMatrixRain = settings.marqueeEffect == EFFECT_MATRIX_RAIN
    val dynamicEnabled = settings.marqueeEffect in FULLSCREEN_EFFECTS && dynBase >= 0f

    // V1.6 需求5：文字与背景色相周期彻底分离（两个独立 transition）
    val textPeriod = settings.marqueeTextHuePeriod.coerceAtLeast(1200)
    val bgPeriod = settings.marqueeBgHuePeriod.coerceAtLeast(1200)
    val textHueTransition = rememberInfiniteTransition(label = "textHue-$dynBase-$dynSpan-$textPeriod")
    val textHuePhase by textHueTransition.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween<Float>(textPeriod, easing = LinearEasing), RepeatMode.Reverse),
        label = "textHuePhase"
    )
    val bgHueTransition = rememberInfiniteTransition(label = "bgHue-$dynBase-$dynSpan-$bgPeriod")
    val bgHuePhase by bgHueTransition.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween<Float>(bgPeriod, easing = LinearEasing), RepeatMode.Reverse),
        label = "bgHuePhase"
    )
    fun hueAt(phase: Float): Float =
        if (dynSpan >= 360f) phase * 360f else dynBase + dynSpan * (phase * 2f - 1f)
    val textHue = hueAt(textHuePhase)
    val bgHue = hueAt(bgHuePhase)

    val textColor = parseColor(settings.marqueeColor, Color(0xFF4FC3F7))
    val bgColor = parseColor(settings.marqueeBgColor, Color(0xFF0B1020))
    // 文字渐变（用文字色相周期）
    val textBrush = when {
        dynamicEnabled -> Brush.linearGradient(hueGradient(textHue, 4, 30f, 0.85f, 0.95f))
        parseGradient(settings.marqueeTextGradient).isNotEmpty() ->
            Brush.linearGradient(parseGradient(settings.marqueeTextGradient))
        settings.marqueeColorEnd.isNotBlank() ->
            Brush.linearGradient(listOf(textColor, parseColor(settings.marqueeColorEnd, textColor)))
        else -> null
    }
    // 背景渐变（用背景色相周期）；代码雨强制纯黑，不使用互补浅色
    val bgBrush = when {
        isMatrixRain -> null
        dynamicEnabled -> Brush.linearGradient(hueGradient(bgHue + 180f, 4, 24f, 0.20f, 0.60f))
        parseGradient(settings.marqueeBgGradient).isNotEmpty() ->
            Brush.linearGradient(parseGradient(settings.marqueeBgGradient))
        settings.marqueeBgColorEnd.isNotBlank() ->
            Brush.linearGradient(listOf(bgColor, parseColor(settings.marqueeBgColorEnd, bgColor)))
        else -> null
    }
    val fontFamily = remember(settings.marqueeFontPath) { fontFamilyOf(settings.marqueeFontPath) }

    // 背景亮度：代码雨=纯黑暗底；其余动态主题为中暗底，文字用亮描边+阴影
    val bgBrightness = if (isMatrixRain) 0f else if (dynamicEnabled) 0.28f else run {
        val colors = if (settings.marqueeBgGradient.isNotBlank()) {
            settings.marqueeBgGradient.split("|").filter { it.isNotBlank() }
        } else {
            listOf(settings.marqueeBgColor, settings.marqueeBgColorEnd).filter { it.isNotBlank() }
        }
        if (colors.isEmpty()) 0f else colors.map(::luminance).average().toFloat()
    }
    val isLightBg = bgBrightness > 0.5f
    val outlineColor =
        if (isMatrixRain) Color(0xFF39FF14).copy(alpha = 0.85f)
        else if (isLightBg) Color.Black.copy(alpha = 0.55f)
        else Color.White.copy(alpha = 0.9f)
    // 无任何"传送带"底板：所有动态/全屏特效都不画底板
    val plateColor = if (dynamicEnabled || isMatrixRain) null
                     else if (isLightBg) Color.White.copy(alpha = 0.38f) else Color.Black.copy(alpha = 0.38f)
    val useContrastFinal = dynamicEnabled || isMatrixRain || settings.marqueeContrastOutline

    // ---- 无缝滚动几何 ----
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
            progress.animateTo(1f, animationSpec = tween(durationMillis = duration, easing = LinearEasing))
            progress.snapTo(0f)
        }
    }
    val p = progress.value

    // 全屏特效独立动画（4s 一轮），与滚动周期解耦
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
        // ---- 背景层：四种渐变方式完全不同，无条状传送带 ----
        BackdropLayer(
            effect = settings.marqueeEffect,
            hue = bgHue,
            progress = fx,
            textColors = hueGradient(textHue, 6, 45f, 0.9f, 0.98f),
            modifier = Modifier.matchParentSize()
        )

        // ---- 特效纹理层（在文字下方）：光斑/粒子/雨滴/补间图形 ----
        if (settings.marqueeEffect in FULLSCREEN_EFFECTS) {
            FullscreenEffect(
                effect = settings.marqueeEffect,
                progress = fx,
                accent = textColor,
                hue = textHue,
                textGradient = hueGradient(textHue, 6, 45f, 0.9f, 0.98f),
                modifier = Modifier.matchParentSize()
            )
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
                    if (useContrastFinal) outlineColor else null,
                    if (useContrastFinal) plateColor else null
                )
                Spacer(Modifier.width(gapDp))
                TickerText(
                    settings.marqueeText, settings.marqueeFontSize, textColor, textBrush, fontFamily,
                    settings.marqueeEffect, p, Modifier,
                    if (useContrastFinal) outlineColor else null,
                    if (useContrastFinal) plateColor else null
                )
                Spacer(Modifier.width(gapDp))
                TickerText(
                    settings.marqueeText, settings.marqueeFontSize, textColor, textBrush, fontFamily,
                    settings.marqueeEffect, p, Modifier,
                    if (useContrastFinal) outlineColor else null,
                    if (useContrastFinal) plateColor else null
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
            ) { Icon(Icons.Filled.ArrowBack, "返回", tint = Color.White) }
            IconButton(
                onClick = { showSettings = true },
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
                    .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(50))
            ) { Icon(Icons.Filled.Settings, "字幕设置", tint = Color.White) }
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
 * 背景层 V1.7：四种渐变方式彼此独立 + 6 个参考 yuemiu 组件的新特效：
 *   - NEBULA 线性渐变 / SUNSET 径向渐变 / OCEAN 扫描渐变 / AURORA 流光极光（V1.6）
 *   - MATRIX_RAIN 纯黑底（V1.6）
 *   - MESH_GRADIENT 动态网格渐变：6 色团块变形漂移 + screen + 噪点
 *   - AURORA_BG 极光背景：5 层椭圆光斑 screen 混合漂移
 *   - BUBBLE_BG 气泡背景：底部升起 + 正弦摇曳 + 高光
 *   - PARTICLES_BG Canvas 粒子：飘动 + 近距连线
 *   - FLOW_BG 渐变流动：多层渐变流动 + 扫描高光
 *   - MATRIX_RAIN_BG 矩阵雨：纯 ASCII 字符下落 + 拖尾
 * 全部不绘制任何横向/纵向"条状传送带"。
 */
@Composable
private fun BackdropLayer(
    effect: String,
    hue: Float,
    progress: Float,
    textColors: List<Color>,
    modifier: Modifier = Modifier
) {
    // V1.7：慢速相位（12s 循环）供气泡/粒子/网格/流动/矩阵雨使用，与文字滚动周期解耦
    val slowTransition = rememberInfiniteTransition(label = "backdropSlow")
    val slow by slowTransition.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween<Float>(12000, easing = LinearEasing), RepeatMode.Restart),
        label = "backdropSlowPhase"
    )
    val measurer = rememberTextMeasurer()
    // 固定伪随机种子：粒子/气泡每帧位置稳定，不会抖动
    val seeds = remember {
        List(72) { i ->
            floatArrayOf(
                ((i * 37) % 100) / 100f, ((i * 61) % 100) / 100f,
                ((i * 89) % 100) / 100f, ((i * 113) % 100) / 100f
            )
        }
    }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        when (effect) {
            "NEBULA" -> {
                // 线性渐变：斜向 5 色停，随 hue 流动；叠加静态星点
                val colors = hueGradient(hue, 5, 30f, 0.72f, 0.30f)
                drawRect(
                    brush = Brush.linearGradient(colors, start = Offset(0f, 0f), end = Offset(w, h)),
                    size = size
                )
                for (i in 0 until 90) {
                    val sx = ((i * 173) % 100) / 100f * w
                    val sy = ((i * 97) % 100) / 100f * h
                    val twinkle = 0.35f + 0.65f * abs(sin(progress * 6.283f + i))
                    drawCircle(
                        color = Color.White.copy(alpha = 0.30f * twinkle),
                        radius = 1f + (i % 3).toFloat(), center = Offset(sx, sy)
                    )
                }
            }
            "SUNSET" -> {
                // 径向渐变：底部偏中光源，向外依次 亮→橙→红→暗
                val colors = listOf(
                    hsv(hue + 18f, 0.55f, 0.98f),
                    hsv(hue + 6f, 0.85f, 0.82f),
                    hsv(hue - 6f, 0.92f, 0.52f),
                    hsv(hue - 14f, 0.88f, 0.22f),
                    Color(0xFF120408)
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors, center = Offset(w * 0.5f, h * 0.78f),
                        radius = maxOf(w, h) * 0.95f
                    ), size = size
                )
            }
            "OCEAN" -> {
                // 扫描渐变：绕中心旋转，首尾同色闭合，形成流动光轮
                val colors = hueGradient(hue, 6, 26f, 0.86f, 0.42f) + listOf(hueGradient(hue, 1, 0f, 0.86f, 0.42f)[0])
                drawRect(
                    brush = Brush.sweepGradient(colors, center = Offset(w * 0.5f, h * 0.5f)),
                    size = size
                )
                // 中心暗化，避免扫描中心刺眼
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xAA001018), Color(0x00001018)),
                        center = Offset(w * 0.5f, h * 0.5f), radius = h * 0.42f
                    ),
                    radius = h * 0.42f, center = Offset(w * 0.5f, h * 0.5f)
                )
            }
            "AURORA" -> {
                // 极光：深色夜空 + 5 层径向光斑 screen 叠加 + 漂移/呼吸，绝无条带
                drawRect(brush = Brush.radialGradient(
                    listOf(Color(0xFF0C1330), Color(0xFF05060F)),
                    center = Offset(w * 0.5f, 0f), radius = maxOf(w, h) * 1.2f
                ), size = size)
                val t = progress * 6.283f
                val spots = listOf(
                    Triple(0.28f, 0.18f, 0.62f),
                    Triple(0.74f, 0.24f, 0.58f),
                    Triple(0.40f, 0.74f, 0.66f),
                    Triple(0.82f, 0.68f, 0.52f),
                    Triple(0.52f, 0.44f, 0.48f)
                )
                spots.forEachIndexed { i, (px, py, rr) ->
                    val c = textColors[i % textColors.size]
                    val cx = (px + 0.13f * sin(t + i * 1.3f)) * w
                    val cy = (py + 0.11f * cos(t * 0.8f + i * 0.9f)) * h
                    val radius = rr * maxOf(w, h) * (1f + 0.12f * sin(t * 0.6f + i))
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(c.copy(alpha = 0.82f), c.copy(alpha = 0.30f), Color.Transparent),
                            center = Offset(cx, cy), radius = radius
                        ),
                        radius = radius, center = Offset(cx, cy), blendMode = BlendMode.Screen
                    )
                }
            }
            EFFECT_MATRIX_RAIN -> {
                // 黑客代码雨：纯黑底 + 极淡绿径向辉光（不是条状传送带）
                drawRect(Color(0xFF000000), size = size)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0x0A00FF44), Color(0x00000000)),
                        center = Offset(w * 0.5f, h * 0.5f), radius = maxOf(w, h) * 0.7f
                    ),
                    radius = maxOf(w, h) * 0.7f, center = Offset(w * 0.5f, h * 0.5f)
                )
            }
            // ---------- V1.7 新增 6 个 yuemiu 参考特效 ----------
            "MESH_GRADIENT" -> {
                // 动态网格渐变：6 色团块变形漂移 + screen 混合 + 噪点纹理（参考 animated-mesh-gradient）
                drawRect(Color(0xFF0A0D16), size = size)
                val t = slow * 6.283f
                val meshColors = listOf(
                    hsv(265f, 0.82f, 0.92f), hsv(190f, 0.85f, 0.90f), hsv(28f, 0.88f, 0.92f),
                    hsv(158f, 0.78f, 0.85f), hsv(320f, 0.80f, 0.92f), hsv(215f, 0.82f, 0.90f)
                )
                val meshPos = listOf(
                    floatArrayOf(-0.12f, -0.18f, 0.58f), floatArrayOf(0.70f, -0.10f, 0.55f),
                    floatArrayOf(0.18f, 0.70f, 0.60f), floatArrayOf(0.76f, 0.68f, 0.50f),
                    floatArrayOf(0.36f, -0.20f, 0.48f), floatArrayOf(-0.08f, 0.84f, 0.46f)
                )
                meshPos.forEachIndexed { i, a ->
                    val c = meshColors[i % meshColors.size]
                    val cx = (a[0] + 0.10f * sin(t + i * 1.1f)) * w
                    val cy = (a[1] + 0.09f * cos(t * 0.9f + i * 0.8f)) * h
                    val rr = a[2] * maxOf(w, h) * (1f + 0.16f * sin(t * 0.7f + i))
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(c.copy(alpha = 0.80f), c.copy(alpha = 0.28f), Color.Transparent),
                            center = Offset(cx, cy), radius = rr
                        ),
                        radius = rr, center = Offset(cx, cy), blendMode = BlendMode.Screen
                    )
                }
                // SVG feTurbulence 噪点的轻量替代：散布半透明细点
                for (i in 0 until 160) {
                    val s = seeds[i % seeds.size]
                    drawCircle(
                        color = Color.White.copy(alpha = 0.06f), radius = 1.2f,
                        center = Offset(s[0] * w, s[1] * h)
                    )
                }
            }
            "AURORA_BG" -> {
                // 极光背景：5 层不同时长/位移/旋转的径向光斑 screen 叠加（参考 aurora-background）
                drawRect(brush = Brush.radialGradient(
                    listOf(Color(0xFF0C1330), Color(0xFF05060F)),
                    center = Offset(w * 0.5f, 0f), radius = maxOf(w, h) * 1.25f
                ), size = size)
                val t = slow * 6.283f
                val auroraLayers = listOf(
                    floatArrayOf(-0.20f, -0.30f, 0.70f, 0.90f), floatArrayOf(0.85f, -0.10f, 0.60f, 0.80f),
                    floatArrayOf(0.08f, 0.42f, 0.75f, 0.85f), floatArrayOf(0.96f, 0.72f, 0.55f, 0.70f),
                    floatArrayOf(0.30f, 0.18f, 0.45f, 0.60f)
                )
                val auroraColors = listOf(
                    Color(0xFF4F6EF7), Color(0xFF22D3EE), Color(0xFFA855F7),
                    Color(0xFFF472B6), Color(0xFF34D399)
                )
                auroraLayers.forEachIndexed { i, a ->
                    val c = auroraColors[i % auroraColors.size]
                    val ph = t * (1f + i * 0.2f)
                    val cx = (a[0] + 0.16f * sin(ph + i)) * w
                    val cy = (a[1] + 0.12f * cos(ph * 0.8f + i)) * h
                    val rx = a[2] * w * (1f + 0.15f * sin(ph * 0.6f + i))
                    val ry = a[3] * h
                    drawOval(
                        brush = Brush.radialGradient(
                            listOf(c.copy(alpha = 0.72f), Color.Transparent),
                            center = Offset(cx, cy), radius = maxOf(rx, ry)
                        ),
                        topLeft = Offset(cx - rx, cy - ry), size = Size(rx * 2f, ry * 2f),
                        blendMode = BlendMode.Screen
                    )
                }
            }
            "BUBBLE_BG" -> {
                // 气泡背景：从底部升起 + 正弦摇曳 + 高光（参考 bubble-background）
                drawRect(brush = Brush.linearGradient(
                    listOf(Color(0xFF0E1A3A), Color(0xFF0B2A4A)),
                    start = Offset(0f, 0f), end = Offset(0f, h)
                ), size = size)
                for (i in 0 until 30) {
                    val s = seeds[i % seeds.size]
                    val r = 8f + s[2] * 26f
                    val speed = 0.30f + s[3] * 0.70f
                    val travel = ((slow * speed + s[1]) % 1f) * (h + 2 * r)
                    val cy = h + r - travel
                    val wobble = sin(slow * 6.283f * 2f + s[0] * 6.283f) * (10f + s[0] * 22f)
                    val cx = s[0] * w + wobble
                    drawCircle(Color(0x148CBEFF), radius = r, center = Offset(cx, cy))
                    drawCircle(Color(0x80AAD2FF), radius = r, center = Offset(cx, cy), style = CanvasStroke(width = 1.2f))
                    drawCircle(Color(0xB3FFFFFF), radius = r * 0.18f, center = Offset(cx - r * 0.35f, cy - r * 0.35f))
                }
            }
            "PARTICLES_BG" -> {
                // Canvas 粒子：飘动 + 近距离连线（参考 canvas-particles）
                drawRect(Color(0xFF0F1117), size = size)
                val count = 46
                val pts = (0 until count).map { i ->
                    val s = seeds[i % seeds.size]
                    val x = ((s[0] + slow * (0.15f + s[2] * 0.25f)) % 1f) * w
                    val y = ((s[1] + slow * (0.12f + s[3] * 0.22f)) % 1f) * h
                    Offset(x, y)
                }
                val linkDist = 110f
                for (i in 0 until count) {
                    for (j in i + 1 until count) {
                        val d = kotlin.math.hypot(pts[i].x - pts[j].x, pts[i].y - pts[j].y)
                        if (d < linkDist) {
                            drawLine(
                                color = Color(0xFF6C8CFF).copy(alpha = (1f - d / linkDist) * 0.5f),
                                start = pts[i], end = pts[j], strokeWidth = 1f
                            )
                        }
                    }
                }
                pts.forEach { p ->
                    drawCircle(Color(0xFF93A9FF), radius = 2.6f, center = p)
                }
            }
            "FLOW_BG" -> {
                // 渐变流动背景：多层渐变随相位流动 + 旋转扫描高光（参考 gradient-flow-background）
                drawRect(Color(0xFF0F1117), size = size)
                val t = slow
                val flowColors = listOf(
                    hsv(230f, 0.90f, 0.95f), hsv(320f, 0.88f, 0.94f), hsv(190f, 0.88f, 0.92f),
                    hsv(45f, 0.85f, 0.94f), hsv(230f, 0.90f, 0.95f)
                )
                val startX = (sin(t * 6.283f) * 0.25f) * w
                drawRect(
                    brush = Brush.linearGradient(
                        flowColors,
                        start = Offset(startX - w, 0f), end = Offset(startX + w * 2f, h)
                    ),
                    size = size, alpha = 0.78f
                )
                val hc = Offset(
                    w * (0.3f + 0.4f * sin(t * 6.283f)),
                    h * (0.3f + 0.4f * cos(t * 6.283f))
                )
                drawRect(
                    brush = Brush.sweepGradient(
                        listOf(
                            Color.Transparent, Color.White.copy(alpha = 0.10f),
                            Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.10f),
                            Color.Transparent
                        ), center = hc
                    ),
                    size = size, blendMode = BlendMode.Overlay
                )
            }
            "MATRIX_RAIN_BG" -> {
                // 矩阵雨背景：纯 ASCII 字符下落 + 半透明拖尾（参考 matrix-rain，字符全 ASCII 无日文）
                drawRect(Color(0xFF02080A), size = size)
                val step = 22f
                val cols = (w / step).toInt().coerceAtLeast(1)
                val frame = (slow * 60f).toInt()   // 字符随帧刷新
                for (c in 0 until cols) {
                    val seed = (c * 37) % 23
                    val speed = 0.5f + (seed % 7) * 0.12f
                    val pr = (slow * speed + seed / 23f) % 1f
                    val headY = pr * (h + 160f) - 80f
                    val trail = 12
                    for (k in 0 until trail) {
                        val yy = headY - k * step
                        if (yy in -step..h) {
                            val ch = MATRIX_CHARS[(seed + k * 5 + c * 3 + frame) % MATRIX_CHARS.length].toString()
                            val alpha = 0.88f * (1f - k / trail.toFloat())
                            val col = if (k == 0) Color(0xFFEAFFE4) else Color(0xFF00FF41)
                            val cs = TextStyle(
                                color = col.copy(alpha = alpha),
                                fontSize = 17.sp, fontFamily = FontFamily.Monospace
                            )
                            drawText(measurer.measure(ch, style = cs), topLeft = Offset(c * step, yy))
                        }
                    }
                }
            }
            else -> {
                // 其它特效沿用外层 Box 的 bgBrush/bgColor（此处不重复绘制）
            }
        }
    }
}

/**
 * 特效纹理层 V1.6：
 *   - NEON_GRID：扩散光晕波纹
 *   - MATRIX_RAIN：ASCII 字母数字雨（禁止日文），颜色随文字色相流动
 *   - PARTICLE：黄金角分布爆炸粒子 + 阻尼 + 重力 + 拖尾
 *   - TWEEN：alpha/scale/rotate/translate 补间运动的几何元素
 *   - HUE_CYCLE：极淡光波（桌面时钟风格）
 */
@Composable
private fun FullscreenEffect(
    effect: String,
    progress: Float,
    accent: Color,
    hue: Float,
    textGradient: List<Color>,
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer()
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val flow = textGradient.ifEmpty { listOf(accent, accent, accent) }

        when (effect) {
            "NEON_GRID" -> {
                val cx = w * 0.5f
                val cy = h * 0.5f
                for (i in 0 until 4) {
                    val pr = (progress + i / 4f) % 1f
                    val radius = pr * w * 0.62f
                    val c = flow[i % flow.size]
                    val ringAlpha = 0.32f * (1f - pr)
                    for (k in 0..4) {
                        drawCircle(
                            color = c.copy(alpha = ringAlpha * (1f - k / 5f) * 0.4f),
                            radius = radius + k * 5f,
                            center = Offset(cx, cy),
                            style = CanvasStroke(width = (7 - k).toFloat().coerceAtLeast(1f))
                        )
                    }
                }
                for (k in 8 downTo 1) {
                    drawCircle(
                        color = flow.first().copy(alpha = 0.05f),
                        radius = w * 0.04f * k, center = Offset(cx, cy)
                    )
                }
            }
            EFFECT_MATRIX_RAIN -> {
                // 纯 ASCII：数字 + 大小写字母 + 代码符号；绝无日文/假名
                val chars = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz<>{}[]()/\\|=+-*\$%&@!?:;."
                val colW = 22f
                val cols = (w / colW).toInt().coerceAtLeast(1)
                for (c in 0 until cols) {
                    val seed = (c * 37) % 23
                    val speed = 0.45f + (seed % 7) * 0.11f   // 每列速度不同，整体放慢
                    val pr = (progress * speed + seed / 23f) % 1f
                    val headY = pr * (h + 140f) - 70f
                    val trail = 12
                    for (k in 0 until trail) {
                        val yy = headY - k * 21f
                        if (yy in -24f..h) {
                            val ch = chars[(seed + k * 5 + c * 3) % chars.length].toString()
                            val alpha = 0.88f * (1f - k / trail.toFloat())
                            // 雨滴也随文字色相动态渐变：头亮近白，尾绿渐隐
                            val col = if (k == 0) Color(0xFFEAFFE4)
                                      else hsv(hue + k * 2.2f, 0.92f, 0.96f)
                            val charStyle = TextStyle(
                                color = col.copy(alpha = alpha),
                                fontSize = 18.sp, fontFamily = FontFamily.Monospace
                            )
                            drawText(
                                measurer.measure(ch, style = charStyle),
                                topLeft = Offset(c * colW, yy)
                            )
                        }
                    }
                }
            }
            "PARTICLE" -> {
                val cx = w * 0.5f
                val cy = h * 0.52f
                val golden = 137.508f   // 黄金角，粒子分布均匀不重复
                val count = 110
                for (i in 0 until count) {
                    val angle = Math.toRadians((i * golden).toDouble()).toFloat()
                    val speed = 0.28f + (i % 9) * 0.075f
                    val t = progress                       // 0..1，一轮即一次爆炸
                    val damping = (1f - t * 0.45f).coerceAtLeast(0.1f)
                    val travel = speed * t * damping
                    val x = cx + cos(angle) * travel * w * 0.62f
                    val y = cy + sin(angle) * travel * h * 0.62f + 0.16f * h * t * t  // 重力
                    if (x in 0f..w && y in 0f..h) {
                        val alpha = (1f - t).coerceIn(0f, 1f)
                        val c = flow[i % flow.size]
                        val radius = (2.2f + (i % 6) * 1.1f) * (1f - t * 0.35f)
                        // 拖尾：沿运动反方向画渐隐短线
                        drawLine(
                            brush = Brush.linearGradient(
                                listOf(c.copy(alpha = 0f), c.copy(alpha = alpha * 0.7f))
                            ),
                            start = Offset(x - cos(angle) * 16f, y - sin(angle) * 16f),
                            end = Offset(x, y), strokeWidth = radius * 0.9f
                        )
                        drawCircle(color = c.copy(alpha = alpha), radius = radius, center = Offset(x, y))
                    }
                }
            }
            "TWEEN" -> {
                // 四类补间运动的几何元素：平移方块、缩放圆、旋转环、透明度星点
                val t = progress * 6.283f
                // translate：左右往返方块
                val tx = w * (0.12f + 0.12f * (1f + sin(t)) )
                drawRect(
                    brush = Brush.linearGradient(listOf(flow[0].copy(alpha = 0.35f), Color.Transparent)),
                    topLeft = Offset(tx, h * 0.18f), size = Size(w * 0.16f, h * 0.16f)
                )
                // scale：呼吸圆
                val sr = h * (0.06f + 0.05f * (1f + sin(t * 0.7f)) / 2f)
                drawCircle(
                    brush = Brush.radialGradient(listOf(flow[1].copy(alpha = 0.42f), Color.Transparent)),
                    radius = sr, center = Offset(w * 0.82f, h * 0.28f)
                )
                // rotate：旋转虚线环（用弧段模拟）
                for (i in 0 until 12) {
                    val a = t + i * 0.5236f
                    drawCircle(
                        color = flow[2].copy(alpha = 0.30f),
                        radius = 4f, center = Offset(w * 0.5f + cos(a) * w * 0.3f, h * 0.5f + sin(a) * h * 0.3f)
                    )
                }
                // alpha：明暗呼吸光斑
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(flow[3].copy(alpha = 0.25f + 0.2f * abs(sin(t * 1.3f))), Color.Transparent)
                    ),
                    radius = h * 0.3f, center = Offset(w * 0.3f, h * 0.78f)
                )
            }
            "HUE_CYCLE" -> {
                // 桌面时钟风格：极淡光波，整屏色相由外层 bgHue 循环承担
                val y = h * 0.5f
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color.Transparent, flow.first().copy(alpha = 0.08f), Color.Transparent)
                    ),
                    topLeft = Offset(0f, y - h * 0.15f), size = Size(w, h * 0.3f)
                )
            }
            else -> Unit
        }
    }
}

/** 单段滚动文字：按特效切换样式；V1.6 四种渐变 + 粒子/补间/代码雨统一带阴影 */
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
    // V1.6：渐变/粒子/补间/代码雨主题文字统一加阴影，凸显层次
    val shadow = when (effect) {
        "NEON" -> Shadow(blurRadius = 20f, color = glow)
        "MATRIX" -> Shadow(blurRadius = 14f, color = Color(0xFF39FF14))
        "SHADOW" -> Shadow(blurRadius = 8f, offset = Offset(8f, 8f), color = Color.Black.copy(alpha = 0.85f))
        EFFECT_MATRIX_RAIN -> Shadow(blurRadius = 16f, color = Color(0xFF39FF14).copy(alpha = 0.9f))
        "MATRIX_RAIN_BG" -> Shadow(blurRadius = 16f, color = Color(0xFF00FF41).copy(alpha = 0.9f))
        "AURORA", "NEBULA", "OCEAN", "SUNSET", "PARTICLE", "TWEEN", "NEON_GRID",
        "MESH_GRADIENT", "AURORA_BG", "BUBBLE_BG", "PARTICLES_BG", "FLOW_BG" ->
            Shadow(blurRadius = 14f, offset = Offset(0f, 6f), color = Color.Black.copy(alpha = 0.8f))
        else -> Shadow(blurRadius = 0f)
    }
    val base = TextStyle.Default.copy(
        fontFamily = fontFamily, fontSize = fontSize.sp,
        fontWeight = FontWeight.Bold, shadow = shadow
    )
    val baseStyle = if (brush != null) {
        base.copy(brush = brush)
    } else {
        base.copy(color = if (effect == "MATRIX" || effect == EFFECT_MATRIX_RAIN) Color(0xFF39FF14) else color)
    }
    val noBrushBase = if (brush != null) base.copy(brush = null) else base

    // 自适应描边层：对比色 + 发光阴影模拟描边
    val strokeStyle: TextStyle? = if (contrastColor != null) {
        val contourBase = if (brush != null) noBrushBase else base
        contourBase.copy(
            color = contrastColor,
            shadow = Shadow(color = contrastColor, offset = Offset.Zero, blurRadius = 9f)
        )
    } else null

    when (effect) {
        "BLINK" -> {
            val blink = rememberInfiniteTransition(label = "blink")
            val a by blink.animateFloat(0.3f, 1f, infiniteRepeatable(tween<Float>(700), RepeatMode.Reverse), label = "a")
            ReadableText(text, baseStyle, strokeStyle, plateColor, modifier.alpha(a))
        }
        "MIRROR" -> Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text, style = baseStyle, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
            Text(
                text, style = noBrushBase.copy(color = color.copy(alpha = 0.25f)),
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
        EFFECT_MATRIX_RAIN -> ReadableText(text, baseStyle, strokeStyle, plateColor, modifier)
        "MATRIX" -> ReadableText(
            text, baseStyle, strokeStyle, plateColor,
            modifier.drawWithContent {
                drawContent()
                // 原版数字雨的扫描线属于 MATRIX 主题，V1.6 代码雨 MATRIX_RAIN 已彻底去掉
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
                rotationY = 14f * sin(t).toFloat()
                rotationX = 5f * cos(t).toFloat()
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
        "TWEEN" -> TweenDecoratedText(text, baseStyle, strokeStyle, plateColor, modifier)
        else -> ReadableText(text, baseStyle, strokeStyle, plateColor, modifier)
    }
}

/**
 * 补间动画文字：alpha / scale / rotate / translate 四类补间，
 * 刻意使用四个不同周期与不同缓动，避免"同一个文字颜色/动作变化太小"。
 */
@Composable
private fun TweenDecoratedText(
    text: String, mainStyle: TextStyle, strokeStyle: TextStyle?, plateColor: Color?, modifier: Modifier
) {
    val alphaTr = rememberInfiniteTransition(label = "tweenAlpha")
    val a by alphaTr.animateFloat(
        0.45f, 1f, infiniteRepeatable(tween<Float>(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "ta"
    )
    val scaleTr = rememberInfiniteTransition(label = "tweenScale")
    val s by scaleTr.animateFloat(
        0.86f, 1.14f, infiniteRepeatable(tween<Float>(3100, easing = EaseInOutCubic), RepeatMode.Reverse), label = "ts"
    )
    val rotateTr = rememberInfiniteTransition(label = "tweenRotate")
    val r by rotateTr.animateFloat(
        -8f, 8f, infiniteRepeatable(tween<Float>(4300, easing = EaseInOutSine), RepeatMode.Reverse), label = "tr"
    )
    val txTr = rememberInfiniteTransition(label = "tweenTranslate")
    val tx by txTr.animateFloat(
        -18f, 18f, infiniteRepeatable(tween<Float>(2700, easing = EaseInOutSine), RepeatMode.Reverse), label = "ttx"
    )
    ReadableText(
        text, mainStyle, strokeStyle, plateColor,
        modifier.graphicsLayer {
            alpha = a
            scaleX = s; scaleY = s
            rotationZ = r
            translationX = tx
        }
    )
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
                color = plateColor, topLeft = Offset.Zero, size = size,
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

/** 字幕设置面板 */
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

    suspend fun markCustom() {
        store.setMarqueeTheme("")
        store.setMarqueeColorEnd("")
        store.setMarqueeBgColorEnd("")
        store.setMarqueeTextGradient("")
        store.setMarqueeBgGradient("")
        store.setMarqueeContrastOutline(false)
    }

    val currentThemeIndex by remember(settings.marqueeTheme, settings.marqueeEffect) {
        derivedStateOf {
            val byId = MARQUEE_THEMES.indexOfFirst { it.id == settings.marqueeTheme }
            if (byId >= 0) byId else {
                val byEffect = MARQUEE_THEMES.indexOfFirst { it.effect == settings.marqueeEffect }
                if (byEffect >= 0) byEffect else 0
            }
        }
    }
    LaunchedEffect(currentThemeIndex) { themeListState.animateScrollToItem(currentThemeIndex) }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp).padding(bottom = 24.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("流光字幕设置", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "关闭") }
        }

        Text("预置主题（极光 / 星云 / 碧海 / 余晖 / 代码雨 / 粒子 / 补间）",
            style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
        LazyRow(
            state = themeListState, modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(MARQUEE_THEMES.size, key = { MARQUEE_THEMES[it].id }) { idx ->
                val theme = MARQUEE_THEMES[idx]
                FilterChip(
                    selected = settings.marqueeTheme == theme.id,
                    onClick = { scope.launch { store.applyMarqueeTheme(theme, fontPathFor(theme.fontKeyword)) } },
                    label = { Text(theme.label) }
                )
            }
        }
        Text(
            "套用主题会同时设置文字/背景渐变、字体、特效、位置、速度与字号；列表自动定位当前主题。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp)
        )

        OutlinedTextField(
            value = settings.marqueeText,
            onValueChange = { scope.launch { store.setMarqueeText(it) } },
            label = { Text("字幕文字（支持表情符号）") },
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp), minLines = 2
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
            settings.marqueeSpeed.toFloat(), 10f..300f) { scope.launch { store.setMarqueeSpeed(it.toInt()) } }
        SettingSlider("字号：${settings.marqueeFontSize} sp",
            settings.marqueeFontSize.toFloat(), 16f..120f) { scope.launch { store.setMarqueeFontSize(it.toInt()) } }
        SettingSlider("两遍文字间隔：${settings.marqueeGap} 格",
            settings.marqueeGap.toFloat(), 0f..30f) { scope.launch { store.setMarqueeGap(it.toInt()) } }

        Text("色相渐变周期（V1.6 拆分）", style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 12.dp))
        SettingSlider("文字色相周期：${settings.marqueeTextHuePeriod} ms",
            settings.marqueeTextHuePeriod.toFloat(), 1200f..20000f) {
            scope.launch { store.setMarqueeTextHuePeriod(it.toInt()) }
        }
        SettingSlider("背景色相周期：${settings.marqueeBgHuePeriod} ms",
            settings.marqueeBgHuePeriod.toFloat(), 1200f..20000f) {
            scope.launch { store.setMarqueeBgHuePeriod(it.toInt()) }
        }
        Text("两者默认不同：同一段文字在滚动时会明显变色，而不是几乎不变。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)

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
            OutlinedTextField(
                value = effectLabel(settings.marqueeEffect), onValueChange = {}, readOnly = true,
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

private val POSITIONS = listOf("TOP" to "顶部", "CENTER" to "中部", "BOTTOM" to "底部")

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
                        ).clickable { onPick(hex) }
                )
                Text(name, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private fun parseColor(hex: String, fallback: Color): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)

/**
 * 设计期预览：流光字幕文字特效（纯 UI，不依赖 DataStore/Activity）。
 */
@Preview(name = "流光字幕文字特效", showBackground = true)
@Composable
private fun TickerTextPreview() {
    ShiLiTheme {
        Column(
            Modifier.fillMaxWidth().background(Color(0xFF061426)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val gradient = hueGradient(150f, 4, 30f, 0.85f, 0.95f)
            TickerText(
                text = "时历 · 流光字幕", fontSize = 36, color = Color.White,
                brush = Brush.linearGradient(gradient), fontFamily = FontFamily.Default,
                effect = "AURORA", progress = 0f,
                contrastColor = Color.Black.copy(alpha = 0.55f), plateColor = null
            )
            TickerText(
                text = "NEON GLOW 霓虹", fontSize = 36, color = Color(0xFFFF2BD6),
                brush = null, fontFamily = FontFamily.Default,
                effect = "NEON", progress = 0f
            )
        }
    }
}
