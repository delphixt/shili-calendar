/*
 * MarqueeThemes.kt —— 流光字幕预置主题（V1.4 增强）
 * 作用：把"文字颜色（可渐变）/ 背景颜色（可渐变）/ 字体 / 特效 / 位置 / 速度 / 字号 / 间隔"
 *       打包成一键套用的主题。主题只保存配置值，不保存任何图片资源，便于持久化到 DataStore。
 *
 * V1.4 需求1：新增 textGradient / bgGradient（"|"分隔的多色停，实现全色域/极光渐变），
 *             contrastOutline（自适应描边：底色亮用黑描边、底色暗用白描边，保证任何渐变下文字都清晰），
 *             并新增极光/星云/代码雨/炸裂/冲击波等"全屏"特效主题。
 *
 * 教学注释：
 *   - 字体不写死路径：不同手机系统字体文件名不同，运行时按关键字在 SystemFonts.available() 中匹配，
 *     匹配不到时回退系统默认，保证任何设备都能套用主题而不崩溃。
 *   - 渐变通过 textColorEnd / bgColorEnd 表达（2 色）；多色渐变通过 textGradient / bgGradient 表达（"|"分隔）。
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
    // V1.4 新增：多色渐变（"|"分隔）与自适应描边；为空表示沿用 2 色旧逻辑
    val textGradient: String = "",
    val bgGradient: String = "",
    val contrastOutline: Boolean = false
)

/** V1.3 的 8 套基础主题 */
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
 * V1.4 需求1：新增全色域渐变 + 全屏特效主题。
 * 这些主题统一启用 contrastOutline（自适应描边），保证文字在任意渐变底色上都清晰可读。
 */
private val V14_THEMES = listOf(
    MarqueeTheme(
        id = "AURORA_FULL", label = "极光全色域",
        textColor = "#FFFFFF", textColorEnd = "#B9FBC0",
        bgColor = "#061426", bgColorEnd = "#0B2E3A",
        fontKeyword = "Sans", effect = "AURORA", position = "CENTER",
        speed = 55, fontSize = 46, gap = 4,
        textGradient = "#FFFFFF|#B9FBC0|#81D4FA|#F8BBD0",
        bgGradient = "#061426|#0B2E3A|#123B4A|#1A237E",
        contrastOutline = true
    ),
    MarqueeTheme(
        id = "NEBULA", label = "深空星云",
        textColor = "#FFFFFF", textColorEnd = "#D1C4E9",
        bgColor = "#0A0618", bgColorEnd = "#1A0B2E",
        fontKeyword = "Bold", effect = "NEBULA", position = "CENTER",
        speed = 65, fontSize = 48, gap = 5,
        textGradient = "#FFFFFF|#E1BEE7|#B388FF|#80D8FF",
        bgGradient = "#0A0618|#1A0B2E|#311B92|#4A148C",
        contrastOutline = true
    ),
    MarqueeTheme(
        id = "MATRIX_RAIN", label = "黑客代码雨",
        textColor = "#39FF14", textColorEnd = "#B9FF66",
        bgColor = "#000000", bgColorEnd = "#001A0A",
        fontKeyword = "Mono", effect = "MATRIX_RAIN", position = "CENTER",
        speed = 110, fontSize = 50, gap = 4,
        textGradient = "#39FF14|#00E676|#B9FF66",
        bgGradient = "#000000|#001A0A|#003D1A",
        contrastOutline = true
    ),
    MarqueeTheme(
        id = "EXPLOSION", label = "炸裂冲击",
        textColor = "#FFF3E0", textColorEnd = "#FFAB00",
        bgColor = "#1A0500", bgColorEnd = "#3E0A00",
        fontKeyword = "Bold", effect = "EXPLOSION", position = "CENTER",
        speed = 95, fontSize = 52, gap = 5,
        textGradient = "#FFFFFF|#FFE082|#FF8F00|#FF3D00",
        bgGradient = "#1A0500|#3E0A00|#7F1D00",
        contrastOutline = true
    ),
    MarqueeTheme(
        id = "SHOCKWAVE", label = "震撼波纹",
        textColor = "#E0F7FA", textColorEnd = "#00E5FF",
        bgColor = "#001018", bgColorEnd = "#002A3A",
        fontKeyword = "Sans", effect = "SHOCKWAVE", position = "CENTER",
        speed = 85, fontSize = 50, gap = 5,
        textGradient = "#FFFFFF|#80DEEA|#00E5FF|#7C4DFF",
        bgGradient = "#001018|#002A3A|#0D47A1",
        contrastOutline = true
    ),
    MarqueeTheme(
        id = "OCEAN", label = "碧海流光",
        textColor = "#FFFFFF", textColorEnd = "#84FFFF",
        bgColor = "#00212B", bgColorEnd = "#004D5E",
        fontKeyword = "Serif", effect = "AURORA", position = "CENTER",
        speed = 45, fontSize = 44, gap = 4,
        textGradient = "#FFFFFF|#84FFFF|#4FC3F7|#B2FFEB",
        bgGradient = "#00212B|#004D5E|#006064|#01579B",
        contrastOutline = true
    ),
    MarqueeTheme(
        id = "SUNSET", label = "落日余晖",
        textColor = "#FFF8E1", textColorEnd = "#FFB74D",
        bgColor = "#2A0A12", bgColorEnd = "#5E1A2A",
        fontKeyword = "Serif", effect = "NEBULA", position = "CENTER",
        speed = 40, fontSize = 46, gap = 4,
        textGradient = "#FFF8E1|#FFCC80|#FF8A65|#F48FB1",
        bgGradient = "#2A0A12|#5E1A2A|#8E2A3A|#B71C1C",
        contrastOutline = true
    ),
    MarqueeTheme(
        id = "NEON_GRID", label = "霓虹矩阵",
        textColor = "#EAFFFF", textColorEnd = "#00E5FF",
        bgColor = "#04060F", bgColorEnd = "#0A1030",
        fontKeyword = "Mono", effect = "SHOCKWAVE", position = "CENTER",
        speed = 100, fontSize = 48, gap = 5,
        textGradient = "#EAFFFF|#00E5FF|#FF2BD6|#7C4DFF",
        bgGradient = "#04060F|#0A1030|#1A0B3A",
        contrastOutline = true
    )
)

val MARQUEE_THEMES: List<MarqueeTheme> = BASE_THEMES + V14_THEMES

/** 按关键字解析系统字体路径；未命中时优先回退无衬线字体，再回退系统默认 */
fun fontPathFor(keyword: String): String {
    if (keyword.isBlank()) return ""
    val fonts = SystemFonts.available()
    return fonts.firstOrNull { it.displayName.contains(keyword, ignoreCase = true) }?.path
        ?: fonts.firstOrNull { it.displayName.contains("Sans", ignoreCase = true) }?.path
        ?: ""
}
