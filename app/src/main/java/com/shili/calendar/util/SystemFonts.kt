/*
 * SystemFonts.kt —— 枚举手机上可用字体（需求8：字体列表）
 * 作用：读取系统字体目录，给用户提供可选择的字体清单。
 * 教学注释：
 *   - Android 系统字体位于 /system/fonts（部分厂商在 /system/font），均为全局可读，无需权限。
 *   - 用 Typeface.createFromFile(File) 加载 .ttf/.otf；失败时回退系统默认字体。
 *   - 结果缓存到内存（系统字体运行时基本不变），避免每次打开设置页都扫描磁盘。
 */
package com.shili.calendar.util

import android.graphics.Typeface
import java.io.File

/** 字体选项：显示名 + 字体文件路径（空串表示系统默认） */
data class FontOption(val displayName: String, val path: String)

object SystemFonts {
    private var cache: List<FontOption>? = null

    /** 获取手机可用字体列表（同步读取，建议在主线程外首次调用；字体数量少，实测很快） */
    fun available(): List<FontOption> {
        cache?.let { return it }
        val list = mutableListOf(FontOption("系统默认", ""))
        val dirs = listOf(File("/system/fonts"), File("/system/font"))
        dirs.firstOrNull { it.exists() && it.isDirectory }?.let { dir ->
            dir.listFiles()
                ?.filter { it.isFile && (it.name.endsWith(".ttf", true) || it.name.endsWith(".otf", true)) }
                ?.sortedBy { it.name }
                ?.forEach { file ->
                    // 去掉扩展名与常见的供应商前缀，展示更友好
                    val name = file.name
                        .removeSuffix("." + file.extension)
                        .removePrefix("NotoSansCJK-")
                        .removePrefix("NotoSans-")
                        .replace("_", " ")
                    list += FontOption(name, file.absolutePath)
                }
        }
        cache = list
        return list
    }

    /** 按路径创建 Typeface；空路径或失败时返回系统默认 */
    fun typefaceOf(path: String): Typeface =
        if (path.isBlank()) Typeface.DEFAULT
        else runCatching { Typeface.createFromFile(File(path)) }.getOrDefault(Typeface.DEFAULT)
}
