# 12 — Compose 预览（Preview）与界面修改指南（V1.5 需求6）

本文回答三个问题：
1. **哪些文件、哪些位置、哪些代码**提供了设计期预览（Compose Preview）；
2. **如何修改**某个界面的尺寸、颜色、效果、位置；
3. **在 Android Studio 中如何操作**预览。

---

## 一、Compose Preview 是什么

Compose Preview 是 Jetpack Compose 的**设计期预览**能力：在 Android Studio 里不必运行 App、不必连接真机，就能在右
侧的 Preview 面板看到某个 `@Composable` 函数渲染出来的界面。它的核心是给函数加两个注解：

```kotlin
@Preview(name = "自定义名称", showBackground = true, showSystemUi = true)
@Composable
private fun XxxPreview() {
    ShiLiTheme {  // 用本项目主题包裹，保证配色与真机一致
        SomeScreen(...)  // 要预览的界面
    }
}
```

> 前提：本项目 `app/build.gradle.kts` 已包含 `implementation(libs.androidx.compose.ui.tooling.preview)`，
> 因此无需再添加任何依赖。

---

## 二、预览清单（文件 / 位置 / 代码）

下表列出**每一个界面**对应的预览函数所在文件与函数名（均在文件末尾或集中预览文件中）：

| 序号 | 界面 | 预览所在文件 | 预览函数名 | 预览内容 |
|---|---|---|---|---|
| 1 | 节气查询 | `ui/preview/UiPreviews.kt` | `SolarTermPreview` | 完整节气页（含年份原地输入） |
| 2 | 日期推算 | `ui/preview/UiPreviews.kt` | `DateComputePreview` | 完整推算页 |
| 3 | 天数/间隔计算 | `ui/preview/UiPreviews.kt` | `IntervalPreview` | 完整间隔页 |
| 4 | 农历阳历互查 | `ui/preview/UiPreviews.kt` | `LunarSolarPreview` | 完整互查工具页（独立，无 Tab） |
| 5 | 生肖年龄互查 | `ui/preview/UiPreviews.kt` | `ZodiacAgePreview` | 完整生肖工具页（独立，无 Tab） |
| 6 | 帮助 | `ui/preview/UiPreviews.kt` | `HelpPreview` | 帮助页 |
| 7 | 关于 | `ui/preview/UiPreviews.kt` | `AboutPreview` | 关于页 |
| 8 | 倒计时卡片 | `ui/countdown/CountdownScreen.kt` | `EventCardPreview` | 未过期/已过期两种卡片对比 |
| 9 | 倒计时编辑器 | `ui/editor/EventEditorScreen.kt` | `EventEditorPreview` | 新建事件弹窗（Dialog） |
| 10 | 流光字幕文字 | `ui/marquee/MarqueeTickerScreen.kt` | `TickerTextPreview` | 动态渐变 + 霓虹两种文字特效 |
| 11 | 工具卡片 | `ui/navigation/ToolsHubScreen.kt` | `ToolCardPreview` | 工具入口卡片 |
| 12 | 设置条目 | `ui/settings/SettingsScreen.kt` | `SettingsEntryPreview` | 设置列表项 |
| 13 | 常用日期信息区 | `ui/common/DateInfoSection.kt` | `DateInfoSectionPreview` | 星座/节日/月相/节气等信息行 |
| 14 | 节气查询（本地预览） | `ui/solarterm/SolarTermScreen.kt` | `SolarTermLocalPreview` | V1.8 年份输入框 4 位完整显示 |
| 15 | V1.8 新文字特效 | `ui/marquee/MarqueeTickerScreen.kt` | `NewTextEffectsPreview` | 3D 立体 / 打字机 / 实时时间 |
| 16 | V1.8 矩阵雨背景 | `ui/marquee/MarqueeTickerScreen.kt` | `MatrixRainPreview` | 字符固定 + 原位淡出 |
| 17 | V1.8 Canvas 粒子 | `ui/marquee/MarqueeTickerScreen.kt` | `ParticlesBgPreview` | 四周连线成团 |
| 18 | V1.8 极光背景 | `ui/marquee/MarqueeTickerScreen.kt` | `AuroraBgPreview` | 朦胧混合光斑 |
| 19 | V1.9 时间背景水印 | `ui/marquee/MarqueeTickerScreen.kt` | `TimeBgPreview` | 日期时间星期作背景大字 |
| 20 | V1.9 呼吸时间背景 | `ui/marquee/MarqueeTickerScreen.kt` | `TimeBgBreathPreview` | 背景+时间一起呼吸 |
| 21 | V1.9 打字机文字 | `ui/marquee/MarqueeTickerScreen.kt` | `TypewriterStandalonePreview` | 系统纯文字+方块光标、可换行 |

> 更详尽的"每个控件/部件/界面改哪里、怎么改尺寸/效果/位置"见 `docs/17-界面修改手册.md`。

### 为什么倒计时、编辑器、设置、字幕用"局部预览"

- 倒计时主界面 `CountdownRoute` 依赖 `ViewModel` + Room 数据库，构造有副作用（会访问数据库），
  不适合在预览里实例化，因此预览其**卡片组件** `EventCard` 的视觉复现。
- 编辑器 `EventEditorScreen` 整体是一个 `Dialog`，静态预览中部分 IDE 不渲染对话框内容，
  需在预览的**交互模式（Interactive）**下查看，或运行到设备。
- 设置主界面 `SettingsScreen` 依赖 `ViewModel`，因此预览其**列表条目** `SettingsEntry`。
- 字幕主界面 `MarqueeTickerScreen` 依赖 `DataStore` 与 `Activity` 窗口，因此预览其**文字组件** `TickerText`。

> 集中预览文件 `UiPreviews.kt` 之所以能直接渲染完整页面，是因为这些页面只依赖无参构造的
> `CalendarGateway()`（纯历法计算，无数据库/网络），预览稳定。

---

## 三、如何修改尺寸 / 颜色 / 效果 / 位置

下面按"想改什么 → 改哪个文件的哪段代码"给出速查表。所有路径均相对
`app/src/main/java/com/shili/calendar/`。

### 3.1 通用改动入口

| 想改的内容 | 文件 | 代码位置 / 关键符号 |
|---|---|---|
| 全局配色（主色/背景/文字） | `ui/theme/Color.kt` | `LightColors` / `DarkColors` 里的 `Color(0xFF...)` |
| 全局字体大小、字重 | `ui/theme/Type.kt` | `ShiLiTypography` 各 `TextStyle(fontSize=..., fontWeight=...)` |
| 全局圆角/间距风格 | 各界面文件 | `RoundedCornerShape(N.dp)` 的 N、`Modifier.padding(N.dp)` |
| 底部导航栏 | `ui/navigation/AppNavHost.kt` | `navItems` 列表、`NavigationBar {}` 块 |

### 3.2 各界面具体入口

**① 倒计时卡片**（`ui/countdown/CountdownScreen.kt` → `EventCard`）
- 卡片圆角：`shape = RoundedCornerShape(16.dp)` → 改 `16`
- 卡片内边距：`Row(Modifier...padding(16.dp))` → 改 `16`
- 过期淡化：`expired` 分支的 `copy(alpha = 0.30f / 0.42f / 0.35f)` → 改 alpha 值
- 天数大字：`style = MaterialTheme.typography.displaySmall` → 改字号
- 强调色：事件自身的 `colorHex`（编辑页选）或本文件 `baseColor`

**② 流光字幕**（`ui/marquee/MarqueeTickerScreen.kt` + `util/MarqueeThemes.kt`）
- 文字字号：主题 `fontSize` 字段，或设置页"字号"滑块
- 滚动速度：设置页"滚动速度"滑块 → `settings.marqueeSpeed`
- 文字位置：`POSITIONS` 列表 + `alignmentFor()` 函数
- 渐变颜色：`MarqueeThemes.kt` 的 `hueBase/hueSpan/huePeriod`（动态色相区间），
  或 `textGradient/bgGradient`（静态多色停，"|"分隔）
- 动态渐变算法：本文件 `hsv()` / `hueGradient()` 函数
- 全屏特效：本文件 `FullscreenEffect()` 的 `when(effect)` 分支
- 文字特效：本文件 `TickerText()` 的 `when(effect)` 分支
- 传送带底纹：代码雨分支已去掉横纹；如需给其它特效加底纹，在 `ReadableText` 的 `plateColor` 处理
- 特效下拉选项：本文件 `EFFECTS` 列表

**③ 节气页**（`ui/solarterm/SolarTermScreen.kt`）
- 年份输入：`SolarTermScreen()` 内 `editingYear` / `OutlinedTextField` 块
- 双击回今年：`onDoubleTap = { year = gateway.today().year }`
- 季节配色：`termColor()` 函数（春绿/夏金/秋红/冬蓝）
- 列表行样式：`TermRow()` 的 `Card` / `Box(Modifier.size(52.dp))`

**④ 农历阳历互查 / 生肖年龄互查**（`ui/converter/ConverterScreen.kt`）
- 这是两个独立函数：`LunarSolarScreen()` 与 `ZodiacAgeScreen()`，各自是一个完整工具
- 闰月自动关闭：`LaunchedEffect(ly, lm)` 块
- 异常处理：`Button(onClick=...)` 里的 `when` 分支与 `runCatching`
- 结果卡片：`DetailCard()` / `DetailRow()`

**⑤ 日期推算 / 间隔**（`ui/compute/DateComputeScreen.kt`、`ui/interval/IntervalScreen.kt`）
- 默认偏移：`var offsetText = "0"`
- 结果行：`ResultRow()`；复制文案：`allResultText()`

**⑥ 常用日期信息**（`ui/common/DateInfoSection.kt`）
- 行样式：`InfoRow()` 的 `Modifier.padding(vertical = 4.dp)` 与 `weight(1f/1.4f)`

**⑦ 工具入口**（`ui/navigation/ToolsHubScreen.kt`）
- 条目：`ToolCard(...)` 调用；卡片样式：`ToolCard()` 的 `Card` / `Row`

**⑧ 设置 / 帮助 / 关于**（`ui/settings/SettingsScreen.kt`、`ui/navigation/HelpAboutScreens.kt`）
- 设置条目：`SettingsEntry()`；帮助段落：`HelpSection()`；关于文案：`AboutScreen()`

### 3.3 修改示例：把倒计时卡片圆角从 16dp 改成 24dp

```kotlin
// 文件：ui/countdown/CountdownScreen.kt，EventCard 函数
Card(
    modifier = ...,
    shape = RoundedCornerShape(24.dp),   // ← 把 16 改成 24
    colors = CardDefaults.cardColors(containerColor = container)
)
```

改完点 Preview 面板的刷新按钮（或自动刷新），即可看到圆角变化，无需运行 App。

---

## 四、在 Android Studio 中如何操作预览

1. **打开预览面板**：用 Android Studio 打开工程 `shili/`，打开任一含 `@Preview` 的 Kotlin 文件
   （如 `UiPreviews.kt`），点击右上角工具栏的 **Split（分屏）** 或 **Design** 视图，右侧即出现 Preview 面板。
   多个预览会以网格形式显示（本工程共 13 个）。

2. **刷新预览**：修改代码后点预览面板上方的 **刷新图标**（或菜单 `Build > Refresh Live Edit`）；
   若开启了 Live Edit，保存代码后会自动刷新。

3. **交互模式**：对于 Dialog 类（倒计时编辑器）或需要点击的界面，点预览卡片右上角的
   **拇指图标（Interactive Mode）**，即可在预览里点击、输入、滚动。

4. **查看不同主题**：本工程预览统一用 `ShiLiTheme`。若要预览深色，可临时把预览函数里的
   `ShiLiTheme` 改成 `ShiLiTheme(themeMode = "DARK")`，刷新即可。

5. **常见问题**：
   - 预览显示"预览渲染失败"：点面板上的 **Build** 让项目先编译通过；本工程预览均为
     无副作用构造，正常编译后即可渲染。
   - 看不到某个预览：确认函数名前有 `@Preview` 注解，且所在文件已同步（Gradle Sync）。
   - 编辑器 Dialog 空白：属正常现象，改用交互模式或运行到设备查看。

---

## 五、V1.5 需求5 方案评估：节气年份"原地输入 vs 对话框"

用户问"不能原地输入吗？还要弹出对话框吗？原地输入和对话框输入哪个好"。评估如下：

| 维度 | 原地输入（Inline） | 对话框（Dialog） |
|---|---|---|
| 操作步骤 | 点击即变输入框，回车确认（2 步） | 点击→弹窗→输入→确定（4 步） |
| 上下文连续性 | 年份就在原位置，视野不跳转 | 弹窗遮挡列表，需重新定位 |
| 输入目标复杂度 | 仅 4 位数字，输入框足够 | 适合多字段表单 |
| 误操作成本 | 回车/失焦即确认，Esc 取消 | 有明确确定/取消按钮 |
| 移动端体验 | 更轻量、符合 Material inline edit 惯例 | 更重，适合重要/危险输入 |

**结论：年份只是单个 4 位数字，采用原地输入更优**（步骤少、不遮挡、上下文连续）。
因此 V1.5 已把 V1.4 的 `AlertDialog` 改为原地 `OutlinedTextField`：
- 单击中间年份 → 就地变输入框并自动聚焦
- 输入数字（限 4 位）→ 回车或点击空白处确认
- `Esc` 取消
- 双击年份 → 返回今年
代码位置：`ui/solarterm/SolarTermScreen.kt` 的 `editingYear` / `OutlinedTextField` 块。
