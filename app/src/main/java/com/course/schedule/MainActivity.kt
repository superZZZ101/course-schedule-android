package com.course.schedule

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.course.schedule.alarm.CourseAlarmActivity
import com.course.schedule.alarm.CourseAlarmReceiver
import com.course.schedule.alarm.CourseAlarmScheduler
import com.course.schedule.data.TimetableRepository
import com.course.schedule.ics.IcsExporter
import com.course.schedule.ics.IcsImportResult
import com.course.schedule.ics.IcsParser
import com.course.schedule.model.CourseItem
import com.course.schedule.model.PeriodSlot
import com.course.schedule.model.TimetableState
import com.course.schedule.ui.AlarmOverviewSheet
import com.course.schedule.ui.CourseAlarmDialog
import com.course.schedule.ui.CourseDetailSheet
import com.course.schedule.ui.CourseEditDialog
import com.course.schedule.ui.CourseScheduleTheme
import com.course.schedule.ui.CourseTimeQuickEditDialog
import com.course.schedule.ui.IcsImportPreviewDialog
import com.course.schedule.ui.ImportMethodSheet
import com.course.schedule.ui.NepuWebImportScreen
import com.course.schedule.ui.PeriodTimesEditorScreen
import com.course.schedule.ui.SettingsSheet
import com.course.schedule.ui.TimetableScreen
import com.course.schedule.ui.WeekPickerSheet
import com.course.schedule.web.NepuWebParser
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

class MainActivity : ComponentActivity() {

    private lateinit var repository: TimetableRepository
    private val pendingIncomingUri = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        repository = TimetableRepository(applicationContext)
        CourseAlarmReceiver.ensureChannel(applicationContext)
        extractIncomingUri(intent)?.let { pendingIncomingUri.value = it }

        setContent {
            CourseScheduleTheme {
                var timetableState by remember { mutableStateOf(repository.load()) }
                val today = remember { LocalDate.now() }

                LaunchedEffect(Unit) {
                    CourseAlarmScheduler.rescheduleAll(applicationContext, timetableState)
                }

                var targetWeekRequest by remember { mutableStateOf<Int?>(null) }
                var selectedDetail by remember { mutableStateOf<Pair<CourseItem, Int>?>(null) }
                var editingCourse by remember { mutableStateOf<Triple<CourseItem?, Int, Int>?>(null) } // (course, defaultDay, defaultPeriod)
                var quickEditingTimeCourse by remember { mutableStateOf<CourseItem?>(null) }
                var editingAlarmCourse by remember { mutableStateOf<CourseItem?>(null) }
                var showAlarmOverview by remember { mutableStateOf(false) }
                var weekPickerWeek by remember { mutableStateOf<Int?>(null) }
                var showSettings by remember { mutableStateOf(false) }
                var editingPeriodTimesFocus by remember { mutableStateOf<Int?>(null) }
                var showImportMethodSheet by remember { mutableStateOf(false) }
                var showNepuWebImport by remember { mutableStateOf(false) }
                var pendingImport by remember { mutableStateOf<Pair<String, IcsImportResult>?>(null) }

                val notifPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (!granted) {
                        Toast.makeText(
                            this@MainActivity,
                            "未授予通知权限，课前闹钟可能无法弹出通知提醒",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }

                fun ensureNotificationPermission() {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val granted = ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                fun updateState(newState: TimetableState) {
                    timetableState = newState
                    repository.save(newState)
                    CourseAlarmScheduler.rescheduleAll(applicationContext, newState)
                }

                fun handleIcsUri(uri: Uri) {
                    runCatching {
                        val content = contentResolver.openInputStream(uri)?.use {
                            it.bufferedReader(Charsets.UTF_8).readText()
                        } ?: throw IllegalStateException("无法读取所选文件")

                        val fileName = resolveFileName(uri) ?: "课程表.ics"
                        val existingColors = timetableState.courses.associate { it.name to it.colorHex }
                        val parsed = IcsParser.parse(
                            icsContent = content,
                            periods = timetableState.config.periods,
                            existingColors = existingColors
                        )
                        pendingImport = fileName to parsed
                    }.onFailure { err ->
                        Toast.makeText(
                            this@MainActivity,
                            "导入失败：${err.message ?: "无效的 .ics 文件"}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }

                val openIcsLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri: Uri? ->
                    if (uri != null) {
                        handleIcsUri(uri)
                    }
                }

                // Handle incoming .ics intent from Files / WeChat / ADB
                val incoming = pendingIncomingUri.value
                LaunchedEffect(incoming) {
                    if (incoming != null) {
                        pendingIncomingUri.value = null
                        handleIcsUri(incoming)
                    }
                }

                if (showNepuWebImport) {
                    NepuWebImportScreen(
                        initialUrl = NepuWebParser.DEFAULT_TIMETABLE_URL,
                        onClose = { showNepuWebImport = false },
                        onPayloadCaptured = { combinedJson ->
                            runCatching {
                                val existingColors = timetableState.courses.associate { it.name to it.colorHex }
                                val parsed = NepuWebParser.parseCombinedPayload(
                                    rawJson = combinedJson,
                                    periods = timetableState.config.periods,
                                    existingColors = existingColors
                                )
                                showNepuWebImport = false
                                pendingImport = "东北石油大学教务系统 (jwcwx.nepu.edu.cn)" to parsed
                            }.onFailure { err ->
                                Toast.makeText(
                                    this@MainActivity,
                                    err.message ?: "解析教务课表数据失败",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        },
                        onShowError = { msg ->
                            Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                        }
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                        TimetableScreen(
                            state = timetableState,
                            today = today,
                            targetWeekRequest = targetWeekRequest,
                            onTargetWeekConsumed = { targetWeekRequest = null },
                            onAddClick = { dow, period ->
                                editingCourse = Triple(
                                    null,
                                    dow ?: today.dayOfWeek.value,
                                    period ?: 1
                                )
                            },
                            onImportClick = { showImportMethodSheet = true },
                            onWebImportClick = { showNepuWebImport = true },
                            onIcsImportClick = {
                                openIcsLauncher.launch(arrayOf("text/calendar", "application/octet-stream", "*/*"))
                            },
                            onShareClick = {
                                if (timetableState.courses.isEmpty()) {
                                    Toast.makeText(this@MainActivity, "当前课表为空，请先导入或添加课程", Toast.LENGTH_SHORT).show()
                                } else {
                                    shareExportedIcs(timetableState)
                                }
                            },
                            onMoreClick = { showSettings = true },
                            onWeekHeaderClick = { displayed -> weekPickerWeek = displayed },
                            onCourseClick = { course, week -> selectedDetail = course to week },
                            onPeriodAxisClick = { periodIndex -> editingPeriodTimesFocus = periodIndex }
                        )

                        if (editingPeriodTimesFocus != null) {
                            PeriodTimesEditorScreen(
                                initialPeriods = timetableState.config.periods,
                                initialFocusPeriod = editingPeriodTimesFocus?.takeIf { it > 0 },
                                onClose = { editingPeriodTimesFocus = null },
                                onSave = { updatedPeriods ->
                                    updateState(
                                        timetableState.copy(
                                            config = timetableState.config.copy(periods = updatedPeriods)
                                        )
                                    )
                                    editingPeriodTimesFocus = null
                                    Toast.makeText(this@MainActivity, "已保存作息时间", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }

                // Import Method Picker Sheet (Web vs .ics)
                if (showImportMethodSheet) {
                    ImportMethodSheet(
                        onDismiss = { showImportMethodSheet = false },
                        onImportFromWeb = { showNepuWebImport = true },
                        onImportFromIcs = {
                            openIcsLauncher.launch(arrayOf("text/calendar", "application/octet-stream", "*/*"))
                        }
                    )
                }

                // Course Detail Sheet
                selectedDetail?.let { (course, week) ->
                    val latestCourse = timetableState.courses.find { it.id == course.id } ?: course
                    CourseDetailSheet(
                        course = latestCourse,
                        displayedWeek = week,
                        config = timetableState.config,
                        onDismiss = { selectedDetail = null },
                        onEditTime = {
                            selectedDetail = null
                            quickEditingTimeCourse = latestCourse
                        },
                        onEditAlarm = {
                            selectedDetail = null
                            editingAlarmCourse = latestCourse
                        },
                        onEdit = {
                            selectedDetail = null
                            editingCourse = Triple(latestCourse, latestCourse.dayOfWeek, latestCourse.startPeriod)
                        },
                        onDelete = {
                            selectedDetail = null
                            updateState(
                                timetableState.copy(
                                    courses = timetableState.courses.filterNot { it.id == latestCourse.id }
                                )
                            )
                            Toast.makeText(this@MainActivity, "已删除「${latestCourse.name}」", Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                // Quick Edit Course Start/End Time Dialog
                quickEditingTimeCourse?.let { targetCourse ->
                    CourseTimeQuickEditDialog(
                        course = targetCourse,
                        periods = timetableState.config.periods,
                        onDismiss = { quickEditingTimeCourse = null },
                        onSave = { updated ->
                            quickEditingTimeCourse = null
                            val updatedList = timetableState.courses.map {
                                if (it.id == updated.id) updated else it
                            }
                            updateState(timetableState.copy(courses = updatedList))
                            Toast.makeText(
                                this@MainActivity,
                                "已更新「${updated.name}」时间：${updated.formatTimeSummary(timetableState.config.periods)}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                }

                // Per-course Pre-class Alarm Dialog
                editingAlarmCourse?.let { targetCourse ->
                    CourseAlarmDialog(
                        course = targetCourse,
                        config = timetableState.config,
                        onDismiss = { editingAlarmCourse = null },
                        onSaveAlarm = { minutesBefore ->
                            editingAlarmCourse = null
                            if (minutesBefore != null && minutesBefore > 0) {
                                ensureNotificationPermission()
                            }
                            val updatedCourse = targetCourse.copy(alarmMinutesBefore = minutesBefore)
                            val updatedList = timetableState.courses.map {
                                if (it.id == updatedCourse.id) updatedCourse else it
                            }
                            val newState = timetableState.copy(courses = updatedList)
                            updateState(newState)
                            val toastMsg = if (minutesBefore != null && minutesBefore > 0) {
                                val next = CourseAlarmScheduler.computeNextAlarm(
                                    updatedCourse,
                                    newState.config,
                                    LocalDateTime.now()
                                )
                                if (next != null) {
                                    "已设置课前 ${minutesBefore} 分钟闹钟 · 下次 ${CourseAlarmScheduler.formatTriggerShort(next.triggerTime)}"
                                } else {
                                    "已保存课前 ${minutesBefore} 分钟闹钟（当前周次已结束）"
                                }
                            } else {
                                "已关闭「${targetCourse.name}」课前闹钟"
                            }
                            Toast.makeText(this@MainActivity, toastMsg, Toast.LENGTH_LONG).show()
                        },
                        onSyncToSystemClock = { minutesBefore ->
                            runCatching {
                                val intent = CourseAlarmScheduler.buildSystemClockAlarmIntent(
                                    course = targetCourse,
                                    periods = timetableState.config.periods,
                                    minutesBefore = minutesBefore
                                )
                                startActivity(intent)
                            }.onFailure {
                                Toast.makeText(
                                    this@MainActivity,
                                    "未找到系统时钟应用，已使用应用内置闹钟提醒",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                }

                // Alarm Overview Sheet
                if (showAlarmOverview) {
                    AlarmOverviewSheet(
                        courses = timetableState.courses,
                        config = timetableState.config,
                        onDismiss = { showAlarmOverview = false },
                        onEditCourseAlarm = { course ->
                            showAlarmOverview = false
                            editingAlarmCourse = course
                        },
                        onDisableCourseAlarm = { course ->
                            val updatedList = timetableState.courses.map {
                                if (it.id == course.id) it.copy(alarmMinutesBefore = null) else it
                            }
                            updateState(timetableState.copy(courses = updatedList))
                            Toast.makeText(this@MainActivity, "已关闭「${course.name}」闹钟", Toast.LENGTH_SHORT).show()
                        },
                        onTestAlarmPreview = {
                            ensureNotificationPermission()
                            val sample = timetableState.courses.firstOrNull { (it.alarmMinutesBefore ?: 0) > 0 }
                                ?: timetableState.courses.firstOrNull()
                            val sampleName = sample?.name ?: "示例课程"
                            val sampleLoc = sample?.location ?: "ZL-302"
                            val sampleTeacher = sample?.teacher ?: ""
                            val sampleStart = sample?.resolveStartTime(timetableState.config.periods)?.format(PeriodSlot.TIME_FMT) ?: "08:00"
                            val sampleMin = sample?.alarmMinutesBefore ?: 15
                            CourseAlarmReceiver.postAlarmNotification(
                                context = this@MainActivity,
                                courseId = sample?.id ?: "preview_alarm",
                                courseName = sampleName,
                                location = sampleLoc,
                                teacher = sampleTeacher,
                                startTime = sampleStart,
                                minutesBefore = sampleMin,
                                isSnooze = false
                            )
                            val previewIntent = Intent(this@MainActivity, CourseAlarmActivity::class.java).apply {
                                putExtra(CourseAlarmReceiver.EXTRA_COURSE_ID, sample?.id ?: "preview_alarm")
                                putExtra(CourseAlarmReceiver.EXTRA_COURSE_NAME, sampleName)
                                putExtra(CourseAlarmReceiver.EXTRA_LOCATION, sampleLoc)
                                putExtra(CourseAlarmReceiver.EXTRA_TEACHER, sampleTeacher)
                                putExtra(CourseAlarmReceiver.EXTRA_START_TIME, sampleStart)
                                putExtra(CourseAlarmReceiver.EXTRA_MINUTES_BEFORE, sampleMin)
                                putExtra(CourseAlarmReceiver.EXTRA_IS_SNOOZE, false)
                                putExtra(
                                    CourseAlarmReceiver.EXTRA_NOTIFICATION_ID,
                                    CourseAlarmScheduler.notificationIdForCourse(sample?.id ?: "preview_alarm")
                                )
                            }
                            startActivity(previewIntent)
                        }
                    )
                }

                // Add / Edit Course Dialog
                editingCourse?.let { (initial, defDay, defPeriod) ->
                    CourseEditDialog(
                        initialCourse = initial,
                        defaultDayOfWeek = defDay,
                        defaultStartPeriod = defPeriod,
                        periods = timetableState.config.periods,
                        totalWeeks = timetableState.config.totalWeeks,
                        onDismiss = { editingCourse = null },
                        onSave = { saved ->
                            editingCourse = null
                            if ((saved.alarmMinutesBefore ?: 0) > 0) {
                                ensureNotificationPermission()
                            }
                            val updatedList = if (initial == null) {
                                timetableState.courses + saved
                            } else {
                                timetableState.courses.map { if (it.id == saved.id) saved else it }
                            }
                            val maxCourseWeek = updatedList.flatMap { it.weeks }.maxOrNull() ?: 20
                            val updatedConfig = timetableState.config.copy(
                                totalWeeks = maxOf(timetableState.config.totalWeeks, maxCourseWeek)
                            )
                            updateState(timetableState.copy(config = updatedConfig, courses = updatedList))
                            Toast.makeText(this@MainActivity, "已保存「${saved.name}」", Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                // Week Picker Sheet
                weekPickerWeek?.let { displayed ->
                    WeekPickerSheet(
                        totalWeeks = timetableState.config.totalWeeks,
                        displayedWeek = displayed,
                        realCurrentWeek = timetableState.config.weekNumberForDate(today),
                        onSelectWeek = { chosen ->
                            weekPickerWeek = null
                            targetWeekRequest = chosen
                        },
                        onDismiss = { weekPickerWeek = null }
                    )
                }

                // ICS Import Confirmation Dialog
                pendingImport?.let { (fileName, result) ->
                    IcsImportPreviewDialog(
                        fileName = fileName,
                        result = result,
                        hasExistingCourses = timetableState.courses.isNotEmpty(),
                        onDismiss = { pendingImport = null },
                        onConfirm = { replace ->
                            pendingImport = null
                            val newCourses = if (replace) {
                                result.courses
                            } else {
                                timetableState.courses + result.courses
                            }
                            val newConfig = timetableState.config.copy(
                                semesterStartMonday = if (replace || timetableState.courses.isEmpty()) {
                                    result.semesterStartMonday
                                } else {
                                    timetableState.config.semesterStartMonday
                                },
                                totalWeeks = maxOf(timetableState.config.totalWeeks, result.suggestedTotalWeeks)
                            )
                            updateState(timetableState.copy(config = newConfig, courses = newCourses))
                            val targetWeek = newConfig.weekNumberForDate(today).coerceIn(1, newConfig.totalWeeks)
                            targetWeekRequest = targetWeek
                            Toast.makeText(
                                this@MainActivity,
                                "成功导入 ${result.distinctCourseCount} 门课程 (${result.courses.size} 个时段)",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                }

                // Settings Sheet
                if (showSettings) {
                    SettingsSheet(
                        config = timetableState.config,
                        courseCount = timetableState.courses.size,
                        alarmCourseCount = timetableState.courses.count { (it.alarmMinutesBefore ?: 0) > 0 },
                        onDismiss = { showSettings = false },
                        onToggleShowNonCurrent = { enabled ->
                            updateState(
                                timetableState.copy(
                                    config = timetableState.config.copy(showNonCurrentWeek = enabled)
                                )
                            )
                        },
                        onToggleShowWeekend = { enabled ->
                            updateState(
                                timetableState.copy(
                                    config = timetableState.config.copy(showWeekend = enabled)
                                )
                            )
                        },
                        onUpdateSemesterStart = { newMonday ->
                            val newConfig = timetableState.config.copy(semesterStartMonday = newMonday)
                            updateState(timetableState.copy(config = newConfig))
                            targetWeekRequest = newConfig.weekNumberForDate(today).coerceIn(1, newConfig.totalWeeks)
                        },
                        onUpdateTotalWeeks = { newTotal ->
                            updateState(
                                timetableState.copy(
                                    config = timetableState.config.copy(totalWeeks = newTotal)
                                )
                            )
                        },
                        onEditPeriodTimesClick = { editingPeriodTimesFocus = 0 },
                        onManageAlarmsClick = { showAlarmOverview = true },
                        onWebImportClick = { showNepuWebImport = true },
                        onImportClick = {
                            openIcsLauncher.launch(arrayOf("text/calendar", "application/octet-stream", "*/*"))
                        },
                        onExportClick = { shareExportedIcs(timetableState) },
                        onClearAll = {
                            updateState(timetableState.copy(courses = emptyList()))
                            Toast.makeText(this@MainActivity, "已清空全部课程", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractIncomingUri(intent)?.let { pendingIncomingUri.value = it }
    }

    private fun extractIncomingUri(intent: Intent?): Uri? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
            }
            else -> null
        }
    }

    private fun resolveFileName(uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment
        return runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment
    }

    private fun shareExportedIcs(state: TimetableState) {
        runCatching {
            val exportDir = File(cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, "课程表_${LocalDate.now()}.ics")
            outFile.writeText(IcsExporter.export(state), Charsets.UTF_8)
            val contentUri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", outFile)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/calendar"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(sendIntent, "分享课程表 (.ics)"))
        }.onFailure { err ->
            Toast.makeText(this, "导出失败：${err.message}", Toast.LENGTH_SHORT).show()
        }
    }
}
