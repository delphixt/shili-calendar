/*
 * AppNavHost.kt —— 导航宿主（页面路由器）V1.4
 * 作用：定义所有页面路由，用底部导航栏串联，管理页面切换与返回栈。
 * 教学注释：Compose 用 NavHost + composable(路由) 定义页面；navigate("路由") 跳转。
 * V1.4 需求4/6：主卡片左右滑动切换；工具内小工具页右滑返回工具主界面。
 * V1.4 需求8：处于小工具页时点击底部"工具"返回工具主界面。
 * V1.5 需求4：农历阳历互查 / 生肖年龄互查彻底拆成两个独立路由 converter、zodiac（无 Tab）。
 */
package com.shili.calendar.ui.navigation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.shili.calendar.ShiLiApp
import com.shili.calendar.data.settings.AppSettings
import com.shili.calendar.ui.compute.DateComputeScreen
import com.shili.calendar.ui.converter.LunarSolarScreen
import com.shili.calendar.ui.converter.ZodiacAgeScreen
import com.shili.calendar.ui.countdown.CountdownRoute
import com.shili.calendar.ui.interval.IntervalScreen
import com.shili.calendar.ui.marquee.MarqueeTickerScreen
import com.shili.calendar.ui.settings.SettingsScreen
import com.shili.calendar.ui.solarterm.SolarTermScreen
import com.shili.calendar.util.CountdownVmFactory
import com.shili.calendar.util.LocalSnackbarHost
import com.shili.calendar.util.SettingsVmFactory

private data class NavItem(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val navItems = listOf(
    NavItem("countdown", "倒计时", Icons.Filled.EventNote),
    NavItem("solarterm", "节气", Icons.Filled.DateRange),
    NavItem("tools", "工具", Icons.Filled.ChevronRight),
    NavItem("marquee", "字幕", Icons.Filled.Timer),
    NavItem("settings", "设置", Icons.Filled.Settings)
)

/** 主卡片顺序（左右滑动按此切换） */
private val MAIN_TABS = listOf("countdown", "solarterm", "tools", "marquee", "settings")

/** 是否处于工具内的小工具页（V1.5：converter/zodiac 两个独立路由） */
private fun isToolSubRoute(route: String?): Boolean =
    route == "compute" || route == "interval" || route == "converter" || route == "zodiac"

/** 底部导航统一跳转：回到起始页并用 singleTop + restoreState，保留各页状态 */
private fun navigateMainTab(navController: NavController, route: String) {
    navController.navigate(route) {
        popUpTo(navController.graph.startDestinationId) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** 主卡片切换：delta=+1 下一个，-1 上一个 */
private fun switchMainTab(navController: NavController, delta: Int) {
    val current = navController.currentBackStackEntry?.destination?.route ?: return
    val idx = MAIN_TABS.indexOf(current)
    if (idx < 0) return
    val next = idx + delta
    if (next in MAIN_TABS.indices) navigateMainTab(navController, MAIN_TABS[next])
}

/** 水平滑动手势：阈值 120px；不 consume 事件，避免影响内部横向滚动组件 */
private const val SWIPE_THRESHOLD = 120f
private fun Modifier.cardSwipe(
    key: Any, onSwipeLeft: () -> Unit, onSwipeRight: () -> Unit
): Modifier = this.pointerInput(key) {
        var totalDrag = 0f
        var handled = false
        detectHorizontalDragGestures(
            onDragStart = { totalDrag = 0f; handled = false },
            onDragEnd = {
                if (!handled && kotlin.math.abs(totalDrag) >= SWIPE_THRESHOLD) {
                    // dragAmount<0 表示手指向左滑 → 切到下一张卡片
                    if (totalDrag < 0f) onSwipeLeft() else onSwipeRight()
                }
            },
            onDragCancel = { totalDrag = 0f; handled = false }
        ) { _, dragAmount -> totalDrag += dragAmount }
    }

@Composable
fun AppNavHost(
    app: ShiLiApp,
    deepLinkEventId: Long = -1L,
    onDeepLinkConsumed: () -> Unit = {},
    /** V3.0 需求3：小部件点击令牌，递增即强制切回倒计时页 */
    widgetOpenToken: Int = 0
) {
    val navController = rememberNavController()
    val container = app.container
    val scope = rememberCoroutineScope()
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    val settings by container.settingsDataStore.settings.collectAsState(initial = AppSettings())

    // V3.6 需求6：全局轻提示改用 Snackbar——无图标，且 Scaffold 默认显示在底部选项卡上方
    val snackbarHostState = remember { SnackbarHostState() }

    // V3.6 需求7：工具页计算结果提升到 Activity 级，返回页面不清空；回工具首页统一清空
    val toolsResults = viewModel<ToolsResultViewModel>().holder
    LaunchedEffect(currentRoute) {
        if (currentRoute == "tools") toolsResults.clearAll()
    }

    // V3.4 需求2 / V3.5 需求2：字幕页左右滑默认是「切换预置主题」，
    // 开关已迁至全局设置页（SettingsScreen），关闭该选项后才按全局手势切换页面。
    val swipeMarqueeTheme: (Int) -> Unit = { delta ->
        if (currentRoute == "marquee" && settings.marqueeSwipeTheme) {
            scope.launch {
                val label = container.settingsDataStore.stepMarqueeTheme(delta)
                if (label != null) {
                    snackbarHostState.showSnackbar("已切换主题：$label")
                }
            }
        }
    }
    val isThemeSwipe = currentRoute == "marquee" && settings.marqueeSwipeTheme

    // V3.0 需求3：单 Activity 下从任意页面切后台再点小部件，NavHost 不会自动回倒计时页。
    // 此处显式导航到 countdown（保留其他页状态），然后再由 CountdownRoute 消费 deepLinkEventId。
    LaunchedEffect(widgetOpenToken) {
        if (widgetOpenToken > 0) {
            navigateMainTab(navController, "countdown")
        }
    }
    // V1.3 需求2：字幕页开启真全屏时，隐藏本程序自己的底部导航栏并去掉内容区边距
    val marqueeFullscreen = currentRoute == "marquee" && settings.marqueeFullscreen

    Scaffold(
        // V3.7 需求1：点击轻提示框内即关闭；clickable 仅作用于 Snackbar 自身 bounds，
        // 点击框外或其他界面不会触发 dismiss。
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(snackbarData = data, modifier = Modifier.clickable { data.dismiss() })
            }
        },
        bottomBar = {
            // 全屏字幕页与帮助/关于页隐藏底部导航栏
            if (!marqueeFullscreen && currentRoute != "help" && currentRoute != "about") {
                NavigationBar {
                    navItems.forEach { item ->
                        NavigationBarItem(
                            // V1.4 需求8：处于工具内小工具页时，"工具"tab 也高亮
                            selected = currentRoute == item.route ||
                                (item.route == "tools" && isToolSubRoute(currentRoute)),
                            onClick = {
                                if (item.route == "tools" && isToolSubRoute(currentRoute)) {
                                    // 已在小工具页 → 返回工具主界面（保留栈）
                                    if (!navController.popBackStack("tools", false)) {
                                        navigateMainTab(navController, "tools")
                                    }
                                } else {
                                    navigateMainTab(navController, item.route)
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
        Box(
            Modifier.fillMaxSize().cardSwipe(
                key = "$currentRoute|${settings.marqueeSwipeTheme}",
                onSwipeLeft = {
                    when {
                        // V3.4 需求2：字幕页且开启「左右滑切换预置主题」→ 下一主题
                        isThemeSwipe -> swipeMarqueeTheme(+1)
                        // 小工具页左滑不切主卡片；帮助/关于页不参与
                        !isToolSubRoute(currentRoute) && currentRoute != "help" && currentRoute != "about" ->
                            switchMainTab(navController, +1)
                    }
                },
                onSwipeRight = {
                    when {
                        isThemeSwipe -> swipeMarqueeTheme(-1)
                        // V1.4 需求6：工具内小工具页右滑返回工具主界面
                        isToolSubRoute(currentRoute) -> {
                            if (!navController.popBackStack("tools", false)) {
                                navigateMainTab(navController, "tools")
                            }
                        }
                        currentRoute != "help" && currentRoute != "about" ->
                            switchMainTab(navController, -1)
                    }
                }
            )
        ) {
            // V3.6 需求6：向全部页面下发 SnackbarHost，复制成功等轻提示统一显示在底部选项卡上方
            CompositionLocalProvider(LocalSnackbarHost provides snackbarHostState) {
            NavHost(
                navController = navController,
                startDestination = "countdown",
                modifier = if (marqueeFullscreen) Modifier else Modifier.padding(padding)
            ) {                // V2.3 需求5/6：点小部件空白 deepLinkEventId=-1 → 直接进倒计时首页；
                // 点某条 deepLinkEventId>0 → 进倒计时首页并滚动高亮该条目（不直接弹编辑框）
                composable("countdown") {
                    CountdownRoute(
                        gateway = container.calendarGateway,
                        repo = container.eventRepository,
                        settingsFlow = container.settingsDataStore.settings,
                        openEventId = deepLinkEventId.takeIf { it > 0 },
                        onDeepLinkHandled = onDeepLinkConsumed
                    )
                }
                composable("solarterm") { SolarTermScreen(gateway = container.calendarGateway) }
                composable("tools") { ToolsHubScreen(navController) }
                // V3.6 需求7：四个小工具页的结果状态全部提升到 Activity 级 ToolsResultsHolder
                composable("compute") { DateComputeScreen(gateway = container.calendarGateway, results = toolsResults) }
                composable("interval") { IntervalScreen(gateway = container.calendarGateway, results = toolsResults) }
                // V1.5 需求4：两个完全独立的工具页面（无 Tab）
                composable("converter") { LunarSolarScreen(gateway = container.calendarGateway, results = toolsResults) }
                composable("zodiac") { ZodiacAgeScreen(gateway = container.calendarGateway, results = toolsResults) }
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
    }
}
