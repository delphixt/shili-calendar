/*
 * MainActivity.kt —— 唯一的 Activity（Compose 单 Activity 架构）
 * 作用：承载所有 Compose 界面；订阅配置流，把主题模式交给 ShiLiTheme（修复需求13）。
 * V2.2 需求5 / V2.3 需求5-6：接收桌面小部件点击携带的 EXTRA_EVENT_ID，
 * 交给 AppNavHost → CountdownRoute 定位高亮对应条目（点空白处则直接打开倒计时首页）。
 * V3.0 需求3 修复：单 Activity 架构下，App 处在其他页面切后台时点小部件只是把
 * MainActivity 带回前台，NavHost 仍停留在原页面。现由小部件点击携带
 * EXTRA_WIDGET_NAVIGATE_COUNTDOWN，MainActivity 递增 widgetOpenToken，
 * AppNavHost 收到后主动 navigate 到 countdown 路由，保证任何情况下都回到倒计时页。
 * 教学注释：collectAsState(initial=AppSettings()) 让主题跟随 DataStore 配置流实时重组；
 * launchMode=singleTop + onNewIntent 保证 App 已打开时点小部件也能收到新 Intent。
 */
package com.shili.calendar

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import com.shili.calendar.data.settings.AppSettings
import com.shili.calendar.ui.navigation.AppNavHost
import com.shili.calendar.ui.theme.ShiLiTheme
import com.shili.calendar.widget.EXTRA_EVENT_ID
import com.shili.calendar.widget.EXTRA_WIDGET_NAVIGATE_COUNTDOWN
import com.shili.calendar.widget.requestWidgetRefresh

class MainActivity : ComponentActivity() {
    /** 小部件点击带来的事件 ID（-1 = 无），用 Compose 状态保存以便重组时读取 */
    private val deepLinkEventId = mutableLongStateOf(-1L)

    /** V3.0：每次小部件点击都递增，触发 NavHost 切回倒计时页（即使原本停在其他页面） */
    private val widgetOpenToken = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        readWidgetIntent(intent)

        setContent {
            val app = application as ShiLiApp
            val settings by app.container.settingsDataStore.settings.collectAsState(initial = AppSettings())
            ShiLiTheme(themeMode = settings.themeMode) {
                AppNavHost(
                    app = app,
                    deepLinkEventId = deepLinkEventId.longValue,
                    onDeepLinkConsumed = { deepLinkEventId.longValue = -1L },
                    widgetOpenToken = widgetOpenToken.intValue
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // V2.3 需求8：回到 App 时顺手刷新一次桌面小部件（低成本、无需常驻后台）
        requestWidgetRefresh(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readWidgetIntent(intent)
    }

    /** 统一解析冷启动与 onNewIntent 的小部件点击参数 */
    private fun readWidgetIntent(intent: Intent?) {
        if (intent == null) return
        deepLinkEventId.longValue = intent.getLongExtra(EXTRA_EVENT_ID, -1L)
        if (intent.getBooleanExtra(EXTRA_WIDGET_NAVIGATE_COUNTDOWN, false)) {
            widgetOpenToken.intValue += 1
        }
    }
}
