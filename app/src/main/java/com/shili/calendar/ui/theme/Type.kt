/*
 * Type.kt —— 字体排版定义
 * 作用：定义 Material 3 的 Typography，统一全局文字样式。
 */
package com.shili.calendar.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp

val ShiLiTypography = Typography(
    // 大数字倒计时：等宽数字，避免跳动
    displayLarge = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 72.sp),
    headlineMedium = TextStyle(fontSize = 28.sp),
    bodyLarge = TextStyle(fontSize = 16.sp),
    bodyMedium = TextStyle(fontSize = 14.sp),
    labelLarge = TextStyle(fontSize = 14.sp)
)
