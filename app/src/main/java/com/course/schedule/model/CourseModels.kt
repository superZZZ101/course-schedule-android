package com.course.schedule.model

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.UUID

data class PeriodSlot(
    val index: Int,
    val startTime: LocalTime,
    val endTime: LocalTime
) {
    fun startLabel(): String = startTime.format(TIME_FMT)
    fun endLabel(): String = endTime.format(TIME_FMT)
    fun durationMinutes(): Long = Duration.between(startTime, endTime).toMinutes()
    fun isValid(): Boolean = endTime.isAfter(startTime)

    companion object {
        val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
        private const val MAX_MINUTE_OF_DAY = 23 * 60 + 59

        private fun LocalTime.toMinuteOfDay(): Int = hour * 60 + minute

        private fun minuteOfDayToLocalTime(minuteOfDay: Int): LocalTime {
            val clamped = minuteOfDay.coerceIn(0, MAX_MINUTE_OF_DAY)
            return LocalTime.of(clamped / 60, clamped % 60)
        }

        fun updateStartTime(
            slot: PeriodSlot,
            newStart: LocalTime,
            keepDuration: Boolean
        ): PeriodSlot {
            if (!keepDuration) {
                return slot.copy(startTime = newStart)
            }
            val duration = slot.durationMinutes().toInt().let { if (it > 0) it else 45 }
            val newEndMin = (newStart.toMinuteOfDay() + duration).coerceAtMost(MAX_MINUTE_OF_DAY)
            return slot.copy(
                startTime = newStart,
                endTime = minuteOfDayToLocalTime(newEndMin)
            )
        }

        fun updateEndTime(slot: PeriodSlot, newEnd: LocalTime): PeriodSlot {
            return slot.copy(endTime = newEnd)
        }

        fun applyUniformDuration(
            periods: List<PeriodSlot>,
            durationMinutes: Int
        ): List<PeriodSlot> {
            val dur = durationMinutes.coerceIn(5, 240)
            return periods.map { slot ->
                val endMin = (slot.startTime.toMinuteOfDay() + dur).coerceAtMost(MAX_MINUTE_OF_DAY)
                slot.copy(endTime = minuteOfDayToLocalTime(endMin))
            }
        }

        fun shiftPeriods(
            periods: List<PeriodSlot>,
            fromIndex: Int,
            deltaMinutes: Int
        ): List<PeriodSlot> {
            return periods.map { slot ->
                if (slot.index < fromIndex) {
                    slot
                } else {
                    val dur = slot.durationMinutes().toInt().let { if (it > 0) it else 45 }
                    val maxStart = (MAX_MINUTE_OF_DAY - dur).coerceAtLeast(0)
                    val newStartMin = (slot.startTime.toMinuteOfDay() + deltaMinutes).coerceIn(0, maxStart)
                    val newEndMin = (newStartMin + dur).coerceAtMost(MAX_MINUTE_OF_DAY)
                    slot.copy(
                        startTime = minuteOfDayToLocalTime(newStartMin),
                        endTime = minuteOfDayToLocalTime(newEndMin)
                    )
                }
            }
        }

        fun invalidIndices(periods: List<PeriodSlot>): List<Int> =
            periods.filterNot { it.isValid() }.map { it.index }

        fun defaultPeriods(): List<PeriodSlot> = listOf(
            PeriodSlot(1, LocalTime.of(8, 0), LocalTime.of(8, 45)),
            PeriodSlot(2, LocalTime.of(8, 50), LocalTime.of(9, 35)),
            PeriodSlot(3, LocalTime.of(9, 55), LocalTime.of(10, 40)),
            PeriodSlot(4, LocalTime.of(10, 45), LocalTime.of(11, 30)),
            PeriodSlot(5, LocalTime.of(14, 0), LocalTime.of(14, 45)),
            PeriodSlot(6, LocalTime.of(14, 50), LocalTime.of(15, 35)),
            PeriodSlot(7, LocalTime.of(15, 55), LocalTime.of(16, 40)),
            PeriodSlot(8, LocalTime.of(16, 45), LocalTime.of(17, 30)),
            PeriodSlot(9, LocalTime.of(18, 30), LocalTime.of(19, 15)),
            PeriodSlot(10, LocalTime.of(19, 20), LocalTime.of(20, 5)),
            PeriodSlot(11, LocalTime.of(20, 25), LocalTime.of(21, 10)),
            PeriodSlot(12, LocalTime.of(21, 15), LocalTime.of(22, 0)),
            PeriodSlot(13, LocalTime.of(21, 35), LocalTime.of(21, 40)),
            PeriodSlot(14, LocalTime.of(21, 45), LocalTime.of(21, 50)),
        )
    }
}

data class CourseItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val location: String = "",
    val teacher: String = "",
    val dayOfWeek: Int, // 1 = Monday .. 7 = Sunday
    val startPeriod: Int, // 1-based
    val endPeriod: Int,   // 1-based inclusive
    val exactStartTime: String? = null, // "HH:mm" when non-period-aligned
    val exactEndTime: String? = null,   // "HH:mm" when non-period-aligned
    val weeks: Set<Int>,
    val colorHex: Long,
    val note: String = "",
    val alarmMinutesBefore: Int? = null // null = off, >0 = alarm X minutes before class start
) {
    fun isInWeek(week: Int): Boolean = week in weeks

    fun hasCustomTime(): Boolean = !exactStartTime.isNullOrBlank() && !exactEndTime.isNullOrBlank()

    fun resolveStartTime(periods: List<PeriodSlot>): LocalTime {
        exactStartTime?.let {
            runCatching { LocalTime.parse(it, PeriodSlot.TIME_FMT) }.getOrNull()
        }?.let { return it }
        return periods.find { it.index == startPeriod }?.startTime ?: LocalTime.of(8, 0)
    }

    fun resolveEndTime(periods: List<PeriodSlot>): LocalTime {
        exactEndTime?.let {
            runCatching { LocalTime.parse(it, PeriodSlot.TIME_FMT) }.getOrNull()
        }?.let { return it }
        return periods.find { it.index == endPeriod }?.endTime ?: LocalTime.of(9, 35)
    }

    fun formatWeeksSummary(): String {
        if (weeks.isEmpty()) return "未设置周次"
        val sorted = weeks.sorted()
        if (sorted.size == 1) return "第${sorted.first()}周"
        val ranges = mutableListOf<String>()
        var start = sorted[0]
        var prev = sorted[0]
        var isOddOnly = sorted.all { it % 2 == 1 }
        var isEvenOnly = sorted.all { it % 2 == 0 }
        val step = if (isOddOnly || isEvenOnly) 2 else 1
        val allStep = (1 until sorted.size).all { sorted[it] - sorted[it - 1] == step }
        if (allStep && sorted.size >= 2) {
            val suffix = when {
                isOddOnly -> " (单周)"
                isEvenOnly -> " (双周)"
                else -> ""
            }
            return "第${sorted.first()} - ${sorted.last()}周$suffix"
        }
        for (i in 1 until sorted.size) {
            if (sorted[i] == prev + 1) {
                prev = sorted[i]
            } else {
                ranges += if (start == prev) "$start" else "$start-$prev"
                start = sorted[i]
                prev = sorted[i]
            }
        }
        ranges += if (start == prev) "$start" else "$start-$prev"
        return "第${ranges.joinToString(", ")}周"
    }

    fun formatTimeSummary(periods: List<PeriodSlot>): String {
        val dayName = DAY_NAMES.getOrElse(dayOfWeek - 1) { "周一" }
        return if (!exactStartTime.isNullOrBlank() && !exactEndTime.isNullOrBlank()) {
            "$dayName $exactStartTime - $exactEndTime"
        } else {
            val startSlot = periods.find { it.index == startPeriod }
            val endSlot = periods.find { it.index == endPeriod }
            val timeRange = if (startSlot != null && endSlot != null) {
                " (${startSlot.startLabel()} - ${endSlot.endLabel()})"
            } else ""
            val periodRange = if (startPeriod == endPeriod) "第${startPeriod}节" else "第${startPeriod}-${endPeriod}节"
            "$dayName $periodRange$timeRange"
        }
    }

    companion object {
        val DAY_NAMES = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
        val DAY_SHORT_NAMES = listOf("一", "二", "三", "四", "五", "六", "日")
    }
}

data class TimetableConfig(
    val title: String = "我的课表",
    val semesterStartMonday: LocalDate = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
    val totalWeeks: Int = 20,
    val showNonCurrentWeek: Boolean = true,
    val showWeekend: Boolean = true,
    val periods: List<PeriodSlot> = PeriodSlot.defaultPeriods()
) {
    fun weekNumberForDate(date: LocalDate): Int {
        val days = ChronoUnit.DAYS.between(semesterStartMonday, date)
        return Math.floorDiv(days, 7L).toInt() + 1
    }

    fun mondayOfWeek(week: Int): LocalDate = semesterStartMonday.plusWeeks((week - 1).toLong())
}

data class TimetableState(
    val config: TimetableConfig = TimetableConfig(),
    val courses: List<CourseItem> = emptyList()
)

object CoursePalette {
    val colors: List<Long> = listOf(
        0xFFEB6F92, // Rose Pink (智能电气设计)
        0xFFE594A9, // Soft Dusty Rose (自动控制原理)
        0xFF7EA5F2, // Cornflower Blue (工业机器人与PLC控制)
        0xFF6EC5C8, // Aqua Teal (机器人驱动技术技能训练)
        0xFF74C29D, // Sage Green (石油工程概论)
        0xFF9C8DF0, // Lavender Violet (机器人传感与检测)
        0xFF68B4E8, // Sky Cerulean (形势与政策)
        0xFFE48668, // Warm Coral Orange (科技英语)
        0xFFE6AE5C, // Warm Amber
        0xFFC982B8, // Soft Berry Mauve
        0xFF6BC2B2, // Mint Seafoam
        0xFFEA9778  // Sunset Peach
    )

    fun colorForIndex(index: Int): Long = colors[Math.floorMod(index, colors.size)]
}
