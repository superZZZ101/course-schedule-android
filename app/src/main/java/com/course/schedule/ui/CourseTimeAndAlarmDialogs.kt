package com.course.schedule.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmAdd
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.course.schedule.alarm.CourseAlarmScheduler
import com.course.schedule.model.CourseItem
import com.course.schedule.model.PeriodSlot
import com.course.schedule.model.TimetableConfig
import java.time.LocalDateTime

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CourseTimeQuickEditDialog(
    course: CourseItem,
    periods: List<PeriodSlot>,
    onDismiss: () -> Unit,
    onSave: (CourseItem) -> Unit
) {
    val maxPeriods = periods.size.coerceAtLeast(1)
    var dayOfWeek by remember { mutableIntStateOf(course.dayOfWeek) }
    var startPeriodText by remember { mutableStateOf(course.startPeriod.toString()) }
    var endPeriodText by remember { mutableStateOf(course.endPeriod.toString()) }
    var isCustomTime by remember { mutableStateOf(course.hasCustomTime()) }
    var startTime by remember { mutableStateOf(course.resolveStartTime(periods)) }
    var endTime by remember { mutableStateOf(course.resolveEndTime(periods)) }
    var pickingStart by remember { mutableStateOf<Boolean?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun syncTimesFromPeriods(spText: String, epText: String) {
        if (isCustomTime) return
        val sp = spText.toIntOrNull()
        val ep = epText.toIntOrNull()
        periods.find { it.index == sp }?.let { startTime = it.startTime }
        periods.find { it.index == ep }?.let { endTime = it.endTime }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TimetableColors.SheetSurface,
        title = {
            Column {
                Text("修改上下课时间", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(course.name, fontSize = 13.sp, color = TimetableColors.TextSecondary)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("星期", fontSize = 13.sp, color = TimetableColors.TextSecondary, fontWeight = FontWeight.Medium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    (1..7).forEach { d ->
                        FilterChip(
                            selected = dayOfWeek == d,
                            onClick = { dayOfWeek = d },
                            label = { Text(CourseItem.DAY_SHORT_NAMES[d - 1], fontSize = 12.sp) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = startPeriodText,
                        onValueChange = { raw ->
                            val clean = raw.filter(Char::isDigit).take(2)
                            startPeriodText = clean
                            syncTimesFromPeriods(clean, endPeriodText)
                            errorMsg = null
                        },
                        label = { Text("开始节次") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endPeriodText,
                        onValueChange = { raw ->
                            val clean = raw.filter(Char::isDigit).take(2)
                            endPeriodText = clean
                            syncTimesFromPeriods(startPeriodText, clean)
                            errorMsg = null
                        },
                        label = { Text("结束节次") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isCustomTime) "上下课时间（已自定义）" else "上下课时间（点击可直接修改）",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isCustomTime) TimetableColors.AccentPrimary else TimetableColors.TextSecondary
                    )
                    if (isCustomTime) {
                        TextButton(
                            onClick = {
                                isCustomTime = false
                                val sp = startPeriodText.toIntOrNull()?.coerceIn(1, maxPeriods) ?: course.startPeriod
                                val ep = endPeriodText.toIntOrNull()?.coerceIn(1, maxPeriods) ?: course.endPeriod
                                periods.find { it.index == sp }?.let { startTime = it.startTime }
                                periods.find { it.index == ep }?.let { endTime = it.endTime }
                                errorMsg = null
                            }
                        ) {
                            Icon(Icons.Rounded.RestartAlt, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("按节次", fontSize = 12.sp)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CourseTimePillButton(
                        caption = "上课时间",
                        timeText = startTime.format(PeriodSlot.TIME_FMT),
                        highlighted = isCustomTime,
                        onClick = { pickingStart = true },
                        modifier = Modifier.weight(1f)
                    )
                    CourseTimePillButton(
                        caption = "下课时间",
                        timeText = endTime.format(PeriodSlot.TIME_FMT),
                        highlighted = isCustomTime,
                        onClick = { pickingStart = false },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, color = Color(0xFFD94A5A), fontSize = 12.5.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sp = startPeriodText.toIntOrNull()?.coerceIn(1, maxPeriods)
                    val ep = endPeriodText.toIntOrNull()?.coerceIn(1, maxPeriods)
                    if (sp == null || ep == null || ep < sp) {
                        errorMsg = "请输入有效的节次范围 (1~$maxPeriods)"
                        return@Button
                    }
                    if (!endTime.isAfter(startTime)) {
                        errorMsg = "下课时间必须晚于上课时间"
                        return@Button
                    }
                    val slotStart = periods.find { it.index == sp }?.startTime
                    val slotEnd = periods.find { it.index == ep }?.endTime
                    val matchesSlot = (slotStart == startTime && slotEnd == endTime)
                    val saveCustom = isCustomTime && !matchesSlot

                    onSave(
                        course.copy(
                            dayOfWeek = dayOfWeek,
                            startPeriod = sp,
                            endPeriod = ep,
                            exactStartTime = if (saveCustom) startTime.format(PeriodSlot.TIME_FMT) else null,
                            exactEndTime = if (saveCustom) endTime.format(PeriodSlot.TIME_FMT) else null
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = TimetableColors.AccentPrimary)
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )

    pickingStart?.let { isStart ->
        PeriodTimePickerDialog(
            title = if (isStart) "设置课程上课时间" else "设置课程下课时间",
            initialTime = if (isStart) startTime else endTime,
            onDismiss = { pickingStart = null },
            onConfirm = { picked ->
                if (isStart) {
                    val prevDur = java.time.Duration.between(startTime, endTime).toMinutes()
                    startTime = picked
                    if (!endTime.isAfter(picked)) {
                        val fallbackDur = if (prevDur > 0) prevDur else 95L
                        val endMin = (picked.hour * 60 + picked.minute + fallbackDur.toInt()).coerceAtMost(23 * 60 + 59)
                        endTime = java.time.LocalTime.of(endMin / 60, endMin % 60)
                    }
                } else {
                    endTime = picked
                }
                isCustomTime = true
                errorMsg = null
                pickingStart = null
            }
        )
    }
}

@Composable
fun CourseTimePillButton(
    caption: String,
    timeText: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (highlighted) Color(0xFFEEF3FD) else Color(0xFFF3F5FA)
    val borderColor = if (highlighted) TimetableColors.AccentPrimary.copy(alpha = 0.5f) else Color(0xFFDDE2EE)
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(caption, fontSize = 11.sp, color = TimetableColors.TextMuted)
            Spacer(Modifier.height(2.dp))
            Text(
                text = timeText,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = if (highlighted) TimetableColors.AccentPrimary else TimetableColors.TextPrimary
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CourseAlarmDialog(
    course: CourseItem,
    config: TimetableConfig,
    onDismiss: () -> Unit,
    onSaveAlarm: (minutesBefore: Int?) -> Unit,
    onSyncToSystemClock: (minutesBefore: Int) -> Unit
) {
    var enabled by remember { mutableStateOf(true) }
    var minutesText by remember {
        mutableStateOf((course.alarmMinutesBefore ?: 15).toString())
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val parsedMinutes = minutesText.toIntOrNull()
    val validMinutes = parsedMinutes != null && parsedMinutes in 1..180
    val classStartTime = remember(course, config.periods) { course.resolveStartTime(config.periods) }
    val previewNextAlarm = remember(course, config, enabled, parsedMinutes) {
        if (enabled && parsedMinutes != null && parsedMinutes in 1..180) {
            CourseAlarmScheduler.computeNextAlarm(
                course = course,
                config = config,
                now = LocalDateTime.now(),
                overrideMinutesBefore = parsedMinutes
            )
        } else {
            null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TimetableColors.SheetSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Alarm,
                    contentDescription = null,
                    tint = TimetableColors.AccentPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("课前闹钟设置", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(
                        "${course.name} · ${course.formatTimeSummary(config.periods)}",
                        fontSize = 12.sp,
                        color = TimetableColors.TextSecondary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("开启课前闹钟", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = TimetableColors.TextPrimary)
                        Text("将在该课程每次上课前准时响铃提醒", fontSize = 12.sp, color = TimetableColors.TextMuted)
                    }
                    Switch(checked = enabled, onCheckedChange = { enabled = it; errorMsg = null })
                }

                if (enabled) {
                    Text("提前提醒时间", fontSize = 13.sp, color = TimetableColors.TextSecondary, fontWeight = FontWeight.Medium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(5, 10, 15, 20, 30, 45, 60).forEach { preset ->
                            FilterChip(
                                selected = minutesText == preset.toString(),
                                onClick = {
                                    minutesText = preset.toString()
                                    errorMsg = null
                                },
                                label = { Text("${preset}分钟", fontSize = 12.sp) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = minutesText,
                        onValueChange = {
                            minutesText = it.filter(Char::isDigit).take(3)
                            errorMsg = null
                        },
                        label = { Text("自定义提前分钟数 (1~180)") },
                        suffix = { Text("分钟") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (parsedMinutes != null && parsedMinutes in 1..180) {
                        val alarmClockTime = CourseAlarmScheduler.computeAlarmClockTime(classStartTime, parsedMinutes)
                        Surface(
                            color = Color(0xFFEEF3FD),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, TimetableColors.AccentPrimary.copy(alpha = 0.22f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "上课 ${classStartTime.format(PeriodSlot.TIME_FMT)} → 闹钟 ${alarmClockTime.format(PeriodSlot.TIME_FMT)}（提前 ${parsedMinutes} 分钟）",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TimetableColors.TextPrimary
                                )
                                Text(
                                    text = if (previewNextAlarm != null) {
                                        "下次响铃：${CourseAlarmScheduler.formatNextAlarmLabel(previewNextAlarm)} (第${previewNextAlarm.week}周)"
                                    } else {
                                        "该课程当前周次已全部结束，暂无后续响铃"
                                    },
                                    fontSize = 12.sp,
                                    color = if (previewNextAlarm != null) TimetableColors.AccentPrimary else TimetableColors.TextMuted
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { onSyncToSystemClock(parsedMinutes) },
                            shape = RoundedCornerShape(11.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.AlarmAdd, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("同时添加到系统时钟闹钟", fontSize = 13.sp)
                        }
                    }
                } else {
                    Surface(
                        color = Color(0xFFF3F5FA),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.AlarmOff, null, tint = TimetableColors.TextMuted, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("保存后将关闭该课程的课前闹钟提醒", fontSize = 12.5.sp, color = TimetableColors.TextSecondary)
                        }
                    }
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, color = Color(0xFFD94A5A), fontSize = 12.5.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!enabled) {
                        onSaveAlarm(null)
                    } else if (parsedMinutes == null || parsedMinutes !in 1..180) {
                        errorMsg = "请输入 1 到 180 之间的分钟数"
                    } else {
                        onSaveAlarm(parsedMinutes)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = TimetableColors.AccentPrimary)
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmOverviewSheet(
    courses: List<CourseItem>,
    config: TimetableConfig,
    onDismiss: () -> Unit,
    onEditCourseAlarm: (CourseItem) -> Unit,
    onDisableCourseAlarm: (CourseItem) -> Unit,
    onTestAlarmPreview: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val now = remember { LocalDateTime.now() }
    val alarmEntries = remember(courses, config) {
        courses.filter { (it.alarmMinutesBefore ?: 0) > 0 }
            .map { c -> c to CourseAlarmScheduler.computeNextAlarm(c, config, now) }
            .sortedWith(compareBy(nullsLast()) { it.second?.triggerTime })
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = TimetableColors.SheetSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("课前闹钟管理", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = TimetableColors.TextPrimary)
                TextButton(onClick = onTestAlarmPreview) {
                    Icon(Icons.Rounded.NotificationsActive, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("测试提醒", fontSize = 13.sp)
                }
            }

            if (alarmEntries.isEmpty()) {
                Surface(
                    color = Color(0xFFF3F5FA),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Alarm, null, tint = TimetableColors.TextMuted, modifier = Modifier.size(28.dp))
                        Text("暂未设置任何课程闹钟", fontSize = 14.5.sp, fontWeight = FontWeight.Medium, color = TimetableColors.TextPrimary)
                        Text(
                            "点击课表中的任意一门课程，即可为该课单独设置「课前 X 分钟闹钟」",
                            fontSize = 12.5.sp,
                            color = TimetableColors.TextSecondary
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    alarmEntries.forEach { (course, nextAlarm) ->
                        val min = course.alarmMinutesBefore ?: 15
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color(0xFFE5EAF4)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onEditCourseAlarm(course) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color(course.colorHex))
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = course.name,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TimetableColors.TextPrimary
                                    )
                                    Text(
                                        text = "${course.formatTimeSummary(config.periods)} · 提前${min}分钟",
                                        fontSize = 12.sp,
                                        color = TimetableColors.TextSecondary
                                    )
                                    Text(
                                        text = if (nextAlarm != null) {
                                            "下次响铃：${CourseAlarmScheduler.formatNextAlarmLabel(nextAlarm)}"
                                        } else {
                                            "本学期已无后续上课"
                                        },
                                        fontSize = 11.5.sp,
                                        color = if (nextAlarm != null) TimetableColors.AccentPrimary else TimetableColors.TextMuted
                                    )
                                }
                                TextButton(onClick = { onDisableCourseAlarm(course) }) {
                                    Text("关闭", color = Color(0xFFD94A5A), fontSize = 12.5.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
