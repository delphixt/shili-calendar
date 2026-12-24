# Compose 预览与小部件手册（V2.2）

本手册回答三个问题：**每个控件/部件/界面有没有设计期预览、它在哪个文件、怎么改位置/尺寸/效果；Android Studio 里怎么操作**。

---

## 一、Android Studio 中使用预览（以商店版/新版 Studio 为准）

1. 打开任意 `.kt` 源码文件，右侧点 **Split（拆分）** 或 **Design（设计）** 视图 → 出现 Compose 预览面板。
2. 预览面板按 `@Preview(name = "...")` 显示多个卡片，可点 **齿轮图标** 勾选「Only show previews in this file / Group by file」。
3. 改代码后按 **Build / Refresh**（或勾选自动刷新）即可看到变化，不需要运行 App、不需要连接手机。
4. 需要交互（点下拉菜单、切 Chip）时，点预览卡片上方的 **Interactive Mode（交互模式）** 小手指图标。
5. 横竖屏与不同屏幕宽度：在 `@Preview` 参数里改 `widthDp / heightDp / showSystemUi`，或在预览面板顶部选设备预设。
6. 预览不崩溃的约定：所有 `@Preview` 只用无参 `CalendarGateway()` 与假数据，绝不构造 Room 数据库或 ViewModel。

---

## 二、全部 26 个预览清单（作用 / 文件 / 修改入口）

| 预览名称 | 作用 | 所在文件 | 改位置 / 尺寸 / 效果的位置 |
|---|---|---|---|
| 倒计时卡片（未过期/已过期） | 卡片配色、圆角、农历中文简称、剩余天数排版 | `ui/countdown/CountdownScreen.kt` | `EventCard` 的 `padding(16.dp)`、`RoundedCornerShape(16.dp)`、`displaySmall`；农历文案在 `core/CalendarGateway.kt` `briefOf()` |
| 倒计时编辑器（新建） | 添加/编辑弹窗表单 | `ui/editor/EventEditorScreen.kt` | `Dialog` 内 `Column(Modifier.padding(20.dp))`；农历月日选择见 `LunarMonthDaySelectors`；错误提示见 `lunarInputError` |
| 常用日期信息区 | 星期/农历/节气/星座信息块 | `ui/common/DateInfoSection.kt` | `DateInfoSection` 的 Row/Column 与 `MaterialTheme.typography` |
| 设置条目 | 设置页开关、下拉项样式 | `ui/settings/SettingsScreen.kt` | `SettingItem` 的 padding 与 `FilterChip` |
| 工具卡片 | 工具首页网格卡片 | `ui/navigation/ToolsHubScreen.kt` | `ToolCard` 的 `RoundedCornerShape`、`height` |
| 节气查询 / 节气查询（年份输入） | 节气列表 + 原地年份输入 | `ui/preview/UiPreviews.kt`、`ui/solarterm/SolarTermScreen.kt` | 年份输入框宽度 `widthIn(min = 132.dp)`、`weight(1f)`；错误提示 `yearError` |
| 日期推算 | 起始日 + 天数偏移 | `ui/preview/UiPreviews.kt` | `ui/compute/DateComputeScreen.kt` 内 Column padding 与 TextField |
| 天数间隔计算 | 两日间隔拆分 | `ui/preview/UiPreviews.kt` | `ui/interval/IntervalScreen.kt` 内卡片间距 |
| 农历阳历互查 | 双向转换 + 月日下拉 | `ui/preview/UiPreviews.kt` | `ui/converter/ConverterScreen.kt` `LunarSolarScreen` 的「选择月日 / 手动输入」Chip |
| 生肖年龄互查 | 生肖与年龄双向查询 | `ui/preview/UiPreviews.kt` | `ui/converter/ConverterScreen.kt` `ZodiacAgeScreen` |
| 帮助 / 关于 | 帮助说明与版本信息 | `ui/preview/UiPreviews.kt` | `ui/navigation/HelpAboutScreens.kt` |
| 农历月日选择控件 | 月/日下拉（含闰月，按真实天数联动） | `util/PickerFields.kt` | `LunarMonthDaySelectors` 的两个 `ExposedDropdownMenuBox`、weight(1f)、`horizontalArrangement.spacedBy(6.dp)` |
| 流光字幕文字特效 | 基础文字样式集合 | `ui/marquee/MarqueeTickerScreen.kt` | `TickerText` 的 `fontSize.sp`、阴影 `shadow`、描边 `strokeStyle` |
| V1.8 新文字特效 | 3D / 打字机 / 时间文字 | 同上 | `Extruded3DText`、`TypewriterText`、`TimeText` |
| V1.8 矩阵雨背景 | 绿色矩阵雨格距与拖尾 | 同上 | `MatrixRainBackground` + `FxTuning.MATRIX_*` |
| V1.8 Canvas粒子背景 | 粒子数量、连线、速度 | 同上 | `BackdropLayer` `"PARTICLES_BG"` + `FxTuning.CANVAS_PARTICLE_*` |
| V1.8 极光背景（朦胧） | 光斑融合与无边界 | 同上 | `BackdropLayer` `"AURORA_BG"` |
| V1.9 时间背景水印 | 日期/星期/时间固定槽位 | 同上 | `BackdropLayer` `"TIME_BG"` + `TimeLine` |
| V1.9 呼吸时间背景 | 冷暖呼吸配色与频率 | 同上 | `BackdropLayer` `"TIME_BG_BREATH"` + `FxTuning.BREATH_*` |
| V1.9 打字机文字 | 逐字速度、光标宽度/颜色 | 同上 | `TypewriterText` + `FxTuning.TYPEWRITER_*` |
| V2.1 补间律动背景 | 不规则多边形→规则花环 | 同上 | `FullscreenEffect` `"TWEEN"` + `FxTuning.TWEEN_*` |
| V2.1 烟花绽放 | 升空弹/爆裂/火花/爆闪 | 同上 | `FireworksEngine` + `FxTuning.FIREWORK_*` |
| 倒计时桌面小部件 2x2 | 桌面小部件 2×2 视觉 | `widget/CountdownGlanceWidget.kt` | 运行时布局 `CountdownWidgetContent` / `WidgetRow`（字号、padding、条目数）；预览复现 `CountdownWidgetPreview` |

> 全部特效数值集中在 `MarqueeTickerScreen.kt` 的 `private object FxTuning`，逐项参数含义见 `docs/20-V2.1参数修改指南.md`。

---

## 三、桌面小部件（Glance）修改指南

| 想改什么 | 改哪里 |
|---|---|
| 位置/初始尺寸（最小 2×2） | `app/src/main/res/xml/countdown_widget_info.xml`：`minWidth=180dp`、`minHeight=110dp`、`targetCellWidth/Height=2` |
| 各尺寸显示几条 | `widget/CountdownGlanceWidget.kt` `CountdownWidgetContent` 的 `maxRows`（2×2=3、4×2=5、4×4+=7）；`WIDGET_SIZES` 定义响应式尺寸档 |
| 字号/颜色/间距 | `CountdownWidgetContent` 与 `WidgetRow` 的 `GlanceTextStyle`、`padding`、`background`；同步改 `CountdownWidgetPreview` 让预览保持一致 |
| 刷新粒度（当前方案 A 60 秒） | `widget/WidgetRefreshAlarm.kt` `WIDGET_REFRESH_INTERVAL_MS` |
| 显示内容（剩余天时分） | `widget/WidgetCountdownData.kt` `formatMinuteRemaining()` |
| 点击跳转目标 | `widget/CountdownGlanceWidget.kt` `actionStartActivity(MainActivity::class.java, ...)`；接收与打开详情在 `MainActivity.kt` / `AppNavHost.kt` / `CountdownScreen.kt` `CountdownRoute(openEventId)` |
| 数据来源 | `widget/WidgetCountdownData.kt` `loadWidgetSummary()`（与 App 共用 Room/DataStore/日历内核） |

### 小部件设计期预览说明
Android 桌面小部件运行时由系统 `RemoteViews` 渲染，不能直接把 `@Composable` 画到桌面上；
因此 `widget/CountdownGlanceWidget.kt` 内提供了**标准 Compose `@Preview`**（`CountdownWidgetPreview`），
按相同配色/字号/间距复现 2×2 视觉效果，在 Android Studio 的 Design/Split 视图中直接可见。
如需在真实桌面验证，运行 App 后长按桌面空白处 → 小部件 → 时历 → 拖到桌面；数据会在 60 秒内自动刷新。

---

## 四、常见预览报错排查
- **预览不显示**：确认 `ui-tooling-preview` 依赖存在、已执行 Gradle Sync；点预览面板刷新按钮。
- **预览崩溃**：检查是否误在预览里构造 Room/DataStore/ViewModel；本工程所有预览均使用纯 UI 子组件 + `CalendarGateway()`。
- **农历选择控件下拉不展开**：需开启预览 **Interactive Mode**（下拉菜单属于交互组件）。
- **Dialog 预览空白**：Material3 Dialog 在部分静态预览里不渲染，开启 Interactive Mode 或运行到设备。
