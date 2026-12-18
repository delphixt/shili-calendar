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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.shili.calendar.ShiLiApp
import com.shili.calendar.data.settings.AppSettings
import com.shili.calendar.ui.compute.DateComputeScreen
import com.shili.calendar.ui.converter.ConverterScreen
import com.shili.calendar.ui.countdown.CountdownRoute
import com.shili.calendar.ui.interval.IntervalScreen
import com.shili.calendar.ui.marquee.MarqueeTickerScreen
import com.shili.calendar.ui.settings.SettingsScreen
import com.shili.calendar.ui.solarterm.SolarTermScreen
import com.shili.calendar.util.CountdownVmFactory
import com.shili.calendar.util.SettingsVmFactory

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
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    val settings by container.settingsDataStore.settings.collectAsState(initial = AppSettings())
    // V1.3 需求2：字幕页开启真全屏时，隐藏本程序自己的底部导航栏并去掉内容区边距
    val marqueeFullscreen = currentRoute == "marquee" && settings.marqueeFullscreen

    Scaffold(
        bottomBar = {
            // 全屏字幕页与帮助/关于页隐藏底部导航栏
            if (!marqueeFullscreen && currentRoute != "help" && currentRoute != "about") {
                NavigationBar {
                    navItems.forEach { item ->
                        NavigationBarItem(
                            selected = currentRoute == item.route,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.startDestinationId) { saveState = true }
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
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "countdown",
            modifier = if (marqueeFullscreen) Modifier else Modifier.padding(padding)
        ) {
            composable("countdown") {
                CountdownRoute(
                    gateway = container.calendarGateway,
                    repo = container.eventRepository,
                    settingsFlow = container.settingsDataStore.settings
                )
            }
            composable("solarterm") { SolarTermScreen(gateway = container.calendarGateway) }
            composable("tools") { ToolsHubScreen(navController) }
            composable("compute") { DateComputeScreen(gateway = container.calendarGateway) }
            composable("interval") { IntervalScreen(gateway = container.calendarGateway) }
            composable("converter") { ConverterScreen(gateway = container.calendarGateway) }
            composable("marquee") {
                MarqueeTickerScreen(
                    settingsFlow = container.settingsDataStore.settings,
                    store = container.settingsDataStore,
                    onBack = { navController.popBackStack() }
                )
            }
            composable("settings") {
                SettingsScreen(
                    vmFactory = { SettingsVmFactory(container.settingsDataStore) },
                    onHelp = { navController.navigate("help") },
                    onAbout = { navController.navigate("about") }
                )
            }
            composable("help") { HelpScreen(onBack = { navController.popBackStack() }) }
            composable("about") { AboutScreen(onBack = { navController.popBackStack() }) }
        }
    }
}
