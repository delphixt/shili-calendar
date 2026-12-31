/*
 * SettingsViewModel.kt —— 设置页状态管理
 * 作用：读写配置（主题、农历显示、字幕等），UI 修改后写回 DataStore。
 */
package com.shili.calendar.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shili.calendar.data.settings.AppSettings
import com.shili.calendar.data.settings.SettingsDataStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val store: SettingsDataStore) : ViewModel() {

    val settings: StateFlow<AppSettings> = store.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppSettings()
    )

    fun setTheme(v: String) = viewModelScope.launch { store.setThemeMode(v) }
    fun setShowLunar(v: Boolean) = viewModelScope.launch { store.setShowLunar(v) }
    fun setDefaultSort(v: String) = viewModelScope.launch { store.setDefaultSort(v) }
    fun setShowExpired(v: Boolean) = viewModelScope.launch { store.setShowExpired(v) }
    // V3.5 需求2：字幕页左右滑行为迁入全局设置页（true=切换预置主题，false=切换页面）
    fun setMarqueeSwipeTheme(v: Boolean) = viewModelScope.launch { store.setMarqueeSwipeTheme(v) }
}
