package com.course.schedule.ics

import com.course.schedule.model.CourseItem
import com.course.schedule.model.PeriodSlot
import com.course.schedule.model.TimetableState
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

object IcsExporter {
    private val ZONE = ZoneId.of("Asia/Shanghai")
    private val DT_FMT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")
    private val UTC_FMT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")

    fun export(state: TimetableState): String {
        val sb = StringBuilder()
        sb.append("BEGIN:VCALENDAR\r\n")
        sb.append("VERSION:2.0\r\n")
        sb.append("PRODID:-//CourseScheduleApp//Timetable//ZH\r\n")
        sb.append("BEGIN:VTIMEZONE\r\n")
        sb.append("TZID:Asia/Shanghai\r\n")
        sb.append("BEGIN:STANDARD\r\n")
        sb.append("TZNAME:CST\r\n")
        sb.append("TZOFFSETFROM:+0800\r\n")
        sb.append("TZOFFSETTO:+0800\r\n")
        sb.append("DTSTART:19700101T000000\r\n")
        sb.append("END:STANDARD\r\n")
        sb.append("END:VTIMEZONE\r\n")

        val stamp = Instant.now().atOffset(ZoneOffset.UTC).format(UTC_FMT)
        val periods = state.config.periods

        for (course in state.courses) {
            val sortedWeeks = course.weeks.sorted()
            if (sortedWeeks.isEmpty()) continue

            val (startTime, endTime) = resolveCourseTimes(course, periods)
            val ranges = groupConsecutiveWeeks(sortedWeeks)

            for ((rangeStartWeek, rangeEndWeek, step) in ranges) {
                val firstDate = state.config.mondayOfWeek(rangeStartWeek).plusDays((course.dayOfWeek - 1).toLong())
                val lastDate = state.config.mondayOfWeek(rangeEndWeek).plusDays((course.dayOfWeek - 1).toLong())
                val startDt = LocalDateTime.of(firstDate, startTime)
                val endDt = LocalDateTime.of(firstDate, endTime)
                val untilUtc = LocalDateTime.of(lastDate, LocalTime.of(23, 59, 59))
                    .atZone(ZONE).withZoneSameInstant(ZoneOffset.UTC).format(UTC_FMT)

                sb.append("BEGIN:VEVENT\r\n")
                sb.append("DTSTAMP:$stamp\r\n")
                sb.append("UID:CourseSchedule-${course.id}-$rangeStartWeek\r\n")
                sb.append("SUMMARY:${escapeText(course.name)}\r\n")
                sb.append("DTSTART;TZID=Asia/Shanghai:${startDt.format(DT_FMT)}\r\n")
                sb.append("DTEND;TZID=Asia/Shanghai:${endDt.format(DT_FMT)}\r\n")
                if (rangeEndWeek > rangeStartWeek) {
                    sb.append("RRULE:FREQ=WEEKLY;UNTIL=$untilUtc;INTERVAL=$step\r\n")
                }
                val locLine = listOf(course.location, course.teacher).filter { it.isNotBlank() }.joinToString(" ")
                if (locLine.isNotBlank()) {
                    sb.append("LOCATION:${escapeText(locLine)}\r\n")
                }
                val descParts = mutableListOf<String>()
                if (course.exactStartTime == null) {
                    descParts += "第${course.startPeriod} - ${course.endPeriod}节"
                }
                if (course.location.isNotBlank()) descParts += course.location
                if (course.teacher.isNotBlank()) descParts += course.teacher
                if (course.note.isNotBlank()) descParts += course.note
                if (descParts.isNotEmpty()) {
                    sb.append("DESCRIPTION:${escapeText(descParts.joinToString("\n"))}\r\n")
                }
                val alarmMin = course.alarmMinutesBefore
                if (alarmMin != null && alarmMin > 0) {
                    sb.append("BEGIN:VALARM\r\n")
                    sb.append("ACTION:DISPLAY\r\n")
                    sb.append("DESCRIPTION:${escapeText("课前${alarmMin}分钟提醒：${course.name}")}\r\n")
                    sb.append("TRIGGER:-PT${alarmMin}M\r\n")
                    sb.append("END:VALARM\r\n")
                }
                sb.append("END:VEVENT\r\n")
            }
        }

        sb.append("END:VCALENDAR\r\n")
        return sb.toString()
    }

    private fun resolveCourseTimes(course: CourseItem, periods: List<PeriodSlot>): Pair<LocalTime, LocalTime> {
        val exactStart = course.exactStartTime?.let { runCatching { LocalTime.parse(it, PeriodSlot.TIME_FMT) }.getOrNull() }
        val exactEnd = course.exactEndTime?.let { runCatching { LocalTime.parse(it, PeriodSlot.TIME_FMT) }.getOrNull() }
        if (exactStart != null && exactEnd != null) return exactStart to exactEnd

        val startSlot = periods.find { it.index == course.startPeriod }
        val endSlot = periods.find { it.index == course.endPeriod }
        return (startSlot?.startTime ?: LocalTime.of(8, 0)) to (endSlot?.endTime ?: LocalTime.of(9, 35))
    }

    private data class WeekRun(val start: Int, val end: Int, val step: Int)

    private fun groupConsecutiveWeeks(sorted: List<Int>): List<WeekRun> {
        if (sorted.size == 1) return listOf(WeekRun(sorted[0], sorted[0], 1))
        val step = sorted[1] - sorted[0]
        if ((step == 1 || step == 2) && (1 until sorted.size).all { sorted[it] - sorted[it - 1] == step }) {
            return listOf(WeekRun(sorted.first(), sorted.last(), step))
        }
        val runs = mutableListOf<WeekRun>()
        var start = sorted[0]
        var prev = sorted[0]
        for (i in 1 until sorted.size) {
            if (sorted[i] == prev + 1) {
                prev = sorted[i]
            } else {
                runs += WeekRun(start, prev, 1)
                start = sorted[i]
                prev = sorted[i]
            }
        }
        runs += WeekRun(start, prev, 1)
        return runs
    }

    private fun escapeText(text: String): String = text
        .replace("\\", "\\\\")
        .replace(",", "\\,")
        .replace(";", "\\;")
        .replace("\n", "\\n")
}
