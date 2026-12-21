/*
 * MarqueeThemes.kt —— 流光字幕预置主题（V1.5 动态渐变增强）
 * ============================================================================
 * V1.5 需求1（参考桌面时钟 AHK 的动态渐变）：
 *   - 新增 hueBase/hueSpan/huePeriod 三个字段，实现"色相随时间平滑流动"的动态渐变：
 *       当前色相 = hueBase + hueSpan * sin(2π·t/period)
 *     每个主题在自己的色相区间内来回流动，因此"颜色逐渐变化、看着不重复"。
 *   - 文字用高饱和鲜艳色渐变，背景用互补色 + 低饱和 + 高明度（浅色），
 *     二者天然对比清晰（与 AHK 桌面时钟 HSV(Hue,0.85,0.9) / HSV(Hue+180,0.15,0.92) 同原理）。
 *   - 删除"炸裂冲击""震撼波纹"两个主题；"霓虹矩阵"改为扩散光晕波纹效果。
 *   - "黑客代码雨"速度放慢，改用字母数字雨（绘制在 MarqueeTickerScreen）。
 * ============================================================================
 * V1.4：textGradient / bgGradient（"|"分隔多色停）、contrastOutline 自适应描边。
 * 教学注释：
 *   - 字体不写死路径：运行时按关键字在 SystemFonts.available() 中匹配，未命中回退默认。
 *   - hueBase = -1f 表示不使用动态色相，回退静态渐变（兼容旧主题与手动配色）。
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
    // V1.5 动态色相渐变：hueBase<0 表示关闭；hueSpan 为波动幅度；huePeriod 为一轮毫秒数
    val hueBase: Float = -1f,
    val hueSpan: Float = 0f,
    val huePeriod: Int = 10000
)

/** V1.3 的 8 套基础主题（静态配色，保留） */
private val BASE_THEMES = listOf(
    MarqueeTheme(
        id = "MATRIX", label = "黑客帝国",
        textColor = "#39FF14", textColorEnd = "#00E5A8",
        bgColor = "#000000", bgColorEnd = "#001A0A",
        fontKeyword = "Mono", effect = "MATRIX", position = "BOTTOM",
        speed = 100, fontSize = 44, gap = 4
    ),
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
 * V1.5 动态渐变主题：每个主题绑定独立色相区间，色相随时间平滑流动，互不重复。
 * 文字 = HSV(hue, 0.85, 0.95) 鲜艳渐变；背景 = HSV(hue+180, 0.16, 0.94) 互补浅色渐变。
 * 说明：textGradient/bgGradient 作为"静态兜底色"保留（动态色相关闭时仍可用）。
 */
private val V15_THEMES = listOf(
    MarqueeTheme(
        id = "AURORA_FULL", label = "极光全色域",
        textColor = "#FFFFFF", textColorEnd = "#B9FBC0",
        bgColor = "#061426", bgColorEnd = "#0B2E3A",
        fontKeyword = "Sans", effect = "AURORA", position = "CENTER",
        speed = 55, fontSize = 46, gap = 4,
        textGradient = "#B9FBC0|#81D4FA|#F8BBD0",
        bgGradient = "#061426|#0B2E3A|#123B4A",
        contrastOutline = true,
        // 绿(150°)为中心，±90° 流动：青绿→蓝→紫，极光观感
        hueBase = 150f, hueSpan = 90f, huePeriod = 9000
    ),
    MarqueeTheme(
        id = "NEBULA", label = "深空星云",
        textColor = "#FFFFFF", textColorEnd = "#D1C4E9",
        bgColor = "#0A0618", bgColorEnd = "#1A0B2E",
        fontKeyword = "Bold", effect = "NEBULA", position = "CENTER",
        speed = 65, fontSize = 48, gap = 5,
        textGradient = "#E1BEE7|#B388FF|#80D8FF",
        bgGradient = "#0A0618|#1A0B2E|#311B92",
        contrastOutline = true,
        // 紫(290°)为中心，±60° 流动：蓝紫→紫红→粉
        hueBase = 290f, hueSpan = 60f, huePeriod = 11000
    ),
    MarqueeTheme(
        id = "OCEAN", label = "碧海流光",
        textColor = "#FFFFFF", textColorEnd = "#84FFFF",
        bgColor = "#00212B", bgColorEnd = "#004D5E",
        fontKeyword = "Serif", effect = "AURORA", position = "CENTER",
        speed = 45, fontSize = 44, gap = 4,
        textGradient = "#84FFFF|#4FC3F7|#B2FFEB",
        bgGradient = "#00212B|#004D5E|#006064",
        contrastOutline = true,
        // 青(195°)为中心，±45° 流动：青绿→青→蓝，明显区别于极光
        hueBase = 195f, hueSpan = 45f, huePeriod = 13000
    ),
    MarqueeTheme(
        id = "SUNSET", label = "落日余晖",
        textColor = "#FFF8E1", textColorEnd = "#FFB74D",
        bgColor = "#2A0A12", bgColorEnd = "#5E1A2A",
        fontKeyword = "Serif", effect = "NEBULA", position = "CENTER",
        speed = 40, fontSize = 46, gap = 4,
        textGradient = "#FFF8E1|#FFCC80|#FF8A65",
        bgGradient = "#2A0A12|#5E1A2A|#8E2A3A",
        contrastOutline = true,
        // 橙(25°)为中心，±35° 流动：红→橙→金黄，暖色系
        hueBase = 25f, hueSpan = 35f, huePeriod = 12000
    ),
    MarqueeTheme(
        id = "MATRIX_RAIN", label = "黑客代码雨",
        textColor = "#39FF14", textColorEnd = "#B9FF66",
        bgColor = "#000000", bgColorEnd = "#001A0A",
        fontKeyword = "Mono", effect = "MATRIX_RAIN", position = "CENTER",
        // V1.5：速度由 110 放慢到 58 px/s，雨滴下落也放慢（在特效层控制）
        speed = 58, fontSize = 50, gap = 4,
        textGradient = "#39FF14|#00E676|#B9FF66",
        bgGradient = "#000000|#001A0A|#003D1A",
        contrastOutline = true,
        hueBase = 120f, hueSpan = 18f, huePeriod = 9000
    ),
    MarqueeTheme(
        id = "NEON_GRID", label = "霓虹矩阵",
        textColor = "#EAFFFF", textColorEnd = "#00E5FF",
        bgColor = "#04060F", bgColorEnd = "#0A1030",
        fontKeyword = "Mono", effect = "NEON_GRID", position = "CENTER",
        speed = 70, fontSize = 48, gap = 5,
        textGradient = "#EAFFFF|#00E5FF|#FF2BD6|#7C4DFF",
        bgGradient = "#04060F|#0A1030|#1A0B3A",
        contrastOutline = true,
        // 青(190°)为中心，±70° 流动：绿→青→蓝→紫，配合扩散光晕波纹
        hueBase = 190f, hueSpan = 70f, huePeriod = 7000
    )
)

val MARQUEE_THEMES: List<MarqueeTheme> = BASE_THEMES + V15_THEMES

/** 按特效名给出默认色相基准（用户未套用主题、只从特效菜单选择时使用） */
fun hueBaseForEffect(effect: String): Float = when (effect) {
    "AURORA" -> 150f
    "NEBULA" -> 290f
    "MATRIX_RAIN" -> 120f
    "NEON_GRID" -> 190f
    "HUE_CYCLE" -> -2f  // 特殊值：全色相 0..360 循环一轮（AHK 桌面时钟原版风格）
    else -> -1f
}

/** 按特效名给出默认色相波动幅度 */
fun hueSpanForEffect(effect: String): Float = when (effect) {
    "HUE_CYCLE" -> 360f
    "AURORA" -> 90f
    "NEBULA" -> 60f
    "MATRIX_RAIN" -> 18f
    "NEON_GRID" -> 70f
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
