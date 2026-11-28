package com.course.schedule.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.course.schedule.alarm.CourseAlarmScheduler
import com.course.schedule.ics.IcsImportResult
import com.course.schedule.model.CourseItem
import com.course.schedule.model.CoursePalette
import com.course.schedule.model.PeriodSlot
import com.course.schedule.model.TimetableConfig
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseDetailSheet(
    course: CourseItem,
    displayedWeek: Int,
    config: TimetableConfig,
    onDismiss: () -> Unit,
    onEditTime: () -> Unit,
    onEditAlarm: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val inThisWeek = course.isInWeek(displayedWeek)
    val periods = config.periods
    val nextAlarm = remember(course, config) {
        CourseAlarmScheduler.computeNextAlarm(course, config, LocalDateTime.now())
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = TimetableColors.SheetSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Color(course.colorHex))
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = course.name,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = TimetableColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = if (inThisWeek) Color(0xFF6B8CE8).copy(alpha = 0.14f) else Color(0x182B2D38),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (inThisWeek) "第${displayedWeek}周上课" else "非第${displayedWeek}周",
                        fontSize = 11.5.sp,
                        color = if (inThisWeek) Color(0xFF4769CC) else TimetableColors.TextSecondary,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Schedule, contentDescription = "时间", tint = TimetableColors.TextMuted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(text = "时间", fontSize = 13.5.sp, color = TimetableColors.TextMuted, modifier = Modifier.width(42.dp))
                Text(
                    text = course.formatTimeSummary(periods),
                    fontSize = 14.5.sp,
                    color = TimetableColors.TextPrimary,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = TimetableColors.AccentPrimary.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onEditTime)
                ) {
                    Text(
                        text = "改时间",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TimetableColors.AccentPrimary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }

            if (course.location.isNotBlank()) {
                DetailRow(Icons.Rounded.LocationOn, "教室", course.location)
            }
            if (course.teacher.isNotBlank()) {
                DetailRow(Icons.Rounded.Person, "教师", course.teacher)
            }
            DetailRow(Icons.Rounded.CalendarMonth, "周次", course.formatWeeksSummary())

            Spacer(Modifier.height(10.dp))
            // Per-course alarm quick card
            val alarmMin = course.alarmMinutesBefore
            val alarmEnabled = alarmMin != null && alarmMin > 0
            Surface(
                color = if (alarmEnabled) Color(0xFFEEF3FD) else Color(0xFFF3F5FA),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (alarmEnabled) TimetableColors.AccentPrimary.copy(alpha = 0.28f) else Color(0xFFE3E7F0)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onEditAlarm)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (alarmEnabled) TimetableColors.AccentPrimary.copy(alpha = 0.16f)
                                else Color(0x162B2D38)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = "课前闹钟",
                            tint = if (alarmEnabled) TimetableColors.AccentPrimary else TimetableColors.TextMuted,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (alarmEnabled) "课前 ${alarmMin} 分钟闹钟已开启" else "课前闹钟（未开启）",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TimetableColors.TextPrimary
                        )
                        Text(
                            text = when {
                                !alarmEnabled -> "点击设置该课程上课前 X 分钟响铃提醒"
                                nextAlarm != null -> "下次响铃：${CourseAlarmScheduler.formatNextAlarmLabel(nextAlarm)}"
                                else -> "本学期课程已结束，暂无后续响铃"
                            },
                            fontSize = 11.5.sp,
                            color = if (alarmEnabled && nextAlarm != null) TimetableColors.AccentPrimary else TimetableColors.TextSecondary
                        )
                    }
                    Text(
                        text = if (alarmEnabled) "修改" else "设置闹钟",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TimetableColors.AccentPrimary
                    )
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = TimetableColors.AccentPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (course.note.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    color = Color(0xFFF1F3F9),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                ) {
                    Text(
                        text = course.note,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = TimetableColors.TextSecondary,
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDelete,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFFE05C6E)),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Delete, null, tint = Color(0xFFE05C6E), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("删除", color = Color(0xFFE05C6E))
                }
                Button(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TimetableColors.AccentPrimary),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("编辑")
                }
            }
        }
    }
}

@Composable
private fun DetailRow(icon: ImageVector, label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = TimetableColors.TextMuted, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(text = label, fontSize = 13.5.sp, color = TimetableColors.TextMuted, modifier = Modifier.width(42.dp))
        Text(text = value, fontSize = 14.5.sp, color = TimetableColors.TextPrimary, fontWeight = FontWeight.Medium)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CourseEditDialog(
    initialCourse: CourseItem?,
    defaultDayOfWeek: Int,
    defaultStartPeriod: Int,
    periods: List<PeriodSlot>,
    totalWeeks: Int,
    onDismiss: () -> Unit,
    onSave: (CourseItem) -> Unit
) {
    val maxPeriods = periods.size.coerceAtLeast(1)
    var name by remember { mutableStateOf(initialCourse?.name ?: "") }
    var location by remember { mutableStateOf(initialCourse?.location ?: "") }
    var teacher by remember { mutableStateOf(initialCourse?.teacher ?: "") }
    var note by remember { mutableStateOf(initialCourse?.note ?: "") }
    var dayOfWeek by remember { mutableIntStateOf(initialCourse?.dayOfWeek ?: defaultDayOfWeek) }
    var startPeriodText by remember { mutableStateOf((initialCourse?.startPeriod ?: defaultStartPeriod).toString()) }
    var endPeriodText by remember {
        val defEnd = initialCourse?.endPeriod ?: (defaultStartPeriod + 1).coerceAtMost(maxPeriods)
        mutableStateOf(defEnd.toString())
    }
    var useCustomTime by remember {
        mutableStateOf(
            !initialCourse?.exactStartTime.isNullOrBlank() && !initialCourse?.exactEndTime.isNullOrBlank()
        )
    }
    var customStartTime by remember {
        val initialStart = initialCourse?.exactStartTime?.let {
            runCatching { LocalTime.parse(it, PeriodSlot.TIME_FMT) }.getOrNull()
        } ?: periods.find { it.index == (initialCourse?.startPeriod ?: defaultStartPeriod) }?.startTime
            ?: LocalTime.of(8, 0)
        mutableStateOf(initialStart)
    }
    var customEndTime by remember {
        val defEndPeriod = initialCourse?.endPeriod ?: (defaultStartPeriod + 1).coerceAtMost(maxPeriods)
        val initialEnd = initialCourse?.exactEndTime?.let {
            runCatching { LocalTime.parse(it, PeriodSlot.TIME_FMT) }.getOrNull()
        } ?: periods.find { it.index == defEndPeriod }?.endTime
            ?: LocalTime.of(9, 35)
        mutableStateOf(initialEnd)
    }
    var pickingCustomStart by remember { mutableStateOf<Boolean?>(null) }
    var alarmEnabled by remember { mutableStateOf((initialCourse?.alarmMinutesBefore ?: 0) > 0) }
    var alarmMinutesText by remember { mutableStateOf((initialCourse?.alarmMinutesBefore ?: 15).toString()) }
    var startWeekText by remember { mutableStateOf((initialCourse?.weeks?.minOrNull() ?: 1).toString()) }
    var endWeekText by remember { mutableStateOf((initialCourse?.weeks?.maxOrNull() ?: 16).toString()) }
    var weekMode by remember {
        val w = initialCourse?.weeks.orEmpty()
        val mode = when {
            w.size >= 2 && w.all { it % 2 == 1 } -> 1
            w.size >= 2 && w.all { it % 2 == 0 } -> 2
            else -> 0
        }
        mutableIntStateOf(mode) // 0=每周, 1=单周, 2=双周
    }
    var selectedColor by remember {
        mutableLongStateOf(initialCourse?.colorHex ?: CoursePalette.colors.first())
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TimetableColors.SheetSurface,
        title = {
            Text(
                text = if (initialCourse == null) "添加课程" else "编辑课程",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("课程名称 *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("教室地点 (如 ZL-302)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = teacher,
                    onValueChange = { teacher = it },
                    label = { Text("任课教师") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("星期", fontSize = 13.sp, color = TimetableColors.TextSecondary, fontWeight = FontWeight.Medium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                            if (!useCustomTime) {
                                periods.find { it.index == clean.toIntOrNull() }?.let { customStartTime = it.startTime }
                            }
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
                            if (!useCustomTime) {
                                periods.find { it.index == clean.toIntOrNull() }?.let { customEndTime = it.endTime }
                            }
                            errorMsg = null
                        },
                        label = { Text("结束节次") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Direct start & end time pickers for this course (always visible & directly tappable)
                val previewStartSlot = periods.find { it.index == startPeriodText.toIntOrNull() }
                val previewEndSlot = periods.find { it.index == endPeriodText.toIntOrNull() }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (useCustomTime) "上下课时间（已自定义）" else "上下课时间（点击可直接修改）",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (useCustomTime) TimetableColors.AccentPrimary else TimetableColors.TextSecondary
                    )
                    if (useCustomTime) {
                        TextButton(
                            onClick = {
                                useCustomTime = false
                                if (previewStartSlot != null) customStartTime = previewStartSlot.startTime
                                if (previewEndSlot != null) customEndTime = previewEndSlot.endTime
                                errorMsg = null
                            }
                        ) {
                            Icon(Icons.Rounded.RestartAlt, null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("按节次", fontSize = 11.5.sp)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CourseTimePillButton(
                        caption = "上课时间",
                        timeText = customStartTime.format(PeriodSlot.TIME_FMT),
                        highlighted = useCustomTime,
                        onClick = { pickingCustomStart = true },
                        modifier = Modifier.weight(1f)
                    )
                    CourseTimePillButton(
                        caption = "下课时间",
                        timeText = customEndTime.format(PeriodSlot.TIME_FMT),
                        highlighted = useCustomTime,
                        onClick = { pickingCustomStart = false },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Per-course alarm setting inline
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("课前闹钟提醒", fontSize = 13.sp, color = TimetableColors.TextSecondary, fontWeight = FontWeight.Medium)
                    Switch(checked = alarmEnabled, onCheckedChange = { alarmEnabled = it; errorMsg = null })
                }
                if (alarmEnabled) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(10, 15, 20, 30, 60).forEach { m ->
                            FilterChip(
                                selected = alarmMinutesText == m.toString(),
                                onClick = { alarmMinutesText = m.toString(); errorMsg = null },
                                label = { Text("前${m}分", fontSize = 11.5.sp) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = alarmMinutesText,
                        onValueChange = { alarmMinutesText = it.filter(Char::isDigit).take(3); errorMsg = null },
                        label = { Text("课前提醒分钟数 (1~180)") },
                        suffix = { Text("分钟") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = startWeekText,
                        onValueChange = { startWeekText = it.filter(Char::isDigit) },
                        label = { Text("开始周") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endWeekText,
                        onValueChange = { endWeekText = it.filter(Char::isDigit) },
                        label = { Text("结束周") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("每周", "单周", "双周").forEachIndexed { idx, label ->
                        FilterChip(
                            selected = weekMode == idx,
                            onClick = { weekMode = idx },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }

                Text("卡片颜色", fontSize = 13.sp, color = TimetableColors.TextSecondary, fontWeight = FontWeight.Medium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CoursePalette.colors.forEach { hex ->
                        val isSel = selectedColor == hex
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .then(
                                    if (isSel) Modifier.border(2.5.dp, TimetableColors.TextPrimary, CircleShape)
                                    else Modifier
                                )
                                .clickable { selectedColor = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSel) {
                                Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("备注") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMsg != null) {
                    Text(errorMsg!!, color = Color(0xFFD94A5A), fontSize = 12.5.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = name.trim()
                    val sp = startPeriodText.toIntOrNull()?.coerceIn(1, maxPeriods)
                    val ep = endPeriodText.toIntOrNull()?.coerceIn(1, maxPeriods)
                    val sw = startWeekText.toIntOrNull()?.coerceIn(1, maxOf(totalWeeks, 30))
                    val ew = endWeekText.toIntOrNull()?.coerceIn(1, maxOf(totalWeeks, 30))

                    if (trimmedName.isEmpty()) {
                        errorMsg = "请输入课程名称"
                        return@Button
                    }
                    if (sp == null || ep == null || ep < sp) {
                        errorMsg = "请输入有效的节次范围 (1~$maxPeriods)"
                        return@Button
                    }
                    if (sw == null || ew == null || ew < sw) {
                        errorMsg = "请输入有效的周次范围"
                        return@Button
                    }
                    if (!customEndTime.isAfter(customStartTime)) {
                        errorMsg = "下课时间必须晚于上课时间"
                        return@Button
                    }
                    val resolvedAlarmMin = if (alarmEnabled) {
                        val parsed = alarmMinutesText.toIntOrNull()
                        if (parsed == null || parsed !in 1..180) {
                            errorMsg = "请输入有效的闹钟提前分钟数 (1~180)"
                            return@Button
                        }
                        parsed
                    } else {
                        null
                    }
                    val weeksSet = (sw..ew).filter { w ->
                        when (weekMode) {
                            1 -> w % 2 == 1
                            2 -> w % 2 == 0
                            else -> true
                        }
                    }.toSet().ifEmpty { setOf(sw) }

                    val slotStart = periods.find { it.index == sp }?.startTime
                    val slotEnd = periods.find { it.index == ep }?.endTime
                    val saveCustom = useCustomTime && !(slotStart == customStartTime && slotEnd == customEndTime)

                    val item = (initialCourse ?: CourseItem(
                        name = trimmedName,
                        dayOfWeek = dayOfWeek,
                        startPeriod = sp,
                        endPeriod = ep,
                        weeks = weeksSet,
                        colorHex = selectedColor
                    )).copy(
                        name = trimmedName,
                        location = location.trim(),
                        teacher = teacher.trim(),
                        dayOfWeek = dayOfWeek,
                        startPeriod = sp,
                        endPeriod = ep,
                        exactStartTime = if (saveCustom) customStartTime.format(PeriodSlot.TIME_FMT) else null,
                        exactEndTime = if (saveCustom) customEndTime.format(PeriodSlot.TIME_FMT) else null,
                        weeks = weeksSet,
                        colorHex = selectedColor,
                        note = note.trim(),
                        alarmMinutesBefore = resolvedAlarmMin
                    )
                    onSave(item)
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

    pickingCustomStart?.let { isStart ->
        PeriodTimePickerDialog(
            title = if (isStart) "设置课程上课时间" else "设置课程下课时间",
            initialTime = if (isStart) customStartTime else customEndTime,
            onDismiss = { pickingCustomStart = null },
            onConfirm = { picked ->
                if (isStart) {
                    val prevDur = Duration.between(customStartTime, customEndTime).toMinutes()
                    customStartTime = picked
                    if (!customEndTime.isAfter(picked)) {
                        val fallbackDur = if (prevDur > 0) prevDur else 95L
                        val endMin = (picked.hour * 60 + picked.minute + fallbackDur.toInt()).coerceAtMost(23 * 60 + 59)
                        customEndTime = LocalTime.of(endMin / 60, endMin % 60)
                    }
                } else {
                    customEndTime = picked
                }
                useCustomTime = true
                errorMsg = null
                pickingCustomStart = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WeekPickerSheet(
    totalWeeks: Int,
    displayedWeek: Int,
    realCurrentWeek: Int,
    onSelectWeek: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = TimetableColors.SheetSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("选择周次", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TimetableColors.TextPrimary)
                if (realCurrentWeek in 1..totalWeeks) {
                    TextButton(onClick = { onSelectWeek(realCurrentWeek) }) {
                        Text("回到本周 (第${realCurrentWeek}周)", color = TimetableColors.AccentPrimary)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                (1..totalWeeks).forEach { w ->
                    val isSelected = w == displayedWeek
                    val isCurrent = w == realCurrentWeek
                    Surface(
                        color = when {
                            isSelected -> TimetableColors.TodayPillBg
                            isCurrent -> TimetableColors.AccentPrimary.copy(alpha = 0.16f)
                            else -> Color(0xFFF0F2F8)
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .width(60.dp)
                            .height(44.dp)
                            .clickable { onSelectWeek(w) }
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "第${w}周",
                                fontSize = 12.5.sp,
                                fontWeight = if (isSelected || isCurrent) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color.White else TimetableColors.TextPrimary
                            )
                            if (isCurrent && !isSelected) {
                                Text("本周", fontSize = 9.sp, color = TimetableColors.AccentPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportMethodSheet(
    onDismiss: () -> Unit,
    onImportFromWeb: () -> Unit,
    onImportFromIcs: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "选择导入方式",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = TimetableColors.TextPrimary
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFEEF3FD),
                border = BorderStroke(1.dp, TimetableColors.AccentPrimary.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onDismiss()
                        onImportFromWeb()
                    }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(TimetableColors.AccentPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Language, null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "从教务网站读取课表",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TimetableColors.TextPrimary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "东北石油大学 jwcwx.nepu.edu.cn，登录后一键同步全学期课表",
                            fontSize = 12.sp,
                            color = TimetableColors.TextSecondary,
                            lineHeight = 16.sp
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFF5F6FA),
                border = BorderStroke(1.dp, Color(0xFFE3E7F0)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onDismiss()
                        onImportFromIcs()
                    }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFEB6F92)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.FileUpload, null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "导入本地 .ics 文件",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TimetableColors.TextPrimary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "支持 WakeUp / 教务系统 / 日历导出的 .ics 文件",
                            fontSize = 12.sp,
                            color = TimetableColors.TextSecondary,
                            lineHeight = 16.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun IcsImportPreviewDialog(
    fileName: String,
    result: IcsImportResult,
    hasExistingCourses: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (replaceExisting: Boolean) -> Unit
) {
    var replaceExisting by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TimetableColors.SheetSurface,
        title = {
            Text("确认导入课表", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("来源：$fileName", fontSize = 13.5.sp, color = TimetableColors.TextSecondary)
                Surface(
                    color = Color(0xFFF1F4FB),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "共解析 ${result.parsedEventCount} 条日程，${result.distinctCourseCount} 门课程 (${result.courses.size} 个时段)",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TimetableColors.TextPrimary
                        )
                        Text(
                            "识别开学第1周周一：${result.semesterStartMonday}",
                            fontSize = 12.5.sp,
                            color = TimetableColors.TextSecondary
                        )
                        Spacer(Modifier.height(4.dp))
                        val previewNames = result.courses.map { it.name }.distinct().take(6)
                        Text(
                            text = "包含课程：${previewNames.joinToString("、")}${if (result.distinctCourseCount > 6) " 等" else ""}",
                            fontSize = 12.sp,
                            color = TimetableColors.TextMuted,
                            lineHeight = 17.sp
                        )
                    }
                }

                if (hasExistingCourses) {
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { replaceExisting = true }
                    ) {
                        RadioButton(selected = replaceExisting, onClick = { replaceExisting = true })
                        Text("覆盖当前课表（推荐）", fontSize = 13.5.sp)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { replaceExisting = false }
                    ) {
                        RadioButton(selected = !replaceExisting, onClick = { replaceExisting = false })
                        Text("合并到当前课表", fontSize = 13.5.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(replaceExisting) },
                colors = ButtonDefaults.buttonColors(containerColor = TimetableColors.AccentPrimary)
            ) {
                Text("确认导入")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    config: TimetableConfig,
    courseCount: Int,
    alarmCourseCount: Int,
    onDismiss: () -> Unit,
    onToggleShowNonCurrent: (Boolean) -> Unit,
    onToggleShowWeekend: (Boolean) -> Unit,
    onUpdateSemesterStart: (LocalDate) -> Unit,
    onUpdateTotalWeeks: (Int) -> Unit,
    onEditPeriodTimesClick: () -> Unit,
    onManageAlarmsClick: () -> Unit,
    onWebImportClick: () -> Unit,
    onImportClick: () -> Unit,
    onExportClick: () -> Unit,
    onClearAll: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirmClear by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = TimetableColors.SheetSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("课表设置", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = TimetableColors.TextPrimary)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("显示非本周课程", fontSize = 15.sp, color = TimetableColors.TextPrimary)
                    Text("在空余时段以半透明卡片展示其他周次课程", fontSize = 12.sp, color = TimetableColors.TextMuted)
                }
                Switch(checked = config.showNonCurrentWeek, onCheckedChange = onToggleShowNonCurrent)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("显示周六、周日", fontSize = 15.sp, color = TimetableColors.TextPrimary)
                    Text("关闭后仅显示周一至周五", fontSize = 12.sp, color = TimetableColors.TextMuted)
                }
                Switch(checked = config.showWeekend, onCheckedChange = onToggleShowWeekend)
            }

            HorizontalDivider(color = Color(0xFFE7EAF2))

            // Semester Start Monday quick adjuster
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("第一周周一", fontSize = 14.5.sp, color = TimetableColors.TextPrimary)
                    Text(config.semesterStartMonday.toString(), fontSize = 12.5.sp, color = TimetableColors.AccentPrimary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { onUpdateSemesterStart(config.semesterStartMonday.minusWeeks(1)) }) {
                        Text("-1周", fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = { onUpdateSemesterStart(config.semesterStartMonday.plusWeeks(1)) }) {
                        Text("+1周", fontSize = 12.sp)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("学期总周数 (${config.totalWeeks}周)", fontSize = 14.5.sp, color = TimetableColors.TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(16, 18, 20, 25).forEach { w ->
                        FilterChip(
                            selected = config.totalWeeks == w,
                            onClick = { onUpdateTotalWeeks(w) },
                            label = { Text("$w", fontSize = 12.sp) }
                        )
                    }
                }
            }

            // Period start/end time schedule editor entry
            val periodRangeSummary = remember(config.periods) {
                val first = config.periods.firstOrNull()?.startLabel() ?: "--:--"
                val last = config.periods.lastOrNull()?.endLabel() ?: "--:--"
                "共 ${config.periods.size} 节 · $first ~ $last"
            }
            Surface(
                color = Color(0xFFEEF3FD),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, TimetableColors.AccentPrimary.copy(alpha = 0.22f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        onDismiss()
                        onEditPeriodTimesClick()
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(TimetableColors.AccentPrimary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = TimetableColors.AccentPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "每节课上下课时间",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TimetableColors.TextPrimary
                        )
                        Text(
                            text = periodRangeSummary,
                            fontSize = 12.sp,
                            color = TimetableColors.TextSecondary
                        )
                    }
                    Text(
                        text = "修改",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = TimetableColors.AccentPrimary
                    )
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = TimetableColors.AccentPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Per-course alarm management overview entry
            Surface(
                color = Color(0xFFF5F6FA),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFFE3E7F0)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        onDismiss()
                        onManageAlarmsClick()
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFEB6F92).copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = Color(0xFFD8557A),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "课前闹钟管理",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TimetableColors.TextPrimary
                        )
                        Text(
                            text = if (alarmCourseCount > 0) "已为 $alarmCourseCount 个课程时段开启闹钟" else "点击单门课程即可设置课前 X 分钟闹钟",
                            fontSize = 12.sp,
                            color = TimetableColors.TextSecondary
                        )
                    }
                    Text(
                        text = "查看",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = TimetableColors.TextSecondary
                    )
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = TimetableColors.TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            HorizontalDivider(color = Color(0xFFE7EAF2))

            Button(
                onClick = { onDismiss(); onWebImportClick() },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TimetableColors.AccentPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Language, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("从教务网站读取课表 (jwcwx.nepu.edu.cn)")
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onDismiss(); onImportClick() },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.FileUpload, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("导入 .ics")
                }
                OutlinedButton(
                    onClick = { onDismiss(); onExportClick() },
                    shape = RoundedCornerShape(12.dp),
                    enabled = courseCount > 0,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Share, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("导出 .ics")
                }
            }

            if (courseCount > 0) {
                TextButton(
                    onClick = { confirmClear = true },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("清空全部课程 ($courseCount 条)", color = Color(0xFFD94A5A), fontSize = 13.sp)
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空课程表") },
            text = { Text("确定要删除当前全部 $courseCount 条课程安排吗？此操作无法撤销。") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClear = false
                        onClearAll()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD94A5A))
                ) { Text("确定清空") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("取消") }
            }
        )
    }
}
