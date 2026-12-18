/*
 * Color.kt —— 主题色定义
 * 作用：集中定义亮色/暗色两套配色，供 Theme.kt 组装。
 */
package com.shili.calendar.ui.theme

import androidx.compose.ui.graphics.Color

// 品牌主色：青蓝（"时历"的理性、历法感）
val PrimaryLight = Color(0xFF1565C0)
val PrimaryDark = Color(0xFF90CAF9)

// 倒计时强调色（红色系：中国用户"临近/警示"语义，涨红用色习惯一致）
val CountdownRed = Color(0xFFD32F2F)

// 节气/节日辅助色
val FestivalGold = Color(0xFFF9A825)
