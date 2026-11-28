# 课程表 Android App（CourseScheduleApp）

原生 Android（Kotlin + Jetpack Compose）高校课程表应用，参考 WakeUp 课程表视觉风格（淡紫蓝渐变背景、莫兰迪圆角课程卡片、半透明「非本周」展示与非整节精确时间落位）。

## 下载安装

**[⬇ 下载最新安装包（course-schedule-v1.0.0-debug.apk）](https://github.com/superZZZ101/course-schedule-android/releases/latest)**

- 支持 Android 8.0+（`minSdk 26`），Debug 签名，可直接侧载安装。
- 全部版本见 [Releases](https://github.com/superZZZ101/course-schedule-android/releases)。
- 安装包 SHA-256：`042B56386743D77CEC3440CCAA2E42CE1971A9F37060174DFCA48AAF61FD49F4`

## 核心功能

- **多渠道导入与导出**
  - **`.ics` 课表导入 / 导出**：完整解析 RFC 5545（折行、时区、`RRULE`、`EXDATE`、`RDATE`、WakeUp 格式节次/教室/教师），支持 App 内选文件与从微信/文件管理器「用课程表打开」，并支持导出含 `VALARM` 的标准 `.ics` 分享。
  - **教务网站直连读取（东北石油大学 `jwcwx.nepu.edu.cn`）**：内置 WebView 绕过非企业微信跳转限制，支持账号密码 / 统一身份认证登录，自动持久化会话并一键同步全学期课表。
- **灵活的时间编辑**
  - **全局作息时间设置**：设置面板或直接点击主课表左侧节次时间栏，即可修改每节课（1–14 节）的开始与结束时间；支持 24 小时表盘/键盘输入切换、改开始时间保持单节时长、统一节长、批量平移（冬/夏令时）与恢复默认。
  - **单门课程自定义上下课时间**：点击任意课程卡片 →「改时间」或「编辑」，即可独立修改该门课的上课时间与下课时间，按精确时间在课表纵轴落位。
- **单门课程课前闹钟提醒**
  - 可为课表中的单个课程时段单独开启「课前 X 分钟闹钟」（支持快捷档位或 `1~180` 分钟自定义）。
  - 基于 `AlarmManager.setAlarmClock` 按该课程实际有课周次自动循环排期（非本周不响，结课自动停止，重启/改时区/改课表时间自动重新排期），到点触发高优先级通知与全屏响铃页（铃声+震动、延迟 5 分钟、我知道了），并支持一键同步到系统时钟闹钟。
- **完整课表交互与本地持久化**
  - 左右滑动切周、顶栏选周、「回到本周」浮标、显示/隐藏非本周与周末、第一周周一与学期总周数调节，全部配置与课表数据以 JSON 原子持久化到本地。

## 技术栈

- **语言与框架**：Kotlin + Jetpack Compose（Material 3）
- **构建环境**：AGP `9.3.0` + Gradle Wrapper `9.5.0`（`compileSdk/targetSdk = 35`，`minSdk = 26`，Java 17）
- **核心模块**：
  - `model/CourseModels.kt`：课程、节次、作息工具方法与配置模型
  - `data/TimetableRepository.kt`：本地 JSON 原子持久化
  - `ics/IcsParser.kt` & `ics/IcsExporter.kt`：`.ics` 解析与导出
  - `web/NepuWebParser.kt` & `ui/NepuWebImportScreen.kt`：教务 WebView 桥接与课表解析
  - `alarm/`：`CourseAlarmScheduler`、`CourseAlarmReceiver`、`CourseAlarmActivity`
  - `ui/`：`TimetableScreen`、`GridLayoutHelper`、`CourseDialogs`、`CourseTimeAndAlarmDialogs`、`PeriodTimesEditor`

## 本地构建与测试

```powershell
# 1. 确保已配置 JAVA_HOME (JDK 17+) 与 ANDROID_HOME (含 Android SDK 35)
# 2. 运行全部单元测试并构建 Debug APK
.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon
```

构建产物位于 `app/build/outputs/apk/debug/app-debug.apk`。更多架构与调试细节见 [HANDOFF.md](HANDOFF.md)。
