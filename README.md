# 时历 ShiLi

> 日期倒计时 + 中国历法工具箱（Android / Kotlin / Jetpack Compose）
> 当前版本：**V2.7.0（versionCode 18）**

## 功能

- **日期倒计时**：自定义 + 节日/节气模板；按日期/剩余/名称/创建排序；长按复制、编辑、删除；已过期事件浅色淡化显示。
- **节气查询**：24 节气 + 精确交接时刻、下一节气倒计时、儒略日数；点击年份输入、双击回今年。
- **日期推算**：起始日 + 偏移（默认 0）→ 阳历/农历/干支/星期/阳历日数/儒略日数，并附常用历法信息。
- **天数 / 间隔计算**：年月日 / 月日 / 总天数 / 周数 / 期间节气数；起止日各自带历法详情。
- **农历阳历互查、生肖年龄互查**：两个完全独立的工具页面（无 Tab）；含星期、闰月、月相、节日、节气倒计时等增强信息；生肖结果同时给出对应阳历与农历；非法日期友好提示、非闰月自动关闭闰月开关。
- **流光字幕 Marquee Ticker**：LED 风格滚动字幕；文字位置（上/中/下）、速度、字体、**动态色相渐变**（文字/背景 HSV 轮转，二者周期独立可调，滚动时文字明显变色）；四套差异化背景——极光（多层光斑 screen 混合）、深空星云（线性渐变）、碧海流光（扫描渐变）、落日余晖（径向渐变），文字统一带阴影、无条状底纹；纯 ASCII 黑客代码雨（无日文、文字动态渐变）、粒子星爆、补间律动、霓虹矩阵，以及 V1.7 新增的动态网格渐变、极光背景、气泡背景、Canvas 粒子、渐变流动、矩阵雨背景（纯 ASCII 无日文）等全屏特效；V1.8 矩阵雨改为字符固定+原位淡出+下方出新字符（间距加大、限定字符集）、Canvas 粒子四周连线成团、极光朦胧融合，并新增 3D 立体文字+呼吸灯、打字机文字+呼吸、实时日期时间星期背景三种文字特效；V1.9 矩阵雨间距按字符高 1/3 加大、代码雨/粒子/极光背景循环无缝衔接、极光背景改无边界自然融合、3D 文字改 6 层彩色堆叠+透视倾斜、打字机改系统纯文字+固定换行、时间背景改为日期时间星期作水印大字并新增呼吸时间背景；点击隐藏控件、真全屏、主题自动定位。
- **卡片翻页**：主界面左右滑切换卡片；小工具页右滑返回工具主界面。
- **节气年份**：点击中间年份原地输入（4 位年份完整显示，✓确定/✗取消/回车/Esc 均可退出），双击返回今年。
- **配置持久化**：主题、默认排序、显示过期、字幕参数均存入 DataStore。
- **桌面小部件（V2.2–V2.7）**：Jetpack Glance 1.2.0；标准 Android 原生 AppWidget，仅提供「倒计时 2×2」与「倒计时 3×2」两种固定尺寸（`resizeMode="none"`）；`SizeMode.Exact` + 加权行布局消除底部空白；主题实时跟随 App；以天为单位；系统 30 分钟 + 每日零点 + App 内改动即时同步 + 右上角 ↻ 手动刷新（无需常驻后台）；点空白打开倒计时首页，点条目定位高亮；设置页调用标准 `requestPinAppWidget`（Activity 类型成功回调、延迟 300ms 避免抢焦点）并提供 HyperOS「创建桌面快捷方式」权限直达。小米 / Redmi 手动路径：桌面双指捏合 → 小部件 → 右上角搜索「时历」→ 应用列表底部「安卓原生小部件」→ 选尺寸。详见 `docs/24-V2.3更新说明.md`、`docs/26-V2.4更新说明.md`、`docs/27-V2.5更新说明.md`、`docs/28-V2.6更新说明.md` 与 `docs/29-V2.7更新说明.md`。
- **设计期预览**：35 个 Compose Preview 覆盖全部界面、控件与小部件尺寸，修改方法见 `docs/12`、`docs/17-界面修改手册.md` 与 `docs/23-Compose预览与小部件手册.md`。

## 日数口径（V1.3 起）

| 名称 | 起点 / 历元 | 权威来源 |
|---|---|---|
| 阳历日数 | 公元 1 年 1 月 1 日（起点当日 = 0） | `java.time` 前置格里高利历 `toEpochDay()` |
| 儒略日数 JD | 公元前 4713 年 1 月 1 日 12:00（起点 = 0.0） | tyme4j `JulianDay.getDay()` |

注意：tyme4j 在 1582 年前采用儒略历，`SolarDay.fromYmd(1,1,1)` 的 JD 为 1721423.5，
与前置格里高利历的 1721425.5 相差 2 天，因此**阳历日数不能直接用 JD 差**。
口径说明见 `docs/10-V1.3更新说明.md`。

## 技术栈

Kotlin 2.2.21 · Jetpack Compose BOM 2026.06.01 · Material 3 · Room 2.8.5 · DataStore 1.3.0 ·
Navigation 2.9.8 · Glance 1.2.0（桌面小部件）· AGP 8.13.2 · **tyme4j 1.5.5**（历法内核）。

历法计算全部委托给维护中的 tyme4j / java.time，不自研算法，避免累积误差。

## 目录结构

```
shili/
├── app/src/main/java/com/shili/calendar/
│   ├── core/CalendarGateway.kt        # 历法网关（唯一封装 tyme4j）
│   ├── data/{db,settings,repository,di}/
│   ├── ui/{common,countdown,editor,solarterm,compute,interval,converter,marquee,settings,navigation,theme}/
│   └── util/{FestivalTemplates,MarqueeThemes,SystemFonts,...}.kt
├── docs/                              # 需求/方案/步骤/打包/更新说明/提示词归档
├── verify/                            # JVM 实测探针
└── gradle/libs.versions.toml          # 版本单一真相源
```

## 构建

本机无需 Android Studio / SDK / Gradle：推送到 GitHub 后由 `.github/workflows/build-apk.yml` 云端构建，
APK 在 Actions 产物区 `shili-debug-apk`。详见 `docs/05-云端打包操作指引.md`。
