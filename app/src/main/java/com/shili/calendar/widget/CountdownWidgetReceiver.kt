/*
 * CountdownWidgetReceiver.kt —— 桌面小部件广播接收器族（V2.6：标准 Android 原生 AppWidget）
 * ============================================================================
 * 为什么需要 6 个 Receiver 类？
 *   Android 桌面「添加小部件」时，每个 AppWidgetProvider（receiver + provider XML）
 *   在启动器选择器里占一个独立条目。单个 receiver 只能通过拉伸改尺寸，
 *   无法在添加时直接给出「2×2 / 4×2 / 2×4 / 3×3 / 4×3 / 4×4」多种选择。
 *   V2.6 为 6 个 receiver 分别配置带尺寸的 label（「倒计时 2×2」等），
 *   在小米「安卓原生小部件」入口与其他品牌桌面中都能一眼分辨、直接选用。
 *
 * 为什么移除 V2.5 的 miuiWidget 标识与小米详情页路径？
 *   小米官方 Q&A 明确：「小米小部件展示在小部件中心以后，安卓原生组件池里就不会
 *   显示这个小部件」，且小部件中心只展示已通过审核正式上线的组件。未上架的本地
 *   App 声明 miuiWidget=true 后，桌面会去联网加载不存在的小部件配置（提示
 *   「正在努力适配中」），同时从原生组件池消失，导致完全无法添加。
 *   因此回归标准 Android 原生路线，不声明任何 MIUI 专有标识或 action。
 *
 * 教学注释：
 *   - 6 个 receiver 共享同一个 CountdownGlanceWidget 实例类，布局/数据/刷新逻辑完全一致，
 *     只在 AndroidManifest 指向的 provider XML 上声明不同的默认单元格尺寸。
 *   - 保留原始 CountdownWidgetReceiver 类名，确保 V2.2~V2.4 已放到桌面的实例不失效。
 * ============================================================================
 */
package com.shili.calendar.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/** 所有尺寸共用的基类：统一 Glance 宿主、零点闹钟注册与刷新广播转发 */
abstract class BaseCountdownWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CountdownGlanceWidget()

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        // 用户把小部件加到桌面时立即注册每日零点刷新
        scheduleWidgetRefresh(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        // 自定义零点刷新广播 → 统一走标准 APPWIDGET_UPDATE 刷新全部尺寸
        if (intent.action == ACTION_WIDGET_REFRESH) {
            requestWidgetRefresh(context)
        }
    }
}

/** 2×2 正方形（原始组件名，兼容旧桌面实例） */
class CountdownWidgetReceiver : BaseCountdownWidgetReceiver()

/** 4×2 横向宽 */
class CountdownWidget4x2Receiver : BaseCountdownWidgetReceiver()

/** 2×4 竖向 */
class CountdownWidget2x4Receiver : BaseCountdownWidgetReceiver()

/** 3×3 正方形 */
class CountdownWidget3x3Receiver : BaseCountdownWidgetReceiver()

/** 4×3 横向中 */
class CountdownWidget4x3Receiver : BaseCountdownWidgetReceiver()

/** 4×4 大正方形 */
class CountdownWidget4x4Receiver : BaseCountdownWidgetReceiver()

/** 刷新广播需要遍历的全部 Provider 组件（避免只刷 2×2 一种尺寸） */
internal val WIDGET_RECEIVER_CLASSES: List<Class<*>> = listOf(
    CountdownWidgetReceiver::class.java,
    CountdownWidget4x2Receiver::class.java,
    CountdownWidget2x4Receiver::class.java,
    CountdownWidget3x3Receiver::class.java,
    CountdownWidget4x3Receiver::class.java,
    CountdownWidget4x4Receiver::class.java
)
