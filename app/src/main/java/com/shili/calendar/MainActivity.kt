/*
 * MainActivity.kt —— 唯一的 Activity（Compose 单 Activity 架构）
 * 作用：承载所有 Compose 界面；订阅配置流，把主题模式交给 ShiLiTheme（修复需求13）。
 * 教学注释：collectAsState(initial=AppSettings()) 让主题跟随 DataStore 配置流实时重组。
 */
package com.shili.calendar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.shili.calendar.data.settings.AppSettings
import com.shili.calendar.ui.navigation.AppNavHost
import com.shili.calendar.ui.theme.ShiLiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val app = application as ShiLiApp
            val settings by app.container.settingsDataStore.settings.collectAsState(initial = AppSettings())
            ShiLiTheme(themeMode = settings.themeMode) {
                AppNavHost(app = app)
            }
        }
    }
}
