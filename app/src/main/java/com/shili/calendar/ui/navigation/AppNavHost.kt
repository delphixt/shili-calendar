/*
 * AppNavHost.kt —— 导航宿主（页面路由器）
 * 作用：定义所有页面路由，用底部导航栏串联，管理页面切换与返回栈。
 * 教学注释：Compose 用 NavHost + composable(路由) 定义页面；navigate("路由") 跳转。
 */
package com.shili.calendar.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.shili.calendar.ShiLiApp
import com.shili.calendar.ui.compute.DateComputeScreen
import com.shili.calendar.ui.converter.ConverterScreen
import com.shili.calendar.ui.countdown.CountdownRoute
import com.shili.calendar.ui.interval.IntervalScreen
import com.shili.calendar.ui.marquee.MarqueeTickerScreen
import com.shili.calendar.ui.settings.SettingsScreen
import com.shili.calendar.util.SettingsVmFactory
import com.shili.calendar.ui.solarterm.SolarTermScreen

/** 底部导航项定义（路由 + 图标 + 文字） */
private data class NavItem(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val navItems = listOf(
    NavItem("countdown", "倒计时", Icons.Filled.EventNote),
    NavItem("solarterm", "节气", Icons.Filled.DateRange),
    NavItem("tools", "工具", Icons.Filled.ChevronRight),
    NavItem("marquee", "字幕", Icons.Filled.Timer),
    NavItem("settings", "设置", Icons.Filled.Settings)
)

@Composable
fun AppNavHost(app: ShiLiApp) {
    val navController = rememberNavController()
    val container = app.container

    Scaffold(
        bottomBar = {
            NavigationBar {
                val current = navController.currentBackStackEntryAsState().value?.destination
                navItems.forEach { item ->
                    NavigationBarItem(
                        selected = current?.hierarchy?.any { it.route == item.route } == true,
                        onClick = {
                            navController.navigate(item.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(item.icon, contentDescription = item.label) },
                        label = { Text(item.label) }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "countdown",
            modifier = Modifier.padding(padding)
        ) {
            // 倒计时首页（含事件编辑入口）
            composable("countdown") {
                CountdownRoute(
                    gateway = container.calendarGateway,
                    repo = container.eventRepository,
                    onOpenMarquee = { navController.navigate("marquee") }
                )
            }
            // 节气查询
            composable("solarterm") { SolarTermScreen(gateway = container.calendarGateway) }
            // 工具聚合页（推算 / 间隔 / 互查）
            composable("tools") { ToolsHubScreen(navController) }
            composable("compute") { DateComputeScreen(gateway = container.calendarGateway) }
            composable("interval") { IntervalScreen(gateway = container.calendarGateway) }
            composable("converter") { ConverterScreen(gateway = container.calendarGateway) }
            // 流光字幕
            composable("marquee") {
                MarqueeTickerScreen(settingsFlow = container.settingsDataStore.settings)
            }
            // 设置
            composable("settings") { SettingsScreen(vmFactory = { SettingsVmFactory(container.settingsDataStore) }) }
        }
    }
}
