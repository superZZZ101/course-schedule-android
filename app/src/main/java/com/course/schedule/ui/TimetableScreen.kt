package com.course.schedule.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.course.schedule.model.CourseItem
import com.course.schedule.model.PeriodSlot
import com.course.schedule.model.TimetableState
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val DATE_HEADER_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd")
private val TIME_COL_WIDTH: Dp = 40.dp
private val PERIOD_ROW_HEIGHT: Dp = 64.dp

@Composable
fun TimetableScreen(
    state: TimetableState,
    today: LocalDate,
    targetWeekRequest: Int?,
    onTargetWeekConsumed: () -> Unit,
    onAddClick: (dayOfWeek: Int?, startPeriod: Int?) -> Unit,
    onImportClick: () -> Unit,
    onWebImportClick: () -> Unit,
    onIcsImportClick: () -> Unit,
    onShareClick: () -> Unit,
    onMoreClick: () -> Unit,
    onWeekHeaderClick: (currentDisplayedWeek: Int) -> Unit,
    onCourseClick: (course: CourseItem, displayedWeek: Int) -> Unit,
    onPeriodAxisClick: (periodIndex: Int) -> Unit
) {
    val totalWeeks = state.config.totalWeeks.coerceAtLeast(1)
    val realCurrentWeek = state.config.weekNumberForDate(today)
    val initialWeek = realCurrentWeek.coerceIn(1, totalWeeks)

    val pagerState = rememberPagerState(
        initialPage = (initialWeek - 1).coerceIn(0, totalWeeks - 1),
        pageCount = { totalWeeks }
    )
    val scope = rememberCoroutineScope()

    LaunchedEffect(targetWeekRequest, totalWeeks) {
        if (targetWeekRequest != null) {
            val targetPage = (targetWeekRequest - 1).coerceIn(0, totalWeeks - 1)
            pagerState.animateScrollToPage(targetPage)
            onTargetWeekConsumed()
        }
    }

    val displayedWeek = pagerState.currentPage + 1
    val isViewingCurrentWeek = displayedWeek == realCurrentWeek
    val dayCount = if (state.config.showWeekend) 7 else 5
    val weekMonday = state.config.mondayOfWeek(displayedWeek)
    val todayDayName = CourseItem.DAY_NAMES.getOrElse(today.dayOfWeek.value - 1) { "周一" }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TimetableColors.BackgroundBrush)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top App Bar
            TimetableTopBar(
                displayedWeek = displayedWeek,
                isViewingCurrentWeek = isViewingCurrentWeek,
                today = today,
                todayDayName = todayDayName,
                onWeekHeaderClick = { onWeekHeaderClick(displayedWeek) },
                onAddClick = { onAddClick(null, null) },
                onImportClick = onImportClick,
                onShareClick = onShareClick,
                onMoreClick = onMoreClick
            )

            // Weekday + Date Strip
            WeekdayHeaderRow(
                weekMonday = weekMonday,
                today = today,
                dayCount = dayCount
            )

            // Swipeable Weekly Grid
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val week = page + 1
                    WeekScheduleGrid(
                        week = week,
                        dayCount = dayCount,
                        periods = state.config.periods,
                        courses = state.courses,
                        showNonCurrentWeek = state.config.showNonCurrentWeek,
                        onEmptySlotClick = { dow, period -> onAddClick(dow, period) },
                        onCourseClick = { course -> onCourseClick(course, week) },
                        onPeriodAxisClick = onPeriodAxisClick
                    )
                }

                // Empty State Overlay (only when no courses exist)
                if (state.courses.isEmpty()) {
                    EmptySchedulePrompt(
                        onWebImportClick = onWebImportClick,
                        onIcsImportClick = onIcsImportClick,
                        onAddClick = { onAddClick(null, null) },
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 28.dp)
                    )
                }

                // Right-edge floating pill to jump back to current week when browsing other weeks
                ReturnToCurrentWeekTab(
                    visible = !isViewingCurrentWeek && realCurrentWeek in 1..totalWeeks,
                    onClick = {
                        scope.launch {
                            pagerState.animateScrollToPage((realCurrentWeek - 1).coerceIn(0, totalWeeks - 1))
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(bottom = 48.dp)
                )
            }
        }
    }
}

@Composable
private fun ReturnToCurrentWeekTab(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Surface(
            color = Color(0xD93E414C),
            shape = RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp),
            shadowElevation = 4.dp,
            modifier = Modifier.clickable(onClick = onClick)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 10.dp)
            ) {
                listOf("回", "到", "本", "周").forEach { ch ->
                    Text(
                        text = ch,
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun TimetableTopBar(
    displayedWeek: Int,
    isViewingCurrentWeek: Boolean,
    today: LocalDate,
    todayDayName: String,
    onWeekHeaderClick: () -> Unit,
    onAddClick: () -> Unit,
    onImportClick: () -> Unit,
    onShareClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onWeekHeaderClick)
                .padding(vertical = 2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (isViewingCurrentWeek) "第${displayedWeek}周 $todayDayName" else "第${displayedWeek}周",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TimetableColors.TextPrimary,
                    letterSpacing = 0.2.sp
                )
                if (!isViewingCurrentWeek) {
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        color = Color(0x1F2B2D38),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "非本周",
                            fontSize = 11.sp,
                            color = TimetableColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = today.format(DATE_HEADER_FMT),
                fontSize = 13.sp,
                color = TimetableColors.TextSecondary,
                fontWeight = FontWeight.Normal
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            TopBarIconButton(contentDescription = "添加课程", onClick = onAddClick) {
                AddCourseIcon()
            }
            TopBarIconButton(contentDescription = "导入ICS课表", onClick = onImportClick) {
                ImportIcsIcon()
            }
            TopBarIconButton(contentDescription = "分享导出ICS", onClick = onShareClick) {
                ShareExportIcon()
            }
            TopBarIconButton(contentDescription = "更多设置", onClick = onMoreClick) {
                MoreDotsIcon()
            }
        }
    }
}

@Composable
private fun TopBarIconButton(
    contentDescription: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .semantics { this.contentDescription = contentDescription }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        icon()
    }
}

@Composable
private fun WeekdayHeaderRow(
    weekMonday: LocalDate,
    today: LocalDate,
    dayCount: Int
) {
    val monthNumber = weekMonday.monthValue
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left month label aligned over period column
        Column(
            modifier = Modifier.width(TIME_COL_WIDTH),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "$monthNumber",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = TimetableColors.TextPrimary,
                lineHeight = 14.sp
            )
            Text(
                text = "月",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = TimetableColors.TextPrimary,
                lineHeight = 14.sp
            )
        }

        for (i in 0 until dayCount) {
            val date = weekMonday.plusDays(i.toLong())
            val isToday = date == today
            val dayChar = CourseItem.DAY_SHORT_NAMES[i]

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = dayChar,
                    fontSize = 12.sp,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                    color = if (isToday) TimetableColors.TextPrimary else TimetableColors.TextMuted
                )
                Spacer(Modifier.height(3.dp))
                if (isToday) {
                    Box(
                        modifier = Modifier
                            .size(width = 27.dp, height = 23.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(TimetableColors.TodayPillBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${date.dayOfMonth}",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier.height(23.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (date.dayOfMonth == 1) "${date.monthValue}月" else "${date.dayOfMonth}",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Normal,
                            color = TimetableColors.TextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekScheduleGrid(
    week: Int,
    dayCount: Int,
    periods: List<PeriodSlot>,
    courses: List<CourseItem>,
    showNonCurrentWeek: Boolean,
    onEmptySlotClick: (dayOfWeek: Int, startPeriod: Int) -> Unit,
    onCourseClick: (CourseItem) -> Unit,
    onPeriodAxisClick: (periodIndex: Int) -> Unit
) {
    val scrollState = rememberScrollState()
    val totalHeight = PERIOD_ROW_HEIGHT * periods.size

    val placementsByDay = remember(courses, week, showNonCurrentWeek, periods, dayCount) {
        (1..dayCount).associateWith { dow ->
            GridLayoutHelper.computeDayPlacements(
                dayCourses = courses.filter { it.dayOfWeek == dow },
                week = week,
                showNonCurrentWeek = showNonCurrentWeek,
                periods = periods
            )
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
    ) {
        // Left Period & Time Axis (tap any period to edit period start/end times)
        Column(modifier = Modifier.width(TIME_COL_WIDTH)) {
            periods.forEach { slot ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(PERIOD_ROW_HEIGHT)
                        .clip(RoundedCornerShape(6.dp))
                        .semantics {
                            contentDescription = "修改第${slot.index}节时间 ${slot.startLabel()}至${slot.endLabel()}"
                        }
                        .clickable { onPeriodAxisClick(slot.index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "${slot.index}",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TimetableColors.TextPrimary,
                        lineHeight = 16.sp
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = slot.startLabel(),
                        fontSize = 9.5.sp,
                        color = TimetableColors.TextSecondary,
                        lineHeight = 11.sp
                    )
                    Text(
                        text = slot.endLabel(),
                        fontSize = 9.5.sp,
                        color = TimetableColors.TextSecondary,
                        lineHeight = 11.sp
                    )
                }
            }
        }

        // 7 (or 5) Day Columns
        for (dow in 1..dayCount) {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .height(totalHeight)
            ) {
                val colWidth = maxWidth

                // Subtle period grid cells (tap empty slot to add a course there)
                Column(modifier = Modifier.fillMaxSize()) {
                    periods.forEach { slot ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(PERIOD_ROW_HEIGHT)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    onEmptySlotClick(dow, slot.index)
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(0.5.dp)
                                    .align(Alignment.BottomCenter)
                                    .background(TimetableColors.GridLine)
                            )
                        }
                    }
                }

                // Placed course cards
                val dayCards = placementsByDay[dow].orEmpty()
                dayCards.forEach { placed ->
                    val cardWidth = colWidth / placed.subColumnCount
                    val xOffset = cardWidth * placed.subColumn
                    val yOffset = PERIOD_ROW_HEIGHT * placed.topSlot
                    val cardHeight = (PERIOD_ROW_HEIGHT * (placed.bottomSlot - placed.topSlot)).coerceAtLeast(36.dp)

                    CourseCardTile(
                        placed = placed,
                        onClick = { onCourseClick(placed.course) },
                        modifier = Modifier
                            .offset(x = xOffset, y = yOffset)
                            .width(cardWidth)
                            .height(cardHeight)
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseCardTile(
    placed: PlacedCourseCard,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val baseColor = Color(placed.course.colorHex)
    val cardBg = if (placed.isCurrentWeek) {
        baseColor.copy(alpha = 0.90f)
    } else {
        baseColor.copy(alpha = 0.44f).compositeOver(Color(0x55F0F4FA))
    }
    val borderColor = if (placed.isCurrentWeek) {
        Color.White.copy(alpha = 0.45f)
    } else {
        Color.White.copy(alpha = 0.58f)
    }
    val titleColor = if (placed.isCurrentWeek) Color.White else Color.White.copy(alpha = 0.90f)
    val locColor = if (placed.isCurrentWeek) Color.White.copy(alpha = 0.94f) else Color.White.copy(alpha = 0.82f)
    val shape = RoundedCornerShape(7.dp)

    val alarmMin = placed.course.alarmMinutesBefore?.takeIf { it > 0 }
    val hasBottomBadge = !placed.isCurrentWeek || alarmMin != null

    Box(
        modifier = modifier
            .padding(horizontal = 1.5.dp, vertical = 1.5.dp)
            .clip(shape)
            .background(cardBg)
            .border(width = 0.75.dp, color = borderColor, shape = shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (hasBottomBadge) 17.dp else 0.dp)
        ) {
            Text(
                text = placed.course.name,
                color = titleColor,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 14.5.sp,
                overflow = TextOverflow.Ellipsis,
                maxLines = if ((placed.bottomSlot - placed.topSlot) >= 3f) 5 else 3
            )
            if (placed.course.location.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "@${placed.course.location}",
                    color = locColor,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Normal,
                    lineHeight = 13.sp,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 2
                )
            }
            if (placed.course.hasCustomTime()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${placed.course.exactStartTime}-${placed.course.exactEndTime}",
                    color = locColor.copy(alpha = 0.90f),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
        }

        if (hasBottomBadge) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 1.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (alarmMin != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.White.copy(alpha = 0.28f))
                            .padding(horizontal = 4.dp, vertical = 1.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = "课前${alarmMin}分钟闹钟",
                            tint = Color.White,
                            modifier = Modifier.size(9.5.dp)
                        )
                        Text(
                            text = "${alarmMin}分",
                            color = Color.White,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 10.sp
                        )
                    }
                }
                if (!placed.isCurrentWeek) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.White.copy(alpha = 0.28f))
                            .padding(horizontal = 5.dp, vertical = 1.5.dp)
                    ) {
                        Text(
                            text = "非本周",
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 10.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptySchedulePrompt(
    onWebImportClick: () -> Unit,
    onIcsImportClick: () -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = Color.White.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, Color.White),
        shadowElevation = 6.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "还没有课程安排",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = TimetableColors.TextPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "支持从东北石油大学教务网站直接读取，或导入 .ics 课表文件",
                fontSize = 13.sp,
                color = TimetableColors.TextSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 19.sp
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onWebImportClick,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TimetableColors.AccentPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("从教务网站读取课表", fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onIcsImportClick,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("导入 .ics 课程表", fontSize = 14.sp, color = TimetableColors.TextPrimary)
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = onAddClick,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("手动添加课程", fontSize = 14.sp, color = TimetableColors.TextSecondary)
            }
        }
    }
}
