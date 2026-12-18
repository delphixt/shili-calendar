/*
 * MainActivity.kt —— 唯一的 Activity（Compose 单 Activity 架构）
 * 作用：承载所有 Compose 界面，设置主题与导航宿主。
 * 教学注释：setContent { } 是 Compose 的入口，里面写的都是 @Composable 函数。
 */
package com.shili.calendar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.shili.calendar.ui.navigation.AppNavHost
import com.shili.calendar.ui.theme.ShiLiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge() // 沉浸式：内容延伸到状态栏/导航栏区域

        setContent {
            ShiLiTheme {
                // AppNavHost：管理所有页面的导航（相当于"页面路由器"）
                AppNavHost(app = application as ShiLiApp)
            }
        }
    }
}
