# Compose 预览与小部件手册（V2.8）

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

## 二、全部预览清单（作用 / 文件 / 修改入口；V2.8 共 39 个）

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
| V2.8 数学公式飘动（V3.5 角度归零） | 由远及近微放大、0° 横向飘动的 48 条公式/符号/计算式，文字仍渐变；V3.4 随机倾角代码注释保留 | 同上 | `MathDriftBackground` + `MATH_FORMULAS` + `FxTuning.MATH_BASE_SP`（随机倾角备用 `MATH_ANGLE_MIN_DEG` / `MATH_ANGLE_MAX_DEG`） |
| V2.8 LED 点阵屏 | 灯珠阵列 + 暖橙红发光分段文字 + 扫描线 | 同上 | `BackdropLayer("LED_DISPLAY")` + `TickerText("LED_DISPLAY")` + `FxTuning.LED_DOT_STEP_DP` |
| V3.2 逐字闪现·飞入汇聚 | 全色域柔和极光背景 + 珠白柔光文字 + 四段式循环预演（V3.3 停用重播按钮，资源保留） | 同上 | `CinematicAssemblePreview`、`CinematicGradientBackground`、`CinematicAssembleText` + `FxTuning.CINE_*` + `util/MarqueeThemes.kt` `CINEMATIC_ASSEMBLE` 主题 |
| 倒计时卡片（小部件跳转高亮） | 高亮描边状态（点小部件条目定位后） | `ui/countdown/CountdownScreen.kt` | `EventCard` 的 `border = BorderStroke(2.dp, baseColor)` 与 `CountdownRoute` 的 `highlightEventId` |
| 设置页（含桌面小部件入口与字幕页左右滑） | 整页设置、字幕页左右滑选项、添加/刷新小部件说明 | `ui/settings/SettingsScreen.kt` | 纯 UI 子组件 `SettingsBody`（主题 Chip、左右滑 Chip、添加入口、刷新说明） |
| 设置条目（含添加小部件） | 列表条目样式 | `ui/settings/SettingsScreen.kt` | `SettingsEntry` 的 padding 与 `SettingsRowDivider` |
| V2.3 静态不滚动文字 | 字幕静态全显（自动换行） | `ui/marquee/MarqueeTickerScreen.kt` | `TickerText(static = true)` / `ReadableText(static = true)` + `marqueeStatic` 开关 |
| 小部件 2×2 深色 / 2×2 浅色 | 最小正方形，深浅主题对比 | `widget/CountdownGlanceWidget.kt` | `WidgetPreviewFrame(150, 110, darkTheme)` → `planFor` / `WidgetPalette` |
| 小部件 3×2 横向 / 3×2 浅色 | 横向矮 | 同上 | `WidgetPreviewFrame(220, 110)` |
| 小部件 3×3 正方形 | 正方形 | 同上 | `WidgetPreviewFrame(220, 180)` |
| 小部件 4×3 横向大 | 横向大尺寸 | 同上 | `WidgetPreviewFrame(300, 180)` |

> 全部特效数值集中在 `MarqueeTickerScreen.kt` 的 `private object FxTuning`，逐项参数含义见 `docs/20-V2.1参数修改指南.md`。

---

## 三、桌面小部件（Glance）修改指南

| 想改什么 | 改哪里 |
|---|---|
| 位置/初始尺寸（V2.9–V3.1：2×2 / 3×2 / 3×3 / 4×3 四档，可缩放；应用内默认添加 3×3） | `AndroidManifest.xml` 中 4 个独立 label 的标准原生 receiver，分别指向 `res/xml/countdown_widget_info.xml`、`countdown_widget_3x2.xml`、`countdown_widget_3x3.xml`、`countdown_widget_4x3.xml`；`targetCellWidth/Height` 控默认格数、`resizeMode="horizontal|vertical"` + `minResizeWidth=110dp / minResizeHeight=60dp` 允许放置后自由缩放；四档各有独立 `@layout/widget_preview[_3x2/_3x3/_4x3]`（Android 12+ 动态预览）与 **`@drawable-nodpi/widget_preview*_img.png` 真实文字 PNG**（V3.0 修复 HyperOS 取 `previewImage` 时全是横条的问题；旧的条形 layer-list 已删除）；`initialLayout=@layout/widget_initial_layout` 为真实深蓝骨架。V2.6 起不声明 `miuiWidget`（详见 `docs/28`、`docs/29`、`docs/31`、`docs/33`、`docs/34`） |
| 各尺寸显示几条 / 底部空白 | `widget/CountdownGlanceWidget.kt` `SizeMode.Exact`（真实尺寸）+ `planFor(DpSize)` 按真实高度反推 2~9 条 + 条目容器/每行 `defaultWeight()` 均匀撑满高度；详见 `docs/27` |
| 字号/颜色/间距 | `CountdownWidgetContent` 与 `WidgetRow` 的 `GlanceTextStyle`、`padding`、`background`；配色在 `WidgetCountdownData.kt` `WidgetPalette.DARK/LIGHT`；同步改 `WidgetPreviewFrame` 让预览一致 |
| 刷新（自动 + 手动） | 四档 XML 的 `updatePeriodMillis=1800000`；`widget/WidgetRefreshAlarm.kt` `requestWidgetRefresh()` 遍历 4 个 Provider（`WIDGET_RECEIVER_CLASSES`）、`forceUpdateAllWidgets()` / `RefreshWidgetActionCallback` / `WIDGET_REFRESH_TICK`；手动刷新按钮在 `CountdownWidgetContent` 右上角 ↻ |
| 显示内容（按天） | `widget/WidgetCountdownData.kt` `formatDayRemaining()`（V2.3 去掉时分秒） |
| 点击跳转目标 | `CountdownGlanceWidget.kt` 根节点 `openCountdown` 与 `WidgetRow.clickAction` 均带 `EXTRA_WIDGET_NAVIGATE_COUNTDOWN=true`（条目另带 `EXTRA_EVENT_ID`）；`MainActivity.readWidgetIntent()` 递增 `widgetOpenToken` → `AppNavHost.LaunchedEffect` 强制 `navigateMainTab("countdown")`，无论 App 此前停在哪一页或切后台都能回到倒计时页（V3.0 修复）；`CountdownScreen.kt` `CountdownRoute` 滚动并高亮对应条目 |
| 添加小部件与尺寸选择 | `ui/settings/SettingsScreen.kt`「向桌面添加倒计时小部件」→（小米/HyperOS 需权限时先弹 `WidgetPinPreGuideDialog`）→ `WidgetSizePickerDialog`（V3.1：3×3 推荐默认 + 2×2 / 3×2 / 4×3 单选）→ `widget/WidgetPinHelper.kt` `requestPin(context, size)`。因 `requestPinAppWidget` 无尺寸参数，V3.1 用 `WidgetSize` 枚举映射到对应 Provider 的 `ComponentName`，由各 provider XML 的 `targetCellWidth/Height` 决定初始格数；`DEFAULT_WIDGET_SIZE = SIZE_3X3`。保留与 FadCam `requestPinClockWidget()` 逐字对齐的 `PendingIntent.getActivity(...FLAG_IMMUTABLE)` + `extras=null` + 300ms 延迟；`diagnostics()` 附带目标尺寸、Android/机型/支持 Pin/AppOps 模式/返回值供真机反馈；失败弹 `WidgetPinGuideDialog`；小米手动路径为「桌面双指捏合 → 小部件 → 右上角搜索 → 底部『安卓原生小部件』→ 时历」 |
| 数据来源与主题 | `widget/CountdownGlanceWidget.kt` `provideContent` 内 `collectAsState` 订阅 `settingsDataStore.settings` 与 `eventRepository.allEvents()`，经 `WidgetCountdownData.kt` `buildWidgetSummary()` 派生（V2.4 主题实时同步） |
| 第二行「今天 + 农历」防截断（V2.8.1） | `planFor()` 用 `estimateTextWidthDp()` 按最坏日期文本（含闰月）估算宽度：够宽则 11sp 单行；不够则 `splitTodayText()` 拆成「今天 YYYY-MM-DD 周X」与「农历…」两行；同时把 `todayHeight` 计入 `headerAndGap` 重算 `maxRows`，与 `WidgetPreviewFrame` 完全一致 |

### 小部件设计期预览说明
Android 桌面小部件运行时由系统 `RemoteViews` 渲染，不能直接把 `@Composable` 画到桌面上；
因此 `widget/CountdownGlanceWidget.kt` 内提供了 **6 个标准 Compose `@Preview`**（`WidgetPreviewFrame`，覆盖 2×2 深/浅、3×2 深/浅、3×3、4×3），
另有 `ui/settings/SettingsScreen.kt` 的「添加小部件引导弹窗」预览，在 Android Studio 的 Design/Split 视图中直接可见。
如需在真实桌面验证，可在设置页点「向桌面添加倒计时小部件」打开系统确认框，
或桌面双指捏合 → 小部件 → 右上角搜索「时历」→ 底部「安卓原生小部件」→ 选 2×2 / 3×2 / 3×3 / 4×3；
右上角 ↻ 可随时手动刷新，自动刷新机制见 `docs/25` 与 `docs/27`。

---

## 四、常见预览报错排查
- **预览不显示**：确认 `ui-tooling-preview` 依赖存在、已执行 Gradle Sync；点预览面板刷新按钮。
- **预览崩溃**：检查是否误在预览里构造 Room/DataStore/ViewModel；本工程所有预览均使用纯 UI 子组件 + `CalendarGateway()`。
- **农历选择控件下拉不展开**：需开启预览 **Interactive Mode**（下拉菜单属于交互组件）。
- **Dialog 预览空白**：Material3 Dialog 在部分静态预览里不渲染，开启 Interactive Mode 或运行到设备。
