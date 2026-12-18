# 时历 ShiLi

> 日期倒计时 + 中国历法工具箱（Android / Kotlin / Jetpack Compose）

## 功能

- 日期倒计时：自定义 + 内置预设（高考、春节、元旦、元宵、端午、中秋），显示剩余天数，0 点为分隔点
- 节气查询：24 节气列表 + 精确到秒的交接时刻
- 日期推算：阳历/阴历/星期/公历日数/等效标准日数（儒略日差 ÷ 365.2425）
- 天数计算 / 间隔计算：年月日 / 月日 / 日 三种粒度
- 农历阳历互查、生肖年龄互查（生肖按农历正月初一分界）
- 流光字幕 Marquee Ticker：LED 风格全屏滚动字幕
- 配置持久化 + 手势快捷键自定义（DataStore）

## 技术栈

Kotlin 2.2.21 · Jetpack Compose BOM 2026.12.00 · Material 3 · Room 2.8.5 · DataStore 1.3.0 · Navigation 2.10.2 · **tyme4j 1.5.5**（历法内核）

历法计算全部委托给维护中的 tyme4j，不自研算法，避免累积误差。

## 目录结构

```
shili/
├── app/src/main/java/com/shili/calendar/
│   ├── core/CalendarGateway.kt        # 历法网关（唯一封装 tyme4j）
│   ├── data/{db,settings,repository,di}/  # 数据层
│   ├── domain/                        # （业务逻辑在 ui 各 ViewModel 与 Gateway 中）
│   ├── ui/{countdown,editor,solarterm,compute,interval,converter,marquee,settings,navigation,theme}/
│   └── util/ViewModelFactories.kt
├── docs/                              # 需求/方案/步骤/打包文档
├── verify/                            # JVM 实测探针（Java 源码 + 运行记录）
└── gradle/libs.versions.toml          # 版本单一真相源
```

## 快速开始

用 Android Studio 打开本目录 → Gradle Sync → Run。详见 `docs/04-打包与验证指南.md`。

## 实测验证

`verify/` 目录含真实运行过的探针（ApiProbe / TermProbe / InheritProbe / AlgorithmTest），核心算法口径全部 PASS，详见 `docs/04-打包与验证指南.md` 第 0 节。
