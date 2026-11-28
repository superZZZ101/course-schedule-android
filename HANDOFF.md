# 课程表 Android App（CourseScheduleApp）交接文档

> 编写日期：2026-11-28  
> 工程目录：`CourseScheduleApp/`  
> 应用包名：`com.course.schedule`  
> 当前 APK：`app/build/outputs/apk/debug/app-debug.apk`

---

## 1. 项目概述与当前状态

本项目是一个原生 Android（Kotlin + Jetpack Compose）高校课程表 App，视觉风格参考 WakeUp 课程表风格（淡紫蓝渐变背景、圆角莫兰迪色块、半透明「非本周」卡片与非整节时间精确落位），已完成以下核心能力并在 **MuMu 模拟器（Android 15）** 上完成端到端实测：

- **`.ics` 课表导入与导出**：支持 WakeUp 课程表 / 教务系统 / 日历导出的标准 RFC 5545 `.ics` 文件，支持 App 内点选文件以及从微信/系统文件管理器直接「用课程表打开」，并支持重新导出分享 `.ics`。
- **东北石油大学教务网站直连读取**：内置 WebView 对接 `http://jwcwx.nepu.edu.cn/#/appTimetable`，已绕过非企业微信环境下的死胡同跳转，可直接用账号密码或统一身份认证登录（亦支持粘贴带 `code`/`state` 的微信链接），登录一次后自动持久化会话，一键拉取全学期全部课表。
- **完整课表交互、单课上下课时间修改与课前闹钟**：左右滑动切周、点击顶栏选周、非本周右侧「回到本周」浮标、点击课程查看详情/快捷修改该课上下课时间/设置该课**课前 X 分钟闹钟**（基于 `AlarmManager.setAlarmClock` + 高优先级通知 + 全屏响铃提醒页 `CourseAlarmActivity`，并支持一键同步到系统时钟闹钟与开机自动恢复）/完整编辑/删除、点击空白格或 `+` 手动添课、设置面板调节「显示非本周」「显示周末」「第一周周一」「学期总周数」「每节课上下课时间（作息时间设置）」与「课前闹钟管理」，数据以 JSON 持久化到本地。

当前所有单元测试（`IcsParserTest`、`NepuWebParserTest`、`PeriodScheduleTest`、`CourseAlarmAndTimeTest`）均已通过，最新 Debug APK 已安装至 MuMu 模拟器（`127.0.0.1:16384`）并已同步真实的 10 门课程（24 个时段 / 134 条学期日程）。

---

## 2. 工程目录结构

```text
CourseScheduleApp/
├── build.gradle.kts                          # AGP 9.3.0 + Kotlin Compose Plugin 2.2.10
├── settings.gradle.kts                       # 仓库与模块配置
├── gradle.properties                         # JVM 参数与 AndroidX 配置
├── local.properties                          # 本地 Android SDK 路径
├── gradlew / gradlew.bat                     # Gradle 9.5.0 Wrapper
├── HANDOFF.md                                # 本交接文档
├── test_screenshots/                         # MuMu 实测全流程截图（01 ~ 22）
└── app/
    ├── build.gradle.kts                      # compileSdk/targetSdk=35, minSdk=26, Compose BOM 2024.12.01
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml           # 竖屏锁定、INTERNET、明文 HTTP、.ics VIEW/SEND Intent、FileProvider
        │   ├── java/com/course/schedule/
        │   │   ├── MainActivity.kt           # 主入口：状态管理、文件选择、外部 .ics Intent、Web 导入回调、分享导出
        │   │   ├── model/
        │   │   │   └── CourseModels.kt       # PeriodSlot、CourseItem、TimetableConfig、TimetableState、CoursePalette
        │   │   ├── data/
        │   │   │   └── TimetableRepository.kt # 本地 JSON 原子读写持久化（filesDir/timetable_v1.json）
        │   │   ├── ics/
        │   │   │   ├── IcsParser.kt          # RFC 5545 .ics 解析器（折行、时区、RRULE/EXDATE/RDATE、节次/地点/教师识别）
        │   │   │   └── IcsExporter.kt        # .ics 导出器（含 VTIMEZONE 与 RRULE 折叠）
        │   │   ├── web/
        │   │   │   └── NepuWebParser.kt      # 东北石油大学教务接口 JSON 解析器（兼容 Studentkb/data 与 Studentkb/index）
        │   │   ├── alarm/
        │   │   │   ├── CourseAlarmScheduler.kt # 下次响铃计算、AlarmManager 精确闹钟调度/取消、延迟提醒与系统时钟 Intent
        │   │   │   ├── CourseAlarmReceiver.kt  # 课前闹钟广播接收、高优先级通知、自动排期下一周与开机/时区变更自恢复
        │   │   │   └── CourseAlarmActivity.kt  # 课前闹钟响铃提醒页（铃声+震动、延迟5分钟、我知道了）
        │   │   └── ui/
        │   │       ├── TimetableTheme.kt     # 淡紫蓝渐变背景与莫兰迪配色主题
        │   │       ├── TimetableIcons.kt     # 顶栏极简矢量图标（+ / 导入 / 分享 / 更多）
        │   │       ├── GridLayoutHelper.kt   # 节次/精确时间浮点坐标映射、冲突分列与「非本周」优先级排布
        │   │       ├── TimetableScreen.kt    # 主界面：顶栏、星期日期栏、HorizontalPager 周视图、课程卡片（含自定义时间与闹钟角标）、空态引导
        │   │       ├── CourseDialogs.kt      # 课程详情（含改时间/设闹钟快捷入口）、新增/编辑、周次选择、导入方式选择、导入预览确认、设置面板
        │   │       ├── CourseTimeAndAlarmDialogs.kt # 单门课程上下课时间快捷修改弹窗、课前 X 分钟闹钟设置弹窗、课前闹钟总览面板
        │   │       ├── PeriodTimesEditor.kt  # 作息时间设置页（每节课开始/结束时间、24小时表盘/键盘选择器、统一节长、批量平移、恢复默认）
        │   │       └── NepuWebImportScreen.kt # 内置教务 WebView、XHR/Fetch 监听与一键拉取桥接
        │   └── res/                          # 字符串、主题、自适应图标、FileProvider 路径配置
        └── test/java/com/course/schedule/
            ├── IcsParserTest.kt              # 使用内置脱敏 .ics 样例验证解析、第12周排布与导出往返一致性
            ├── NepuWebParserTest.kt          # 验证 jcdm 解码、Studentkb/data 与 Studentkb/index 解析
            ├── PeriodScheduleTest.kt         # 验证单节起止时间修改、保持时长、校验、统一节长、批量平移及 .ics 导出同步
            └── CourseAlarmAndTimeTest.kt     # 验证单课自定义上下课时间、下次闹钟时刻计算、跨午夜处理与 VALARM 导出往返
```

---

## 3. 核心模块与技术细节

### 3.1 数据模型与持久化
- **`PeriodSlot`**（`model/CourseModels.kt`）：默认内置 14 节作息时间（1–2 节 `08:00–09:35`、3–4 节 `09:55–11:30`、5–6 节 `14:00–15:35`、7–8 节 `15:55–17:30`、9–12 节 `18:30–22:00`、13–14 节 `21:35–21:50`），与参考图及东北石油大学作息一致。
- **`CourseItem`**：每门课的一个固定上课槽位以 `weeks: Set<Int>` 表示所有上课周次（天然支持连续周、单双周、跳周）；对于不按整节对齐的课程（如周二晚 `20:00–21:30` 的科技英语），额外保存 `exactStartTime` / `exactEndTime`，由 `GridLayoutHelper.resolveSlotSpan()` 按单调递增节次时间轴做浮点插值精准落位。
- **`TimetableRepository`**：使用 Android 内置 `org.json` 序列化并先写 `.tmp` 再 `renameTo` 原子落盘至 `filesDir/timetable_v1.json`，无第三方序列化框架开销。

### 3.2 课程卡片排布与「非本周」规则（`ui/GridLayoutHelper.kt`）
1. **本周课程优先**：若某时段同时存在本周课与非本周课，只展示本周课；若同一周内有两门课冲突，则自动分列并排展示。
2. **非本周课程排序**：开启「显示非本周课程」时，空余时段按「即将到来的最近周次优先，其次最近结束的周次」顺序选取，不互相遮挡，渲染为低透明度毛玻璃卡片并附带底部 `非本周` 徽标。

### 3.3 `.ics` 解析策略（`ics/IcsParser.kt`）
- 遵循 RFC 5545 展开折行与转义字符（`\,` `\;` `\\` `\n`），跳过 `VALARM` 内部属性避免干扰 `VEVENT` 的 `DESCRIPTION`。
- 支持 `TZID`、`UTC(Z)`、纯日期与浮动时间，完整展开 `RRULE`（`FREQ=WEEKLY/DAILY`、`INTERVAL`、`UNTIL`、`COUNT`、`BYDAY`）以及 `EXDATE`/`RDATE`。
- 优先识别 WakeUp 格式 `DESCRIPTION` 中的 `第X - Y节` 及「教室 + 教师」分行，非 WakeUp 文件则自动回退到时间匹配与 `LOCATION` 解析。
- 自动取全部事件最早日期所在周一作为 `semesterStartMonday`。

### 3.4 东北石油大学教务系统（`jwcwx.nepu.edu.cn`）抓数原理
通过对 `http://jwcwx.nepu.edu.cn` 前端 Webpack 包（`entss_app`）的分析与实测，确认其核心机制如下：

1. **真实接口前缀**：主业务 `$ajax` 使用 **`/dev-api/`**（`/mt-api/` 会落入前端 SPA fallback 返回 HTML）。
2. **鉴权方式**：登录后页面将凭证写入 `localStorage.getItem("Token")`，请求头携带 `token: <Token>`，无请求体加密。
3. **企业微信跳转绕过**：
   - 未登录直接打开 `http://jwcwx.nepu.edu.cn/#/appTimetable` 时，前端会请求 `/dev-api/appapi/appwxauth`，服务端返回 `redirect_uri = "https://open.weixin.qq.com/connect/oauth2/authorize?..."` 且 `qydlym = "0"`，导致页面跳转到「请在企业微信客户端打开链接」。
   - `NepuWebImportScreen.kt` 在 `WebViewClient.shouldInterceptRequest` 中拦截 `/appapi/appwxauth`，返回 `{"code":200,"redirect_uri":"","qydlym":"1"}`（启用账号登录页标志），并在 `shouldOverrideUrlLoading` 做兜底拦截，使 WebView 直接渲染官方 **师生账号密码 + 统一身份认证（CAS：`cas.nepu.edu.cn`）** 登录页。
   - 若用户在右上角粘贴从企业微信/微信复制的带 `?code=...&state=...` 链接，前端会直接调用 `/dev-api/appapi/wechatlogin` 尝试免密登录。
4. **双通道数据采集**：
   - **被动监听**：注入脚本 hook `XMLHttpRequest` 与 `fetch`，自动监听页面自身发起的 `/Studentkb/data` 与 `/Studentkb/index` 响应。
   - **主动一键拉取**：点击「一键读取课表」时，在同源页面内以 `localStorage.Token` 并行请求：
     - `POST /dev-api/appapi/Studentkb/data`（请求体 `{"teadm": null}`）：返回全学期扁平 `kbList` 数组（含 `kcmc`、`xq`、`jcdm`、`zc`、`qsrq`、`qssj`、`jssj`、`jxcdmc`、`teaxms`、`jzwmc`、`szxqmc`、`jxbmc`、`sknrjj`）。
     - `POST /dev-api/appapi/Studentkb/index`（请求体 `{"zc": "all", "jc": "", "teadm": null}`）：返回 `rq`、`stillWeek`、`maxzc` 以及按 7 天分组的字符串化 `kbList`。
   - `NepuWebParser` 优先消费 `Studentkb/data`，缺失时回退 `Studentkb/index`；结合 `rq` 与 `stillWeek` 精确反推出开学第 1 周周一；按课程槽位合并多周数据，并将教学楼/班级/每周授课内容按行去重写入 `note`。

---

## 4. 环境、构建与 MuMu 模拟器测试指南

### 4.1 本机已验证工具链
- **JDK**：`C:\Program Files\Android\Android Studio\jbr`（JDK 17+，本机验证为 OpenJDK 25.0.2）
- **Android SDK**：`$env:LOCALAPPDATA\Android\Sdk`（需安装 `android-35`、build-tools `34.0.0`/`36.0.0`）
- **Gradle**：项目内置 Wrapper `9.5.0`（AGP `9.3.0` 强依赖 Gradle `>= 9.5.0`）
- **MuMu 模拟器**：`C:\Program Files\Netease\MuMu\nx_main\MuMuManager.exe`、`adb.exe`（实例 `0`，Android 15.0，默认 ADB 端口 `127.0.0.1:16384`，竖屏分辨率 `1080x1920`）

### 4.2 构建与单元测试命令（PowerShell）

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"

# 在工程根目录运行全部单元测试并打 Debug APK
.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon
```

> 说明：`IcsParserTest.kt` 已内置脱敏 `.ics` 测试样例，无需外部本地文件即可在任意机器运行单元测试。

### 4.3 MuMu 启动、安装与截图调试命令

```powershell
$mumu = "C:\Program Files\Netease\MuMu\nx_main\MuMuManager.exe"
$adb  = "C:\Program Files\Netease\MuMu\nx_main\adb.exe"
$dev  = "127.0.0.1:16384"

# 启动模拟器（若未启动）并连接 ADB
& $mumu control -v 0 launch
& $adb connect $dev

# 覆盖安装（保留已导入课表与 WebView 登录态）并启动 App
& $adb -s $dev install -r ".\app\build\outputs\apk\debug\app-debug.apk"
& $adb -s $dev shell am force-stop com.course.schedule
& $adb -s $dev shell am start -n com.course.schedule/.MainActivity

# 稳定截图（避免 exec-out 偶发断流）
& $adb -s $dev shell screencap -p /sdcard/screen.png
& $adb -s $dev pull /sdcard/screen.png .\screen.png
& $adb -s $dev shell rm -f /sdcard/screen.png
```

---

## 5. 已踩坑记录与注意事项

1. **AGP 9.3.0 依赖 Gradle 9.5.0 且内置 Kotlin**：不可使用旧版 Gradle 9.3.0 运行本项目，且 `app/build.gradle.kts` 中无需也不可额外 apply `org.jetbrains.kotlin.android`（只需 `com.android.application` + `org.jetbrains.kotlin.plugin.compose`）。
2. **本地 JVM 单元测试 `org.json` 桩实现问题**：`app/build.gradle.kts` 已显式加入 `testImplementation("org.json:json:20240303")`，否则本地 JUnit 调用 `JSONObject` 会抛出 `Method ... not mocked`。
3. **HTTP 明文访问**：东北石油大学教务网址使用 `http://jwcwx.nepu.edu.cn`，`AndroidManifest.xml` 中必须保留 `android:usesCleartextTraffic="true"`（或针对该域名配置 `network_security_config.xml`）。
4. **MuMu Android 15 上的 `uiautomator dump` 注意事项**：`uiautomator` 进程退出时在 MuMu x86_64 镜像上偶发 `SIGSEGV`，且 `/sdcard/ui*.xml` 会进入系统文件选择器的「最近文件」列表；调试时优先使用 `screencap -p /sdcard/...` + `pull`，必要时及时清理 `/sdcard/*.xml`。
5. **Compose `AnimatedVisibility` 作用域冲突**：在 `Column` 内部嵌套的 `Box` 中直接调用 `AnimatedVisibility` 会误匹配 `ColumnScope.AnimatedVisibility`，本项目已通过独立函数 `ReturnToCurrentWeekTab` 规避。

---

## 6. 已验证清单与实测截图存档

所有实测截图保存在 `CourseScheduleApp/test_screenshots/`：

| 验证场景 | 关键截图 | 结果 |
| :--- | :--- | :--- |
| 首次启动空态引导与顶栏/星期栏还原 | `01_empty_portrait.png` | 通过 |
| 系统文件选择器选取 `.ics` 课表 + 导入预览确认 | `02_file_picker_clean.png`、`03_import_confirm_dialog.png` | 通过（22 条日程 / 8 门课 / `2026-09-07`） |
| 第 12 周主视图（与参考图逐项核对） | `04_week12_full.png`、`05_week12_scrolled.png` | 通过（含周二晚 `20:00–21:30` 精准落位） |
| 课程详情弹窗、周次选择器、滑动切至第 15 周与「回到本周」 | `06_course_detail.png`、`07_week_picker.png`、`08_week15_swiped.png` | 通过 |
| 设置面板与强杀重启数据持久化 | `10_settings_sheet.png`、`11_after_restart.png` | 通过 |
| 统一导入方式面板（教务网站 vs `.ics`） | `12_import_method_sheet.png` | 通过 |
| 教务 WebView 绕过企业微信跳转直达官方登录页 | `16_nepu_login_live.png` | 通过 |
| 真账号登录后自动捕获 + 一键读取全学期课表 | `17_after_user_login.png`、`18_web_import_confirm.png`、`19_web_imported_week12.png` | 通过（134 条日程 / 10 门课 / 24 时段） |
| 升级覆盖安装后免重登二次同步 + 详情备注去重 | `22_clean_note_detail.png` | 通过 |
| 每节课开始/结束时间设置（设置入口、24h 时间选择、保存持久化、左侧节次栏直达定位、单课自定义时间） | `24_settings_period_entry.png`、`25_period_times_editor.png`、`27_time_picker_0815.png`、`30_main_after_relaunch.png`、`31_axis_tap_focus_p5.png`、`34_course_edit_custom_on.png` | 通过 |
| 单门课程修改上下课时间 + 课前 X 分钟闹钟（详情快捷入口、`AlarmManager` 精确调度、卡片角标、闹钟管理与响铃页） | `35_detail_time_and_alarm.png`、`36_quick_edit_course_time.png`、`37_course_alarm_dialog.png`、`38_main_custom_time_and_alarm_badge.png`、`39_alarm_overview.png`、`40_alarm_alert_screen.png` | 通过 |

---

## 7. 后续可迭代方向（Backlog）

- **课前提醒通知**：利用 `AlarmManager` / `WorkManager` 按课表提前 15–20 分钟推送上课提醒（可复用 `.ics` 中的 `VALARM` 提前量）。
- **桌面小组件（App Widget）**：使用 Jetpack Glance 开发「今日课表 / 下一节课」桌面微件。
- **自定义作息时间表**：在设置页增加各节次起止时间编辑与多套作息方案（冬/夏令时）。
- **多课表与多学期管理**：扩展 `TimetableRepository` 支持多个课表槽位切换（如不同学期、蹭课/考试表）。
- **离线自包含测试资源**：将脱敏测试 `.ics` 纳入 `app/src/test/resources/`，解除 `IcsParserTest` 对本机微信目录路径的依赖。
- **正式签名 Release 包**：如需长期在真机安装更新，可在 `app/build.gradle.kts` 中配置 `signingConfigs` 并开启 `isMinifyEnabled = true`（注意保留 `@JavascriptInterface` 方法的 ProGuard keep 规则）。
