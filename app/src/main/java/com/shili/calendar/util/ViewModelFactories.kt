/*
 * ViewModelFactories.kt —— ViewModel 工厂集合
 * 作用：因为我们的 ViewModel 需要构造参数（仓库/网关），默认的无参工厂无法创建，
 *       所以自定义 Factory 把依赖传进去。
 * 教学注释：这是手动 DI 的标准写法；若用 Hilt 则由框架自动生成工厂。
 */
package com.shili.calendar.util

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.data.repository.EventRepository
import com.shili.calendar.data.settings.SettingsDataStore
import kotlinx.coroutines.flow.Flow
import com.shili.calendar.data.settings.AppSettings
import com.shili.calendar.ui.countdown.CountdownViewModel
import com.shili.calendar.ui.settings.SettingsViewModel

/** 倒计时页工厂 */
class CountdownVmFactory(
    private val repo: EventRepository,
    private val gateway: CalendarGateway,
    private val settingsFlow: Flow<AppSettings>
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        CountdownViewModel(repo, gateway, settingsFlow) as T
}

/** 设置页工厂 */
class SettingsVmFactory(
    private val settings: SettingsDataStore
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        SettingsViewModel(settings) as T
}
