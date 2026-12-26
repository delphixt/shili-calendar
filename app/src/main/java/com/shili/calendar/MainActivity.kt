/*
 * MainActivity.kt —— 唯一的 Activity（Compose 单 Activity 架构）
 * 作用：承载所有 Compose 界面；订阅配置流，把主题模式交给 ShiLiTheme（修复需求13）。
 * V2.2 需求5 / V2.3 需求5-6：接收桌面小部件点击携带的 EXTRA_EVENT_ID，
 * 交给 AppNavHost → CountdownRoute 定位高亮对应条目（点空白处则直接打开倒计时首页）。
 * 教学注释：collectAsState(initial=AppSettings()) 让主题跟随 DataStore 配置流实时重组；
 * launchMode=singleTop + onNewIntent 保证 App 已打开时点小部件也能收到新 Intent。
 */
package com.shili.calendar

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import com.shili.calendar.data.settings.AppSettings
import com.shili.calendar.ui.navigation.AppNavHost
import com.shili.calendar.ui.theme.ShiLiTheme
import com.shili.calendar.widget.EXTRA_EVENT_ID
import com.shili.calendar.widget.EXTRA_WIDGET_PIN_SUCCESS
import com.shili.calendar.widget.requestWidgetRefresh

class MainActivity : ComponentActivity() {
    /** 小部件点击带来的事件 ID（-1 = 无），用 Compose 状态保存以便重组时读取 */
    private val deepLinkEventId = mutableLongStateOf(-1L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        deepLinkEventId.longValue = intent?.getLongExtra(EXTRA_EVENT_ID, -1L) ?: -1L
        handlePinSuccess(intent)

        setContent {
            val app = application as ShiLiApp
            val settings by app.container.settingsDataStore.settings.collectAsState(initial = AppSettings())
            ShiLiTheme(themeMode = settings.themeMode) {
                AppNavHost(
                    app = app,
                    deepLinkEventId = deepLinkEventId.longValue,
                    onDeepLinkConsumed = { deepLinkEventId.longValue = -1L }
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
        deepLinkEventId.longValue = intent.getLongExtra(EXTRA_EVENT_ID, -1L)
        handlePinSuccess(intent)
    }

    /** V2.7：桌面确认添加小部件后，Activity 类型 successCallback 回到这里，给出提示并立刻刷新 */
    private fun handlePinSuccess(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_WIDGET_PIN_SUCCESS, false) != true) return
        intent.removeExtra(EXTRA_WIDGET_PIN_SUCCESS)
        Toast.makeText(this, R.string.widget_pin_success, Toast.LENGTH_SHORT).show()
        requestWidgetRefresh(this)
    }
}
