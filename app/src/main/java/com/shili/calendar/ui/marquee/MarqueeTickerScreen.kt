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
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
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
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.Stroke as CanvasStroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.withFrameNanos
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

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
    "MATRIX_RAIN" to "黑客代码雨（全屏）",
    // V2.8：矩阵雨背景前移到黑客代码雨之后、粒子星爆之前
    "MATRIX_RAIN_BG" to "矩阵雨背景（全屏）",
    "PARTICLE" to "粒子星爆（全屏）", "TWEEN" to "补间律动（全屏）",
    // V1.7 新增 6 个参考 yuemiu 组件的全屏背景特效
    "MESH_GRADIENT" to "动态网格渐变（全屏）", "AURORA_BG" to "极光背景（全屏）",
    "BUBBLE_BG" to "气泡背景（全屏）", "PARTICLES_BG" to "Canvas 粒子（全屏）",
    "FLOW_BG" to "渐变流动背景（全屏）",
    // V1.8 新增 3 个文字特效（文字本身即主角，背景为动态色相呼吸灯）
    "TEXT_3D" to "3D 立体文字 + 呼吸灯（全屏）",
    "TYPEWRITER" to "打字机文字 + 呼吸（全屏）",
    "TIME_BG" to "当前时间背景（全屏）",
    // V1.9 新增：时间作为背景水印 + 呼吸版
    "TIME_BG_BREATH" to "呼吸时间背景（全屏）",
    // V2.1 新增：烟花绽放（一个接一个，间隔不固定）
    "FIREWORK" to "烟花绽放（全屏）",
    // V2.8 新增：数学公式飘动 / LED 点阵屏
    "MATH_DRIFT" to "数学公式飘动（全屏）",
    "LED_DISPLAY" to "LED 点阵屏（全屏）",
    // V3.2 新增：四段式文字动画（中心逐字闪现 → 留白 → 四周飞入汇聚 → 弹性律动）
    "CINEMATIC_ASSEMBLE" to "逐字闪现·飞入汇聚（全屏）"
)

/** 需要全屏特效层的效果（V2.8 追加数学公式飘动；LED 点阵屏走固定暖色梯度，不在此集合） */
private val FULLSCREEN_EFFECTS = setOf(
    "AURORA", "NEBULA", "OCEAN", "SUNSET", "MATRIX_RAIN", "NEON_GRID", "PARTICLE", "TWEEN", "HUE_CYCLE",
    "MESH_GRADIENT", "AURORA_BG", "BUBBLE_BG", "PARTICLES_BG", "FLOW_BG", "MATRIX_RAIN_BG",
    "TEXT_3D", "TYPEWRITER", "TIME_BG", "TIME_BG_BREATH", "FIREWORK", "MATH_DRIFT"
)
/** 四种渐变背景 + 粒子/补间/代码雨 + V1.7 六个 + V1.8 三个 + V1.9 呼吸时间 + V2.1 烟花 + V2.8 两个：文字强制带阴影 */
private val SHADOW_EFFECTS = setOf(
    "AURORA", "NEBULA", "OCEAN", "SUNSET", "PARTICLE", "TWEEN", "MATRIX_RAIN", "NEON_GRID",
    "MESH_GRADIENT", "AURORA_BG", "BUBBLE_BG", "PARTICLES_BG", "FLOW_BG", "MATRIX_RAIN_BG",
    "TEXT_3D", "TYPEWRITER", "TIME_BG", "TIME_BG_BREATH", "FIREWORK", "MATH_DRIFT", "LED_DISPLAY"
)
/**
 * V1.8 矩阵雨背景：用户指定字符集（去掉 I/L/O/U/V/W 等易混淆字符与全部日文假名）。
 * 字符一旦在格子中出现就固定不变，只做原位置淡出——因此不需要频繁换字符。
 */
private const val MATRIX_CHARS = "0123456789ABCDEFGHJKMNPQRSTXYZ\$#@%&*"
/** 代码雨专用：背景纯黑，绝不使用互补浅色 */
private const val EFFECT_MATRIX_RAIN = "MATRIX_RAIN"

/**
 * V2.1 集中调参表（详见 docs/20-V2.1参数修改指南.md）
 * 所有界面特效参数集中在此，改数值即可调效果，无需翻找 Canvas 内部逻辑。
 */
private object FxTuning {
    // ---- 黑客代码雨 MATRIX_RAIN ----
    const val CODE_RAIN_PERIOD_MS = 12000      // 下落周期 ms：越大越慢
    const val CODE_RAIN_FONT_SP = 18f          // 字符大小 sp
    const val CODE_RAIN_COL_GAP = 1.5f         // 列间距＝实测字宽×此倍数
    const val CODE_RAIN_ROW_GAP = 1.35f        // 行间距＝实测字高×此倍数
    const val CODE_RAIN_TRAIL = 12             // 单列拖尾字符数

    // ---- 粒子星爆 PARTICLE ----
    const val PARTICLE_BURST_SPREAD = 0.62f    // 爆炸最大范围（屏幕短边比例）
    const val PARTICLE_COUNT = 110             // 粒子数

    // ---- Canvas 粒子 PARTICLES_BG ----
    const val CANVAS_PARTICLE_COUNT = 64       // 粒子数量
    const val CANVAS_PARTICLE_LINK_RATIO = 0.30f // 连线距离＝短边×此比例
    const val CANVAS_PARTICLE_PERIOD_MS = 36000  // 往返周期 ms：越大越慢（V2.2 再放慢）

    // ---- 矩阵雨背景 MATRIX_RAIN_BG（V2.8：字号 20，横/纵间距由实测字宽/字高派生，纵向略小）----
    const val MATRIX_FPS = 12f                 // 下落速度（每秒推进行数基准）
    const val MATRIX_FONT_SP = 20f             // 字符大小 sp
    const val MATRIX_COL_GAP = 1.50f           // 横向字符间距＝实测字宽×此倍数
    const val MATRIX_ROW_GAP = 1.05f           // 纵向字符间距＝实测字高×此倍数（比横向略小）
    const val MATRIX_TRAIL_LEN = 16            // 拖尾长度（格数）
    const val MATRIX_SPEED_BASE = 0.22f        // 每列速度基准（行/帧）
    const val MATRIX_SPEED_STEP = 0.045f       // 每列速度差

    // ---- 数学公式飘动 MATH_DRIFT（V3.4：48 条公式 + 随机倾角 ±15°~90°）----
    const val MATH_BASE_SP = 19f               // 公式基准字号 sp（再乘以 0.78~1.20 实现微放大）
    const val MATH_ANGLE_MIN_DEG = 15f         // 随机倾角绝对值下限（避开 0° 近似水平）
    const val MATH_ANGLE_MAX_DEG = 90f         // 随机倾角绝对值上限：角度落在 0~90° 或 -90~0°

    // ---- LED 点阵屏 LED_DISPLAY（V3.1：超采样 + 硬阈值二值化，解决字形模糊）----
    const val LED_DOT_STEP_DP = 9f             // 背景灯珠栅格间距 dp（保持不变）
    const val LED_GLYPH_MIN_ROWS = 18f         // 单个汉字至少 18 行点阵（V3.0 仅 8 行，汉字糊成一团）
    const val LED_SUPERSAMPLE = 3              // 栅格化超采样倍数：按面积平均后二值化，消除抗锯齿灰边
    const val LED_PIXEL_BLOCK_RATIO = 0.88f    // 点亮像素块占单元格比例（留出发光间隙）
    const val LED_PIXEL_MIN_ALPHA = 0.45f      // 单元格平均覆盖率阈值：>= 则整格点亮，否则全灭

    // ---- 逐字闪现·飞入汇聚 CINEMATIC_ASSEMBLE（V3.2 四段式时序）----
    const val CINE_A_CHAR_MS = 240f            // 阶段 A：单字出现→停留→消失总时长 ms
    const val CINE_A_GAP_MS = 60f              // 阶段 A：字间隔 ms（前字完全消失后再出下一个）
    const val CINE_A_MAX_CHARS = 24            // 阶段 A：最多取前 24 字，长句不拖沓
    const val CINE_B_BLANK_MS = 420f           // 阶段 B：清空留白 ms
    const val CINE_C_STAGGER_MS = 52f          // 阶段 C：逐字飞入错峰 ms
    const val CINE_C_FLIGHT_MS = 820f          // 阶段 C：单字飞行时长 ms（cubic-bezier/easeOutBack）
    const val CINE_C_TRAIL_STEPS = 3           // 阶段 C：运动拖影残像层数
    const val CINE_C_MAX_ROT_DEG = 26f         // 阶段 C：起点最大随机旋转角度
    const val CINE_D_LINE_STAGGER_MS = 150f    // 阶段 D1：逐行弹性回弹错峰 ms（单行跳过）
    const val CINE_D_LINE_BOUNCE_MS = 520f     // 阶段 D1：单行回弹时长 ms
    const val CINE_D_GROUP_MS = 950f           // 阶段 D2：整体弹性补间缩放/呼吸时长 ms
    const val CINE_HOLD_MS = 2400f             // 落位静止展示时长 ms（之后无缝循环）

    // ---- 3D 立体文字 TEXT_3D ----
    const val TEXT_3D_LAYERS = 14              // 立体深度（堆叠层数，V2.2 强化厚度）
    const val TEXT_3D_STEP_DP = 2.2f           // 每层偏移 dp（立体强度，V2.2 加大）
    const val TEXT_3D_TILT_DEG = 24f           // 倾斜角度（透视更明显）

    // ---- 打字机文字 TYPEWRITER ----
    const val TYPEWRITER_CHAR_DELAY_MS = 160L  // 文字速度（每字毫秒，V2.2 放慢）
    const val TYPEWRITER_CARET_RATIO = 0.72f   // 光标宽度（字号倍率）
    const val TYPEWRITER_CARET_ALPHA = 0.92f   // 光标颜色透明度（颜色随字幕色）
    const val TYPEWRITER_CARET_BLINK_MS = 500L // 光标闪烁周期

    // ---- 呼吸时间背景 TIME_BG_BREATH ----
    const val BREATH_PERIOD_MS = 6000          // 呼吸频率：一轮 6 秒（舒适呼吸节奏）
    const val BREATH_HUE_COOL = 196f           // 呼吸颜色·冷（青蓝）
    const val BREATH_HUE_WARM = 286f           // 呼吸颜色·暖（紫罗兰）
    const val BREATH_GLOW_MIN = 0.10f          // 呼吸强度下限（光晕 alpha）
    const val BREATH_GLOW_MAX = 0.58f          // 呼吸强度上限
    const val BREATH_WASH_MAX = 0.22f          // 整屏色相 wash 上限
    const val BREATH_WM_ALPHA_MIN = 0.46f      // 水印透明度下限
    const val BREATH_WM_ALPHA_MAX = 0.96f      // 水印透明度上限
    const val BREATH_SHADOW_MAX = 20f          // 水印发光最大模糊半径

    // ---- 补间律动 TWEEN ----
    const val TWEEN_MORPH_PERIOD_MS = 4200     // 不规则→规则聚合周期
    const val TWEEN_SHAPE_COUNT = 8            // 不规则图形数量
    const val TWEEN_ROTATE_PERIOD_MS = 60000   // 阵型缓慢旋转周期（参考 anim_rotate.xml）

    // ---- 烟花 FIREWORK ----
    const val FIREWORK_GRAVITY = 520f          // 重力加速度（屏幕短边=900 基准）
    const val FIREWORK_MIN_GAP_SEC = 0.65f     // 最小发射间隔（秒）
    const val FIREWORK_RAND_GAP_SEC = 1.65f    // 附加随机间隔（秒）
    const val FIREWORK_MAX_PARTICLES = 700     // 同时在场粒子上限（防止低端机卡顿）
}

/** 时间水印三行配置：text=实时文本，ref=定宽参考串（保证数字变化时槽位不抖动） */
private data class TimeLine(
    val text: String, val ref: String, val spBase: Float, val calm: Color, val vivid: Color
)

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
    // V3.3：右上角「↻ 重播」按钮暂不需要，相关代码注释保留供后续启用。
    // 恢复方式：取消下方三处注释（本状态、CinematicAssembleText 的 replayToken 实参、重播 TextButton），
    // 并把设置按钮的 padding 改回 top = 52.dp 避免与重播按钮重叠。
    // var assembleReplay by remember { mutableIntStateOf(0) }
    // V2.4 需求2：字幕页上滑打开字幕设置（下滑呼出顶部按钮），阈值按屏幕密度换算
    val swipeThresholdPx = 90f * LocalDensity.current.density
    val swipeAccum = remember { mutableFloatStateOf(0f) }

    // 真全屏（刘海/状态栏/导航栏），退出自动恢复
    val view = LocalView.current
    val activity = view.context as? Activity
    DisposableEffect(settings.marqueeFullscreen, activity) {
        val window = activity?.window
        if (window != null) {
            // V2.2 需求2：字幕界面常亮不熄屏。进入字幕页申请 FLAG_KEEP_SCREEN_ON，
            // 离开（或 Compose 预览销毁）时立即释放，避免影响其他页面耗电。
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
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
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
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
    // V2.5 需求2：黑客帝国 / 黑客代码雨 / 矩阵雨背景完全还原到 V2.3 原始色域与渲染，
    // 不再叠加 V2.4 的宽色域高亮与压暗背景处理。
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

    // V1.9 重做时间背景：日期时间星期作为「背景水印」大字，用户字幕文字在其上层滚动。
    // 每秒刷新一次，精确到时分秒；位置/颜色固定不随特效变化。
    // 仅 TIME_BG / TIME_BG_BREATH 两个特效启用，其余特效行为完全不变。
    var nowText by remember { mutableStateOf("") }
    val isTimeEffect = settings.marqueeEffect == "TIME_BG" || settings.marqueeEffect == "TIME_BG_BREATH"
    LaunchedEffect(isTimeEffect) {
        if (isTimeEffect) {
            val weekdays = arrayOf("一", "二", "三", "四", "五", "六", "日")
            while (isActive) {
                val n = java.time.LocalDateTime.now()
                nowText = "${n.year}年${n.monthValue}月${n.dayOfMonth}日 " +
                    "星期${weekdays[n.dayOfWeek.value - 1]} " +
                    "${n.hour.toString().padStart(2, '0')}:${n.minute.toString().padStart(2, '0')}:${n.second.toString().padStart(2, '0')}"
                delay(1000)
            }
        }
    }
    // 时间特效滚动文字仍是用户字幕；时间水印由背景层绘制（见 BackdropLayer）
    val displayText = settings.marqueeText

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
    val plateColor = if (dynamicEnabled || isMatrixRain || settings.marqueeEffect == "LED_DISPLAY") null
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
    // V2.3 需求7：静态显示全部文字时停止滚动动画，省电且避免文字被裁切
    LaunchedEffect(duration, settings.marqueeStatic) {
        if (settings.marqueeStatic) return@LaunchedEffect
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
            .pointerInput(showSettings, swipeThresholdPx) {
                if (showSettings) return@pointerInput
                detectVerticalDragGestures(
                    onDragStart = { swipeAccum.floatValue = 0f },
                    onVerticalDrag = { change, dragAmount ->
                        swipeAccum.floatValue += dragAmount
                        when {
                            swipeAccum.floatValue <= -swipeThresholdPx -> {
                                change.consume()
                                swipeAccum.floatValue = 0f
                                showSettings = true
                            }
                            swipeAccum.floatValue >= swipeThresholdPx -> {
                                change.consume()
                                swipeAccum.floatValue = 0f
                                chromeVisible = true
                            }
                        }
                    }
                )
            }
            .then(if (bgBrush != null) Modifier.background(bgBrush) else Modifier.background(bgColor))
            .clickable { chromeVisible = !chromeVisible }
    ) {
        // ---- 背景层：四种渐变方式完全不同，无条状传送带 ----
        BackdropLayer(
            effect = settings.marqueeEffect,
            hue = bgHue,
            progress = fx,
            textColors = hueGradient(textHue, 6, 45f, 0.9f, 0.98f),
            nowText = nowText,
            modifier = Modifier.matchParentSize()
        )

        // ---- V2.1 烟花层：独立有状态物理引擎，一个接一个、间隔不固定 ----
        if (settings.marqueeEffect == "FIREWORK") {
            FireworksOverlay(Modifier.matchParentSize())
        }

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
            // V1.9：打字机特效脱离滚动 Row——固定位置、可换行、系统纯文字+自绘方块光标。
            // 旧实现把文字放进三重滚动副本里，光标后面会跟着下一段文字且位置不停滚动；
            // 独立渲染后：光标后面没有文字、位置固定、超长自动换行。其余特效一律不变。
            if (settings.marqueeEffect == "TYPEWRITER") {
                TypewriterText(
                    text = settings.marqueeText,
                    fontSize = settings.marqueeFontSize,
                    color = textColor,
                    fontFamily = fontFamily,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
            } else if (settings.marqueeEffect == "CINEMATIC_ASSEMBLE") {
                // V3.2：四段式独立渲染（中心逐字闪现 → 留白 → 四周飞入汇聚 → 弹性律动）
                CinematicAssembleText(
                    text = displayText,
                    fontSize = settings.marqueeFontSize,
                    color = textColor,
                    brush = textBrush,
                    fontFamily = fontFamily,
                    glowHue = bgHue,
                    // replayToken = assembleReplay, // V3.3：重播入口已停用，详见文件顶部注释
                    modifier = Modifier.fillMaxSize()
                )
            } else if (settings.marqueeStatic) {
                // V2.3 需求7：不滚动，完整显示全部文字（支持自动换行，保留当前特效的配色/渐变/描边）
                TickerText(
                    displayText, settings.marqueeFontSize, textColor, textBrush, fontFamily,
                    settings.marqueeEffect, p,
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    if (useContrastFinal) outlineColor else null,
                    if (useContrastFinal) plateColor else null,
                    static = true
                )
            } else {
                Row(
                    modifier = Modifier
                        .wrapContentWidth(unbounded = true, align = Alignment.Start)
                        .graphicsLayer { translationX = -p * cyclePx },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TickerText(
                        displayText, settings.marqueeFontSize, textColor, textBrush, fontFamily,
                        settings.marqueeEffect, p, Modifier.onSizeChanged { segmentWidth = it.width },
                        if (useContrastFinal) outlineColor else null,
                        if (useContrastFinal) plateColor else null
                    )
                    Spacer(Modifier.width(gapDp))
                    TickerText(
                        displayText, settings.marqueeFontSize, textColor, textBrush, fontFamily,
                        settings.marqueeEffect, p, Modifier,
                        if (useContrastFinal) outlineColor else null,
                        if (useContrastFinal) plateColor else null
                    )
                    Spacer(Modifier.width(gapDp))
                    TickerText(
                        displayText, settings.marqueeFontSize, textColor, textBrush, fontFamily,
                        settings.marqueeEffect, p, Modifier,
                        if (useContrastFinal) outlineColor else null,
                        if (useContrastFinal) plateColor else null
                    )
                    Spacer(Modifier.width(gapDp))
                }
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
            // V3.3：暂不需要「↻ 重播」按钮，代码注释保留以便日后恢复。
            // if (settings.marqueeEffect == "CINEMATIC_ASSEMBLE") {
            //     TextButton(
            //         onClick = { assembleReplay++ },
            //         modifier = Modifier.align(Alignment.TopEnd).padding(horizontal = 12.dp, vertical = 6.dp)
            //             .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(50))
            //     ) { Text("↻ 重播", color = Color.White, fontSize = 13.sp) }
            // }
            IconButton(
                onClick = { showSettings = true },
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
                    .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(50))
            ) { Icon(Icons.Filled.Settings, "字幕设置", tint = Color.White) }
            Text(
                "点击隐藏/显示界面 · 上滑打开设置" +
                    if (settings.marqueeSwipeTheme) " · 左右滑切换主题" else " · 左右滑切换页面",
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
    nowText: String = "",
    modifier: Modifier = Modifier
) {
    // V1.7：慢速相位（12s 循环）供气泡/粒子/网格/流动/矩阵雨使用，与文字滚动周期解耦
    val slowTransition = rememberInfiniteTransition(label = "backdropSlow")
    val slow by slowTransition.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween<Float>(12000, easing = LinearEasing), RepeatMode.Restart),
        label = "backdropSlowPhase"
    )
    // V2.0：Canvas 粒子专用 20s 慢相位——原 12s 相位下粒子来回飞过快、连线看不清。
    val particleTransition = rememberInfiniteTransition(label = "particleSlow")
    val particlePhase by particleTransition.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween<Float>(FxTuning.CANVAS_PARTICLE_PERIOD_MS, easing = LinearEasing), RepeatMode.Restart),
        label = "particleSlowPhase"
    )
    // V2.1：呼吸时间背景专用 6s 呼吸相位（独立于 12s 慢相位，与人的舒适呼吸节奏一致）
    val breathTransition = rememberInfiniteTransition(label = "timeBreath")
    val breathPhase by breathTransition.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween<Float>(FxTuning.BREATH_PERIOD_MS, easing = LinearEasing), RepeatMode.Restart),
        label = "timeBreathPhase"
    )
    // V1.8：矩阵雨背景改为独立的有状态组件（字符固定 + 原位淡出 + 下方出新字符），
    // 不再与其他背景共用无状态 Canvas——否则每帧重算字符必然闪烁。
    if (effect == "MATRIX_RAIN_BG") {
        MatrixRainBackground(modifier)
        return
    }
    // V2.8：数学公式由远及近、微放大、飘动背景（独立有状态组件，与文字渐变层解耦）
    if (effect == "MATH_DRIFT") {
        MathDriftBackground(slow, hue, modifier)
        return
    }
    // V3.2：四段式文字动画专用「全色域柔和极光渐变」背景（深空底 + 四角漂移色团）
    if (effect == "CINEMATIC_ASSEMBLE") {
        CinematicGradientBackground(hue, slow, modifier)
        return
    }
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
                    // V2.2 无缝闭环：所有三角波频率必须为整数（1/2），progress 0→1 时首尾完全重合
                    val cx = (px + 0.13f * sin(t + i * 1.3f)) * w
                    val cy = (py + 0.11f * cos(t * 2f + i * 0.9f)) * h
                    val radius = rr * maxOf(w, h) * (1f + 0.12f * sin(t + i))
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
                    // V2.2 无缝闭环：0.9 / 0.7 等非整数频率会在 slow=1→0 时跳变，统一改为整数 1/2
                    val cx = (a[0] + 0.10f * sin(t + i * 1.1f)) * w
                    val cy = (a[1] + 0.09f * cos(t * 2f + i * 0.8f)) * h
                    val rr = a[2] * maxOf(w, h) * (1f + 0.16f * sin(t + i))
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
                // V1.9 重做：与「极光全色域 AURORA」同类画法——圆形光斑 + 多色停平滑衰减到透明
                // + screen 叠加。光斑改小（半径 0.42~0.55×最大边，旧版 0.95/1.0 过大）、
                // 边缘完全透明无硬边、层间大面积重叠自然融合，不再像"两个有边界的形状交叉"。
                // 无缝循环：所有漂移频率取整数倍(k=1/2/3)，slow 0→1 时 t=0→2π，
                // sin(t*k)/cos(t*k) 首尾相等，周期切换不再跳变。
                drawRect(brush = Brush.radialGradient(
                    listOf(Color(0xFF0C1330), Color(0xFF05060F)),
                    center = Offset(w * 0.5f, 0f), radius = maxOf(w, h) * 1.25f
                ), size = size)
                val t = slow * 6.283185f
                // 每项：px, py, 半径系数, 整数频率 k, 相位
                val auroraSpots = listOf(
                    floatArrayOf(0.22f, 0.20f, 0.52f, 1f, 0.0f),
                    floatArrayOf(0.78f, 0.16f, 0.46f, 2f, 1.1f),
                    floatArrayOf(0.18f, 0.72f, 0.55f, 2f, 2.3f),
                    floatArrayOf(0.82f, 0.70f, 0.44f, 3f, 0.7f),
                    floatArrayOf(0.50f, 0.44f, 0.42f, 1f, 2.6f)
                )
                val auroraColors = listOf(
                    Color(0xFF4F6EF7), Color(0xFF22D3EE), Color(0xFFA855F7),
                    Color(0xFFF472B6), Color(0xFF34D399)
                )
                auroraSpots.forEachIndexed { i, a ->
                    val c = auroraColors[i % auroraColors.size]
                    val ph = t * a[3] + a[4]
                    val cx = (a[0] + 0.15f * sin(ph)) * w
                    val cy = (a[1] + 0.13f * cos(ph)) * h
                    val r = a[2] * maxOf(w, h) * (1f + 0.10f * sin(ph))
                    // 6 色停平滑衰减：中心→逐级降低→完全透明，模拟 blur(72px) 的朦胧边缘
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(
                                c.copy(alpha = 0.50f), c.copy(alpha = 0.38f),
                                c.copy(alpha = 0.26f), c.copy(alpha = 0.15f),
                                c.copy(alpha = 0.06f), Color.Transparent
                            ),
                            center = Offset(cx, cy), radius = r
                        ),
                        radius = r, center = Offset(cx, cy), blendMode = BlendMode.Screen
                    )
                }
                // 整体柔光罩：一层超大范围低透明渐晕，把 5 层光斑进一步"糊"在一起（稳态，无相位）
                drawRect(
                    brush = Brush.radialGradient(
                        listOf(Color(0x084F6EF7), Color(0x04A855F7), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.45f), radius = maxOf(w, h)
                    ),
                    size = size, blendMode = BlendMode.Screen
                )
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
                    // V2.2 需求6 循环跳变根因：旧 speed=0.30..1.00 非整数，slow 0→1 时
                    // (speed + s[1]) % 1 ≠ s[1]，整屏气泡瞬间重排。改为整数周期 1/2/3 后
                    // (cycles + s[1]) % 1 == s[1]，且气泡在屏幕外的上/下边缘完成回绕，完全闭合。
                    val cycles = 1 + (i % 3)
                    val travel = ((slow * cycles + s[1]) % 1f) * (h + 2 * r)
                    val cy = h + r - travel
                    val wobble = sin(slow * 6.283f * 2f + s[0] * 6.283f) * (10f + s[0] * 22f)
                    val cx = s[0] * w + wobble
                    drawCircle(Color(0x148CBEFF), radius = r, center = Offset(cx, cy))
                    drawCircle(Color(0x80AAD2FF), radius = r, center = Offset(cx, cy), style = CanvasStroke(width = 1.2f))
                    drawCircle(Color(0xB3FFFFFF), radius = r * 0.18f, center = Offset(cx - r * 0.35f, cy - r * 0.35f))
                }
            }
            "PARTICLES_BG" -> {
                // V1.8 修正：粒子改为"随机分布 + 各自独立 vx/vy 双向飘动 + 边界反弹"，
                // Position 完全打散不再规则网格，连线阈值加大→横向/纵向/四周都能连成一团。
                // 参考 canvas-particles：count/dist/vx,vy 参数同源。
                drawRect(Color(0xFF0F1117), size = size)
                val count = FxTuning.CANVAS_PARTICLE_COUNT
                // V2.0：连线阈值按屏幕尺寸取（旧写死 150px，真机上粒子稀疏、连线看不见）
                val dist = minOf(w, h) * FxTuning.CANVAS_PARTICLE_LINK_RATIO
                // 每粒独立伪随机初始位置与速度（含正负方向），用 seeds 做稳定哈希
                val particles = (0 until count).map { i ->
                    val s = seeds[i % seeds.size]
                    // 位置：x/y 用不同哈希分量打散，避免规则行列
                    val px = ((s[0] * 7 + s[2] * 3) % 1f) * w
                    val py = ((s[1] * 5 + s[3] * 11) % 1f) * h
                    // V2.0：改用 20s 慢相位；整数周期(1/2)保证首尾闭合，来回反弹不跳变。
                    val cx = 1 + (i % 2)
                    val cy = 1 + ((i / 3) % 2)
                    fun bounce(origin: Float, cycles: Int, span: Float): Float {
                        val q = (origin / span + particlePhase * 2f * cycles) % 2f
                        return (if (q <= 1f) q else 2f - q) * span
                    }
                    Offset(bounce(px, cx, w), bounce(py, cy, h))
                }
                // 全向近距连线：任意两粒距离 < dist 即连，透明度随距离衰减
                for (i in 0 until count) {
                    for (j in i + 1 until count) {
                        val d = kotlin.math.hypot(particles[i].x - particles[j].x, particles[i].y - particles[j].y)
                        if (d < dist) {
                            drawLine(
                                color = Color(0xFF6C8CFF).copy(alpha = (1f - d / dist) * 0.75f),
                                start = particles[i], end = particles[j], strokeWidth = 1.8f
                            )
                        }
                    }
                }
                particles.forEach { p ->
                    drawCircle(Color(0xFF93A9FF).copy(alpha = 0.95f), radius = 4.5f, center = p)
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
            // ---------- V1.8 新增 3 个文字特效的呼吸灯背景 ----------
            "TEXT_3D" -> {
                // 3D 立体文字背景：深色夜幕 + 大范围色相径向光晕随 slow 呼吸（明暗起伏）
                drawRect(Color(0xFF070912), size = size)
                val breathe = 0.5f + 0.5f * sin(slow * 6.283f)
                val c = hsv(hue, 0.72f, 0.92f)
                drawRect(
                    brush = Brush.radialGradient(
                        listOf(
                            c.copy(alpha = 0.16f + 0.24f * breathe),
                            c.copy(alpha = 0.05f), Color.Transparent
                        ),
                        center = Offset(w * 0.5f, h * 0.5f), radius = maxOf(w, h) * 0.78f
                    ), size = size, blendMode = BlendMode.Screen
                )
                // 左右各一个漂移小光点，增加空间层次
                for (i in 0 until 2) {
                    val c2 = hsv(hue + 40f + i * 60f, 0.8f, 0.95f)
                    val cx = (0.25f + i * 0.5f + 0.12f * sin(slow * 6.283f + i)) * w
                    val cy = (0.35f + 0.2f * cos(slow * 6.283f + i * 2f)) * h
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(c2.copy(alpha = 0.22f), Color.Transparent),
                            center = Offset(cx, cy), radius = h * 0.3f
                        ), radius = h * 0.3f, center = Offset(cx, cy), blendMode = BlendMode.Screen
                    )
                }
            }
            "TYPEWRITER" -> {
                // 打字机背景：柔和色相线性渐变，整体透明度缓慢呼吸（不刺眼，专注文字）
                drawRect(Color(0xFF080B14), size = size)
                val breathe = 0.5f + 0.5f * sin(slow * 6.283f)
                drawRect(
                    brush = Brush.linearGradient(
                        listOf(
                            hsv(hue, 0.50f, 0.20f + 0.14f * breathe),
                            hsv(hue + 40f, 0.55f, 0.16f),
                            hsv(hue - 40f, 0.50f, 0.18f + 0.10f * breathe)
                        ), start = Offset(0f, 0f), end = Offset(w, h)
                    ), size = size
                )
            }
            "LED_DISPLAY" -> {
                // V3.1 LED 点阵屏：深黑红面板 + 未点亮灯珠阵列 + 缓慢扫描高光；
                // 文字由 TickerText 的 LedPixelText 以独立高亮点阵方块绘制。
                drawRect(Color(0xFF080405), size = size)
                drawRect(
                    brush = Brush.radialGradient(
                        listOf(Color(0x331E0605), Color(0x00000000)),
                        center = Offset(w * 0.5f, h * 0.5f), radius = maxOf(w, h) * 0.75f
                    ), size = size
                )
                val step = FxTuning.LED_DOT_STEP_DP * density
                val dotR = (step * 0.24f).coerceAtLeast(1.0f)
                // V2.9：更大更亮的未点亮灯珠 + 极淡栅格线，强化「一格格灯珠」的面板质感
                var y = dotR
                while (y < h) {
                    drawLine(Color(0xFF2C0A06).copy(alpha = 0.28f), Offset(0f, y), Offset(w, y), strokeWidth = 0.6f)
                    var x = dotR
                    while (x < w) {
                        drawCircle(Color(0xFF6E2416).copy(alpha = 0.58f), radius = dotR, center = Offset(x, y))
                        x += step
                    }
                    y += step
                }
                var gx = dotR
                while (gx < w) {
                    drawLine(Color(0xFF2C0A06).copy(alpha = 0.28f), Offset(gx, 0f), Offset(gx, h), strokeWidth = 0.6f)
                    gx += step
                }
                val scanY = (slow * 1.25f - 0.12f) * h
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0x26FF6A3D), Color.Transparent)
                    ),
                    topLeft = Offset(0f, scanY - h * 0.06f), size = Size(w, h * 0.12f)
                )
            }
            "TIME_BG", "TIME_BG_BREATH" -> {
                // V2.1 需求2/4 重做：
                // ① 位置稳定：几何（缩放系数 / 行槽宽 / 行高 / 起始 y）全部由「定宽参考串」推算，
                //    且用等宽字体绘制，秒/分数字每次变化都不会再让文字左右或上下跳动。
                // ② 呼吸美学：6s 舒适周期 + 青蓝↔紫罗兰冷暖色相渐变 + 光晕/整屏 wash/水印颜色同步起伏，
                //    强度与频率均可在 FxTuning 中直接调整。
                val breathing = effect == "TIME_BG_BREATH"
                // 0→1→0 平滑余弦呼吸，起点为最暗，6s 一呼一吸
                val b = if (breathing) 0.5f - 0.5f * cos(breathPhase * 6.283f) else 0.35f

                // 1) 稳态底色（两特效一致）
                drawRect(
                    brush = Brush.linearGradient(
                        listOf(Color(0xFF090E1E), Color(0xFF121B3A), Color(0xFF081522)),
                        start = Offset(0f, 0f), end = Offset(w, h)
                    ), size = size
                )

                // 2) 冷暖呼吸色 + 整屏 wash + 径向光晕
                val cool = hsv(FxTuning.BREATH_HUE_COOL, 0.78f, 0.95f)
                val warm = hsv(FxTuning.BREATH_HUE_WARM, 0.76f, 0.94f)
                val breathColor = lerp(cool, warm, b)
                if (breathing) {
                    val wash = 0.02f + (FxTuning.BREATH_WASH_MAX - 0.02f) * b
                    drawRect(
                        brush = Brush.linearGradient(
                            listOf(breathColor.copy(alpha = wash), Color.Transparent, breathColor.copy(alpha = wash)),
                            start = Offset(0f, 0f), end = Offset(w, h)
                        ), size = size, blendMode = BlendMode.Screen
                    )
                }
                val glowR = maxOf(w, h) * (0.48f + 0.32f * b)
                val glowA = if (breathing) {
                    FxTuning.BREATH_GLOW_MIN + (FxTuning.BREATH_GLOW_MAX - FxTuning.BREATH_GLOW_MIN) * b
                } else 0.20f
                drawRect(
                    brush = Brush.radialGradient(
                        listOf(breathColor.copy(alpha = glowA), breathColor.copy(alpha = glowA * 0.35f), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.42f), radius = glowR
                    ), size = size, blendMode = BlendMode.Screen
                )

                // 3) 时间水印：固定参考串定槽位，时间每秒变化只换数字、不动位置
                if (nowText.isNotBlank()) {
                    val parts = nowText.split(" ")
                    val lines = listOf(
                        TimeLine(
                            parts.getOrNull(0).orEmpty(), "8888年88月88日", 34f,
                            Color(0xFF9EC4FF), Color(0xFF7CF0FF)
                        ),
                        TimeLine(
                            parts.getOrNull(1).orEmpty(), "星期〇", 30f,
                            Color(0xFF82A8FF), Color(0xFFC8A8FF)
                        ),
                        TimeLine(
                            parts.getOrNull(2).orEmpty(), "88:88:88", 56f,
                            Color(0xFFE6F0FF), Color(0xFFFFFFFF)
                        )
                    )
                    val wmAlpha = if (breathing) {
                        FxTuning.BREATH_WM_ALPHA_MIN + (FxTuning.BREATH_WM_ALPHA_MAX - FxTuning.BREATH_WM_ALPHA_MIN) * b
                    } else 0.72f
                    val probeStyle = TextStyle(fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)

                    // 用参考串计算整体缩放和每行高度——与实际数字无关，保证跨秒零位移
                    val maxRefW = lines.maxOf { ln ->
                        measurer.measure(ln.ref, probeStyle.copy(fontSize = ln.spBase.sp)).size.width.toFloat()
                    }
                    var fitScale = (w * 0.88f / maxRefW.coerceAtLeast(1f)).coerceIn(0.25f, 1.6f)
                    fun refHeight(s: Float): Float =
                        lines.sumOf { ln ->
                            measurer.measure(ln.ref, probeStyle.copy(fontSize = (ln.spBase * s).sp)).size.height.toDouble()
                        }.toFloat() + minOf(w, h) * 0.02f * (lines.size - 1)

                    val maxH = h * 0.80f
                    var totalH = refHeight(fitScale)
                    if (totalH > maxH) {
                        fitScale *= (maxH / totalH).coerceAtLeast(0.25f)
                        totalH = refHeight(fitScale)
                    }
                    val gapPx = minOf(w, h) * 0.02f
                    var y = ((h - totalH) / 2f - h * 0.06f).coerceAtLeast(h * 0.03f)

                    lines.forEach { ln ->
                        val style = probeStyle.copy(
                            color = lerp(ln.calm, ln.vivid, b).copy(alpha = wmAlpha),
                            fontSize = (ln.spBase * fitScale).sp,
                            shadow = if (breathing) {
                                Shadow(
                                    color = breathColor.copy(alpha = 0.22f + 0.58f * b),
                                    offset = Offset.Zero,
                                    blurRadius = 4f + FxTuning.BREATH_SHADOW_MAX * b
                                )
                            } else Shadow()
                        )
                        // 槽宽固定 → 左边缘固定；实际文字不二次居中，杜绝数位变化时的水平抖动
                        val slotW = measurer.measure(ln.ref, style).size.width
                        val layout = measurer.measure(ln.text.ifEmpty { " " }, style)
                        drawText(layout, topLeft = Offset((w - slotW) / 2f, y))
                        y += measurer.measure(ln.ref, style).size.height + gapPx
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
 * V1.8 矩阵雨背景（独立有状态组件）——精确复刻参考页 matrix-rain 的语义：
 *   1) 字符固定：每个"格子"的字符在生成时随机选定一次，之后永不变（不再是每帧乱跳）；
 *   2) 原位淡出：字符留在原格，随"年龄"按 alpha 衰减到 0 才消失（拖尾）；
 *   3) 下方出新字符：每列头部按速度逐行下移，进入新行时生成新字符；
 *   4) 重置概率 Math.random() > .975：头部到底后约 2.5% 概率随机重置，形成错落节奏；
 *   5) 参数同源参考页：cfg.speed 帧率节流、cfg.density 决定列宽（此处换算为字符间距，V1.8 加大间距）、
 *      拖尾 alpha 越小越长（此处用 TRAIL_LEN 与衰减曲线控制）。
 *   字符集仅用 [MATRIX_CHARS]，纯 ASCII 无日文假名。
 *
 * 教学注释：Compose 的 Canvas 每帧重绘是无状态的，若用"帧号算字符"必然闪烁；
 * 这里用 remember 保存每列字符格状态，用 LaunchedEffect 以固定帧率推进 tick，
 * 字符内容只随 tick 增长而"老化"，不会重新随机——这是"字符固定淡出"的关键。
 */
@Composable
private fun MatrixRainBackground(modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    // 参考参数：帧率(每秒推进行数上限)、字符间距(px，越大越疏)、拖尾格数(越大越长)
    val cfgSpeed = FxTuning.MATRIX_FPS
    // V2.0 修正（真机字符重叠根因）：旧代码字号用 26.sp，但 cellStep 写死 42f(px)。
    // 高密度屏上 26.sp 实际≈78px，远超 42px 的格子 → 字符互相重叠。
    // 新做法：字号仍用 sp，但列/行步长由「实测渲染字宽」推导，任何密度下都留固定比例空隙。
    val fontSize = FxTuning.MATRIX_FONT_SP.sp
    val trailLen = FxTuning.MATRIX_TRAIL_LEN     // 拖尾长度：字符在原位保留 N 帧后完全淡出

    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (isActive) {
            delay((1000f / cfgSpeed).toLong())
            tick++
        }
    }

    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(Color(0xFF02080A), size = size)   // 参考页背景 #02080a
        // 实测一个等宽字符的像素尺寸：字宽/高随密度自动变化，步长=字宽×1.55 留足空隙
        val probe = measurer.measure("0", style = TextStyle(fontSize = fontSize, fontFamily = FontFamily.Monospace))
        val cellW = (probe.size.width * FxTuning.MATRIX_COL_GAP).coerceAtLeast(8f)
        val cellH = (probe.size.height * FxTuning.MATRIX_ROW_GAP).coerceAtLeast(8f)
        val cols = (w / cellW).toInt().coerceAtLeast(1)
        val rows = (h / cellH).toInt().coerceAtLeast(1)

        // 用 tick 派生每列状态，全部确定性哈希——不依赖跨帧可变对象，重组/预览都稳定。
        for (c in 0 until cols) {
            val seed = (c * 37) % 101
            // 每列独立速度（行/帧）与相位；整体放慢，符合用户"放慢"要求
            val speed = FxTuning.MATRIX_SPEED_BASE + (seed % 6) * FxTuning.MATRIX_SPEED_STEP
            val phase = (seed % 17) / 17f
            // 头部行位置（浮点）。到底后按 ~2.5% 概率重置：用 (tick+seed) 的确定性"伪随机"模拟
            // Math.random() > .975 —— 每列每轮到底时是否重置由哈希决定，视觉上错落自然。
            val cycleLen = rows + trailLen + 4
            var head = (tick * speed + phase * cycleLen) % cycleLen
            val resetRoll = ((tick + seed * 13) % 101) / 100f
            if (head >= rows + trailLen && resetRoll > 0.975f) head = 0f
            if (head > rows + trailLen) head = (rows + trailLen).toFloat()   // 未重置时停在底部等待下轮 roll

            val headRow = head.toInt()
            // 绘制该列可见的 trailLen 个格子：k=0 为头（最新），k 越大越老
            for (k in 0 until trailLen) {
                val row = headRow - k
                if (row < 0 || row >= rows) continue
                // 字符固定：只由(列, 行)哈希决定，与 tick/年龄无关——同一格永远是同一字符
                val ch = MATRIX_CHARS[(seed + row * 7 + c * 3) % MATRIX_CHARS.length].toString()
                // 年龄衰减：k 越大越淡；曲线用平方让尾部拖得更长更柔和
                val age = k.toFloat() / trailLen
                val alpha = (1f - age) * (1f - age)
                val col = if (k == 0) Color(0xFFEAFFE4) else Color(0xFF00FF41)
                val cs = TextStyle(
                    color = col.copy(alpha = alpha * 0.95f),
                    fontSize = fontSize, fontFamily = FontFamily.Monospace
                )
                drawText(
                    measurer.measure(ch, style = cs),
                    topLeft = Offset(c * cellW, row * cellH)
                )
            }
        }
    }
}

/**
 * V2.8 数学公式飘动背景、V2.9 加密至 48 条、V3.4 改为随机角度倾斜飘动。
 * 教学注释：
 *   - 每个公式拥有固定归一化坐标、固定倾角与深度 t=(phase + i/N) % 1；
 *   - 深度越大 → 字号微放大（0.78~1.20 倍）、向屏幕外扩散、亮度提高；
 *   - V3.4：按公式序号固定哈希生成 ±15°~90° 倾角（落在 0~90° 或 -90~0°），
 *     绕公式中心 rotate，不再清一色横向；同一公式每轮角度稳定不抖动；
 *   - 两端 alpha 由 sin(t·π) 归零，所以 phase 1→0 回绕时肉眼无跳变（无缝循环）。
 *   - 字幕文字仍由外层 textBrush 承担动态渐变，与本背景层完全独立。
 */
private val MATH_FORMULAS = listOf(
    "E = mc²", "∫ f(x) dx", "a² + b² = c²", "∑ n² = n(n+1)(2n+1)/6",
    "f'(x) = 2x", "e^{iπ} + 1 = 0", "∇ · E = ρ / ε₀", "Δx · Δp ≥ ℏ/2",
    "y = ax² + bx + c", "x = (−b ± √Δ) / 2a", "π ≈ 3.1415926",
    "lim(n→∞) (1+1/n)ⁿ = e", "F = G·m₁m₂ / r²", "λ = h / p",
    "P(A|B) = P(B|A)P(A)/P(B)", "cos²θ + sin²θ = 1",
    "√2", "∞", "∂u/∂t", "∑ 1/n² = π²/6",
    // V2.9 新增 28 条：物理公式 / 微积分 / 集合符号 / 计算式，整体密度翻倍
    "V = IR", "PV = nRT", "F = ma", "W = F·s·cosθ", "p = mv", "Ek = ½mv²",
    "∇ × B = μ₀J", "∮ E·dA = Q/ε₀", "∫₀^∞ e^(−x²) dx = √π/2", "d/dx (xⁿ) = nxⁿ⁻¹",
    "log₂ 8 = 3", "ln(eˣ) = x", "sin(α+β)", "tan θ = sin θ / cos θ",
    "n! ≈ √(2πn)(n/e)ⁿ", "C(n,k) = n!/k!(n−k)!", "det(A·B) = det A · det B",
    "∀x ∈ ℝ, x² ≥ 0", "∃! x : f(x) = 0", "ℕ ⊂ ℤ ⊂ ℚ ⊂ ℝ ⊂ ℂ",
    "φ = (1+√5)/2", "Ω = 2πf", "σ² = E[(X−μ)²]", "ℏ = h / 2π",
    "3² + 4² = 5²", "2¹⁰ = 1024", "1/3 + 1/6 = 1/2", "lim x→0 sin x / x = 1"
)

@Composable
private fun MathDriftBackground(phase: Float, hue: Float, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.radialGradient(
                listOf(Color(0xFF0B1430), Color(0xFF03060F)),
                center = Offset(w * 0.5f, h * 0.5f), radius = maxOf(w, h) * 0.9f
            ), size = size
        )
        val n = MATH_FORMULAS.size
        for (i in 0 until n) {
            val t = (phase + i.toFloat() / n) % 1f
            val fade = sin(t * PI.toFloat()).coerceIn(0f, 1f)
            if (fade <= 0.01f) continue
            val scale = 0.78f + 0.42f * t                  // 微放大，不做夸张透视
            val spread = 0.52f + 0.58f * t                 // 由远及近向外散开
            val nx = ((i * 37) % 100) / 100f
            val ny = ((i * 61) % 100) / 100f
            // 整数圈三角波保证 phase 首尾闭合
            val swayX = 0.035f * sin(t * 12.566f + i)
            val swayY = 0.025f * cos(t * 6.283f + i * 1.7f)
            val cx = w * (0.5f + (nx - 0.5f) * spread + swayX)
            val cy = h * (0.5f + (ny - 0.5f) * spread + swayY - 0.10f * t)
            val color = hsv(hue + i * 23f, 0.72f, 0.96f).copy(alpha = (0.10f + 0.38f * fade).coerceAtMost(0.52f))
            val style = TextStyle(
                color = color,
                fontSize = (FxTuning.MATH_BASE_SP * scale).sp,
                fontFamily = FontFamily.Default,
                fontWeight = FontWeight.Medium,
                shadow = Shadow(color = color.copy(alpha = 0.45f), blurRadius = 8f)
            )
            val layout = measurer.measure(MATH_FORMULAS[i], style = style)
            // V3.4：每条公式固定伪随机倾角，绝对值 15°~90°，正负各半（0~90° / -90~0°）
            val absDeg = FxTuning.MATH_ANGLE_MIN_DEG +
                (((i * 53 + 17) % (FxTuning.MATH_ANGLE_MAX_DEG - FxTuning.MATH_ANGLE_MIN_DEG).toInt() + 1))
            val angle = if (((i * 29 + 7) % 2) == 0) absDeg else -absDeg
            val pivot = Offset(cx, cy)
            rotate(angle, pivot = pivot) {
                drawText(layout, topLeft = Offset(cx - layout.size.width / 2f, cy - layout.size.height / 2f))
            }
        }
    }
}

/* ============================================================================
 * V2.1 烟花特效：参考 I:\HTML\烟花特效.html（CodePen Firework Simulator v2）
 * 与 https://www.jyshare.com/codedemo/9095/ 的物理参数与视觉层次：
 *   · 升空弹 → 到顶点爆炸 → 球面均匀星点 + 内芯 pistil + 金色尾迹火花
 *   · 重力/空气阻尼/拖尾/爆闪/天空提亮，全部按屏幕短边等比缩放（真机/模拟器一致）
 *   · 发射间隔 = MIN_GAP + random*RAND_GAP（不固定），偶尔双发，一个接一个
 * ============================================================================ */

/** 烟花星点/火花：vx/vy 单位为 px/s，life 单位 s */
private data class FwParticle(
    var x: Float, var y: Float, var vx: Float, var vy: Float,
    var life: Float, val maxLife: Float, val color: Color,
    val isSpark: Boolean, val radius: Float, val drag: Float
)

/** 升空弹：到达 targetY 或升速归零时爆炸 */
private data class FwShell(
    var x: Float, var y: Float, var vy: Float,
    val targetY: Float, val color: Color, val size: Float
)

/** 爆炸瞬间亮闪（含天空提亮） */
private data class FwFlash(
    val x: Float, val y: Float, val radius: Float,
    var life: Float, val maxLife: Float, val color: Color
)

/** 独立有状态烟花物理引擎（帧驱动，不随重组重置） */
private class FireworksEngine {
    val particles = mutableListOf<FwParticle>()
    val shells = mutableListOf<FwShell>()
    val flashes = mutableListOf<FwFlash>()
    var width = 0f
    var height = 0f
    var lastNanos = 0L
    var nextLaunch = 0.35f
    var pendingVolley = 0
    var pendingDelay = 0f

    private val palette = listOf(
        Color(0xFFFF0043), Color(0xFF14FC56), Color(0xFF1E7FFF),
        Color(0xFFE60AFF), Color(0xFFFFBF36), Color(0xFFFFFFFF)
    )

    private fun scaleOf(): Float = (minOf(width, height) / 900f).coerceIn(0.45f, 2.2f)
    private fun randomColor(): Color = palette[Random.nextInt(palette.size)]

    /** 发射一发：位置/高度/弹径均随机，初速按 g 与上升距离反推 */
    fun launch() {
        if (width <= 0f || height <= 0f) return
        val scale = scaleOf()
        val x = width * (0.16f + Random.nextFloat() * 0.68f)
        val targetY = height * (0.14f + Random.nextFloat() * 0.36f)
        val rise = (height - targetY).coerceAtLeast(100f)
        val g = FxTuning.FIREWORK_GRAVITY * scale
        val vy = -sqrt(2f * g * rise) * (0.94f + Random.nextFloat() * 0.12f)
        shells.add(FwShell(x, height + 4f, vy, targetY, randomColor(), 1f + Random.nextFloat() * 2f))
    }

    /** 爆炸：球面均匀星点 + 45% 概率内芯 pistil（参考 Shell.burst） */
    private fun burst(shell: FwShell) {
        val scale = scaleOf()
        val size = shell.size
        val spread = (180f + size * 78f) * scale
        val speed = spread / 0.96f
        val count = (34 + size * 20).toInt()
        val lifeBase = 1.0f + size * 0.22f
        val twoColor = Random.nextFloat() < 0.35f
        val colorB = randomColor()
        flashes.add(FwFlash(shell.x, shell.y, spread * 0.55f, 0.32f, 0.32f, shell.color))
        for (i in 0 until count) {
            if (particles.size >= FxTuning.FIREWORK_MAX_PARTICLES) break
            val a = (i.toFloat() / count) * 6.283f + (Random.nextFloat() - 0.5f) * 0.06f
            val spd = speed * (0.82f + Random.nextFloat() * 0.32f)
            val col = if (twoColor && i % 2 == 0) colorB else shell.color
            particles.add(
                FwParticle(
                    shell.x, shell.y, cos(a) * spd, sin(a) * spd,
                    lifeBase * (0.78f + Random.nextFloat() * 0.44f), lifeBase * 1.22f,
                    col, false, (1.8f + Random.nextFloat() * 1.4f) * scale, 0.982f
                )
            )
        }
        if (Random.nextFloat() < 0.45f) {
            val coreSpeed = speed * 0.45f
            for (i in 0 until 20) {
                val a = (i / 20f) * 6.283f
                particles.add(
                    FwParticle(
                        shell.x, shell.y, cos(a) * coreSpeed, sin(a) * coreSpeed,
                        lifeBase * 0.65f, lifeBase * 0.65f,
                        Color(0xFFFFFFFF), false, 1.6f * scale, 0.975f
                    )
                )
            }
        }
    }

    /** 每帧推进物理；dt 上限 0.05s 防止切后台回来瞬间炸开 */
    fun update(dt: Float, autoLaunch: Boolean) {
        if (width <= 0f || height <= 0f) return
        val g = FxTuning.FIREWORK_GRAVITY * scaleOf()
        val frame = dt * 60f
        if (autoLaunch) {
            nextLaunch -= dt
            if (nextLaunch <= 0f) {
                launch()
                if (Random.nextFloat() < 0.22f) {   // 偶尔补一发，仍以「一个接一个」为主
                    pendingVolley = 1
                    pendingDelay = 0.12f + Random.nextFloat() * 0.22f
                }
                nextLaunch = FxTuning.FIREWORK_MIN_GAP_SEC +
                    Random.nextFloat() * FxTuning.FIREWORK_RAND_GAP_SEC
            }
            if (pendingVolley > 0) {
                pendingDelay -= dt
                if (pendingDelay <= 0f) { launch(); pendingVolley-- }
            }
        }
        for (i in shells.indices.reversed()) {
            val sh = shells[i]
            sh.y += sh.vy * dt
            sh.vy += g * 0.55f * dt
            if (sh.y <= sh.targetY || sh.vy >= 0f) {
                burst(sh)
                shells.removeAt(i)
            }
        }
        for (i in particles.indices.reversed()) {
            val p = particles[i]
            p.life -= dt
            if (p.life <= 0f) { particles.removeAt(i); continue }
            val drag = p.drag.pow(frame)
            p.vx *= drag
            p.vy = p.vy * drag + g * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            if (!p.isSpark && p.life > p.maxLife * 0.35f &&
                Random.nextFloat() < dt * 6f && particles.size < FxTuning.FIREWORK_MAX_PARTICLES
            ) {
                particles.add(
                    FwParticle(
                        p.x, p.y,
                        p.vx * 0.25f + (Random.nextFloat() - 0.5f) * 40f,
                        p.vy * 0.25f + (Random.nextFloat() - 0.5f) * 40f,
                        0.28f + Random.nextFloat() * 0.25f, 0.53f,
                        if (Random.nextFloat() < 0.6f) Color(0xFFFFBF36) else Color(0xFFFFFFFF),
                        true, 1.1f, 0.90f
                    )
                )
            }
        }
        for (i in flashes.indices.reversed()) {
            flashes[i].life -= dt
            if (flashes[i].life <= 0f) flashes.removeAt(i)
        }
    }
}

/** 烟花全屏绘制层；previewMode 下静态呈现两发已爆开的烟花，方便 @Preview 检视 */
@Composable
private fun FireworksOverlay(modifier: Modifier = Modifier, previewMode: Boolean = false) {
    val engine = remember { FireworksEngine() }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(previewMode) {
        if (previewMode) {
            engine.width = 720f
            engine.height = 420f
            engine.launch()
            engine.launch()
            repeat(42) { engine.update(0.04f, false) }
            tick++
        } else {
            while (isActive) {
                withFrameNanos { now ->
                    if (engine.lastNanos == 0L) engine.lastNanos = now
                    val dt = ((now - engine.lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    engine.lastNanos = now
                    engine.update(dt, true)
                }
                tick++
            }
        }
    }
    Canvas(modifier) {
        @Suppress("UNUSED_VARIABLE") val frameTick = tick
        engine.width = size.width
        engine.height = size.height
        drawRect(Color(0xFF03040C), size = size)
        if (previewMode && engine.particles.isEmpty()) {
            engine.launch()
            engine.launch()
            repeat(42) { engine.update(0.04f, false) }
        }
        // 天空提亮（参考 colorSky）+ 爆闪核心
        for (f in engine.flashes) {
            val k = (f.life / f.maxLife).coerceIn(0f, 1f)
            val skyR = maxOf(size.width, size.height) * 0.62f
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(f.color.copy(alpha = 0.14f * k), Color.Transparent),
                    center = Offset(f.x, f.y), radius = skyR
                ),
                radius = skyR, center = Offset(f.x, f.y), blendMode = BlendMode.Screen
            )
            val fr = f.radius * (1.3f - 0.3f * k)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0.90f * k), f.color.copy(alpha = 0.35f * k), Color.Transparent),
                    center = Offset(f.x, f.y), radius = fr
                ),
                radius = fr, center = Offset(f.x, f.y), blendMode = BlendMode.Screen
            )
        }
        // 升空弹亮尾
        engine.shells.forEach { sh ->
            drawLine(
                color = Color(0xFFFFD88A).copy(alpha = 0.85f),
                start = Offset(sh.x, sh.y), end = Offset(sh.x, sh.y + 28f),
                strokeWidth = 2.2f, cap = StrokeCap.Round
            )
            drawCircle(Color.White.copy(alpha = 0.95f), radius = 2.6f, center = Offset(sh.x, sh.y))
        }
        // 星点拖尾（Screen 混合，亮而不糊）
        engine.particles.forEach { p ->
            val a = (p.life / p.maxLife).coerceIn(0f, 1f)
            val tail = if (p.isSpark) 0.02f else 0.038f
            drawLine(
                color = p.color.copy(alpha = a * (if (p.isSpark) 0.7f else 0.9f)),
                start = Offset(p.x - p.vx * tail, p.y - p.vy * tail),
                end = Offset(p.x, p.y),
                strokeWidth = p.radius * (if (p.isSpark) 0.8f else 1.2f),
                cap = StrokeCap.Round, blendMode = BlendMode.Screen
            )
            if (!p.isSpark) {
                drawCircle(
                    p.color.copy(alpha = a), radius = p.radius * 0.85f,
                    center = Offset(p.x, p.y), blendMode = BlendMode.Screen
                )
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
    // V2.0：全屏特效专用 12s 慢相位。代码雨/粒子原来挂在 4s 的 fx 上过快，看不清；
    // 这里单独给一个更长的周期，无缝 Restart，速度降到可读范围。其它特效仍用 progress(fx)。
    val slowTransitionFx = rememberInfiniteTransition(label = "fxSlow")
    val rainProgress by slowTransitionFx.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween<Float>(FxTuning.CODE_RAIN_PERIOD_MS, easing = LinearEasing), RepeatMode.Restart),
        label = "fxSlowPhase"
    )
    // V2.1：补间律动专用「不规则→规则」聚合相位（4200ms，缓入缓出，往返）
    val morphTransition = rememberInfiniteTransition(label = "tweenMorph")
    val morph by morphTransition.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween<Float>(FxTuning.TWEEN_MORPH_PERIOD_MS, easing = EaseInOutCubic), RepeatMode.Reverse),
        label = "tweenMorphPhase"
    )
    // V2.1：阵型缓慢整体旋转（参考 kongpf8848/Animation anim_rotate.xml 60000ms）
    val rotateTransition = rememberInfiniteTransition(label = "tweenRotate")
    val slowAngle by rotateTransition.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween<Float>(FxTuning.TWEEN_ROTATE_PERIOD_MS, easing = LinearEasing), RepeatMode.Restart),
        label = "tweenRotatePhase"
    )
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
                // V2.0 修正：字号用 sp，列宽/行距由实测字宽推导（不再写死 22/21px），
                // 高密度屏不再重叠；速度改用 12s 慢相位，一屏约 12s 落完，清晰可辨。
                val fontSize = FxTuning.CODE_RAIN_FONT_SP.sp
                val probe = measurer.measure("0", style = TextStyle(fontSize = fontSize, fontFamily = FontFamily.Monospace))
                val colW = (probe.size.width * FxTuning.CODE_RAIN_COL_GAP).coerceAtLeast(8f)
                val rowStep = (probe.size.height * FxTuning.CODE_RAIN_ROW_GAP).coerceAtLeast(8f)
                val cols = (w / colW).toInt().coerceAtLeast(1)
                for (c in 0 until cols) {
                    val seed = (c * 37) % 23
                    // 无缝循环：整数周期数(1/2/3)保证 progress 首尾闭合；整体用 12s 慢相位放慢下落
                    val cycles = (seed % 3) + 1
                    val pr = (rainProgress * cycles + seed / 23f) % 1f
                    val headY = pr * (h + rowStep * 8f) - rowStep * 4f
                    val trail = FxTuning.CODE_RAIN_TRAIL
                    for (k in 0 until trail) {
                        val yy = headY - k * rowStep
                        if (yy in -rowStep..h) {
                            val ch = chars[(seed + k * 5 + c * 3) % chars.length].toString()
                            val alpha = 0.88f * (1f - k / trail.toFloat())
                            // 雨滴也随文字色相动态渐变：头亮近白，尾绿渐隐
                            val col = if (k == 0) Color(0xFFEAFFE4)
                                      else hsv(hue + k * 2.2f, 0.92f, 0.96f)
                            val charStyle = TextStyle(
                                color = col.copy(alpha = alpha),
                                fontSize = fontSize, fontFamily = FontFamily.Monospace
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
                val count = FxTuning.PARTICLE_COUNT
                for (i in 0 until count) {
                    val angle = Math.toRadians((i * golden).toDouble()).toFloat()
                    val speed = 0.28f + (i % 9) * 0.075f
                    val t = progress                       // 0..1，一轮即一次爆炸
                    val damping = (1f - t * 0.45f).coerceAtLeast(0.1f)
                    val travel = speed * t * damping
                    val x = cx + cos(angle) * travel * w * FxTuning.PARTICLE_BURST_SPREAD
                    val y = cy + sin(angle) * travel * h * FxTuning.PARTICLE_BURST_SPREAD + 0.16f * h * t * t  // 重力
                    if (x in 0f..w && y in 0f..h) {
                        // V2.2 无缝闭环：t=0 与 t=1 两端透明度都归零，
                        // 避免下一轮爆炸瞬间在圆心突然冒出满亮粒子
                        val alpha = ((1f - t) * minOf(1f, t * 8f)).coerceIn(0f, 1f)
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
                // V2.1 重做：参考 kongpf8848/Animation 的补间参数
                //   · scale_rotate.xml / my_scale_action.xml：duration 2000ms，scale 0→1 / 0→1.4，
                //     rotate 0→355°，accelerate_decelerate_interpolator
                //   · scale_with_alpha.xml：alpha 0.5→1.0 + scale 1.0→1.8 组合补间
                //   · anim_rotate.xml：0→360° / 60000ms 缓慢整体旋转
                //   · 各元素错峰 startOffset，形成层次而非齐步走
                // 本特效让 N 个「不规则多边形」从散乱位置/角度/尺寸补间聚合为「规则八重花环」，
                // 再柔和散开，配合中心光晕与规则连线，得到舒适、有秩序感的律动，不再是 3 个相同图形往返。
                val n = FxTuning.TWEEN_SHAPE_COUNT
                val center = Offset(w * 0.5f, h * 0.5f)
                val ringR = minOf(w, h) * 0.27f
                val ringRot = slowAngle * 6.283f
                val settled = (morph - 0.28f).coerceIn(0f, 1f) / 0.72f

                // 中心组合光晕（alpha 0.5→1.0 + scale 1.0→1.8，参考 scale_with_alpha.xml）
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(
                            flow[0].copy(alpha = 0.08f + 0.24f * settled),
                            flow[1].copy(alpha = 0.04f + 0.10f * settled),
                            Color.Transparent
                        ),
                        center = center, radius = minOf(w, h) * (0.16f + 0.16f * settled)
                    ),
                    radius = minOf(w, h) * (0.16f + 0.16f * settled),
                    center = center, blendMode = BlendMode.Screen
                )

                val positions = ArrayList<Offset>(n)
                for (i in 0 until n) {
                    val s0 = ((i * 37) % 100) / 100f
                    val s1 = ((i * 61) % 100) / 100f
                    val s2 = ((i * 89) % 100) / 100f
                    // 错峰补间（类似 startOffset）+ 先加减速缓动（accelerate_decelerate）
                    val local = FastOutSlowInEasing.transform((morph * 1.32f - i * 0.04f).coerceIn(0f, 1f))
                    val angle = ringRot + i * (6.283f / n)
                    val tx = center.x + cos(angle) * ringR
                    val ty = center.y + sin(angle) * ringR
                    val sx = w * (0.10f + 0.80f * s0)
                    val sy = h * (0.10f + 0.80f * s1)
                    val x = sx + (tx - sx) * local
                    val y = sy + (ty - sy) * local
                    positions.add(Offset(x, y))

                    // 不规则多边形：边数 3~7、顶点半径带确定性扰动
                    val sides = 3 + (i % 5)
                    val rad = minOf(w, h) * (0.040f + 0.022f * s2) * (0.72f + 0.78f * local)
                    val rot = s0 * 6.283f * (1f - local) + (angle + 0.4f) * local
                    val p = Path()
                    for (k in 0 until sides) {
                        val a = rot + k * (6.283f / sides)
                        val jitter = 0.72f + 0.42f * (((i * 13 + k * 29) % 17) / 16f) * (1f - 0.55f * local)
                        val px = x + cos(a) * rad * jitter
                        val py = y + sin(a) * rad * jitter
                        if (k == 0) p.moveTo(px, py) else p.lineTo(px, py)
                    }
                    p.close()
                    val c = flow[i % flow.size]
                    drawPath(
                        path = p,
                        brush = Brush.linearGradient(
                            listOf(c.copy(alpha = 0.22f + 0.36f * local), c.copy(alpha = 0.08f + 0.14f * local)),
                            start = Offset(x - rad, y - rad), end = Offset(x + rad, y + rad)
                        ),
                        blendMode = BlendMode.Screen
                    )
                    drawPath(path = p, color = c.copy(alpha = 0.28f + 0.48f * local), style = CanvasStroke(width = 1.5f))
                }

                // 聚合到位后浮现规则八边形连线 + 同心环，强化「由不规则补间成规则图形」
                if (settled > 0.01f) {
                    for (i in 0 until n) {
                        val a = positions[i]
                        val b = positions[(i + 1) % n]
                        drawLine(
                            color = flow[i % flow.size].copy(alpha = 0.10f + 0.42f * settled),
                            start = a, end = b, strokeWidth = 1.2f + 1.2f * settled
                        )
                        drawLine(
                            color = flow[i % flow.size].copy(alpha = 0.05f + 0.20f * settled),
                            start = center, end = a, strokeWidth = 1f
                        )
                    }
                    drawCircle(
                        color = flow[1].copy(alpha = 0.10f + 0.36f * settled),
                        radius = ringR * 0.52f, center = center, style = CanvasStroke(width = 1.6f)
                    )
                    drawCircle(
                        color = flow[2].copy(alpha = 0.06f + 0.22f * settled),
                        radius = ringR * (0.68f + 0.03f * sin(morph * 6.283f)),
                        center = center, style = CanvasStroke(width = 1.2f)
                    )
                }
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
    plateColor: Color? = null,
    /** V2.3 需求7：true=静态显示全部文字（自动换行），false=滚动单行 */
    static: Boolean = false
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
        "TEXT_3D", "TYPEWRITER", "TIME_BG", "TIME_BG_BREATH", "FIREWORK", "MATH_DRIFT" ->
            Shadow(blurRadius = 10f, offset = Offset(0f, 4f), color = Color.Black.copy(alpha = 0.7f))
        "LED_DISPLAY" -> Shadow(blurRadius = 22f, color = Color(0xFFFF5522).copy(alpha = 0.90f))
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

    // V2.5 需求2：黑客帝国 / 黑客代码雨 / 矩阵雨背景还原 V2.3 原始静态行为
    // （静态时统一走可换行 ReadableText，不额外叠加扫描线或字符雨装饰）。
    if (static && (effect == "MATRIX" || effect == EFFECT_MATRIX_RAIN || effect == "MATRIX_RAIN_BG")) {
        return ReadableText(text, baseStyle, strokeStyle, plateColor, modifier, static = true)
    }

    // V2.4 需求3：其余特效静态模式保留专属装饰（3D 立体厚度、补间动效等），仅改为可换行。
    when (effect) {
        "BLINK" -> {
            val blink = rememberInfiniteTransition(label = "blink")
            val a by blink.animateFloat(0.3f, 1f, infiniteRepeatable(tween<Float>(700), RepeatMode.Reverse), label = "a")
            ReadableText(text, baseStyle, strokeStyle, plateColor, modifier.alpha(a), static = static)
        }
        "MIRROR" -> Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            if (static) {
                ReadableText(text, baseStyle, strokeStyle, plateColor, Modifier.fillMaxWidth(), static = true)
                Text(
                    text, style = noBrushBase.copy(color = color.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth().scale(1f, -1f)
                )
            } else {
                Text(text, style = baseStyle, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
                Text(
                    text, style = noBrushBase.copy(color = color.copy(alpha = 0.25f)),
                    maxLines = 1, softWrap = false, overflow = TextOverflow.Visible,
                    modifier = Modifier.scale(1f, -1f)
                )
            }
        }
        "GLITCH" -> Box(modifier) {
            val glitchMod = if (static) Modifier.fillMaxWidth() else Modifier
            Text(
                text, style = noBrushBase.copy(color = Color.Red.copy(alpha = 0.7f)),
                maxLines = if (static) Int.MAX_VALUE else 1,
                softWrap = static, overflow = TextOverflow.Visible,
                modifier = glitchMod.offset(x = (-3).dp, y = 1.dp)
            )
            Text(
                text, style = noBrushBase.copy(color = Color.Cyan.copy(alpha = 0.7f)),
                maxLines = if (static) Int.MAX_VALUE else 1,
                softWrap = static, overflow = TextOverflow.Visible,
                modifier = glitchMod.offset(x = 3.dp, y = (-1).dp)
            )
            Text(
                text, style = baseStyle,
                maxLines = if (static) Int.MAX_VALUE else 1,
                softWrap = static, overflow = TextOverflow.Visible,
                modifier = glitchMod
            )
        }
        EFFECT_MATRIX_RAIN -> ReadableText(text, baseStyle, strokeStyle, plateColor, modifier, static = static)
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
            },
            static = static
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
            },
            static = static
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
            },
            static = static
        )
        // V3.0 需求4：不再用「矢量文字 + 暗色圆点遮盖」（笔画被切碎、辨识度差），
        // 改为把文字先栅格化成低分辨率点阵，再用高亮方块逐像素点亮，与背景灯珠对齐。
        "LED_DISPLAY" -> LedPixelText(
            text = text,
            fontSize = fontSize,
            color = if (brush != null) color else baseStyle.color,
            fontFamily = fontFamily,
            modifier = modifier,
            static = static
        )
        "TWEEN" -> TweenDecoratedText(text, baseStyle, strokeStyle, plateColor, modifier, static = static)
        "TEXT_3D" -> Extruded3DText(text, baseStyle, strokeStyle, plateColor, modifier, static = static)
        // V1.9：打字机已在主函数独立渲染（固定位置/换行/无重影），此处仅作兼容回退
        "TYPEWRITER" -> TypewriterText(text, fontSize, color, fontFamily, modifier)
        "TIME_BG", "TIME_BG_BREATH" -> TimeText(text, baseStyle, strokeStyle, plateColor, modifier, static = static)
        else -> ReadableText(text, baseStyle, strokeStyle, plateColor, modifier, static = static)
    }
}

/**
 * V3.1 需求2：LED 点阵屏「高分辨率像素块文字」。
 * V3.0 模糊根因：把文字直接画到「1 位图像素 = 1 个灯珠」的位图，
 * 默认 40sp 时单个汉字只有约 9 行像素，再加抗锯齿灰边与半透明发光，肉眼即糊成一片。
 * V3.1 分三步重做：
 *   1) 3× 超采样光栅化：每个灯珠对应 3×3 个位图像素，单字至少 18 行点阵；
 *   2) 面积平均 + 硬阈值二值化：覆盖率 >= 阈值整格点亮，否则全灭，彻底去掉灰边；
 *   3) 在 Compose Canvas 上以实心圆角方块逐格点亮 + 极淡外溢光晕，笔画边界干脆。
 * 教学注释：这是「超采样抗锯齿（SSAA）+ 点阵量化」，兼顾点阵颗粒感与汉字辨识度。
 */
@Composable
private fun LedPixelText(
    text: String,
    fontSize: Int,
    color: Color,
    fontFamily: FontFamily,
    modifier: Modifier,
    static: Boolean
) {
    val lines = remember(text, static) {
        if (static) text.split('\n') else listOf(text.replace('\n', ' '))
    }
    if (lines.size == 1) {
        LedPixelLine(lines.first(), fontSize, color, fontFamily, modifier)
    } else {
        Column(
            modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            lines.forEach { line ->
                LedPixelLine(line, fontSize, color, fontFamily, Modifier)
            }
        }
    }
}

/** 单个 LED 像素矩阵的数据结构（cols × rows，cells 为二值化的 0/1 点亮状态） */
private data class LedGlyphMatrix(val cols: Int, val rows: Int, val cells: FloatArray)

/** 3× 超采样栅格化 + 面积平均硬阈值二值化：每个灯珠只有「亮 / 灭」两态 */
private fun rasterizeLedLine(
    line: String,
    fontSizePx: Float,
    cellPx: Float,
    fontFamily: FontFamily
): LedGlyphMatrix {
    val ss = FxTuning.LED_SUPERSAMPLE.toInt()
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        // 位图分辨率 = 输出点阵 × ss，所以字号也要乘 ss
        textSize = fontSizePx / cellPx * ss
        typeface = when (fontFamily) {
            FontFamily.Monospace -> Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            FontFamily.Serif -> Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            else -> Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        color = android.graphics.Color.WHITE
    }
    val fm = paint.fontMetrics
    val outCols = (kotlin.math.ceil(paint.measureText(line) / ss) + 2)
        .toInt().coerceIn(1, 512)
    val outRows = (kotlin.math.ceil((fm.descent - fm.ascent) * 1.08f / ss) + 2)
        .toInt().coerceIn(4, 192)
    val cols = outCols * ss
    val rows = outRows * ss
    val bitmap = Bitmap.createBitmap(cols, rows, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    canvas.drawText(line, ss.toFloat(), ss.toFloat() - fm.ascent, paint)
    val threshold = FxTuning.LED_PIXEL_MIN_ALPHA * 255f * ss * ss
    val cells = FloatArray(outCols * outRows)
    for (y in 0 until outRows) {
        for (x in 0 until outCols) {
            var sum = 0f
            for (dy in 0 until ss) {
                for (dx in 0 until ss) {
                    sum += ((bitmap.getPixel(x * ss + dx, y * ss + dy) ushr 24) and 0xFF)
                }
            }
            cells[y * outCols + x] = if (sum >= threshold) 1f else 0f
        }
    }
    bitmap.recycle()
    return LedGlyphMatrix(outCols, outRows, cells)
}

/** 按像素块绘制一行点阵文字；尺寸显式给出，保证滚动行宽度测量准确 */
@Composable
private fun LedPixelLine(
    line: String,
    fontSize: Int,
    color: Color,
    fontFamily: FontFamily,
    modifier: Modifier
) {
    val density = LocalDensity.current
    val densityValue = density.density
    val stepPx = FxTuning.LED_DOT_STEP_DP * densityValue
    val fontSizePx = fontSize * densityValue
    // V3.1：默认 40sp 时 cell ≈ 2.2dp，单字至少 18 行灯珠，汉字笔画与内部留白都能分清；
    // 背景 9dp 灯珠栅格保持原样，文字点阵更细密但仍是清晰的方块像素。
    val cellPx = minOf(stepPx / 3f, fontSizePx / FxTuning.LED_GLYPH_MIN_ROWS)
        .coerceAtLeast(2f)
    val matrix = remember(line, fontSize, densityValue, fontFamily) {
        rasterizeLedLine(line, fontSizePx, cellPx, fontFamily)
    }
    val cellDp = (cellPx / densityValue).dp
    val w = cellDp * matrix.cols
    val h = cellDp * matrix.rows
    Canvas(modifier.size(w, h)) {
        val block = cellPx * FxTuning.LED_PIXEL_BLOCK_RATIO
        val pad = (cellPx - block) / 2f
        val radius = CornerRadius(block * 0.16f)
        for (y in 0 until matrix.rows) {
            for (x in 0 until matrix.cols) {
                if (matrix.cells[y * matrix.cols + x] <= 0f) continue
                val left = x * cellPx
                val top = y * cellPx
                // 极淡外溢光晕 + 实心高亮方块，边界干脆不发虚
                drawRect(
                    color = color.copy(alpha = 0.10f),
                    topLeft = Offset(left, top),
                    size = Size(cellPx, cellPx)
                )
                drawRoundRect(
                    color = color.copy(alpha = 0.96f),
                    topLeft = Offset(left + pad, top + pad),
                    size = Size(block, block),
                    cornerRadius = radius
                )
            }
        }
    }
}

/**
 * V3.2 需求1：四段式文字动画「逐字闪现 · 飞入汇聚 · 弹性律动」（CINEMATIC_ASSEMBLE）
 * ============================================================================
 * 时序分段（全部由一条线性相位 elapsed 驱动，天然支持无缝循环与即时重播）：
 *   A 中心逐字闪现：所有字符共用屏幕中心坐标，单字淡入→停留→淡出，前字消失后才出下一个；
 *   B 清空留白：画面短暂空白，作为节奏过渡；
 *   C 四面八方飞入：逐字拆分为独立字符，起点按 8 个方位（上/下/左/右/四角）伪随机分布在画面外，
 *     带轻微旋转与缩放，按 stagger 错峰用 easeOutBack（弹性过冲）飞到正常排版位置，并附 3 层运动拖影；
 *   D 收尾律动：多行时先逐行阻尼弹性回弹（单行跳过），再整组做一次阻尼缩放/呼吸后静止。
 * 教学注释：把「时间戳 → 每字符独立状态」写成纯函数，比堆叠多个 Animatable 更易循环与重播。
 */
private data class CineChar(
    val char: String,
    val line: Int,
    val x: Float,
    val y: Float,
    val w: Float,
    val originX: Float,
    val originY: Float,
    val startRot: Float,
    val arcX: Float
)

private data class CineLayout(
    val chars: List<CineChar>,
    val lineCount: Int,
    val centerX: Float,
    val centerY: Float,
    val lineHeight: Float,
    val fontSp: Float
)

/** easeOutBack：轻微越过目标再回弹，模拟弹性落位 */
private fun easeOutBack(t: Float, overshoot: Float = 1.15f): Float {
    val u = t - 1f
    return 1f + (overshoot + 1f) * u * u * u + overshoot * u * u
}

/** 阻尼正弦弹性：t=0 为 0，先扬后抑收敛到 0 */
private fun dampedSpring(t: Float, freq: Float, decay: Float): Float =
    (exp((-decay * t).toDouble()) * sin((t * freq * PI).toDouble())).toFloat()

/** 按预测量的字符布局绘制：有渐变刷时走 brush 重载，否则走纯色重载 */
private fun DrawScope.drawCineChar(
    layoutResult: TextLayoutResult,
    topLeft: Offset,
    color: Color,
    brush: Brush?,
    alpha: Float,
    shadow: Shadow? = null
) {
    if (brush != null) {
        drawText(layoutResult, brush = brush, topLeft = topLeft, alpha = alpha, shadow = shadow)
    } else {
        drawText(layoutResult, color = color, topLeft = topLeft, alpha = alpha, shadow = shadow)
    }
}

/** 按屏幕可用宽高自动换行、等比缩字，并为每个字符分配四周起点 */
private fun buildCineLayout(
    text: String,
    fontSizeSp: Float,
    fontFamily: FontFamily,
    measurer: TextMeasurer,
    canvasW: Float,
    canvasH: Float
): CineLayout {
    val safeText = text.ifBlank { "时历" }
    val maxWidth = (canvasW - 64f).coerceAtLeast(80f)
    val maxHeight = (canvasH - 96f).coerceAtLeast(80f)
    var fontSp = fontSizeSp.coerceIn(16f, 120f)

    fun charWidth(ch: String, sp: Float): Float =
        measurer.measure(ch, TextStyle(fontSize = sp.sp, fontFamily = fontFamily)).size.width.toFloat()

    fun lineHeightOf(sp: Float): Float =
        measurer.measure("永", TextStyle(fontSize = sp.sp, fontFamily = fontFamily)).size.height * 1.18f

    fun wrap(sp: Float): List<List<String>> {
        val result = mutableListOf<List<String>>()
        for (para in safeText.split('\n')) {
            if (para.isEmpty()) {
                result.add(emptyList())
                continue
            }
            val cur = mutableListOf<String>()
            var w = 0f
            for (ch in para) {
                val cw = charWidth(ch.toString(), sp)
                if (cur.isNotEmpty() && w + cw > maxWidth) {
                    result.add(cur.toList())
                    cur.clear()
                    w = 0f
                }
                cur.add(ch.toString())
                w += cw
            }
            if (cur.isNotEmpty()) result.add(cur.toList())
        }
        return result
    }

    var lines = wrap(fontSp)
    var lineHeight = lineHeightOf(fontSp)
    if (lines.size * lineHeight > maxHeight && lineHeight > 0f) {
        fontSp = (fontSp * maxHeight / (lines.size * lineHeight)).coerceAtLeast(14f)
        lines = wrap(fontSp)
        lineHeight = lineHeightOf(fontSp)
    }
    val lineWidths = lines.map { line -> line.sumOf { charWidth(it, fontSp).toDouble() }.toFloat() }
    val blockW = lineWidths.maxOrNull() ?: 0f
    val blockH = lines.size * lineHeight
    val baseX = (canvasW - blockW) / 2f
    val baseY = (canvasH - blockH) / 2f

    val chars = mutableListOf<CineChar>()
    var idx = 0
    lines.forEachIndexed { li, line ->
        var x = baseX + (blockW - lineWidths[li]) / 2f
        val y = baseY + li * lineHeight
        line.forEach { ch ->
            val cw = charWidth(ch, fontSp)
            // 固定哈希保证同一句每次重播起点一致，不会每帧乱跳
            val seed = ((idx + 1) * 2654435761L xor safeText.hashCode().toLong()) and 0x7FFFFFFFL
            val r1 = (seed % 1000) / 1000f
            val r2 = ((seed / 1000) % 1000) / 1000f
            val sector = (seed % 8).toInt()
            val m = 70f
            val (ox, oy) = when (sector) {
                0 -> baseX + blockW * r1 to -m - r2 * 80f
                1 -> baseX + blockW * r1 to canvasH + m + r2 * 80f
                2 -> -m - r2 * 80f to baseY + blockH * r1
                3 -> canvasW + m + r2 * 80f to baseY + blockH * r1
                4 -> -m to -m
                5 -> canvasW + m to -m
                6 -> -m to canvasH + m
                else -> canvasW + m to canvasH + m
            }
            chars.add(
                CineChar(
                    char = ch, line = li, x = x, y = y, w = cw,
                    originX = ox + (r1 - 0.5f) * 140f,
                    originY = oy + (r2 - 0.5f) * 140f,
                    startRot = (r2 - 0.5f) * 2f * FxTuning.CINE_C_MAX_ROT_DEG,
                    arcX = (r1 - 0.5f) * 160f
                )
            )
            x += cw
            idx++
        }
    }
    return CineLayout(chars, lines.size, canvasW / 2f, canvasH / 2f, lineHeight, fontSp)
}

/** V3.2 四段式文字动画主渲染：自动循环（V3.3 保留 replayToken 供未来重播入口使用） */
@Composable
private fun CinematicAssembleText(
    text: String,
    fontSize: Int,
    color: Color,
    brush: Brush?,
    fontFamily: FontFamily,
    glowHue: Float,
    replayToken: Int = 0,
    modifier: Modifier
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val canvasW = maxWidth.value * density.density
        val canvasH = maxHeight.value * density.density
        val layout = remember(text, fontSize, fontFamily, canvasW, canvasH, measurer) {
            buildCineLayout(text, fontSize.toFloat(), fontFamily, measurer, canvasW, canvasH)
        }
        val aChars = minOf(layout.chars.size, FxTuning.CINE_A_MAX_CHARS.toInt())
        val aStep = FxTuning.CINE_A_CHAR_MS + FxTuning.CINE_A_GAP_MS
        val aDur = aChars * aStep
        val cStart = aDur + FxTuning.CINE_B_BLANK_MS
        val cDur = maxOf(0, layout.chars.size - 1) * FxTuning.CINE_C_STAGGER_MS + FxTuning.CINE_C_FLIGHT_MS
        val dStart = cStart + cDur
        val dLineDur = maxOf(0, layout.lineCount - 1) * FxTuning.CINE_D_LINE_STAGGER_MS +
            FxTuning.CINE_D_LINE_BOUNCE_MS
        val dGroupStart = if (layout.lineCount > 1) dStart + dLineDur - 160f else dStart
        val totalMs = dGroupStart + FxTuning.CINE_D_GROUP_MS + FxTuning.CINE_HOLD_MS

        val cycle = remember { Animatable(0f) }
        LaunchedEffect(totalMs, replayToken, text, fontSize, fontFamily) {
            cycle.snapTo(0f)
            while (isActive) {
                cycle.animateTo(
                    1f, animationSpec = tween(totalMs.toInt().coerceAtLeast(1000), easing = LinearEasing)
                )
                cycle.snapTo(0f)
            }
        }
        val elapsed = cycle.value * totalMs

        val glowColor = hsv(glowHue, 0.55f, 1f).copy(alpha = 0.42f)
        // 预测量每个字符一次，绘制时按需走纯色 / 渐变 brush 重载，避免每帧重新排版
        val charLayouts = remember(layout.chars, layout.fontSp, fontFamily, measurer) {
            layout.chars.map { ch ->
                measurer.measure(ch.char, TextStyle(fontSize = layout.fontSp.sp, fontFamily = fontFamily))
            }
        }
        val glowShadow = Shadow(blurRadius = 14f * density.density, color = glowColor, offset = Offset.Zero)
        val haloShadow = Shadow(
            blurRadius = 28f * density.density,
            color = glowColor.copy(alpha = 0.22f),
            offset = Offset.Zero
        )

        Canvas(Modifier.fillMaxSize()) {
            // ---- 阶段 A：中心逐字出现→停留→消失（不是并排）----
            if (elapsed < aDur) {
                val slot = (elapsed / aStep).toInt().coerceIn(0, aChars - 1)
                val local = ((elapsed - slot * aStep) / FxTuning.CINE_A_CHAR_MS).coerceIn(0f, 1f)
                val alpha = when {
                    local < 0.24f -> local / 0.24f
                    local < 0.72f -> 1f
                    else -> (1f - local) / 0.28f
                }.coerceIn(0f, 1f)
                val ch = layout.chars[slot]
                val drawPos = Offset(layout.centerX - ch.w / 2f, layout.centerY - layout.lineHeight / 2f)
                val pivot = Offset(layout.centerX, layout.centerY)
                scale(0.92f + 0.08f * alpha, 0.92f + 0.08f * alpha, pivot = pivot) {
                    drawCineChar(charLayouts[slot], drawPos, color, brush, alpha * 0.60f, haloShadow)
                    drawCineChar(charLayouts[slot], drawPos, color, brush, alpha, glowShadow)
                }
                return@Canvas
            }
            // ---- 阶段 B：清空留白 ----
            if (elapsed < cStart) return@Canvas

            // ---- 阶段 D2：整组弹性补间缩放 / 呼吸 ----
            val groupT = ((elapsed - dGroupStart) / FxTuning.CINE_D_GROUP_MS).coerceIn(0f, 1f)
            val groupScale = if (elapsed >= dGroupStart && groupT < 1f)
                1f + 0.055f * dampedSpring(groupT, 2.2f, 3.8f) else 1f

            scale(groupScale, groupScale, pivot = Offset(layout.centerX, layout.centerY)) {
                // ---- 阶段 C：四面八方飞入 + 运动拖影；阶段 D1：逐行弹性回弹 ----
                layout.chars.forEachIndexed { idx, ch ->
                    val ct = (elapsed - cStart - idx * FxTuning.CINE_C_STAGGER_MS) / FxTuning.CINE_C_FLIGHT_MS
                    if (ct < 0f) return@forEachIndexed
                    val ct01 = ct.coerceIn(0f, 1f)
                    val e = easeOutBack(ct01)
                    val pos = Offset(
                        ch.originX + (ch.x - ch.originX) * e + ch.arcX * sin((ct01 * PI).toFloat()),
                        ch.originY + (ch.y - ch.originY) * e
                    )
                    val alpha = (ct * 3.6f).coerceIn(0f, 1f)
                    val rot = ch.startRot * (1f - e)
                    val cScale = 1f + 0.28f * (1f - e)
                    val ec = e.coerceIn(0f, 1.1f)

                    // 3 层运动拖影（仅飞行途中）
                    if (ct < 1f) {
                        for (k in 1..FxTuning.CINE_C_TRAIL_STEPS) {
                            val tt = ct - k * 0.045f
                            if (tt <= 0f) continue
                            val tt01 = tt.coerceIn(0f, 1f)
                            val te = easeOutBack(tt01)
                            val tPos = Offset(
                                ch.originX + (ch.x - ch.originX) * te + ch.arcX * sin((tt01 * PI).toFloat()),
                                ch.originY + (ch.y - ch.originY) * te
                            )
                            val pivot = Offset(tPos.x + ch.w / 2f, tPos.y + layout.lineHeight / 2f)
                            rotate(ch.startRot * (1f - te), pivot = pivot) {
                                drawText(charLayouts[idx], color = color, topLeft = tPos,
                                    alpha = alpha * (0.30f / k))
                            }
                        }
                    }
                    // 多行时逐行阻尼回弹（单行跳过）
                    var lineDy = 0f
                    var lineScale = 1f
                    if (layout.lineCount > 1) {
                        val lt = (elapsed - dStart - ch.line * FxTuning.CINE_D_LINE_STAGGER_MS) /
                            FxTuning.CINE_D_LINE_BOUNCE_MS
                        if (lt in 0f..1f) {
                            lineScale = 1f + 0.05f * dampedSpring(lt, 3.0f, 4.2f)
                            lineDy = -10f * density.density * dampedSpring(lt, 2.2f, 3.8f)
                        }
                    }
                    val drawPos = Offset(pos.x, pos.y + lineDy)
                    val pivot = Offset(drawPos.x + ch.w / 2f, drawPos.y + layout.lineHeight / 2f)
                    val finalScale = (cScale * lineScale).coerceIn(0.7f, 1.4f)
                    scale(finalScale, finalScale, pivot = pivot) {
                        rotate(ch.startRot * (1f - ec), pivot = pivot) {
                            drawCineChar(charLayouts[idx], drawPos, color, brush, alpha * 0.55f, haloShadow)
                            drawCineChar(charLayouts[idx], drawPos, color, brush, alpha, glowShadow)
                        }
                    }
                }
            }
        }
    }
}

/** V3.2 四段式特效专用全色域柔和极光背景：深空底 + 4 个漂移色团 + 暗角 + 星尘 */
@Composable
private fun CinematicGradientBackground(hue: Float, phase: Float, modifier: Modifier) {
    val density = LocalDensity.current
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val rad = maxOf(w, h)
        drawRect(
            brush = Brush.linearGradient(
                listOf(hsv(hue, 0.55f, 0.10f), hsv(hue + 55f, 0.50f, 0.06f), hsv(hue + 165f, 0.48f, 0.11f)),
                start = Offset(0f, 0f), end = Offset(w, h)
            ),
            size = size
        )
        val a = phase * 2f * PI.toFloat()
        val blobs = listOf(
            floatArrayOf(0.20f + 0.07f * sin(a), 0.22f + 0.06f * cos(a), hue),
            floatArrayOf(0.80f + 0.06f * cos(a), 0.24f + 0.07f * sin(a), hue + 90f),
            floatArrayOf(0.24f + 0.06f * sin(a + 1.4f), 0.78f + 0.06f * cos(a + 1.4f), hue + 180f),
            floatArrayOf(0.78f + 0.07f * cos(a + 2.3f), 0.76f + 0.06f * sin(a + 2.3f), hue + 270f)
        )
        blobs.forEach { b ->
            val c = Offset(w * b[0], h * b[1])
            val r = rad * 0.52f
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(hsv(b[2], 0.72f, 0.40f).copy(alpha = 0.44f), Color.Transparent),
                    center = c, radius = r
                ),
                radius = r, center = c, blendMode = BlendMode.Screen
            )
        }
        drawRect(
            brush = Brush.radialGradient(
                listOf(Color.Transparent, Color(0x8A000000)),
                center = Offset(w / 2f, h / 2f), radius = rad * 0.78f
            ),
            size = size
        )
        for (i in 0 until 42) {
            val sx = (((i * 173) % 100) / 100f) * w
            val sy = (((i * 97) % 100) / 100f) * h
            val twinkle = 0.25f + 0.55f * abs(sin(a + i * 0.7f))
            drawCircle(
                Color.White.copy(alpha = 0.18f * twinkle),
                radius = 1.2f * density.density, center = Offset(sx, sy)
            )
        }
    }
}

/**
 * V1.9 3D 立体文字：按参考 text-shadow-3d 重做，做出真正的"彩色厚度"而非黑色暗影。
 * ① 堆叠 6 层，每层右下偏移 1 个单位，颜色由深到浅逐级过渡（每往下一层加深一档）；
 * ② 凹陷高光 0 1px：主字底部一条浅色亮边 + 顶部暗影；
 * ③ 透视距离 600px + 悬停倾斜 18°：用缓慢往返动画模拟鼠标 hover 弹出（手机无 hover）。
 * 教学注释：Compose 里 text-shadow 的多层堆叠用多个 Text 叠放实现；graphicsLayer 的
 * cameraDistance 对应 CSS perspective，rotationX 对应 rotateX。
 */
@Composable
private fun Extruded3DText(
    text: String, mainStyle: TextStyle, strokeStyle: TextStyle?, plateColor: Color?,
    modifier: Modifier,
    /** V2.4 需求3：静态模式下允许换行，但保留全部 14 层厚度与透视倾斜 */
    static: Boolean = false
) {
    val density = LocalDensity.current
    val tiltTransition = rememberInfiniteTransition(label = "tilt3d")
    val tilt by tiltTransition.animateFloat(
        0f, FxTuning.TEXT_3D_TILT_DEG,
        infiniteRepeatable(tween<Float>(2600, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "tilt3dAngle"
    )
    // V2.2 需求6：强化立体感——厚度层数 6→14、每层偏移 1dp→2.2dp，
    // 色阶从最远层深蓝黑 (#0A1440) 逐级过渡到最近层亮蓝 (#6FA8FF)，
    // 再叠加一层深色投射阴影，让"厚度"在暗背景上也能一眼看出。
    val layers = FxTuning.TEXT_3D_LAYERS.coerceAtLeast(2)
    val extrudeColors = (0 until layers).map { idx ->
        val t = idx.toFloat() / (layers - 1).toFloat()
        lerp(Color(0xFF0A1440), Color(0xFF6FA8FF), t)
    }
    // 阴影层不能用渐变 brush（否则每层都是彩色而非厚度色阶），先去掉 brush 再设纯色。
    // TextStyle.copy 有两个重载（带 color / 带 brush），不能同时传两者，必须分两步。
    val noBrushStyle = mainStyle.copy(brush = null)
    /** 所有厚度层共用同一换行/单行策略，保证静态与滚动的立体感完全一致 */
    @Composable
    fun LayerText(style: TextStyle, layerModifier: Modifier = Modifier) {
        Text(
            text, style = style,
            maxLines = if (static) Int.MAX_VALUE else 1,
            softWrap = static, overflow = TextOverflow.Visible,
            modifier = if (static) Modifier.fillMaxWidth().then(layerModifier) else layerModifier
        )
    }
    Box(
        modifier
            .graphicsLayer {
                cameraDistance = 600f * density.density   // 透视距离 600px
                rotationX = tilt                          // 悬停倾斜 0→24°
                rotationZ = -2f                           // 轻微斜置强化透视体积感
            }
            .drawBehind {
                if (plateColor != null) {
                    drawRoundRect(color = plateColor, topLeft = Offset.Zero, size = size,
                        cornerRadius = CornerRadius(14.dp.toPx()))
                }
            }
    ) {
        // 投射阴影：落在最远厚度层之后，形成"离屏悬浮"的纵深
        LayerText(
            style = noBrushStyle.copy(
                color = Color(0xFF060A20),
                shadow = Shadow(color = Color(0xCC000000), offset = Offset(8f, 10f), blurRadius = 12f)
            ),
            layerModifier = Modifier.offset(
                x = (layers * FxTuning.TEXT_3D_STEP_DP + 3f).dp,
                y = (layers * FxTuning.TEXT_3D_STEP_DP + 3f).dp
            )
        )
        // 从最深一层画到最浅一层，每层右下偏移 i×TEXT_3D_STEP_DP，色阶逐级变浅
        for (i in layers downTo 1) {
            LayerText(
                style = noBrushStyle.copy(
                    color = extrudeColors[layers - i],
                    shadow = Shadow(color = Color(0x66000000), offset = Offset(1f, 1f), blurRadius = 1f)
                ),
                layerModifier = Modifier.offset(
                    x = (i * FxTuning.TEXT_3D_STEP_DP).dp,
                    y = (i * FxTuning.TEXT_3D_STEP_DP).dp
                )
            )
        }
        // 凹陷高光：底部 1px 浅色亮边（0 1px 0 #f2f5ff）+ 顶部暗影
        LayerText(
            style = noBrushStyle.copy(
                color = Color.Transparent,
                shadow = Shadow(color = Color(0xFFF2F5FF), offset = Offset(0f, 1f), blurRadius = 0f)
            )
        )
        if (strokeStyle != null) LayerText(style = strokeStyle)
        LayerText(style = mainStyle)
    }
}

/**
 * V1.9 打字机文字：参考 typewriter-effect 的 JS 逐字输入/清空循环，按用户反馈彻底去特效。
 *   - 文字/光标用系统默认样式：无渐变 brush、无阴影、无描边，不再闪动；
 *   - 光标是末尾一个方块（AnnotatedString 底色块），其后绝不再出现任何文字；
 *   - 文字位置固定不滚动，屏幕放不下自动换行（softWrap），起始位置由外层 Box 对齐决定；
 *   - 打完 → 停留 1.8s → 一次性清空 → 停 0.6s → 再循环（清空按参考页"显示完成后清空"语义）。
 * 教学注释：光标用 SpanStyle 给末尾空格加背景色实现，比字形 "▌" 更可控且各字体一致。
 */
@Composable
private fun TypewriterText(
    text: String,
    fontSize: Int,
    color: Color,
    fontFamily: FontFamily,
    modifier: Modifier = Modifier
) {
    var shown by remember { mutableIntStateOf(0) }
    var caretVisible by remember { mutableStateOf(true) }
    LaunchedEffect(text) {
        while (isActive) {
            // 逐字敲出（速度由 FxTuning.TYPEWRITER_CHAR_DELAY_MS 控制）
            while (shown < text.length) { delay(FxTuning.TYPEWRITER_CHAR_DELAY_MS); shown++ }
            delay(1800)                       // 显示完成后停留
            shown = 0                         // 一次性清空（不再逐字删除）
            delay(600)                        // 清空后停顿，再进入下一轮
        }
    }
    LaunchedEffect(Unit) {
        while (isActive) {
            delay(FxTuning.TYPEWRITER_CARET_BLINK_MS)
            caretVisible = !caretVisible
        }
    }
    // 系统纯文字：不套 brush / shadow / 描边
    val plain = TextStyle.Default.copy(
        fontFamily = fontFamily, fontSize = fontSize.sp, color = color,
        textAlign = TextAlign.Start
    )
    val caretColor = color.copy(alpha = FxTuning.TYPEWRITER_CARET_ALPHA)
    val annotated = buildAnnotatedString {
        append(text.take(shown))
        if (caretVisible) {
            // V2.0：光标收窄——单个窄空格 + 字号倍率；宽度/颜色均由 FxTuning 控制
            withStyle(
                SpanStyle(
                    background = caretColor, color = caretColor,
                    fontSize = (fontSize * FxTuning.TYPEWRITER_CARET_RATIO).sp
                )
            ) { append(" ") }
        }
    }
    Text(
        annotated, style = plain, modifier = modifier,
        softWrap = true, maxLines = Int.MAX_VALUE
    )
}

/** V1.8 时间文字：实时日期时间星期，用常规可读渲染（配色由主题 textGradient + 阴影承担） */
@Composable
private fun TimeText(
    text: String, mainStyle: TextStyle, strokeStyle: TextStyle?, plateColor: Color?,
    modifier: Modifier, static: Boolean = false
) = ReadableText(text, mainStyle, strokeStyle, plateColor, modifier, static = static)

/**
 * 补间动画文字：alpha / scale / rotate / translate 四类补间，
 * 刻意使用四个不同周期与不同缓动，避免"同一个文字颜色/动作变化太小"。
 */
@Composable
private fun TweenDecoratedText(
    text: String, mainStyle: TextStyle, strokeStyle: TextStyle?, plateColor: Color?,
    modifier: Modifier, static: Boolean = false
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
        },
        static = static
    )
}

/** 带自适应可读性层的文字：先画半透明底板，再画描边字，最后画主字 */
@Composable
private fun ReadableText(
    text: String,
    mainStyle: TextStyle,
    strokeStyle: TextStyle?,
    plateColor: Color?,
    modifier: Modifier = Modifier,
    /** V2.3 需求7：静态模式允许换行并显示全部文字 */
    static: Boolean = false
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
            if (static) {
                Text(text, style = strokeStyle, modifier = Modifier.fillMaxWidth())
            } else {
                Text(text, style = strokeStyle, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
            }
        }
        if (static) {
            Text(text, style = mainStyle, modifier = Modifier.fillMaxWidth())
        } else {
            Text(text, style = mainStyle, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
        }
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

    // V2.8 需求4：预置主题只按 marqueeTheme 精确匹配；无匹配则为 -1（全部不选中，也不自动定位）
    val currentThemeIndex by remember(settings.marqueeTheme) {
        derivedStateOf { MARQUEE_THEMES.indexOfFirst { it.id == settings.marqueeTheme } }
    }
    LaunchedEffect(currentThemeIndex) {
        if (currentThemeIndex >= 0) themeListState.animateScrollToItem(currentThemeIndex)
    }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp).padding(bottom = 24.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("流光字幕设置", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "关闭") }
        }

        Text("预置主题（与特效下拉双向同步；选中特效后若主题不匹配则主题全部不选中）",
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

        // V3.4 需求2：字幕页左右滑行为（默认切换预置主题，可改为切换主页面）
        Text("字幕页左右滑", style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = settings.marqueeSwipeTheme,
                onClick = { scope.launch { store.setMarqueeSwipeTheme(true) } },
                label = { Text("切换预置主题（默认）") }
            )
            FilterChip(
                selected = !settings.marqueeSwipeTheme,
                onClick = { scope.launch { store.setMarqueeSwipeTheme(false) } },
                label = { Text("切换页面") }
            )
        }
        Text(
            "默认左右滑循环切换上面的预置主题并轻提示主题名；选「切换页面」则恢复全局左右滑切换主卡片。上下滑打开设置不受影响。",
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

        // V2.3 需求7：静态显示全部文字开关（打字机特效本身已固定不滚动）
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("文字不滚动（显示全部文字）", style = MaterialTheme.typography.bodyMedium)
                Text(
                    when (settings.marqueeEffect) {
                        "TYPEWRITER" -> "打字机特效本身固定位置逐字显示，无需开启此项"
                        "CINEMATIC_ASSEMBLE" -> "四段式特效自带循环时间轴，无需开启此项"
                        else -> "开启后停止横向滚动，自动换行完整显示整段字幕"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = settings.marqueeStatic,
                onCheckedChange = { scope.launch { store.setMarqueeStatic(it) } })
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
                label = { Text("特效（不选时为空白）") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(effectExpanded) },
                modifier = Modifier.menuAnchor().fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = effectExpanded, onDismissRequest = { effectExpanded = false }) {
                EFFECTS.forEach { (value, label) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            scope.launch {
                                // V2.8 需求4：当前预置主题的特效与新特效不一致时清掉主题选中态
                                val activeThemeEffect = MARQUEE_THEMES
                                    .firstOrNull { it.id == settings.marqueeTheme }?.effect
                                if (activeThemeEffect != value) markCustom()
                                store.setMarqueeEffect(value)
                            }
                            effectExpanded = false
                        }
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

/** V2.8 需求4：下拉列表找不到当前特效时返回空串（不误选中「标准滚动」） */
private fun effectLabel(value: String): String =
    EFFECTS.firstOrNull { it.first == value }?.second.orEmpty()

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

/** V1.8 预览：3 个新文字特效（3D 立体 / 打字机 / 实时时间样式）。 */
@Preview(name = "V1.8 新文字特效", showBackground = true, widthDp = 420)
@Composable
private fun NewTextEffectsPreview() {
    ShiLiTheme {
        Column(
            Modifier.fillMaxWidth().background(Color(0xFF0A0E1A)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            val g = hueGradient(230f, 4, 30f, 0.85f, 0.95f)
            Text("3D 立体文字 + 呼吸灯", color = Color.White, style = MaterialTheme.typography.labelMedium)
            TickerText("时历 3D", 40, Color.White, Brush.linearGradient(g), FontFamily.Default,
                "TEXT_3D", 0f, contrastColor = Color.Black.copy(alpha = 0.4f))
            Text("打字机文字 + 呼吸", color = Color.White, style = MaterialTheme.typography.labelMedium)
            TickerText("时历 · 逐字敲出", 32, Color(0xFF7CFFB2), null, FontFamily.Monospace,
                "TYPEWRITER", 0f)
            Text("当前时间背景", color = Color.White, style = MaterialTheme.typography.labelMedium)
            TickerText("2026年12月21日 星期一 15:52:00", 28, Color(0xFFEAF2FF), null, FontFamily.Default,
                "TIME_BG", 0f)
        }
    }
}

/** V1.8 预览：矩阵雨背景（字符固定 + 原位淡出，纯 ASCII）。 */
@Preview(name = "V1.8 矩阵雨背景", showBackground = true, widthDp = 320, heightDp = 420)
@Composable
private fun MatrixRainPreview() {
    ShiLiTheme { MatrixRainBackground(Modifier.fillMaxSize()) }
}

/** V1.8 预览：Canvas 粒子（四周连线成团）与极光背景（朦胧混合）。 */
@Preview(name = "V1.8 Canvas粒子背景", showBackground = true, widthDp = 320, heightDp = 240)
@Composable
private fun ParticlesBgPreview() {
    ShiLiTheme {
        BackdropLayer("PARTICLES_BG", 232f, 0.3f, hueGradient(232f, 6, 45f, 0.9f, 0.98f),
            modifier = Modifier.fillMaxSize())
    }
}

@Preview(name = "V1.8 极光背景（朦胧）", showBackground = true, widthDp = 320, heightDp = 240)
@Composable
private fun AuroraBgPreview() {
    ShiLiTheme {
        BackdropLayer("AURORA_BG", 170f, 0.4f, hueGradient(170f, 6, 45f, 0.9f, 0.98f),
            modifier = Modifier.fillMaxSize())
    }
}

/** V1.9 预览：时间背景（日期时间星期作为水印大字）+ 呼吸时间背景。 */
@Preview(name = "V1.9 时间背景水印", showBackground = true, widthDp = 420, heightDp = 260)
@Composable
private fun TimeBgPreview() {
    ShiLiTheme {
        BackdropLayer(
            effect = "TIME_BG", hue = 215f, progress = 0.4f,
            textColors = hueGradient(215f, 6, 45f, 0.9f, 0.98f),
            nowText = "2026年12月21日 星期一 16:59:23",
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Preview(name = "V1.9 呼吸时间背景", showBackground = true, widthDp = 420, heightDp = 260)
@Composable
private fun TimeBgBreathPreview() {
    ShiLiTheme {
        BackdropLayer(
            effect = "TIME_BG_BREATH", hue = 205f, progress = 0.7f,
            textColors = hueGradient(205f, 6, 45f, 0.9f, 0.98f),
            nowText = "2026年12月21日 星期一 16:59:23",
            modifier = Modifier.fillMaxSize()
        )
    }
}

/** V1.9 预览：独立打字机文字（系统纯文字 + 方块光标，固定位置可换行）。 */
@Preview(name = "V1.9 打字机文字", showBackground = true, widthDp = 420)
@Composable
private fun TypewriterStandalonePreview() {
    ShiLiTheme {
        Box(Modifier.fillMaxWidth().background(Color(0xFF080B14)).padding(24.dp)) {
            TypewriterText(
                text = "时历 · 逐字敲出，屏幕放不下会自动换行显示完整内容",
                fontSize = 34, color = Color(0xFF7CFFB2), fontFamily = FontFamily.Monospace
            )
        }
    }
}

/** V2.1 预览：补间律动（多个不规则图形补间成规则八重花环）。 */
@Preview(name = "V2.1 补间律动背景", showBackground = true, widthDp = 360, heightDp = 360)
@Composable
private fun TweenMorphPreview() {
    ShiLiTheme {
        Box(Modifier.fillMaxSize().background(Color(0xFF0B0616))) {
            FullscreenEffect(
                effect = "TWEEN", progress = 0.6f, accent = Color(0xFFFFB74D),
                hue = 315f, textGradient = hueGradient(315f, 6, 45f, 0.9f, 0.98f),
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/** V2.1 预览：烟花绽放（升空弹 + 球面爆裂星点 + 金色火花）。 */
@Preview(name = "V2.1 烟花绽放", showBackground = true, widthDp = 360, heightDp = 420)
@Composable
private fun FireworksPreview() {
    ShiLiTheme {
        Box(Modifier.fillMaxSize()) {
            FireworksOverlay(Modifier.fillMaxSize(), previewMode = true)
            TickerText(
                text = "时历 · 烟花绽放", fontSize = 30, color = Color.White,
                brush = null, fontFamily = FontFamily.Default, effect = "FIREWORK", progress = 0f,
                contrastColor = Color.Black.copy(alpha = 0.6f), plateColor = null
            )
        }
    }
}

/** V2.3 预览：静态不滚动、完整显示全部文字（保留渐变/描边/阴影）。 */
@Preview(name = "V2.3 静态不滚动文字", showBackground = true, widthDp = 360, heightDp = 220)
@Composable
private fun StaticTickerPreview() {
    ShiLiTheme {
        Box(
            Modifier.fillMaxSize().background(Color(0xFF0B1020)).padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            TickerText(
                text = "时历 · 开启「文字不滚动」后，整段字幕会在此自动换行完整显示，不再左右循环滚动。",
                fontSize = 26, color = Color(0xFF4FC3F7),
                brush = null, fontFamily = FontFamily.Default, effect = "AURORA", progress = 0f,
                contrastColor = Color.Black.copy(alpha = 0.55f), plateColor = null,
                static = true
            )
        }
    }
}

/** V2.8 预览：数学公式飘动（由远及近、微放大，文字仍走渐变）。 */
@Preview(name = "V2.8 数学公式飘动", showBackground = true, widthDp = 360, heightDp = 220)
@Composable
private fun MathDriftPreview() {
    ShiLiTheme {
        Box(Modifier.fillMaxSize()) {
            MathDriftBackground(0.35f, 205f, Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                TickerText(
                    text = "时历 · 数学公式飘动", fontSize = 28, color = Color(0xFFE0F2FE),
                    brush = Brush.linearGradient(hueGradient(205f, 4, 30f, 0.85f, 0.95f)),
                    fontFamily = FontFamily.Default, effect = "MATH_DRIFT", progress = 0f,
                    contrastColor = Color.Black.copy(alpha = 0.6f), plateColor = null
                )
            }
        }
    }
}

/** V3.1 预览：LED 点阵屏（灯珠阵列 + 18 行二值化像素块文字）。 */
@Preview(name = "V3.1 LED 点阵屏", showBackground = true, widthDp = 360, heightDp = 220)
@Composable
private fun LedDisplayPreview() {
    ShiLiTheme {
        Box(Modifier.fillMaxSize()) {
            BackdropLayer("LED_DISPLAY", 16f, 0.4f, emptyList(), modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                TickerText(
                    text = "时历 · LED 点阵屏", fontSize = 30, color = Color(0xFFFF6B35),
                    brush = Brush.linearGradient(
                        listOf(Color(0xFFFF3B30), Color(0xFFFF7A29), Color(0xFFFFB300))
                    ), fontFamily = FontFamily.Monospace, effect = "LED_DISPLAY", progress = 0f,
                    contrastColor = null, plateColor = null
                )
            }
        }
    }
}

/** V3.2 预览：全色域柔和极光背景 + 珠白柔光文字 */
@Preview(name = "V3.2 逐字闪现·飞入汇聚背景", showBackground = true, widthDp = 360, heightDp = 220)
@Composable
private fun CinematicAssemblePreview() {
    ShiLiTheme {
        Box(Modifier.fillMaxSize()) {
            CinematicGradientBackground(210f, 0.32f, Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "逐字闪现 · 飞入汇聚", color = Color(0xFFFFF8F0), fontSize = 26.sp,
                    fontFamily = FontFamily.SansSerif,
                    style = TextStyle(
                        shadow = Shadow(blurRadius = 16f, color = Color(0xAA88CCFF), offset = Offset.Zero)
                    )
                )
            }
        }
    }
}
