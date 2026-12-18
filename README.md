# ff课程表 · Android 版（CampusSchedule-Android）

鸿蒙版 `CampusSchedule`（ArkTS + ArkUI）到 Android（Kotlin + Jetpack Compose）的迁移工程，保留应用内基本功能，可独立编译为 APK 真机运行。

- 迁移设计：[docs/迁移设计方案.md](docs/迁移设计方案.md)
- 界面设计：[docs/界面设计说明.md](docs/界面设计说明.md)（白底蓝调 OriginOS 风格，含设计令牌与截图）
- 真机测试：[docs/真机测试指南.md](docs/真机测试指南.md)
- 提醒实测：[docs/提醒实测记录-2026-12-15.md](docs/提醒实测记录-2026-12-15.md)（模拟器熄屏准点触发 / 自动排下一条 / 点击通知回应用）
- 常驻通知优化：[docs/常驻通知优化说明.md](docs/常驻通知优化说明.md)（课前常驻至上课、上课后自动消失、点「知道了」提前关闭、强停后重开自动补发）
- 成绩功能：[docs/成绩功能说明.md](docs/成绩功能说明.md)（成绩页、教务成绩抓取、JSON 备份识别与课表周次解析修复）
- 真机调试：[docs/真机调试记录-2026-12-15.md](docs/真机调试记录-2026-12-15.md)（iQOO Neo9 / Android 17：360dp 窄屏适配、vivo 后台冻结与白名单、16:05 提醒复测）
- 真实课表导入样例：[samples/import-schedule.json](samples/import-schedule.json)（27 门课，字段与鸿蒙版备份一致）
- 下载安装包：[GitHub Releases · v1.0.0-debug](https://github.com/jiang520442/CampusSchedule-Android/releases/tag/v1.0.0-debug)（APK 10.06 MB + zip 9.42 MB；本地 `dist/CampusSchedule-Android-debug.apk` 保留，`*.apk` 不入库）

## 下载安装

- Releases 页面：<https://github.com/jiang520442/CampusSchedule-Android/releases>
- 直接下载 APK：<https://github.com/jiang520442/CampusSchedule-Android/releases/download/v1.0.0-debug/ff-campus-schedule-v1.0.0-debug.apk>
- 备用 zip（微信/QQ 传输若拦截 APK 时用）：<https://github.com/jiang520442/CampusSchedule-Android/releases/download/v1.0.0-debug/ff-campus-schedule-v1.0.0-debug.zip>
- 包信息：debug 测试包，`com.example.campusschedule`，versionName 1.0.0，Android 8.0+；SHA256 `670211DD0E295398B843091476C93957EC2B2D15E3D648AE186EB82925B1DFFE`
- 安装后请在设置页授予通知权限、允许精确闹钟，并把「上课提醒」的响铃/震动打开；vivo/iQOO 还需在电池后台耗电管理里允许后台高耗电与自启动。

## 界面预览

白色为主调、蓝色为辅调的 OriginOS 风格：大圆角白卡、压缩后的蓝色周次胶囊条、课程浅色色块 + 左侧色条、底部悬浮胶囊导航（课表 / 事项 / 成绩 / 设置，带待办数徽标）。课表首页不再放周末开关（已移到设置），网格铺满剩余高度，1080×2400 下一屏可直接看到第 9 节。

| 课表 | 设置 | 新增课程 |
|---|---|---|
| ![课表](docs/screenshots/schedule.png) | ![设置](docs/screenshots/settings.png) | ![新增课程](docs/screenshots/course_edit.png) |

| 事项 | 导入与导出 |
|---|---|
| ![事项](docs/screenshots/tasks.png) | ![导入与导出](docs/screenshots/transfer.png) |

## 构建验证状态（2026-12-15）

- 已真实编译通过：JDK 17（Temurin 17.0.21.1）+ Gradle 8.7 + AGP 8.5.2 + Kotlin 1.9.24 + KSP 1.9.24-1.0.20 + Compose BOM 2024.06.00 + Room 2.6.1，Android SDK Platform 34 / Build-Tools 34.0.0
- 命令：`assembleDebug --no-daemon` → **BUILD SUCCESSFUL**（首次含依赖下载约 4 分钟，增量约 1 分钟）
- 工程与工具链已整体迁到 F 盘：`F:\安卓课程表开发\CampusSchedule-Android`、`F:\安卓课程表开发\.toolchain`，并已在新的中文路径下重新编译通过（`gradle.properties` 已加 `android.overridePathCheck=true`；中文父目录下 Gradle/AGP 实测可正常出包）
- 产物：`app/build/outputs/apk/debug/app-debug.apk`（9,896 KB；`dist/` 下有同名副本）
- **模拟器走查已完成、真机待验证**：已在 Android 17（API 37）模拟器实装运行新版界面，走查首页空态、设置、事项空态、新增课程，并通过系统文件选择器导入 `samples/import-schedule.json`（27 门课）验证课表渲染与周次过滤；通知弹出、锁屏提醒、教务登录抓取等 58 条用例仍需真机/真实账号按《真机测试指南》第五节验证
- 编译工具链在同级 `..\.toolchain`（JDK 17、Gradle 8.7、Android SDK、Gradle 缓存，以及从 C 盘迁来的 8.17 GB API 37.2 预览系统镜像 `android-sdk\system-images\android-37.2`，合计约 10.1 GB；C 盘 SDK 原路径通过目录联接指向此处，不占 C 盘空间），可复用也可整体删除

## 已实现功能

- 周课表：切周、回到本周、今天高亮、周末开关、单双周、离散周次（支持 `1-5,7-18` 区间）
- 课程：新增 / 编辑 / 详情 / 删除，时间冲突检测（同天 + 节次重叠 + 周次交集）
- 教务导入：应用内 WebView 登录正方 jwglxt 9.0（jw.unn.edu.cn），注入 JS 同时抓取课表（`xskbcx_cxXsgrkb.html`）与本学期成绩（`cjcx_cxXsgrcj.html`），双预览后事务整表替换；默认不保存账密
- 成绩：底部「成绩」页按新到旧显示各学年，学年标题按键可收起/展开对应学期胶囊；当前学期即使成绩未公布也会显示并排在最前，可切换查看任意学期；展示所选学期平均分、学分与 优秀/良好/不及格 统计，支持按等级筛选；等级 `<60` 不及格、`[60,80)` 良好、`[80,100]` 优秀，兼容五级制文本；教务抓取会遍历账号下所有学年学期，并解析补考（`bkcj`）与重修（`cxcj`）成绩，取最高一次作为有效成绩并保留初修记录；成绩随课表、事项、配置一起导出为一份完整 JSON，导入自动识别完整备份 / 单独课表 / 单独成绩并只替换对应部分
- 作业与考试：分类筛选、截止倒计时、完成勾选分组、关联课程、删除
- 课前提醒：AlarmManager 链式单闹钟 + **常驻通知**；通知从提醒时刻保留到上课时间，上课后自动消失，被滑动清除会自动补发，点「知道了」可提前关闭；只提醒当前教学周实际开课，单双周、结课与学期结束后不误响；开机/更新/改时区自动重排，被强制停止后重新打开会补发当前时段提醒；设置页实时显示下一条提醒
- 数据：Room 三表（course / campus_task / grade，v3）+ DataStore；一份 JSON 统一导出课表、事项、成绩与学期配置（文件 + 剪贴板）；导入自动识别完整备份 / 单独课表 / 单独成绩，只替换文件包含的部分；兼容鸿蒙版旧备份
- 学期设置：学期名称、开学第一天（自动对齐所在自然周周一）、总周数、当前周推算、提前提醒分钟、周末开关、记住教务账密、清空数据（同步取消提醒）
- 关于与隐私说明页

未做：桌面小组件（对应鸿蒙版 FR-07，原版也未实现）、端侧 PDF/xlsx 解析、WebView 域名白名单、自动化测试。

## 环境要求

- Android Studio（Ladybug 2024.2 或更新，自带 JDK 17 与 Android SDK）
- JDK 17（命令行构建时用；**不要用 DevEco Studio 的 JBR 25**）
- Android SDK Platform 34、Build-Tools 34.0.0、Platform-Tools
- 真机 Android 8.0（API 26）及以上

## 快速开始（Android Studio）

1. Android Studio → **File → Open** → 选择子目录 `F:\安卓课程表开发\CampusSchedule-Android`。**不要打开父目录 `F:\安卓课程表开发`**：父目录不是 Gradle 工程，打开后没有 Run 配置、无法运行（详见《真机测试指南》第九节）。
2. 等待 Gradle Sync（首次会下载 Gradle 8.7 与依赖；wrapper 与仓库已改为国内镜像）
3. 菜单 **Build → Build Bundle(s) / APK(s) → Build APK(s)**
4. 连接开启 USB 调试的真机，点工具栏 **Run ▶**；或安装产物：
   `app/build/outputs/apk/debug/app-debug.apk`

## 快速开始（命令行 / 已装 Android SDK）

```bat
set "JAVA_HOME=C:\Program Files\Android\Android Studio\jbr"
set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
gradlew.bat assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

本机同时装了 DevEco Studio 时，请务必显式设置 `JAVA_HOME` 为 Android Studio 的 `jbr`（JDK 17/21），不要把 DevEco 的 `jbr`（JDK 25）用作 `JAVA_HOME`。

> 本机 Android Studio 2026.2.3 自带 JBR 25，Gradle 8.7 不支持；工程已在 `gradle.properties` 用 `org.gradle.java.home` 固定到同级 `.toolchain` 的 JDK 17（已实测 JBR 25 启动 wrapper 仍会切到 JDK 17 并构建成功）。若 Studio Sync 仍报 JDK 版本错误，在 Settings → Build Tools → Gradle → Gradle JDK 手动添加该 JDK 17。`local.properties` 已指向 `.toolchain\android-sdk`（Platform 34），模拟器 AVD 已迁到 `F:\Android\avd`（C 盘只剩 4 GB，放不下 12 GB 的 userdata）；原 `Medium Phone` 用的 16KB 页大小预览镜像会 zygote 循环崩溃，请改选新建的 `Medium Phone 37 (可用)`（API 37.0 普通镜像，冷启动约 2 分钟，已实测 `sys.boot_completed=1`）。

## 包名与版本

- `applicationId` / `namespace`：`com.example.campusschedule`
- `minSdk 26`，`compileSdk / targetSdk 34`，`versionName 1.0.0`
- 应用名：ff课程表（非学校官方应用）
- 图标：深蓝渐变底 + 白色日历图形（自适应图标：`ic_launcher_foreground` 多密度 PNG + 背景色 `#375079`，另附 48–192px 遗留方形/圆形 PNG）
