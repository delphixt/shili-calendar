/*
 * Theme.kt —— 主题组装（需求13：修复主题模式不生效）
 * 作用：根据用户配置（SYSTEM/LIGHT/DARK）提供 Material 3 配色。
 * 修复要点：原先 darkTheme 永远是 isSystemInDarkTheme()，设置页切换不生效；
 *           现在由 MainActivity 读取 DataStore 的 themeMode 传入，切换即时重组全 App。
 */
package com.shili.calendar.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColors = lightColorScheme(
    primary = PrimaryLight,
    error = CountdownRed
)

private val DarkColors = darkColorScheme(
    primary = PrimaryDark,
    error = CountdownRed
)

/**
 * @param themeMode 主题模式字符串："SYSTEM" / "LIGHT" / "DARK"
 */
@Composable
fun ShiLiTheme(
    themeMode: String = "SYSTEM",
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        "DARK" -> true
        "LIGHT" -> false
        else -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) DarkColors else LightColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(colorScheme = colorScheme, typography = ShiLiTypography, content = content)
}
