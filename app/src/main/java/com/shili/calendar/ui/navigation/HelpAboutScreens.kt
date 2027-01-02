/*
 * HelpAboutScreens.kt —— 帮助 / 关于 页面（需求14）
 * 作用：提供使用说明、口径说明与版本信息，让用户在 App 内即可查到关键概念。
 * 教学注释：纯展示型 Composable，用 verticalScroll 保证内容可完整浏览。
 */
package com.shili.calendar.ui.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpScreen(onBack: () -> Unit) {
    Scaffold(topBar = {
        TopAppBar(title = { Text("帮助") }, navigationIcon = {
            IconButton(onBack) { Icon(Icons.Filled.ArrowBack, "返回") }
        })
    }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState())) {
            HelpSection("倒计时", listOf(
                "V2.3 起以「天」为单位，只显示剩余/已过去天数，不再显示时分秒；可新增阳历/农历日期事件。",
                "支持按日期、剩余天数、名称、创建顺序等多种排序，点击切换升/降序；排序统一在倒计时页操作（设置页不再重复提供默认排序入口）。",
                "长按任意倒计时卡片可弹出菜单，进行复制、编辑或删除。",
                "页面顶部一行显示「今天 YYYY-MM-DD 周X · 农历…」（V3.3 按真机反馈恢复原样式）。"
            ))
            HelpSection("节气", listOf(
                "展示阳历年的 24 节气及精确交接时刻（精确到秒）。",
                "历法内核使用 tyme4j，算法源自寿星天文历，避免自行计算累积误差。",
                "点击顶部中间的年份可输入任意年份查询；双击该年份可一键返回今年。"
            ))
            HelpSection("互查工具", listOf(
                "农历↔阳历互查结果含星期、农历月天数、闰月、干支纪年、生肖、当前节气、本月节气及交接时刻。",
                "生肖年龄可分别按出生阳历日期或农历日期查询，年份范围 1900-2050；结果同时给出对应的阳历与农历日期。",
                "生肖→年份反查结果可直接点击复制，字体加大便于阅读。",
                "生肖分界标准：农历正月初一（民俗标准）。",
                "在小工具页右滑可返回工具主界面；点击底部「工具」也可返回。"
            ))
            HelpSection("工具结果与轻提示", listOf(
                "日期推算/间隔计算/互查页的查询按钮旁均有「清空」按钮，可一键清除结果。",
                "计算结果保留：从计算页切到其它页面再回来，结果不丢失；回到工具首页时统一清空。",
                "起止日的阳历日数/儒略日数在各自「常用历法信息」中显示；点击任意结果行可复制该行单条结果。",
                "复制成功等轻提示显示在底部选项卡上方、无图标，尽量不遮挡底部导航；点击轻提示框内可立即关闭，点击框外或其他界面无效。",
                "节气页「当前节气」同行显示数九/三伏（如「当前节气：冬至 · 二九第2天」），非数九/三伏期自动省略。"
            ))
            HelpSection("流光字幕", listOf(
                "滚动字幕的所有设置都在字幕页右上角齿轮中：速度、字体、字号、文字/背景颜色、特效、真全屏、两遍间隔。",
                "开启「文字不滚动（显示全部文字）」后，字幕停止横向滚动并自动换行完整显示全部文字，同时保留 3D 立体厚度、补间等特效（黑客代码雨 / 矩阵雨背景还原为原始效果；打字机特效本身固定不滚动）。",
                "在字幕页上滑可直接打开字幕设置面板，下滑可重新显示顶部按钮；点击字幕区域可隐藏/显示界面。",
                "预置主题与特效下拉双向同步：当前主题与所选特效不一致时，预置主题全部不选中；反之亦然。",
                "LED 点阵屏（V3.7 重做）：固定 120px 离屏光栅化 + 3×3 区域低阈值采样 + 描边加粗，真实加载所选系统字体；字号仅缩放圆形灯珠间距，点阵分辨率恒定约 37 行/字，宋体、楷体、仿宋、隶书等任意字体与字号下笔画均清晰不糊。",
                "逐字闪现·飞入汇聚（V3.2）：四段式循环动画——①中心同一点逐字淡入淡出闪现（前字消失再出下一个，最多取前 24 字以保持节奏）；②短暂留白；③每个字符从画面上/下/左/右/四角随机位置带轻微旋转与 3 层运动拖影错峰飞入，落到正常排版位置；④多行先逐行弹性回弹，再整体弹性缩放呼吸后静止。全色域柔和极光渐变背景 + 珠白柔光文字；自动循环，改字幕或字号即重播。",
                "数学公式飘动（V3.5）：48 条公式统一 0° 横向由远及近飘动；V3.4 的随机倾角代码已注释保留，供以后重新启用。",
                "字幕页左右滑（V3.5）：默认切换预置主题并轻提示主题名；选项已从字幕设置面板迁至全局「设置 → 字幕页左右滑」，改选「切换页面」后恢复全局左右滑换页。上下滑打开设置/显示按钮不受影响。",
                "真全屏覆盖刘海、状态栏和导航栏；从屏幕边缘滑入可临时显示系统栏。"
            ))
            HelpSection("桌面小部件", listOf(
                "添加：设置页点「向桌面添加倒计时小部件」→ 先选尺寸（默认 3×3）→ 点「添加到桌面」由系统弹出确认框；小米 / Redmi / HyperOS 会先引导开启「桌面快捷方式」权限（设置 → 应用设置 → 应用管理 → 时历 → 权限管理 → 其他权限 → 桌面快捷方式 → 始终允许），再选尺寸继续。若仍无弹窗，可桌面双指捏合 → 小部件 → 右上角搜索「时历」→ 底部「安卓原生小部件」手动添加。无需 BIND_APPWIDGET 等系统权限；弹窗内附真机诊断信息便于排查。",
                "尺寸（V3.1 可选）：应用内添加时可单选「3×3 正方形（推荐/默认）」「2×2 正方形」「3×2 横向」「4×3 横向大」，四档分别对应独立桌面组件；放置后仍可拖边角自由缩放；尺寸越大显示条目越多。",
                "主题：跟随设置页「主题模式」变化（跟随系统 / 浅色 / 深色）。",
                "刷新（无需常驻后台）：系统每 30 分钟自动刷新 + 每日零点刷新 + App 内增删改或改主题即时同步；"
                    + "若国产 ROM 冻结后台，点小部件右上角「↻」手动刷新，或在设置页点「立即刷新已添加的小部件」。",
                "点击（V3.0 修复）：无论 App 当前在哪个页面、是否切后台，点小部件空白处或某一条都会强制切回倒计时页；点某一条还会滚动高亮该条目，再点一次卡片即可编辑。"
            ))
            HelpSection("翻页手势", listOf(
                "在倒计时、节气、工具、字幕、设置等主界面左右滑动，可切换相邻卡片（字幕页默认切换预置主题，可在全局设置中改回切换页面）。",
                "在工具内的小工具页（日期推算/间隔/互查）右滑，返回工具主界面。"
            ))
            HelpSection("主题", listOf(
                "在设置页切换跟随系统/浅色/深色，切换后立即生效并持久保存。"
            ))
        }
    }
}

@Composable
private fun HelpSection(title: String, lines: List<String>) {
    Text(title, style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 16.dp))
    lines.forEach { line ->
        Row(Modifier.padding(top = 6.dp)) {
            Text("•", modifier = Modifier.padding(end = 6.dp))
            Text(line, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    Scaffold(topBar = {
        TopAppBar(title = { Text("关于") }, navigationIcon = {
            IconButton(onBack) { Icon(Icons.Filled.ArrowBack, "返回") }
        })
    }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState())) {
            Text("时历 · ShiLi Calendar", style = MaterialTheme.typography.headlineMedium)
            Text("版本 3.7.0（轻提示点击关闭、LED 点阵清晰度重做、设置页精简）",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(16.dp))
            Text("寓意「历历在目、历法在掌」，集倒计时、节气查询、农历阳历互查、日期推算、流光字幕于一体。",
                style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(16.dp))
            Text("技术栈", style = MaterialTheme.typography.titleMedium)
            listOf(
                "Jetpack Compose + Material 3（声明式 UI）",
                "Kotlin 协程 + Flow（异步与配置流）",
                "Room（事件持久化）+ DataStore（配置持久化）",
                "tyme4j 1.5.5（历法内核，MIT）",
                "Jetpack Navigation Compose（页面路由）"
            ).forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp)) }
            Spacer(Modifier.height(24.dp))
            Text("历法算法由 tyme4j 提供，本项目不自行推算节气与闰月，避免累积误差。",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
