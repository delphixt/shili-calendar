/*
 * UiPreviews.kt —— 全局设计期预览集合（V1.5 需求6）
 * ============================================================================
 * 作用：在 Android Studio 的 Compose 预览面板中，无需运行 App 即可查看各界面外观。
 * 每个 @Preview 函数对应一个界面，方便设计期确认尺寸、颜色、位置、字体。
 *
 * 教学注释：
 *   - @Preview(showBackground = true) 让预览带系统背景；showSystemUi 可看全屏效果。
 *   - 预览只做"纯 UI 渲染"，不触发网络/数据库/ViewModel：这里统一用真实 CalendarGateway
 *     （无参构造、纯计算）和 mock 数据，保证预览稳定、不崩溃。
 *   - 依赖 ViewModel/Room 的界面（倒计时、设置）在各自文件内用纯 UI 子组件预览，
 *     避免构造数据库；本文件负责其余可直接渲染的界面。
 *
 * 如何修改：见 docs/12-Compose预览与界面修改指南.md。
 * ============================================================================
 */
package com.shili.calendar.ui.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.ui.compute.DateComputeScreen
import com.shili.calendar.ui.converter.LunarSolarScreen
import com.shili.calendar.ui.converter.ZodiacAgeScreen
import com.shili.calendar.ui.interval.IntervalScreen
import com.shili.calendar.ui.navigation.AboutScreen
import com.shili.calendar.ui.navigation.HelpScreen
import com.shili.calendar.ui.navigation.ToolsResultsHolder
import com.shili.calendar.ui.solarterm.SolarTermScreen
import com.shili.calendar.ui.theme.ShiLiTheme

@Preview(name = "节气查询", showBackground = true, showSystemUi = true)
@Composable
private fun SolarTermPreview() {
    ShiLiTheme { SolarTermScreen(gateway = CalendarGateway()) }
}

@Preview(name = "日期推算", showBackground = true, showSystemUi = true)
@Composable
private fun DateComputePreview() {
    ShiLiTheme { DateComputeScreen(gateway = CalendarGateway(), results = ToolsResultsHolder()) }
}

@Preview(name = "天数间隔计算", showBackground = true, showSystemUi = true)
@Composable
private fun IntervalPreview() {
    ShiLiTheme { IntervalScreen(gateway = CalendarGateway(), results = ToolsResultsHolder()) }
}

@Preview(name = "农历阳历互查", showBackground = true, showSystemUi = true)
@Composable
private fun LunarSolarPreview() {
    ShiLiTheme { LunarSolarScreen(gateway = CalendarGateway(), results = ToolsResultsHolder()) }
}

@Preview(name = "生肖年龄互查", showBackground = true, showSystemUi = true)
@Composable
private fun ZodiacAgePreview() {
    ShiLiTheme { ZodiacAgeScreen(gateway = CalendarGateway(), results = ToolsResultsHolder()) }
}

@Preview(name = "帮助", showBackground = true, showSystemUi = true)
@Composable
private fun HelpPreview() {
    ShiLiTheme { HelpScreen(onBack = {}) }
}

@Preview(name = "关于", showBackground = true, showSystemUi = true)
@Composable
private fun AboutPreview() {
    ShiLiTheme { AboutScreen(onBack = {}) }
}
