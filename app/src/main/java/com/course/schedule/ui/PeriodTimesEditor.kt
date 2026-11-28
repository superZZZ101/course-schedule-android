package com.course.schedule.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.course.schedule.model.PeriodSlot
import java.time.LocalTime

private data class PeriodTimeEditTarget(
    val periodIndex: Int,
    val isStart: Boolean,
    val currentTime: LocalTime
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeriodTimePickerDialog(
    title: String,
    initialTime: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit
) {
    val timePickerState = rememberTimePickerState(
        initialHour = initialTime.hour,
        initialMinute = initialTime.minute,
        is24Hour = true
    )
    var useKeyboardInput by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = TimetableColors.SheetSurface,
            tonalElevation = 6.dp,
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = title,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = TimetableColors.TextPrimary
                    )
                    IconButton(
                        onClick = { useKeyboardInput = !useKeyboardInput },
                        modifier = Modifier.semantics {
                            contentDescription = if (useKeyboardInput) "切换到时钟表盘" else "切换到键盘输入"
                        }
                    ) {
                        Icon(
                            imageVector = if (useKeyboardInput) Icons.Rounded.AccessTime else Icons.Rounded.Keyboard,
                            contentDescription = if (useKeyboardInput) "切换到表盘" else "切换到键盘输入",
                            tint = TimetableColors.AccentPrimary
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                val pickerColors = TimePickerDefaults.colors(
                    clockDialColor = Color(0xFFEDF1FB),
                    selectorColor = TimetableColors.AccentPrimary,
                    containerColor = TimetableColors.SheetSurface,
                    timeSelectorSelectedContainerColor = TimetableColors.AccentPrimary.copy(alpha = 0.16f),
                    timeSelectorUnselectedContainerColor = Color(0xFFF0F2F8),
                    timeSelectorSelectedContentColor = TimetableColors.AccentPrimary,
                    timeSelectorUnselectedContentColor = TimetableColors.TextPrimary
                )

                if (useKeyboardInput) {
                    TimeInput(
                        state = timePickerState,
                        colors = pickerColors
                    )
                } else {
                    TimePicker(
                        state = timePickerState,
                        colors = pickerColors
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("取消", color = TimetableColors.TextSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onConfirm(LocalTime.of(timePickerState.hour, timePickerState.minute))
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TimetableColors.AccentPrimary)
                    ) {
                        Text("确定")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PeriodTimesEditorScreen(
    initialPeriods: List<PeriodSlot>,
    initialFocusPeriod: Int?,
    onClose: () -> Unit,
    onSave: (List<PeriodSlot>) -> Unit
) {
    var draftPeriods by remember(initialPeriods) { mutableStateOf(initialPeriods) }
    var keepDurationOnStartChange by remember { mutableStateOf(true) }
    var activePicker by remember { mutableStateOf<PeriodTimeEditTarget?>(null) }
    var showUniformDurationDialog by remember { mutableStateOf(false) }
    var showBatchShiftDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }

    val hasChanges = draftPeriods != initialPeriods
    val invalidIndices = remember(draftPeriods) { PeriodSlot.invalidIndices(draftPeriods) }
    val listState = rememberLazyListState()

    val handleBack = {
        if (hasChanges) {
            showDiscardConfirm = true
        } else {
            onClose()
        }
    }

    BackHandler(onBack = handleBack)

    LaunchedEffect(initialFocusPeriod) {
        if (initialFocusPeriod != null && initialFocusPeriod > 0) {
            val idx = draftPeriods.indexOfFirst { it.index == initialFocusPeriod }
            if (idx >= 0) {
                // Item 0 is the quick-tools header card
                listState.scrollToItem((idx + 1).coerceAtLeast(0))
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TimetableColors.BackgroundBrush)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = handleBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回",
                        tint = TimetableColors.TextPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "作息时间设置",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = TimetableColors.TextPrimary
                    )
                    Text(
                        text = "点击时间修改每节课开始与结束时间",
                        fontSize = 12.sp,
                        color = TimetableColors.TextSecondary
                    )
                }
                Button(
                    onClick = { onSave(draftPeriods) },
                    enabled = invalidIndices.isEmpty(),
                    shape = RoundedCornerShape(11.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TimetableColors.AccentPrimary,
                        disabledContainerColor = TimetableColors.AccentPrimary.copy(alpha = 0.4f)
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text("保存", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            if (invalidIndices.isNotEmpty()) {
                Surface(
                    color = Color(0xFFFFECEF),
                    border = BorderStroke(1.dp, Color(0xFFE05C6E).copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "第 ${invalidIndices.joinToString("、")} 节的结束时间必须晚于开始时间",
                        color = Color(0xFFC93C50),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Quick-tools header card
                item(key = "quick_tools") {
                    Surface(
                        color = Color.White.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color.White),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "修改开始时间时保持单节时长",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = TimetableColors.TextPrimary
                                    )
                                    Text(
                                        text = "开启后调整开始时间会自动顺延该节结束时间",
                                        fontSize = 11.5.sp,
                                        color = TimetableColors.TextMuted
                                    )
                                }
                                Switch(
                                    checked = keepDurationOnStartChange,
                                    onCheckedChange = { keepDurationOnStartChange = it }
                                )
                            }

                            HorizontalDivider(color = Color(0xFFEAEEF6))

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                QuickActionPill(
                                    icon = Icons.Rounded.Timer,
                                    label = "统一节长",
                                    onClick = { showUniformDurationDialog = true }
                                )
                                QuickActionPill(
                                    icon = Icons.Rounded.SwapVert,
                                    label = "批量平移",
                                    onClick = { showBatchShiftDialog = true }
                                )
                                QuickActionPill(
                                    icon = Icons.Rounded.RestartAlt,
                                    label = "恢复默认",
                                    tint = Color(0xFF5D667D),
                                    onClick = { showResetConfirm = true }
                                )
                            }
                        }
                    }
                }

                itemsIndexed(
                    items = draftPeriods,
                    key = { _, slot -> slot.index }
                ) { idx, slot ->
                    val sectionTitle = when (slot.index) {
                        1 -> "上午"
                        5 -> "下午"
                        9 -> "晚上"
                        else -> null
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (sectionTitle != null) {
                            Text(
                                text = sectionTitle,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TimetableColors.TextSecondary,
                                modifier = Modifier.padding(start = 4.dp, top = if (idx == 0) 4.dp else 8.dp)
                            )
                        }
                        PeriodSlotEditorRow(
                            slot = slot,
                            isFocused = initialFocusPeriod == slot.index,
                            onStartClick = {
                                activePicker = PeriodTimeEditTarget(
                                    periodIndex = slot.index,
                                    isStart = true,
                                    currentTime = slot.startTime
                                )
                            },
                            onEndClick = {
                                activePicker = PeriodTimeEditTarget(
                                    periodIndex = slot.index,
                                    isStart = false,
                                    currentTime = slot.endTime
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    // Time picker modal
    activePicker?.let { target ->
        PeriodTimePickerDialog(
            title = "第 ${target.periodIndex} 节 · ${if (target.isStart) "开始时间" else "结束时间"}",
            initialTime = target.currentTime,
            onDismiss = { activePicker = null },
            onConfirm = { pickedTime ->
                draftPeriods = draftPeriods.map { slot ->
                    if (slot.index != target.periodIndex) {
                        slot
                    } else if (target.isStart) {
                        PeriodSlot.updateStartTime(slot, pickedTime, keepDurationOnStartChange)
                    } else {
                        PeriodSlot.updateEndTime(slot, pickedTime)
                    }
                }
                activePicker = null
            }
        )
    }

    // Uniform duration dialog
    if (showUniformDurationDialog) {
        UniformDurationDialog(
            onDismiss = { showUniformDurationDialog = false },
            onApply = { minutes ->
                draftPeriods = PeriodSlot.applyUniformDuration(draftPeriods, minutes)
                showUniformDurationDialog = false
            }
        )
    }

    // Batch shift dialog
    if (showBatchShiftDialog) {
        BatchShiftDialog(
            periods = draftPeriods,
            onDismiss = { showBatchShiftDialog = false },
            onApply = { fromIndex, deltaMinutes ->
                draftPeriods = PeriodSlot.shiftPeriods(draftPeriods, fromIndex, deltaMinutes)
                showBatchShiftDialog = false
            }
        )
    }

    // Reset confirm dialog
    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = TimetableColors.SheetSurface,
            title = { Text("恢复默认作息", fontWeight = FontWeight.Bold) },
            text = { Text("确定要将全部节次的开始和结束时间恢复为默认作息表吗？") },
            confirmButton = {
                Button(
                    onClick = {
                        draftPeriods = PeriodSlot.defaultPeriods()
                        showResetConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TimetableColors.AccentPrimary)
                ) {
                    Text("确定恢复")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("取消") }
            }
        )
    }

    // Discard unsaved changes dialog
    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            containerColor = TimetableColors.SheetSurface,
            title = { Text("放弃修改？", fontWeight = FontWeight.Bold) },
            text = { Text("作息时间尚未保存，是否放弃本次修改并返回？") },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardConfirm = false
                        onClose()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD94A5A))
                ) {
                    Text("放弃修改")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) { Text("继续编辑") }
            }
        )
    }
}

@Composable
private fun QuickActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = TimetableColors.AccentPrimary,
    onClick: () -> Unit
) {
    Surface(
        color = tint.copy(alpha = 0.10f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.75.dp, tint.copy(alpha = 0.24f)),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            Text(
                text = label,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = tint
            )
        }
    }
}

@Composable
private fun PeriodSlotEditorRow(
    slot: PeriodSlot,
    isFocused: Boolean,
    onStartClick: () -> Unit,
    onEndClick: () -> Unit
) {
    val valid = slot.isValid()
    val duration = slot.durationMinutes()
    val borderColor = when {
        !valid -> Color(0xFFE05C6E)
        isFocused -> TimetableColors.AccentPrimary
        else -> Color.White
    }
    val borderWidth = if (!valid || isFocused) 1.5.dp else 1.dp

    Surface(
        color = Color.White.copy(alpha = 0.88f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(borderWidth, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Period index badge
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (valid) TimetableColors.AccentPrimary.copy(alpha = 0.14f)
                        else Color(0xFFFFE5E9)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${slot.index}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (valid) TimetableColors.AccentPrimary else Color(0xFFD94A5A)
                )
            }

            Spacer(Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "第 ${slot.index} 节",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TimetableColors.TextPrimary
                )
                Text(
                    text = if (valid) "${duration}分钟" else "结束需晚于开始",
                    fontSize = 11.5.sp,
                    color = if (valid) TimetableColors.TextMuted else Color(0xFFD94A5A)
                )
            }

            TimeValuePill(
                caption = "开始",
                timeText = slot.startLabel(),
                isError = !valid,
                semanticLabel = "第${slot.index}节开始时间 ${slot.startLabel()}",
                onClick = onStartClick
            )

            Text(
                text = "–",
                fontSize = 14.sp,
                color = TimetableColors.TextMuted,
                modifier = Modifier.padding(horizontal = 6.dp)
            )

            TimeValuePill(
                caption = "结束",
                timeText = slot.endLabel(),
                isError = !valid,
                semanticLabel = "第${slot.index}节结束时间 ${slot.endLabel()}",
                onClick = onEndClick
            )
        }
    }
}

@Composable
private fun TimeValuePill(
    caption: String,
    timeText: String,
    isError: Boolean,
    semanticLabel: String,
    onClick: () -> Unit
) {
    val bgColor = if (isError) Color(0xFFFFF1F3) else Color(0xFFF1F4FC)
    val borderColor = if (isError) Color(0xFFE05C6E).copy(alpha = 0.6f) else TimetableColors.AccentPrimary.copy(alpha = 0.25f)
    val textColor = if (isError) Color(0xFFC93C50) else TimetableColors.TextPrimary

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .width(74.dp)
            .clip(RoundedCornerShape(10.dp))
            .semantics { contentDescription = semanticLabel }
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = caption,
                fontSize = 9.5.sp,
                color = TimetableColors.TextMuted,
                lineHeight = 11.sp
            )
            Text(
                text = timeText,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UniformDurationDialog(
    onDismiss: () -> Unit,
    onApply: (Int) -> Unit
) {
    var minutesText by remember { mutableStateOf("45") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TimetableColors.SheetSurface,
        title = { Text("统一每节课时长", fontWeight = FontWeight.Bold, fontSize = 17.5.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "保持各节次开始时间不变，统一调整每节课的结束时间：",
                    fontSize = 13.sp,
                    color = TimetableColors.TextSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(40, 45, 50, 60).forEach { preset ->
                        FilterChip(
                            selected = minutesText == preset.toString(),
                            onClick = {
                                minutesText = preset.toString()
                                errorMsg = null
                            },
                            label = { Text("${preset}分钟", fontSize = 12.5.sp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = minutesText,
                    onValueChange = {
                        minutesText = it.filter(Char::isDigit).take(3)
                        errorMsg = null
                    },
                    label = { Text("单节时长（分钟，5~240）") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = Color(0xFFD94A5A), fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = minutesText.toIntOrNull()
                    if (parsed == null || parsed !in 5..240) {
                        errorMsg = "请输入 5 到 240 之间的分钟数"
                    } else {
                        onApply(parsed)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = TimetableColors.AccentPrimary)
            ) {
                Text("应用")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BatchShiftDialog(
    periods: List<PeriodSlot>,
    onDismiss: () -> Unit,
    onApply: (fromIndex: Int, deltaMinutes: Int) -> Unit
) {
    val scopeOptions = remember(periods) {
        buildList {
            add(1 to "全部节次")
            if (periods.any { it.index >= 5 }) add(5 to "下午及晚上 (第5节起)")
            if (periods.any { it.index >= 9 }) add(9 to "晚上 (第9节起)")
        }
    }
    var selectedFromIndex by remember { mutableIntStateOf(if (periods.any { it.index >= 5 }) 5 else 1) }
    var selectedDelta by remember { mutableIntStateOf(30) }

    val previewSlot = remember(periods, selectedFromIndex, selectedDelta) {
        val original = periods.firstOrNull { it.index >= selectedFromIndex }
        val shifted = PeriodSlot.shiftPeriods(periods, selectedFromIndex, selectedDelta)
            .firstOrNull { it.index >= selectedFromIndex }
        if (original != null && shifted != null) original to shifted else null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TimetableColors.SheetSurface,
        title = { Text("批量平移作息时间", fontWeight = FontWeight.Bold, fontSize = 17.5.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("适用范围（如冬/夏令时调整）：", fontSize = 13.sp, color = TimetableColors.TextSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    scopeOptions.forEach { (fromIdx, label) ->
                        FilterChip(
                            selected = selectedFromIndex == fromIdx,
                            onClick = { selectedFromIndex = fromIdx },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }

                Text("整体平移量：", fontSize = 13.sp, color = TimetableColors.TextSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(-60, -30, -15, 15, 30, 60).forEach { delta ->
                        val sign = if (delta > 0) "+" else ""
                        FilterChip(
                            selected = selectedDelta == delta,
                            onClick = { selectedDelta = delta },
                            label = { Text("${sign}${delta}分", fontSize = 12.sp) }
                        )
                    }
                }

                previewSlot?.let { (orig, shifted) ->
                    Surface(
                        color = Color(0xFFF1F4FB),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = TimetableColors.AccentPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "预览第 ${orig.index} 节：${orig.startLabel()}-${orig.endLabel()} → ${shifted.startLabel()}-${shifted.endLabel()}",
                                fontSize = 12.5.sp,
                                color = TimetableColors.TextPrimary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(selectedFromIndex, selectedDelta) },
                colors = ButtonDefaults.buttonColors(containerColor = TimetableColors.AccentPrimary)
            ) {
                Text("应用平移")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
