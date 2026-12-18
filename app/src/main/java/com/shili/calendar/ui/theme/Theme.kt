/*
 * Theme.kt —— 主题组装
 * 作用：根据系统深色模式或用户配置，提供 Material 3 配色；注意 Compose 中从不硬编码颜色给组件，
 *      而是通过 MaterialTheme.colorScheme 取色，这样切主题全 App 自动跟随。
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

// 亮色配色方案
private val LightColors = lightColorScheme(
    primary = PrimaryLight,
    error = CountdownRed
)

// 暗色配色方案
private val DarkColors = darkColorScheme(
    primary = PrimaryDark,
    error = CountdownRed
)

@Composable
fun ShiLiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(), // 实际项目中这里读 DataStore 的 theme_mode
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors

    // SideEffect：在 Compose 组合完成后同步系统状态栏图标颜色（与主题一致）
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ShiLiTypography,
        content = content
    )
}
