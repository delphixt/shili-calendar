/*
 * SettingsDataStore.kt —— 配置持久化（配置文件）
 * 作用：把主题、字幕速度、手势绑定等参数存入 DataStore（二进制键值对文件）。
 * 教学注释：
 *   - DataStore 是 SharedPreferences 的官方替代：异步、类型安全、不会阻塞主线程。
 *   - 文件位置：/data/data/com.shili.calendar/files/datastore/app_config.pb
 *   - 用 Flow 读取：配置变化会自动推送给订阅者。
 */
package com.shili.calendar.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// 顶层扩展属性：每个 Context 共享一个名为 app_config 的 DataStore 实例
private val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "app_config")

/** 配置键集合（集中定义，避免各处写魔法字符串） */
object SettingsKeys {
    val THEME_MODE = stringPreferencesKey("theme_mode")          // SYSTEM / LIGHT / DARK
    val SHOW_LUNAR = booleanPreferencesKey("show_lunar")         // 倒计时卡片显示农历
    val MARQUEE_SPEED = intPreferencesKey("marquee_speed")       // 字幕速度 px/s
    val MARQUEE_COLOR = stringPreferencesKey("marquee_color")    // 字幕颜色
    val SHORTCUT_DOUBLE_TAP = stringPreferencesKey("shortcut_double_tap")
    val SHORTCUT_LONG_PRESS = stringPreferencesKey("shortcut_long_press")
    val SHORTCUT_SWIPE_DOWN = stringPreferencesKey("shortcut_swipe_down")
}

/** 配置数据快照（不可变数据类，UI 层直接绑定） */
data class AppSettings(
    val themeMode: String = "SYSTEM",
    val showLunar: Boolean = true,
    val marqueeSpeed: Int = 30,
    val marqueeColor: String = "#FF0000",
    val shortcutDoubleTap: String = "ADD_EVENT",
    val shortcutLongPress: String = "OPEN_MARQUEE",
    val shortcutSwipeDown: String = "REFRESH"
)

/**
 * 配置仓库：封装 DataStore 读写。
 * @param context 用 applicationContext，避免持有 Activity 导致内存泄漏
 */
class SettingsDataStore(private val context: Context) {

    /** 读取全部配置（Flow：配置一变就推送） */
    val settings: Flow<AppSettings> = context.appDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[SettingsKeys.THEME_MODE] ?: "SYSTEM",
            showLunar = prefs[SettingsKeys.SHOW_LUNAR] ?: true,
            marqueeSpeed = prefs[SettingsKeys.MARQUEE_SPEED] ?: 30,
            marqueeColor = prefs[SettingsKeys.MARQUEE_COLOR] ?: "#FF0000",
            shortcutDoubleTap = prefs[SettingsKeys.SHORTCUT_DOUBLE_TAP] ?: "ADD_EVENT",
            shortcutLongPress = prefs[SettingsKeys.SHORTCUT_LONG_PRESS] ?: "OPEN_MARQUEE",
            shortcutSwipeDown = prefs[SettingsKeys.SHORTCUT_SWIPE_DOWN] ?: "REFRESH"
        )
    }

    /** 泛型写辅助：减少重复代码 */
    private suspend fun <T> set(key: androidx.datastore.preferences.core.Preferences.Key<T>, value: T) {
        context.appDataStore.edit { it[key] = value }
    }

    suspend fun setThemeMode(value: String) = set(SettingsKeys.THEME_MODE, value)
    suspend fun setShowLunar(value: Boolean) = set(SettingsKeys.SHOW_LUNAR, value)
    suspend fun setMarqueeSpeed(value: Int) = set(SettingsKeys.MARQUEE_SPEED, value)
    suspend fun setMarqueeColor(value: String) = set(SettingsKeys.MARQUEE_COLOR, value)
    suspend fun setShortcutDoubleTap(value: String) = set(SettingsKeys.SHORTCUT_DOUBLE_TAP, value)
    suspend fun setShortcutLongPress(value: String) = set(SettingsKeys.SHORTCUT_LONG_PRESS, value)
    suspend fun setShortcutSwipeDown(value: String) = set(SettingsKeys.SHORTCUT_SWIPE_DOWN, value)
}
