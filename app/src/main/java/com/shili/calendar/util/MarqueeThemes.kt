/*
 * MarqueeThemes.kt —— V1.3 流光字幕预置主题
 * 作用：把"文字颜色（可渐变）/ 背景颜色（可渐变）/ 字体 / 特效 / 位置 / 速度 / 字号 / 间隔"
 *       打包成一键套用的主题。主题只保存配置值，不保存任何图片资源，便于持久化到 DataStore。
 *
 * 教学注释：
 *   - 字体不写死路径：不同手机系统字体文件名不同，运行时按关键字在 SystemFonts.available() 中匹配，
 *     匹配不到时回退系统默认，保证任何设备都能套用主题而不崩溃。
 *   - 渐变通过 textColorEnd / bgColorEnd 表达；为空表示纯色。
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
    val gap: Int
)

/** V1.3 需求2：新增黑客、赛博、全息、极光、薄荷、暖沙、鎏金、冰川共 8 套预置主题 */
val MARQUEE_THEMES = listOf(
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

/** 按关键字解析系统字体路径；未命中时优先回退无衬线字体，再回退系统默认 */
fun fontPathFor(keyword: String): String {
    if (keyword.isBlank()) return ""
    val fonts = SystemFonts.available()
    return fonts.firstOrNull { it.displayName.contains(keyword, ignoreCase = true) }?.path
        ?: fonts.firstOrNull { it.displayName.contains("Sans", ignoreCase = true) }?.path
        ?: ""
}
