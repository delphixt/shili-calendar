/*
 * MarqueeTickerScreen.kt —— 流光字幕（LED 全屏滚动字幕 / Marquee Ticker）V1.4
 * ============================================================================
 * V1.5 需求1（参考桌面时钟动态渐变）：
 *   - 动态色相流动：色相随时间平滑变化，文字=高饱和鲜艳渐变、背景=互补低饱和浅色渐变，
 *     恒相差 180° 保证任意时刻文字都看得清；每个主题独立色相区间，互不重复。
 *   - 文字颜色渐变随动态色相变化；文字直接显示在背景上（去掉传送带横纹/底板）。
 *   - 极光/星云/流光/余晖改为流动光带；霓虹矩阵改为扩散光晕波纹；代码雨用字母数字且放慢。
 *   - 删除"炸裂冲击""震撼波纹"两个特效。
 * V1.4 保留：多色渐变、自适应描边、预置主题自动定位当前项。
 * V1.3 保留：文字位置、滚动速度、真全屏。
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
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.measureText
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
    "AURORA" to "极光流动（全屏）", "NEBULA" to "星云流动（全屏）",
    "MATRIX_RAIN" to "黑客代码雨（全屏）", "NEON_GRID" to "霓虹矩阵光晕（全屏）"
)
private val POSITIONS = listOf("TOP" to "顶部", "CENTER" to "中部", "BOTTOM" to "底部")

/** 全屏特效：只有这些值才绘制全屏特效层（V1.5 删除 EXPLOSION/SHOCKWAVE，新增 NEON_GRID/HUE_CYCLE） */
private val FULLSCREEN_EFFECTS = setOf(
    "AURORA", "NEBULA", "MATRIX_RAIN", "NEON_GRID", "HUE_CYCLE"
)

/**
 * V1.5 动态色相核心：HSV → Compose Color。
 * 与桌面时钟 AHK 的 HSVToRGB 同原理：色相 h 可取任意实数（内部对 360 取模），
 * s/v 为 0~1。文字用高饱和 s=0.85/v=0.95，背景用互补色相 + 低饱和 s=0.16/v=0.94，
 * 二者恒差 180°，因此无论渐变到哪个颜色，文字与背景都保持高对比、清晰可读。
 */
private fun hsv(h: Float, s: Float, v: Float): Color {
    val hue = ((h % 360f) + 360f) % 360f
    val c = v * s
    val x = c * (1f - kotlin.math.abs((hue / 60f) % 2f - 1f))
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

/** 从当前色相生成 N 个色停的渐变色列表（相邻色停相差 step 度，形成文字/背景的颜色渐变） */
private fun hueGradient(base: Float, count: Int, step: Float, s: Float, v: Float): List<Color> =
    (0 until count).map { i -> hsv(base + i * step, s, v) }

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

    // ---- V1.5 动态色相：色相随时间平滑流动，文字/背景恒差 180°，任意时刻都清晰 ----
    val theme = MARQUEE_THEMES.firstOrNull { it.id == settings.marqueeTheme }
    val dynBase = theme?.hueBase?.takeIf { it >= 0f } ?: hueBaseForEffect(settings.marqueeEffect)
    val dynSpan = if (theme != null && theme.hueBase >= 0f) theme.hueSpan else hueSpanForEffect(settings.marqueeEffect)
    val dynPeriod = if (theme != null && theme.hueBase >= 0f) theme.huePeriod else 10000
    val dynamicEnabled = settings.marqueeEffect in FULLSCREEN_EFFECTS && dynBase >= 0f

    val hueTransition = rememberInfiniteTransition(label = "hue-$dynBase-$dynSpan-$dynPeriod")
    val huePhase by hueTransition.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween<Float>(dynPeriod, easing = LinearEasing), RepeatMode.Reverse),
        label = "huePhase"
    )
    // span>=360 为全色相循环（桌面时钟原版风格）；否则在 base±span 区间来回流动（各主题互不重复）
    val currentHue = if (dynSpan >= 360f) huePhase * 360f else dynBase + dynSpan * (huePhase * 2f - 1f)

    val textColor = parseColor(settings.marqueeColor, Color(0xFF4FC3F7))
    val bgColor = parseColor(settings.marqueeBgColor, Color(0xFF0B1020))
    // 动态渐变优先：文字=高饱和鲜艳渐变，背景=互补色+低饱和+高明度（浅色）渐变
    val textBrush = when {
        dynamicEnabled -> Brush.linearGradient(hueGradient(currentHue, 4, 30f, 0.85f, 0.95f))
        parseGradient(settings.marqueeTextGradient).isNotEmpty() ->
            Brush.linearGradient(parseGradient(settings.marqueeTextGradient))
        settings.marqueeColorEnd.isNotBlank() ->
            Brush.linearGradient(listOf(textColor, parseColor(settings.marqueeColorEnd, textColor)))
        else -> null
    }
    val bgBrush = when {
        dynamicEnabled -> Brush.linearGradient(
            hueGradient(currentHue + 180f, 4, 24f, 0.16f, 0.94f)
        )
        parseGradient(settings.marqueeBgGradient).isNotEmpty() ->
            Brush.linearGradient(parseGradient(settings.marqueeBgGradient))
        settings.marqueeBgColorEnd.isNotBlank() ->
            Brush.linearGradient(listOf(bgColor, parseColor(settings.marqueeBgColorEnd, bgColor)))
        else -> null
    }
    val fontFamily = remember(settings.marqueeFontPath) { fontFamilyOf(settings.marqueeFontPath) }

    // V1.5：动态特效下背景是浅色互补色，文字直接显示在背景上（无底板），用深色描边增强对比；
    // 非动态主题仍按背景亮度自适应选描边/底板颜色
    val bgBrightness = if (dynamicEnabled) 0.94f else run {
        val colors = if (settings.marqueeBgGradient.isNotBlank()) {
            settings.marqueeBgGradient.split("|").filter { it.isNotBlank() }
        } else {
            listOf(settings.marqueeBgColor, settings.marqueeBgColorEnd).filter { it.isNotBlank() }
        }
        if (colors.isEmpty()) 0f else colors.map(::luminance).average().toFloat()
    }
    val isLightBg = bgBrightness > 0.5f
    val outlineColor = if (isLightBg) Color.Black.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.9f)
    // V1.5：动态特效不画"传送带"底板，文字直接显示在流动背景上
    val plateColor = if (dynamicEnabled) null
                     else if (isLightBg) Color.White.copy(alpha = 0.38f) else Color.Black.copy(alpha = 0.38f)
    val useContrast = settings.marqueeContrastOutline
    // 动态特效强制开启自适应描边（浅色背景 + 深色描边=始终可读），不受手动开关影响
    val useContrastFinal = dynamicEnabled || useContrast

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
        // V1.5：全屏特效层（在文字下方）。动态主题传入当前色相，光带/光晕颜色也随之流动
        if (settings.marqueeEffect in FULLSCREEN_EFFECTS) {
            FullscreenEffect(
                effect = settings.marqueeEffect,
                progress = fx,
                accent = textColor,
                hue = if (dynamicEnabled) currentHue else -1f,
                textGradient = if (dynamicEnabled) hueGradient(currentHue, 6, 45f, 0.9f, 0.98f) else emptyList(),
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
 * V1.5 需求1：全屏特效层（Canvas 绘制，全部使用稳定 API）。
 * 设计原则：背景层是"互补浅色渐变"（由外层 Box 的 bgBrush 绘制），本层只叠加动感纹理，
 * 且纹理颜色随 hue 流动、透明度较低（≤0.22），绝不压过文字，保证对比清晰。
 *   - 极光/星云/流光/余晖：斜向"流动光带"，颜色随 hue 渐变、位置随 progress 平移，
 *     四个主题用不同的方向/相位/条数，观感互不重复（不再是几个晃动的圆）。
 *   - 霓虹矩阵：多层扩散光晕波纹（粗细渐变 + 透明度衰减 + 光核辉光），不再只是变大的圆圈。
 *   - 代码雨：用字母/数字字符绘制的"雨滴"，速度放慢（每列下落一轮 8s），无小方块。
 *   - HUE_CYCLE：桌面时钟风格——整屏色相随时间循环， texture 只做极淡的横向光波。
 * @param hue 当前色相（-1 表示非动态主题）
 * @param textGradient 文字渐变色（动态时用于光带/光晕取色，保证文字与特效同色系）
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
            "AURORA", "NEBULA", "HUE_CYCLE" -> {
                // 流动光带：多条斜向渐变色带，随 progress 缓慢平移，颜色取自动态色相渐变
                val bandCount = when (effect) {
                    "AURORA" -> 6
                    "NEBULA" -> 5
                    else -> 4
                }
                val reverse = effect == "NEBULA"   // 星云反向流动，区别于极光
                val slant = if (effect == "HUE_CYCLE") 0f else h * 0.35f
                for (i in 0 until bandCount) {
                    val phase = (progress + i / bandCount.toFloat()) % 1f
                    val t = if (reverse) 1f - phase else phase
                    val x = t * (w + slant) - slant
                    val c = flow[i % flow.size]
                    drawRect(
                        brush = Brush.verticalGradient(
                            listOf(Color.Transparent, c.copy(alpha = 0.20f), Color.Transparent)
                        ),
                        topLeft = Offset(x, 0f),
                        size = Size(w * 0.22f, h)
                    )
                }
            }
            "NEON_GRID" -> {
                // 扩散光晕波纹：从中心发出的多层同心波纹，每层由"内亮外淡"的多道细环组成 + 中心光核
                val cx = w * 0.5f
                val cy = h * 0.5f
                val rings = 4
                for (i in 0 until rings) {
                    val pr = (progress + i / rings.toFloat()) % 1f
                    val radius = pr * w * 0.62f
                    val c = flow[i % flow.size]
                    val ringAlpha = 0.32f * (1f - pr)
                    // 多道细环叠出柔光晕（而非单一描边圆）
                    for (k in 0..4) {
                        drawCircle(
                            color = c.copy(alpha = ringAlpha * (1f - k / 5f) * 0.4f),
                            radius = radius + k * 5f,
                            center = Offset(cx, cy),
                            style = CanvasStroke(width = (7 - k).toFloat().coerceAtLeast(1f))
                        )
                    }
                }
                // 中心光核辉光
                for (k in 8 downTo 1) {
                    drawCircle(
                        color = flow.first().copy(alpha = 0.05f),
                        radius = w * 0.04f * k,
                        center = Offset(cx, cy)
                    )
                }
            }
            "MATRIX_RAIN" -> {
                // 字母数字雨：用字符绘制雨滴（不再用小方块）；每列下落一轮 8s，速度放慢
                val chars = "01ABCDEF#$%<>{}アイウエオカキクケコ"
                val colW = 26f
                val cols = (w / colW).toInt().coerceAtLeast(1)
                for (c in 0 until cols) {
                    val seed = (c * 37) % 17
                    // progress 4s 一轮 * 2 圈 ≈ 8s 下落一次，明显放慢
                    val pr = ((progress * 0.5f + seed / 17f) % 1f)
                    val headY = pr * (h + 160f) - 80f
                    val trail = 7
                    for (k in 0 until trail) {
                        val yy = headY - k * 24f
                        if (yy in -24f..h) {
                            val ch = chars[(seed + k * 3 + c) % chars.length].toString()
                            val alpha = 0.65f * (1f - k / trail.toFloat())
                            val col = if (k == 0) Color(0xFFD8FFD0) else Color(0xFF39FF14)
                            // 颜色写入 TextStyle，用最稳妥的两参数 drawText 重载
                            val charStyle = TextStyle(
                                color = col.copy(alpha = alpha),
                                fontSize = 20.sp, fontFamily = FontFamily.Monospace
                            )
                            drawText(
                                measurer.measureText(ch, style = charStyle),
                                topLeft = Offset(c * colW, yy)
                            )
                        }
                    }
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

    // 自适应描边层：用对比色 + 自身发光阴影模拟描边（Shadow 已验证可用，避免依赖会随版本变动的 Stroke 类）
    // 叠加半透明底板，保证任意渐变底色下文字都清晰可读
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
        // V1.5：代码雨文字直接显示在背景上，去掉"传送带"横纹底纹
        "MATRIX_RAIN" -> ReadableText(text, baseStyle, strokeStyle, plateColor, modifier)
        "MATRIX" -> ReadableText(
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
        Text("预置主题（动态渐变 / 极光 / 星云 / 代码雨 / 霓虹矩阵）",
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

/**
 * 设计期预览：流光字幕文字特效（纯 UI，不依赖 DataStore/Activity）。
 * 展示动态渐变文字 + 霓虹发光/描边两种样式。修改字号/颜色/字体请改 TickerText 的 TextStyle。
 */
@Preview(name = "流光字幕文字特效", showBackground = true)
@Composable
private fun TickerTextPreview() {
    ShiLiTheme {
        Column(
            Modifier.fillMaxWidth().background(Color(0xFF061426)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 动态色相渐变文字（模拟 AHK 桌面时钟风格）
            val gradient = hueGradient(150f, 4, 30f, 0.85f, 0.95f)
            TickerText(
                text = "时历 · 流光字幕", fontSize = 36, color = Color.White,
                brush = Brush.linearGradient(gradient), fontFamily = FontFamily.Default,
                effect = "NORMAL", progress = 0f,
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
