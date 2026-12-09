# 心情记录器

一款完全离线的 Android 心情记录应用：用几秒钟记下此刻的心情，回看心情随时间的变化趋势，并根据记录得到总结和建议。

- **记录心情**：五级心情量表、标签（可自定义）、随笔，支持补记
- **趋势**：每日平均曲线或按次曲线，近 7 天到近一年自由切换
- **总结建议**：在本机根据记录生成，不需要联网，也不上传任何数据
- **桌面小组件**：今天的平均心情 + 最近 7 天迷你曲线
- Kotlin + Jetpack Compose + Room，Material 3 设计，支持深色模式，MIT 协议开源

**下载安装**：前往 [Releases 页面](https://github.com/CSN8079/mood-tracker-android/releases/latest) 下载最新的 `MoodTracker-vX.Y.Z.apk`，支持 Android 8.0 及以上。

![浅色模式下的部分页面](docs/screenshots/overview-light.png)

![深色模式下的部分页面](docs/screenshots/overview-dark.png)

## 功能

### 记录

- **五级心情**：很差 😫 / 不好 😔 / 一般 😐 / 不错 🙂 / 很好 😄
- **标签**（可多选）：内置 12 个，还可以**自定义标签**（点标签区的“添加”新建，长按删除）；删除标签不会改动已有记录
- **随笔**：可选，最多 300 字
- **补记**：可以给过去的某一天补记，不能选未来的日期
- 同一天可以记录多次，表单下方会列出这一天已有的记录
- 没选心情时“保存”按钮不可点击，避免存下空记录
- 应用留在后台跨过午夜后，回到前台会把记录日期切到新的一天，“今天”“昨天”和统计区间也随之更新

### 时间线

- 顶部是**最近 14 天的按次曲线**，一天内记多次时起伏一目了然
- **按标签筛选**：点一个标签只看带它的记录；**按时间筛选**：近 7 / 30 / 90 天或全部
- 按天分组、最新的在最上面，每天显示当天所有记录的平均分
- 点击任意一条记录可以修改或删除，删除前会弹出确认

### 趋势

- **两种粒度**：按天（日均线）或**按次**（每条记录按真实时间排列，短时间内的大起大落不会被日均抹平）；点按或左右滑动查看某一天 / 某一条
- 统计区间：近 7 / 30 / 90 天、近半年、近一年
- 平均心情、记录天数、最好的一天、连续记录天数
- 心情构成：五个等级各记录了多少次
- 标签与心情：带某个标签的日子平均心情是多少

![编辑记录、心情构成与标签分析](docs/screenshots/details-light.png)

### 总结

- **这段时间**：用几句话概述记录天数、平均心情、和上一个区间相比的变化、整体走势
- **给你的建议**：最多 4 条，每一条都来自记录里的规律，例如“多安排一点「运动」”“留意「工作」带来的消耗”“周六是你的高光日，而周三相对低落”
- 记录太少时会提示先继续记录，不会硬凑结论
- 连续多天情绪低落时，会提醒照顾自己并给出心理援助热线

### 设置

- **导出 CSV**：全部记录导出为表格（UTF-8 带 BOM，Excel 直接打开），文件保存到你选的位置
- **备份 / 恢复**：一个 JSON 文件包含全部记录和自定义标签；恢复前会先展示“将写入多少条、跳过多少条”，确认后整体覆盖
- **每日提醒**：每天固定时间提醒记录，当天已有记录时静默跳过（基于 WorkManager，不申请精确闹钟权限）
- 卸载应用会删除全部数据，建议定期备份

### 桌面小组件

- 显示今天的平均心情、记录条数和**最近 7 天的迷你曲线**
- 点一下直接打开应用；数据变化和跨天后自动刷新
- 标准小部件实现：**小米 / HyperOS（小米 17MAX）、MIUI、原生 Launcher** 等都可以长按桌面 → 添加小部件 → 心情记录器；支持 4×2 起步自由拉伸

## 统计口径

| 指标 | 计算方式 |
| --- | --- |
| 平均心情 | 区间内所有记录的平均分（按次曲线则逐条展示） |
| 走势图的点 | 按天：当天全部记录的平均分，没有记录的日子留空；按次：每条记录一个点 |
| 走势 | 对有记录的每一天的日均分做线性回归，换算成整个区间的首尾变化量。变化量 ≥ 0.5 为上升，≤ −0.5 为下降，其余为平稳；少于 3 天记录时不做判断 |
| 连续记录 | 截止到今天、连续有记录的天数。今天还没记不算断档 |
| 最好的一天 | 日均分最高的一天，并列时取更近的那天 |
| 低落日 | 日均分不高于 2.0 的日子 |

## 建议是怎么生成的

建议完全由固定规则产生，不调用任何在线服务。规则如下，按顺序最多取前 4 条：

| 建议 | 触发条件 |
| --- | --- |
| 照顾一下自己 | 连续 4 天是低落日；或记录满 7 天且平均心情低于 2.5；或记录满 10 条且四成以上是“不好 / 很差” |
| 多安排一点「某标签」 | 这个标签至少有 3 条记录，平均心情比整体高出 0.5 以上（取最高的一个） |
| 留意「某标签」带来的消耗 | 这个标签至少有 3 条记录，平均心情比整体低 0.5 以上（取最低的一个） |
| 某一天给自己加点甜 | 最好和最差的星期几各有至少 2 天记录，且平均心情相差 0.8 以上 |
| 走势提示 | 心情回升时建议把好状态延续下去；回落时给出调节建议（已经触发“照顾一下自己”时不重复提醒） |
| 记录习惯 | 记录天数不到区间一半时建议固定时间记录；已连续记录满 7 天时给予肯定 |
| 继续保持记录 | 以上都没有触发时给出 |

记录不足 3 天时，总结页只给出“先养成记录的习惯”的引导，不做任何规律分析。

## 技术栈

| 类别 | 选型 |
| --- | --- |
| 语言与界面 | Kotlin 2.2.20、Jetpack Compose（BOM 2024.12.01）、Material 3 |
| 架构 | 单 Activity + Navigation Compose，MVVM（ViewModel + StateFlow） |
| 数据 | Room 2.6.1（KSP），本地 SQLite 数据库，带版本迁移 |
| 后台 | WorkManager：每日提醒与小组件的午夜刷新 |
| 小组件 | 标准 AppWidget API（RemoteViews + 自绘迷你曲线位图） |
| 构建 | Gradle 8.14.3（Kotlin DSL + 版本目录）、AGP 8.13.0、JDK 17 目标 |
| 测试 | JUnit 4、kotlinx-coroutines-test、Robolectric 4.18.1、Compose UI Test |

数据库只保存在本机；唯一申请的权限是通知（`POST_NOTIFICATIONS`，Android 13+ 开启每日提醒时向用户申请）。`minSdk 26`，`targetSdk 34`。

## 项目结构

```
.
├── app
│   ├── schemas/                       # Room 导出的数据库结构，供日后编写迁移
│   └── src
│       ├── main
│       │   ├── AndroidManifest.xml
│       │   ├── res/                   # 文案、主题、图标、小组件布局
│       │   └── java/io/github/csn8079/moodtracker
│       │       ├── data/              # Room 实体、DAO、数据库、仓库、导出备份编码
│       │       ├── domain
│       │       │   ├── analytics/     # 统计计算 MoodAnalytics、总结建议 InsightEngine
│       │       │   └── model/         # 心情等级、内置标签、标签目录
│       │       ├── reminder/          # 每日提醒的调度与 Worker
│       │       ├── widget/            # 桌面小组件
│       │       └── ui
│       │           ├── components/    # 通用组件：心情/标签选择、日期选择、图表选择器……
│       │           ├── record/        # 记录
│       │           ├── timeline/      # 时间线与编辑
│       │           ├── stats/         # 趋势页与总结页共用的 ViewModel
│       │           ├── trends/        # 趋势，含按天与按次两种走势图
│       │           ├── insights/      # 总结
│       │           ├── settings/      # 设置：导出备份、提醒、关于
│       │           └── theme/
│       └── test/                      # JVM 单元测试
├── docs/screenshots/
├── gradle/libs.versions.toml          # 依赖版本目录
├── build.gradle.kts
├── settings.gradle.kts
├── LICENSE                            # MIT
└── gradlew
```

统计与建议都是纯 Kotlin 计算，不依赖 Android 框架，可以直接在 JVM 上测试。

## 构建与运行

### 环境

- JDK 17 或更高
- Android SDK：`platforms;android-34` 和 `build-tools;35.0.0`（AGP 8.13 的最低要求）
- 不需要 Android Studio，命令行即可完成构建；用 Android Studio 打开本工程也可以

在 `local.properties` 中写入 SDK 路径（Windows 下路径里的冒号和反斜杠需要转义），或者设置 `ANDROID_HOME` 环境变量：

```properties
sdk.dir=D\:\\Android\\Sdk
```

### 命令

```bash
# 调试版 APK：app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleDebug

# 发布版 APK（约 1.5 MB）：app/build/outputs/apk/release/app-release.apk
# 工程根目录有 keystore.properties 时自动签名，否则输出未签名的 app-release-unsigned.apk
./gradlew assembleRelease

# 全部单元测试
./gradlew testDebugUnitTest

# 运行单元测试的同时，把各个页面（浅色与深色模式）截图保存到指定目录
./gradlew testDebugUnitTest -PscreenshotDir=build/screenshots

# Android Lint 检查
./gradlew lintDebug

# 安装到已连接的设备或模拟器
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

测试首次运行时，Robolectric 会从 Maven Central 下载 Android 框架的运行时包，需要保持网络畅通。

### 发布版签名

Releases 里的安装包用一把自签名密钥签名，仅供个人安装。密钥和密码保存在工程根目录的 `keystore.properties` 和 `release-keystore/` 里，两者都不入库，所以克隆下来的工程构建出的 release 包是未签名的。需要签名时自己生成一把密钥并填写 `keystore.properties`：

```bash
keytool -genkeypair -keystore release-keystore/mood-tracker-release.jks -storetype PKCS12 \
  -alias mood-tracker -keyalg RSA -keysize 2048 -validity 10000
```

```properties
storeFile=release-keystore/mood-tracker-release.jks
storePassword=密钥库密码
keyAlias=mood-tracker
keyPassword=密钥密码
```

用不同密钥签出的安装包无法覆盖安装已有的版本，用户需要先卸载再装，所以请妥善备份密钥。

## 测试

共 92 个单元测试，全部运行在 JVM 上，不需要连接设备：

| 测试类 | 数量 | 覆盖内容 |
| --- | --- | --- |
| `MoodAnalyticsTest` | 19 | 区间统计、按次趋势点、走势判断、连续天数、低落日、星期与标签统计 |
| `InsightEngineTest` | 17 | 每种建议的触发与不触发、数据不足时的引导、建议数量上限 |
| `BackupTest` | 4 | CSV 表头与转义、JSON 备份往返、无效条目跳过、外来文件拒绝 |
| `MoodEntryDaoTest` | 6 | 内存数据库上的增删改查与排序 |
| `MoodRepositoryTest` | 7 | 输入到数据库字段的翻译规则、自定义标签、备份恢复 |
| `RecordViewModelTest` | 11 | 记录表单、保存与补记、自定义标签、跨过午夜后日期的更新 |
| `EntryEditViewModelTest` | 9 | 编辑、删除确认、时间线分组与筛选、“今天”的更新 |
| `StatsViewModelTest` | 5 | 区间与粒度切换、连续记录、总结随数据变化、统计区间随日期移动 |
| `WidgetModelTest` | 3 | 小组件显示内容的计算规则 |
| `DailyReminderTest` | 3 | 提醒时间的计算、非法时间回退、静默条件 |
| `MoodTrackerAppTest` | 8 | 启动真实界面的端到端流程：记录、编辑、删除、时间线、趋势（两种粒度）、总结、设置、深色模式、从后台回到前台 |

## 已知限制

- 总结基于固定规则，表达比较固定，不能像大模型那样结合随笔内容理解语境
- 界面目前只有中文
- 备份恢复是整体覆盖，不支持与现有数据合并
- 尚未编写需要连接设备的 `androidTest` 用例；小组件的实际渲染未在真机验证过

## 后续计划

- 与现有数据合并式恢复、自动定期备份
- 自定义提醒内容、多个提醒时段
- 周报 / 月报的分享卡片

## 开源协议

[MIT](LICENSE) © 2026 CSN8079
