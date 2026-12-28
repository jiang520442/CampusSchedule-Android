# ff课程表 · Android 版（CampusSchedule-Android）

鸿蒙版 `CampusSchedule`（ArkTS + ArkUI）到 Android（Kotlin + Jetpack Compose）的迁移工程，保留应用内基本功能，可独立编译为 APK 真机运行。

- 迁移设计：[docs/迁移设计方案.md](docs/迁移设计方案.md)
- 界面设计：[docs/界面设计说明.md](docs/界面设计说明.md)（白底蓝调 OriginOS 风格 + 可切换的新版毛玻璃皮肤，含设计令牌与截图）
- 真机测试：[docs/真机测试指南.md](docs/真机测试指南.md)
- 提醒实测：[docs/提醒实测记录-2026-12-15.md](docs/提醒实测记录-2026-12-15.md)（模拟器熄屏准点触发 / 自动排下一条 / 点击通知回应用）
- 常驻通知优化：[docs/常驻通知优化说明.md](docs/常驻通知优化说明.md)（课前常驻至上课、上课后自动消失、点「知道了」提前关闭、强停后重开自动补发）
- 成绩功能：[docs/成绩功能说明.md](docs/成绩功能说明.md)（成绩页学年折叠面板、正方多学期与补考/重修成绩抓取、统一 JSON 备份自动识别）
- 常驻通知优化：[docs/常驻通知优化说明.md](docs/常驻通知优化说明.md)（课前常驻至上课、上课后自动消失、点「知道了」提前关闭、强停后重开自动补发）
- 真机调试：[docs/真机调试记录-2026-12-15.md](docs/真机调试记录-2026-12-15.md)（iQOO Neo9 / Android 17：360dp 窄屏适配、vivo 后台冻结与白名单、16:05 提醒复测）
- 真机全量调试：[docs/真机全量调试记录-2026-12-19.md](docs/真机全量调试记录-2026-12-19.md)（覆盖安装与数据库 v3→v4 迁移、全页面走查、导出/剪贴板识别、闹钟与通知渠道检查及改进项记录）
- 真机调试（v1.1.0 毛玻璃皮肤 / 滑动导航）：[docs/真机调试记录-2026-12-27.md](docs/真机调试记录-2026-12-27.md)（无线调试配对、新增功能与主要路径走查、27 张真机截图、性能与回归；修复非当前周周次条截断与版本号硬编码）
- 真机修复（v1.1.1 原版 FAB 悬浮球色块）：[docs/真机修复记录-2026-12-28.md](docs/真机修复记录-2026-12-28.md)（定位透明底 Material FAB 投影叠画在蓝色底色上的根因，自绘 `Box` 调整投影层级，真机复测原版 / 毛玻璃两套皮肤并补发 Release）
- Release 说明（v1.1.1）：[docs/Release说明-v1.1.1.md](docs/Release说明-v1.1.1.md)　·　（v1.1.0）：[docs/Release说明-v1.1.0.md](docs/Release说明-v1.1.0.md)
- 真实课表导入样例：[samples/import-schedule.json](samples/import-schedule.json)（27 门课，字段与鸿蒙版备份一致）
- 下载安装包：[GitHub Releases · v1.1.1-debug-20261228](https://github.com/jiang520442/CampusSchedule-Android/releases/tag/v1.1.1-debug-20261228)（APK 9.95 MB + zip 9.54 MB；本地 `dist/CampusSchedule-Android-debug.apk` 保留，`*.apk` 不入库）

## 下载安装

- 最新版（2026-12-28 · v1.1.1 修复原版 FAB 色块）：<https://github.com/jiang520442/CampusSchedule-Android/releases/tag/v1.1.1-debug-20261228>
- 直接下载 APK：<https://github.com/jiang520442/CampusSchedule-Android/releases/download/v1.1.1-debug-20261228/ff-campus-schedule-v1.1.1-debug-20261228.apk>
- 备用 zip（微信/QQ 传输若拦截 APK 时用）：<https://github.com/jiang520442/CampusSchedule-Android/releases/download/v1.1.1-debug-20261228/ff-campus-schedule-v1.1.1-debug-20261228.zip>
- 历史版本：[v1.1.0-debug-20261227（毛玻璃皮肤 / 滑动导航）](https://github.com/jiang520442/CampusSchedule-Android/releases/tag/v1.1.0-debug-20261227) · [v1.0.0-debug-20261219（成绩 / 常驻通知）](https://github.com/jiang520442/CampusSchedule-Android/releases/tag/v1.0.0-debug-20261219) · [v1.0.0-debug（旧界面）](https://github.com/jiang520442/CampusSchedule-Android/releases/tag/v1.0.0-debug)
- 包信息：debug 测试包，`com.example.campusschedule`，versionName 1.1.1（versionCode 3），Android 8.0+；APK SHA256 `68bf333906a4c8abcafd9d19e4f1c2764ea4d9f3c2b096b897c784250da26ec8`
- 安装后请在设置页授予通知权限、允许精确闹钟，并把「上课提醒」的响铃/震动打开；vivo/iQOO 还需在电池后台耗电管理里允许后台高耗电与自启动。

## 界面预览

白色为主调、蓝色为辅调的 OriginOS 风格：大圆角白卡、压缩后的蓝色周次胶囊条、课程浅色色块 + 左侧色条、底部悬浮胶囊导航（课表 / 事项 / 成绩 / 设置，带待办数徽标）。课表首页不再放周末开关（已移到设置），网格铺满剩余高度，1080×2400 下一屏可直接看到第 9 节。成绩页顶部为学年折叠面板（每个学年一张卡片，折叠单行紧凑、展开内嵌学期胶囊抽屉，选中/当前学年蓝色高亮带铺满卡片），下方为汇总卡、等级筛选与成绩卡片。

| 课表 | 成绩 | 设置 |
|---|---|---|
| ![课表](docs/screenshots/schedule.png) | ![成绩](docs/screenshots/grades.png) | ![设置](docs/screenshots/settings.png) |

| 事项 | 导入与导出 | 新增课程 |
|---|---|---|
| ![事项](docs/screenshots/tasks.png) | ![导入与导出](docs/screenshots/transfer.png) | ![新增课程](docs/screenshots/course_edit.png) |

## 近期更新（2026-12-28 · v1.1.1）

- **原版悬浮球（FAB）色块修复**：v1.1.0 原版皮肤下右下角蓝色悬浮球出现八边形亮块 + 一圈暗影（`#3058D0` 暗带叠在 `#3B6CFF` 底色上）。根因是毛玻璃改造后 FAB 改为「透明底 Material FAB + 外层背景」，FAB 内部投影画在背景之上；现改为自绘 `Box` 并把投影放到不透明底色之下，原版恢复干净纯色 + 柔和阴影（按下 6dp→8dp），课表页与事项页 FAB 一并修复。
- **影响范围**：仅原版皮肤 FAB 的绘制层级；毛玻璃皮肤 FAB 与 v1.1.0 逐像素一致，交互、数据、备份格式无任何变化。真机复测记录与前后对比见 [docs/真机修复记录-2026-12-28.md](docs/真机修复记录-2026-12-28.md)，修复后特写：`docs/screenshots/fab_origin_fixed.png`。

## 近期更新（2026-12-27 · v1.1.0）

- **新版毛玻璃 UI 皮肤（一键切换）**：课表页右上角扁圆「UI」按钮，单击 / 按压即切换为白色为主、淡蓝为辅的清新毛玻璃全局界面（柔光淡蓝渐变打底、半透明白玻璃卡片 + 1px 白色高光描边 + 淡蓝投影、135° 淡蓝渐变主按钮与 FAB、毛玻璃底部 Dock），再点切回原版；取消左右滑动切换，文案仅保留「UI」。只改视觉样式，全部功能、数据状态、备份格式与接口行为保持不变（切回原版与旧版逐像素一致），皮肤状态仅存进程内不落盘。
- **交互与滑动导航升级**：全局按钮补充按压缩放 + 水波纹反馈与选中态缓动过渡；底部导航栏参考酷安改为滑动导航栏（选中胶囊弹簧滑动，支持在导航栏上左右拖动跟手切换，点击 / 拖动选中与页面一致）；课表 / 事项 / 成绩 / 设置四个顶层页支持左右滑动切页，配合页面切换过渡与换肤柔光过渡。详见 [docs/界面设计说明.md](docs/界面设计说明.md) 第十、十一、十二节。
- **真机修复与验证**：360dp 窄屏非当前周周次条不再截断「共 N 周」；设置页 / 关于页版本号改为读取安装包（1.1.0）；关于页补充「双皮肤界面」说明。iQOO Neo9 / Android 17 无线调试全量走查通过（27 张真机截图、gfxinfo 50th 11ms / 90th 14ms / 99th 44ms / Janky 1.90%、logcat 无崩溃），记录见 [docs/真机调试记录-2026-12-27.md](docs/真机调试记录-2026-12-27.md)。

| 新版·课表 | 新版·成绩 | 新版·设置 |
|---|---|---|
| ![新版课表](docs/screenshots/glass_schedule.png) | ![新版成绩](docs/screenshots/glass_grades.png) | ![新版设置](docs/screenshots/glass_settings.png) |

| 新版·事项 | 新版·导入与导出 | 底部导航拖动跟手 |
|---|---|---|
| ![新版事项](docs/screenshots/glass_tasks.png) | ![新版导入导出](docs/screenshots/glass_transfer.png) | ![Dock 拖动](docs/screenshots/glass_dock_drag.png) |

## 近期更新（2026-12-19）

- **成绩页重构**：学年折叠面板（新到旧、单行紧凑、展开内嵌浅色抽屉与白底学期胶囊、蓝色高亮带完整铺满）；当前学期即使未出成绩也会作为空态学期排在最前；无成绩学期显示专属提示与「去导入成绩」。
- **教务成绩抓取升级**：登录正方教务后同时抓取课表和账号下所有学年学期成绩（自动遍历页面学期选项 + 当前学年往前 6 个学年）；解析补考（`bkcj`）与重修（`cxcj`）成绩，同一门课取最高一次作为有效成绩并保留初修记录；在成绩页抓取时课表固定使用当前学期，避免串学期。
- **统一备份**：只需「导出全部数据」一份 JSON（`courses / tasks / grades` + 学期配置）；导入自动识别完整备份、仅课表或仅成绩 JSON，只替换文件包含的部分，互不影响。
- **常驻通知**：提前提醒后通知保留到上课自动消失，被滑动清除自动补发，点「知道了」提前关闭；vivo/iQOO 后台保活说明已内置。
- **真机全量调试**：iQOO Neo9 / Android 17 完成安装迁移、全页面与导入导出走查、闹钟与通知渠道检查，记录见 [docs/真机全量调试记录-2026-12-19.md](docs/真机全量调试记录-2026-12-19.md)。

## 构建与验证状态（2026-12-28）

- 已真实编译通过：JDK 21（`C:/Users/LENOVO/.jdks/jbr-21.0.11`）+ Gradle 8.7 + AGP 8.5.2 + Kotlin 1.9.24 + KSP 1.9.24-1.0.20 + Compose BOM 2024.06.00 + Room 2.6.1，Android SDK Platform 34 / Build-Tools 34.0.0；`./gradlew assembleDebug --no-daemon` → **BUILD SUCCESSFUL**
- 工程目录：`F:\安卓课程表开发\CampusSchedule-Android`（`gradle.properties` 已加 `android.overridePathCheck=true` 放行中文路径，并把 `org.gradle.java.home` 固定为本机可用的 JDK 21；原 `.toolchain` 目录已清理，裸跑 wrapper 即可出包）
- 产物：`app/build/outputs/apk/debug/app-debug.apk`（9.95 MB，SHA256 `68bf333906a4c8abcafd9d19e4f1c2764ea4d9f3c2b096b897c784250da26ec8`；`dist/` 与 `../安装包/` 下有同名副本）
- **真机验证（v1.1.1 / versionCode 3，2026-12-28）**：覆盖安装保留数据（31 门课 / 0 事项 / 46 条成绩，数据库 v4）；原版课表页、事项页 FAB 暗带像素数 0（纯色 `#3B6CFF` + 柔和阴影），按压态颜色均匀无脏块；毛玻璃 FAB 与 v1.1.0 逐像素一致；FAB 点击进入新增课程 / 新增事项、返回、皮肤往返切换、非当前周周次条正常；冷启动 618 ms，logcat 无崩溃 / 无 ANR；详见 [docs/真机修复记录-2026-12-28.md](docs/真机修复记录-2026-12-28.md)
- **真机验证（iQOO Neo9 / V2338A，Android 17，1260×2800，360×800dp，无线调试，v1.1.0 / versionCode 2）**：
  - 覆盖安装保留数据：`course 31` / `campus_task 0` / `grade 46`，数据库 `user_version 4`
  - 新增功能：UI 按钮单击换肤与再点切回（切回原版后与基线截图逐像素 diff = 0）、按压反馈（UI 按钮 / Dock / FAB 按住截图）、底部 Dock 拖动跟手与吸附（点击 / 拖动 / 滑动切页三者选中态逐像素一致）、内容区左右滑动切页与边缘回弹、换肤薄雾与页面过渡、毛玻璃皮肤下全部页面
  - 既有功能回归：切周 / 回到本周 / 课程详情 / 新增课程、事项「新增 → 保存 → 勾选完成 → 编辑 → 删除」全链路并清理、成绩学年折叠与往期学期（2025-2026 第二学期 12 门，平均分 75.96）、设置页、关于页、导出全部数据（32056 字符）与剪贴板自动识别预览、系统文件选择器、教务 WebView 登录页（正方 V-9.0）、闹钟重排（12-28 07:50 exact）、通知渠道 `class_reminder`（HIGH）
  - 性能与稳定：冷启动 446 ms；gfxinfo 50th 11 ms / 90th 14 ms / 95th 17 ms / 99th 44 ms，Janky 1.90%（1053 帧）；全程无崩溃 / ANR；详见 [docs/真机调试记录-2026-12-27.md](docs/真机调试记录-2026-12-27.md)
  - 真实教务账号登录抓取成绩仍需用户手动在真机完成（详见 [docs/真机全量调试记录-2026-12-19.md](docs/真机全量调试记录-2026-12-19.md) 待改进项）
- 模拟器（Android 17 / API 37，1080×2400）：此前已走查通过；本轮真机为更窄的 360dp 屏幕，新增功能与修复均在真机验证

## 已实现功能

- 周课表：切周、回到本周、今天高亮、周末开关、单双周、离散周次（支持 `1-5,7-18` 区间）
- 课程：新增 / 编辑 / 详情 / 删除，时间冲突检测（同天 + 节次重叠 + 周次交集）
- 教务导入：应用内 WebView 登录正方 jwglxt 9.0（jw.unn.edu.cn），注入 JS 抓取课表（`xskbcx_cxXsgrkb.html`）与账号下所有学年学期成绩（`cjcx_cxXsgrcj.html`，自动遍历页面学期选项 + 当前学年往前 6 个学年），并解析补考（`bkcj`）与重修（`cxcj`）；双预览后事务整表替换；默认不保存账密
- 成绩：底部「成绩」页以学年折叠面板展示（新到旧；每个学年一张卡片，折叠时单行紧凑并显示所选学期摘要，展开时卡片内嵌抽屉列出学期胶囊；当前所选学期所在学年蓝色高亮带铺满卡片）；当前学期即使成绩未公布也会显示并排在最前；所选学期展示平均分、学分与优秀 / 良好 / 不及格 / 未评定统计，支持按等级筛选；等级 `<60` 不及格、`[60,80)` 良好、`[80,100]` 优秀，兼容五级制文本；同一门课有多次成绩取最高一次为有效成绩，并保留初修 / 补考 / 重修记录
- 作业与考试：分类筛选、截止倒计时、完成勾选分组、关联课程、删除
- 课前提醒：AlarmManager 链式单闹钟 + **常驻通知**；通知从提醒时刻保留到上课时间，上课后自动消失，被滑动清除会自动补发，点「知道了」可提前关闭；只提醒当前教学周实际开课，单双周、结课与学期结束后不误响；开机/更新/改时区自动重排，被强制停止后重新打开会补发当前时段提醒；设置页实时显示下一条提醒
- 数据：Room 三表（course / campus_task / grade，数据库 v4）+ DataStore；一份 JSON 统一导出课表、事项、成绩与学期配置（文件 + 剪贴板）；导入自动识别完整备份 / 单独课表 / 单独成绩，只替换文件包含的部分；兼容鸿蒙版旧备份
- 学期设置：学期名称、开学第一天（自动对齐所在自然周周一）、总周数、当前周推算、提前提醒分钟、周末开关、记住教务账密、清空数据（同步取消提醒）
- 双皮肤界面：课表页右上角扁圆「UI」按钮单击 / 按压在 OriginOS 原版与新版毛玻璃皮肤之间切换（仅改视觉，进程内状态）；全局按压缩放 + 水波纹反馈、选中态与页面过渡；底部滑动导航栏（点击 / 左右拖动跟手 / 弹簧吸附）；四个顶层页支持左右滑动切页
- 关于与隐私说明页

未做：桌面小组件（对应鸿蒙版 FR-07，原版也未实现）、端侧 PDF/xlsx 解析、WebView 域名白名单、自动化测试。

## 环境要求

- Android Studio（Ladybug 2024.2 或更新，自带 JDK 17/21 与 Android SDK）
- JDK 17 或 21（命令行构建时用；本机 `gradle.properties` 固定为本机已安装的 `C:/Users/LENOVO/.jdks/jbr-21.0.11`，**不要用 DevEco Studio 的 JBR 25**）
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

> 本机 Android Studio 2026.2.3 自带 JBR 25，Gradle 8.7 不支持；工程已在 `gradle.properties` 用 `org.gradle.java.home` 固定到本机 JDK 21（`C:/Users/LENOVO/.jdks/jbr-21.0.11`，已实测 `./gradlew assembleDebug --no-daemon` 直接构建成功）。若 Studio Sync 仍报 JDK 版本错误，在 Settings → Build Tools → Gradle → Gradle JDK 手动选择该 JDK 17/21。`local.properties` 指向 `C:\Users\LENOVO\AppData\Local\Android\Sdk`（Platform 34）；模拟器 AVD 在 `F:\Android\avd`（C 盘空间不足，原 Medium Phone 的 16KB 页大小预览镜像会 zygote 循环崩溃，模拟器调试请用 `Medium Phone 37` 普通镜像）。

## 包名与版本

- `applicationId` / `namespace`：`com.example.campusschedule`
- `minSdk 26`，`compileSdk / targetSdk 34`，`versionName 1.1.1` / `versionCode 3`
- 应用名：ff课程表（非学校官方应用）
- 图标：深蓝渐变底 + 白色日历图形（自适应图标：`ic_launcher_foreground` 多密度 PNG + 背景色 `#375079`，另附 48–192px 遗留方形/圆形 PNG）
