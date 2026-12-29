/*
 * MarqueeThemes.kt —— 流光字幕预置主题（V1.6 渐变分层 + 粒子/补间特效）
 * ============================================================================
 * V1.6 需求4：四个渐变主题采用完全不同的背景绘制方式，彻底告别"四个主题一个样"：
 *   · 深空星云 NEBULA   → 线性渐变 LinearGradient（Brush.linearGradient）
 *   · 落日余晖 SUNSET   → 径向渐变 RadialGradient（Brush.radialGradient）
 *   · 碧海流光 OCEAN    → 扫描渐变 SweepGradient（Brush.sweepGradient）
 *   · 极光全色域 AURORA → 流光极光背景（多层径向光斑 + screen 混合 + 漂移）
 *   四种背景均无任何"条状传送带"底纹；文字统一带阴影。
 * V1.6 需求3：黑客代码雨推倒重做——纯黑底、ASCII 字母数字雨滴、文字动态色相渐变。
 * V1.6 需求5：文字色相周期 textHuePeriod 与背景色相周期 huePeriod 分离，默认不同。
 * V1.6 需求6：新增粒子特效 PARTICLE、补间动画特效 TWEEN。
 * ============================================================================
 * V1.5 保留：hueBase/hueSpan/huePeriod 动态色相；每主题独立色相区间；
 * V1.4 保留：textGradient / bgGradient（"|"分隔多色停）、contrastOutline。
 * 教学注释：
 *   - hueBase = -1f 表示不使用动态色相，回退静态渐变（兼容旧主题与手动配色）。
 *   - textHuePeriod <= 0 时由 DataStore 取 huePeriod*0.46，确保文字与背景周期不同。
 */
package com.shili.calendar.util

data class MarqueeTheme(
    val id: String,
    val label: String,
    val textColor: String,
    val textColorEnd: String,
    val bgColor: String,
    val bgColorEnd: String,
    val fontKeyword: String,
    val effect: String,
    val position: String,
    val speed: Int,
    val fontSize: Int,
    val gap: Int,
    // V1.4：多色渐变（"|"分隔）；为空表示沿用 2 色旧逻辑
    val textGradient: String = "",
    val bgGradient: String = "",
    val contrastOutline: Boolean = false,
    // V1.5：动态色相——hueBase<0 关闭；hueSpan 波动幅度；huePeriod 背景色相一轮毫秒
    val hueBase: Float = -1f,
    val hueSpan: Float = 0f,
    val huePeriod: Int = 10000,
    // V1.6：文字色相周期（ms），与背景周期不同→同一文字颜色变化明显
    val textHuePeriod: Int = 0
)

/** V1.3 基础主题（V2.8 按用户要求删除「黑客帝国 MATRIX」预置主题） */
private val BASE_THEMES = listOf(
    MarqueeTheme(
        id = "CYBER", label = "赛博霓虹",
        textColor = "#FF2BD6", textColorEnd = "#00E5FF",
        bgColor = "#0A0014", bgColorEnd = "#001B2E",
        fontKeyword = "Bold", effect = "NEON", position = "CENTER",
        speed = 80, fontSize = 48, gap = 5
    ),
    MarqueeTheme(
        id = "HOLO", label = "全息投影",
        textColor = "#E0F7FA", textColorEnd = "#29B6F6",
        bgColor = "#071027", bgColorEnd = "#0D3B66",
        fontKeyword = "Sans", effect = "HOLOGRAM", position = "CENTER",
        speed = 70, fontSize = 44, gap = 4
    ),
    MarqueeTheme(
        id = "AURORA", label = "极光清新",
        textColor = "#B9FBC0", textColorEnd = "#81D4FA",
        bgColor = "#062B2A", bgColorEnd = "#123B4A",
        fontKeyword = "Sans", effect = "FADE", position = "CENTER",
        speed = 55, fontSize = 42, gap = 4
    ),
    MarqueeTheme(
        id = "MINT", label = "薄荷清风",
        textColor = "#1B5E20", textColorEnd = "#00796B",
        bgColor = "#F1F8E9", bgColorEnd = "#E0F7FA",
        fontKeyword = "Serif", effect = "SHADOW", position = "CENTER",
        speed = 45, fontSize = 40, gap = 3
    ),
    MarqueeTheme(
        id = "SAND", label = "暖沙舒适",
        textColor = "#5D4037", textColorEnd = "#B26A00",
        bgColor = "#FFF8E1", bgColorEnd = "#FBE9E7",
        fontKeyword = "Serif", effect = "BLINK", position = "CENTER",
        speed = 35, fontSize = 40, gap = 3
    ),
    MarqueeTheme(
        id = "GOLD", label = "鎏金庆典",
        textColor = "#FFD700", textColorEnd = "#FF6F00",
        bgColor = "#1A1200", bgColorEnd = "#3D1F00",
        fontKeyword = "Bold", effect = "NEON", position = "TOP",
        speed = 60, fontSize = 50, gap = 4
    ),
    MarqueeTheme(
        id = "ICE", label = "冰川激光",
        textColor = "#FFFFFF", textColorEnd = "#7DD3FC",
        bgColor = "#030712", bgColorEnd = "#111827",
        fontKeyword = "Mono", effect = "LASER", position = "CENTER",
        speed = 90, fontSize = 46, gap = 4
    )
)

/**
 * V1.6 动态渐变主题：四种背景绘制方式各不相同 + 代码雨 + 粒子 + 补间。
 * 文字 = HSV(hue, 0.82, 0.98) 鲜艳渐变 + 阴影；背景按 effect 采用不同 Brush。
 */
private val V16_THEMES = listOf(
    // ---- 极光全色域：多层径向光斑 + screen 混合 + 漂移（yuemiu 极光背景思路）----
    MarqueeTheme(
        id = "AURORA_FULL", label = "极光全色域",
        textColor = "#FFFFFF", textColorEnd = "#B9FBC0",
        bgColor = "#05060F", bgColorEnd = "#0C1330",
        fontKeyword = "Sans", effect = "AURORA", position = "CENTER",
        speed = 55, fontSize = 46, gap = 4,
        textGradient = "#B9FBC0|#81D4FA|#F8BBD0|#A5F3FC",
        bgGradient = "#4F6EF7|#22D3EE|#A855F7|#F472B6|#34D399",
        contrastOutline = true,
        hueBase = 150f, hueSpan = 100f, huePeriod = 12600, textHuePeriod = 5300
    ),
    // ---- 深空星云：线性渐变 LinearGradient（斜向多色 + 星点）----
    MarqueeTheme(
        id = "NEBULA", label = "深空星云",
        textColor = "#FFFFFF", textColorEnd = "#D1C4E9",
        bgColor = "#05030F", bgColorEnd = "#1A0B2E",
        fontKeyword = "Bold", effect = "NEBULA", position = "CENTER",
        speed = 65, fontSize = 48, gap = 5,
        textGradient = "#E1BEE7|#B388FF|#80D8FF|#F0E6FF",
        bgGradient = "#0A0618|#3B1C6E|#1A237E|#4A148C|#0A0618",
        contrastOutline = true,
        hueBase = 282f, hueSpan = 55f, huePeriod = 11700, textHuePeriod = 6100
    ),
    // ---- 碧海流光：扫描渐变 SweepGradient（绕中心旋转）----
    MarqueeTheme(
        id = "OCEAN", label = "碧海流光",
        textColor = "#FFFFFF", textColorEnd = "#84FFFF",
        bgColor = "#001018", bgColorEnd = "#00323E",
        fontKeyword = "Serif", effect = "OCEAN", position = "CENTER",
        speed = 45, fontSize = 44, gap = 4,
        textGradient = "#84FFFF|#4FC3F7|#B2FFEB|#E0FFFF",
        bgGradient = "#00212B|#006064|#00ACC1|#004D5E|#00212B",
        contrastOutline = true,
        hueBase = 190f, hueSpan = 48f, huePeriod = 13100, textHuePeriod = 7300
    ),
    // ---- 落日余晖：径向渐变 RadialGradient（中心亮点向外晕开）----
    MarqueeTheme(
        id = "SUNSET", label = "落日余晖",
        textColor = "#FFF8E1", textColorEnd = "#FFB74D",
        bgColor = "#1A0508", bgColorEnd = "#4A1018",
        fontKeyword = "Serif", effect = "SUNSET", position = "CENTER",
        speed = 40, fontSize = 46, gap = 4,
        textGradient = "#FFF8E1|#FFCC80|#FF8A65|#FFE0B2",
        bgGradient = "#FFAB40|#FF6D00|#B71C1C|#3E0A12|#1A0508",
        contrastOutline = true,
        hueBase = 22f, hueSpan = 32f, huePeriod = 10100, textHuePeriod = 4700
    ),
    // ---- 黑客代码雨：纯黑底 + ASCII 字母数字雨 + 文字动态色相 ----
    MarqueeTheme(
        id = "MATRIX_RAIN", label = "黑客代码雨",
        textColor = "#39FF14", textColorEnd = "#B9FF66",
        bgColor = "#000000", bgColorEnd = "#000000",
        fontKeyword = "Mono", effect = "MATRIX_RAIN", position = "CENTER",
        speed = 58, fontSize = 50, gap = 4,
        textGradient = "#39FF14|#00E676|#B9FF66|#C8FFE0",
        bgGradient = "",
        contrastOutline = true,
        hueBase = 125f, hueSpan = 22f, huePeriod = 9700, textHuePeriod = 3900
    ),
    // ---- 矩阵雨背景（V2.8 前移至黑客代码雨后、粒子星爆前；纯 ASCII，字号 20）----
    MarqueeTheme(
        id = "MATRIX_RAIN_BG", label = "矩阵雨背景",
        textColor = "#00FF41", textColorEnd = "#C8FFD4",
        bgColor = "#02080A", bgColorEnd = "#000000",
        fontKeyword = "Mono", effect = "MATRIX_RAIN_BG", position = "CENTER",
        speed = 60, fontSize = 48, gap = 4,
        textGradient = "#00FF41|#C8FFD4|#39FF14|#EAFFE4",
        bgGradient = "",
        contrastOutline = true,
        hueBase = 125f, hueSpan = 20f, huePeriod = 9200, textHuePeriod = 3800
    ),
    // ---- 粒子星爆：参考 Particle 的爆炸粒子，自研 Canvas 粒子系统 ----
    MarqueeTheme(
        id = "PARTICLE", label = "粒子星爆",
        textColor = "#FFFFFF", textColorEnd = "#7DD3FC",
        bgColor = "#04060F", bgColorEnd = "#0A0620",
        fontKeyword = "Sans", effect = "PARTICLE", position = "CENTER",
        speed = 62, fontSize = 48, gap = 5,
        textGradient = "#FFFFFF|#7DD3FC|#B388FF|#F472B6|#FDE68A",
        bgGradient = "#0A1030|#1A0B3A|#04060F",
        contrastOutline = true,
        hueBase = 205f, hueSpan = 155f, huePeriod = 8300, textHuePeriod = 5100
    ),
    // ---- 补间律动：alpha/scale/rotate/translate 四类补间组合 ----
    MarqueeTheme(
        id = "TWEEN", label = "补间律动",
        textColor = "#FFFFFF", textColorEnd = "#FFB74D",
        bgColor = "#0B0616", bgColorEnd = "#1A0B24",
        fontKeyword = "Bold", effect = "TWEEN", position = "CENTER",
        speed = 50, fontSize = 48, gap = 5,
        textGradient = "#FFFFFF|#FFB74D|#F472B6|#A855F7|#22D3EE",
        bgGradient = "#1A0B2E|#0B0616|#2D1B4E",
        contrastOutline = true,
        hueBase = 315f, hueSpan = 125f, huePeriod = 10900, textHuePeriod = 5700
    ),
    // ---- 霓虹矩阵：扩散光晕波纹（V1.5 保留）----
    MarqueeTheme(
        id = "NEON_GRID", label = "霓虹矩阵",
        textColor = "#EAFFFF", textColorEnd = "#00E5FF",
        bgColor = "#04060F", bgColorEnd = "#0A1030",
        fontKeyword = "Mono", effect = "NEON_GRID", position = "CENTER",
        speed = 70, fontSize = 48, gap = 5,
        textGradient = "#EAFFFF|#00E5FF|#FF2BD6|#7C4DFF",
        bgGradient = "#04060F|#0A1030|#1A0B3A",
        contrastOutline = true,
        hueBase = 190f, hueSpan = 70f, huePeriod = 7000, textHuePeriod = 3300
    ),
    // ============ V1.7 新增 6 个参考 yuemiu 组件的全屏背景特效 ============
    // 动态网格渐变
    MarqueeTheme(
        id = "MESH_GRADIENT", label = "动态网格渐变",
        textColor = "#FFFFFF", textColorEnd = "#F8BBD0",
        bgColor = "#0A0D16", bgColorEnd = "#161029",
        fontKeyword = "Sans", effect = "MESH_GRADIENT", position = "CENTER",
        speed = 52, fontSize = 46, gap = 4,
        textGradient = "#FFFFFF|#A5F3FC|#F8BBD0|#C4B5FD",
        bgGradient = "#7C3AED|#06B6D4|#F59E0B|#10B981|#F472B6",
        contrastOutline = true,
        hueBase = 265f, hueSpan = 95f, huePeriod = 9800, textHuePeriod = 4300
    ),
    // 极光背景（yuemiu 原版配色）
    MarqueeTheme(
        id = "AURORA_BG", label = "极光背景",
        textColor = "#FFFFFF", textColorEnd = "#A5F3FC",
        bgColor = "#05060F", bgColorEnd = "#0C1330",
        fontKeyword = "Sans", effect = "AURORA_BG", position = "CENTER",
        speed = 48, fontSize = 48, gap = 4,
        textGradient = "#FFFFFF|#A5F3FC|#C4B5FD|#F9A8D4",
        bgGradient = "#4F6EF7|#22D3EE|#A855F7|#F472B6|#34D399",
        contrastOutline = true,
        hueBase = 170f, hueSpan = 110f, huePeriod = 14200, textHuePeriod = 5600
    ),
    // 气泡背景
    MarqueeTheme(
        id = "BUBBLE_BG", label = "气泡背景",
        textColor = "#FFFFFF", textColorEnd = "#BBDEFB",
        bgColor = "#0E1A3A", bgColorEnd = "#0B2A4A",
        fontKeyword = "Sans", effect = "BUBBLE_BG", position = "CENTER",
        speed = 42, fontSize = 46, gap = 4,
        textGradient = "#FFFFFF|#BBDEFB|#B3E5FC|#E1F5FE",
        bgGradient = "#0E1A3A|#0B2A4A|#1565C0",
        contrastOutline = true,
        hueBase = 205f, hueSpan = 40f, huePeriod = 15200, textHuePeriod = 6200
    ),
    // Canvas 粒子
    MarqueeTheme(
        id = "PARTICLES_BG", label = "Canvas 粒子",
        textColor = "#FFFFFF", textColorEnd = "#93A9FF",
        bgColor = "#0F1117", bgColorEnd = "#171A24",
        fontKeyword = "Mono", effect = "PARTICLES_BG", position = "CENTER",
        speed = 55, fontSize = 46, gap = 4,
        textGradient = "#FFFFFF|#93A9FF|#B0BEC5|#8C9EFF",
        bgGradient = "#0F1117|#171A24|#1C2140",
        contrastOutline = true,
        hueBase = 232f, hueSpan = 35f, huePeriod = 8800, textHuePeriod = 4100
    ),
    // 渐变流动背景
    MarqueeTheme(
        id = "FLOW_BG", label = "渐变流动背景",
        textColor = "#FFFFFF", textColorEnd = "#FDE68A",
        bgColor = "#0F1117", bgColorEnd = "#1A1030",
        fontKeyword = "Sans", effect = "FLOW_BG", position = "CENTER",
        speed = 58, fontSize = 48, gap = 5,
        textGradient = "#FFFFFF|#FDE68A|#F9A8D4|#A5F3FC",
        bgGradient = "#4F6EF7|#F74F9E|#22D3EE|#FBBF24",
        contrastOutline = true,
        hueBase = 240f, hueSpan = 120f, huePeriod = 10400, textHuePeriod = 4900
    ),
    // ============ V1.8 新增 3 个文字特效主题 ============
    // 3D 立体文字：多层偏移堆叠 + 背景色相呼吸灯
    MarqueeTheme(
        id = "TEXT_3D", label = "3D 立体文字",
        textColor = "#FFFFFF", textColorEnd = "#8AB4FF",
        bgColor = "#070912", bgColorEnd = "#0C1330",
        fontKeyword = "Bold", effect = "TEXT_3D", position = "CENTER",
        speed = 42, fontSize = 56, gap = 5,
        textGradient = "#FFFFFF|#8AB4FF|#C4B5FD|#67E8F9",
        bgGradient = "#4F6EF7|#22D3EE|#A855F7",
        contrastOutline = true,
        hueBase = 230f, hueSpan = 130f, huePeriod = 9600, textHuePeriod = 4400
    ),
    // 打字机文字：逐字敲出 + 柔和背景呼吸
    MarqueeTheme(
        id = "TYPEWRITER", label = "打字机文字",
        textColor = "#7CFFB2", textColorEnd = "#B9FBC0",
        bgColor = "#080B14", bgColorEnd = "#101A2E",
        fontKeyword = "Mono", effect = "TYPEWRITER", position = "CENTER",
        speed = 38, fontSize = 42, gap = 4,
        textGradient = "#7CFFB2|#B9FBC0|#E0F7FA|#A5F3FC",
        bgGradient = "#0F2027|#203A43|#2C5364",
        contrastOutline = true,
        hueBase = 150f, hueSpan = 60f, huePeriod = 12000, textHuePeriod = 5200
    ),
    // 当前时间背景：实时日期时间星期作为背景水印大字 + 用户字幕在上层滚动
    MarqueeTheme(
        id = "TIME_BG", label = "当前时间背景",
        textColor = "#EAF2FF", textColorEnd = "#A5C8FF",
        bgColor = "#0B1020", bgColorEnd = "#131A38",
        fontKeyword = "Sans", effect = "TIME_BG", position = "BOTTOM",
        speed = 34, fontSize = 44, gap = 4,
        textGradient = "#EAF2FF|#A5C8FF|#C7D2FE|#93C5FD",
        bgGradient = "#0B1020|#131A38|#0A1626",
        contrastOutline = true,
        hueBase = 215f, hueSpan = 55f, huePeriod = 14000, textHuePeriod = 6800
    ),
    // V1.9 呼吸时间背景：同上，但背景光晕与时间水印一起做呼吸起伏
    MarqueeTheme(
        id = "TIME_BG_BREATH", label = "呼吸时间背景",
        textColor = "#F0F6FF", textColorEnd = "#BFD8FF",
        bgColor = "#0B1020", bgColorEnd = "#16213E",
        fontKeyword = "Sans", effect = "TIME_BG_BREATH", position = "BOTTOM",
        speed = 32, fontSize = 44, gap = 4,
        textGradient = "#F0F6FF|#BFD8FF|#C7D2FE|#A5C8FF",
        bgGradient = "#0B1020|#16213E|#0A1626",
        contrastOutline = true,
        hueBase = 205f, hueSpan = 70f, huePeriod = 9000, textHuePeriod = 5600
    ),
    // V2.1 烟花绽放：深黑夜空 + 彩色爆裂星点 + 金色尾迹火花，一个接一个间隔不固定
    MarqueeTheme(
        id = "FIREWORK", label = "烟花绽放",
        textColor = "#FFFFFF", textColorEnd = "#FFBF36",
        bgColor = "#03040C", bgColorEnd = "#0A0A1E",
        fontKeyword = "Bold", effect = "FIREWORK", position = "CENTER",
        speed = 46, fontSize = 48, gap = 5,
        textGradient = "#FFFFFF|#FFBF36|#FF8A80|#A5D8FF",
        bgGradient = "#03040C|#0A0A1E|#120B24",
        contrastOutline = true,
        hueBase = 32f, hueSpan = 40f, huePeriod = 11400, textHuePeriod = 4900
    ),
    // V2.8 新增：数学公式飘动——由远及近、微放大、飘动的公式/符号/计算式背景 + 文字渐变
    MarqueeTheme(
        id = "MATH_DRIFT", label = "数学公式飘动",
        textColor = "#E0F2FE", textColorEnd = "#A5F3FC",
        bgColor = "#03060F", bgColorEnd = "#0B1430",
        fontKeyword = "Sans", effect = "MATH_DRIFT", position = "CENTER",
        speed = 52, fontSize = 48, gap = 5,
        textGradient = "#E0F2FE|#A5F3FC|#C4B5FD|#67E8F9",
        bgGradient = "#03060F|#0B1430|#0A1030",
        contrastOutline = true,
        hueBase = 205f, hueSpan = 95f, huePeriod = 11800, textHuePeriod = 5100
    ),
    // V2.8 新增：LED 点阵屏——暗底灯珠阵列 + 暖橙红发光分段文字 + 扫描线
    MarqueeTheme(
        id = "LED_DISPLAY", label = "LED 点阵屏",
        textColor = "#FF6B35", textColorEnd = "#FFD166",
        bgColor = "#080405", bgColorEnd = "#1A0705",
        fontKeyword = "Mono", effect = "LED_DISPLAY", position = "CENTER",
        speed = 65, fontSize = 50, gap = 4,
        textGradient = "#FF3B30|#FF7A29|#FFB300|#FF3B30",
        bgGradient = "#080405|#1A0705",
        contrastOutline = false
    ),
    // V3.2 新增：逐字闪现·飞入汇聚——全色域柔和极光底 + 珠白柔光文字 + 四段式时序
    MarqueeTheme(
        id = "CINEMATIC_ASSEMBLE", label = "逐字闪现·飞入汇聚",
        textColor = "#FFF8F0", textColorEnd = "#CFE9FF",
        bgColor = "#070917", bgColorEnd = "#160B2A",
        fontKeyword = "Sans", effect = "CINEMATIC_ASSEMBLE", position = "CENTER",
        speed = 60, fontSize = 46, gap = 5,
        textGradient = "#FFFFFF|#D8ECFF|#FFE0F0|#FFF8D6",
        bgGradient = "#070917|#160B2A|#0B1C2E",
        contrastOutline = true,
        hueBase = -2f, hueSpan = 360f, huePeriod = 16000, textHuePeriod = 7200
    )
)

val MARQUEE_THEMES: List<MarqueeTheme> = BASE_THEMES + V16_THEMES

/** 按特效名给出默认色相基准（用户未套用主题、只从特效菜单选择时使用） */
fun hueBaseForEffect(effect: String): Float = when (effect) {
    "AURORA" -> 150f
    "NEBULA" -> 282f
    "OCEAN" -> 190f
    "SUNSET" -> 22f
    "MATRIX_RAIN" -> 125f
    "PARTICLE" -> 205f
    "TWEEN" -> 315f
    "NEON_GRID" -> 190f
    "MESH_GRADIENT" -> 265f
    "AURORA_BG" -> 170f
    "BUBBLE_BG" -> 205f
    "PARTICLES_BG" -> 232f
    "FLOW_BG" -> 240f
    "MATRIX_RAIN_BG" -> 125f
    "TEXT_3D" -> 230f
    "TYPEWRITER" -> 150f
    "TIME_BG" -> 215f
    "TIME_BG_BREATH" -> 205f
    "FIREWORK" -> 32f
    "MATH_DRIFT" -> 205f
    "LED_DISPLAY" -> 16f
    "CINEMATIC_ASSEMBLE" -> -2f  // 全色相 0..360 柔和极光循环
    "HUE_CYCLE" -> -2f  // 特殊值：全色相 0..360 循环一轮（AHK 桌面时钟原版风格）
    else -> -1f
}

/** 按特效名给出默认色相波动幅度 */
fun hueSpanForEffect(effect: String): Float = when (effect) {
    "HUE_CYCLE" -> 360f
    "AURORA" -> 100f
    "NEBULA" -> 55f
    "OCEAN" -> 48f
    "SUNSET" -> 32f
    "MATRIX_RAIN" -> 22f
    "PARTICLE" -> 155f
    "TWEEN" -> 125f
    "NEON_GRID" -> 70f
    "MESH_GRADIENT" -> 95f
    "AURORA_BG" -> 110f
    "BUBBLE_BG" -> 40f
    "PARTICLES_BG" -> 35f
    "FLOW_BG" -> 120f
    "MATRIX_RAIN_BG" -> 20f
    "TEXT_3D" -> 130f
    "TYPEWRITER" -> 60f
    "TIME_BG" -> 55f
    "TIME_BG_BREATH" -> 70f
    "FIREWORK" -> 40f
    "MATH_DRIFT" -> 95f
    "LED_DISPLAY" -> 12f
    "CINEMATIC_ASSEMBLE" -> 360f
    else -> 0f
}

/** 按关键字解析系统字体路径；未命中时优先回退无衬线字体，再回退系统默认 */
fun fontPathFor(keyword: String): String {
    if (keyword.isBlank()) return ""
    val fonts = SystemFonts.available()
    return fonts.firstOrNull { it.displayName.contains(keyword, ignoreCase = true) }?.path
        ?: fonts.firstOrNull { it.displayName.contains("Sans", ignoreCase = true) }?.path
        ?: ""
}
