package com.course.schedule

import com.course.schedule.alarm.CourseAlarmScheduler
import com.course.schedule.ics.IcsExporter
import com.course.schedule.ics.IcsParser
import com.course.schedule.model.CourseItem
import com.course.schedule.model.CoursePalette
import com.course.schedule.model.PeriodSlot
import com.course.schedule.model.TimetableConfig
import com.course.schedule.model.TimetableState
import com.course.schedule.ui.GridLayoutHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class CourseAlarmAndTimeTest {

    private val baseConfig = TimetableConfig(
        semesterStartMonday = LocalDate.of(2026, 9, 7),
        totalWeeks = 20,
        periods = PeriodSlot.defaultPeriods()
    )

    @Test
    fun perCourseCustomStartAndEndTimeOverridesPeriodSlot() {
        val course = CourseItem(
            id = "c-custom",
            name = "自动控制原理",
            location = "ZL-301",
            dayOfWeek = 1,
            startPeriod = 3,
            endPeriod = 4,
            exactStartTime = "10:05",
            exactEndTime = "11:45",
            weeks = setOf(12, 13),
            colorHex = CoursePalette.colors[1]
        )

        assertTrue(course.hasCustomTime())
        assertEquals(LocalTime.of(10, 5), course.resolveStartTime(baseConfig.periods))
        assertEquals(LocalTime.of(11, 45), course.resolveEndTime(baseConfig.periods))
        assertEquals("周一 10:05 - 11:45", course.formatTimeSummary(baseConfig.periods))

        val (top, bottom) = GridLayoutHelper.resolveSlotSpan(course, baseConfig.periods)
        assertTrue("Expected top > 2.0 for 10:05 (after 09:55), got $top", top > 2.1f && top < 2.4f)
        assertTrue("Expected bottom == 4.0 (clamped to break after 11:30), got $bottom", bottom >= 4.0f)
    }

    @Test
    fun computeNextAlarmFindsUpcomingOccurrenceAndRespectsCustomStartTime() {
        // Week 12 Monday is 2026-11-23, Week 13 Monday is 2026-11-30
        val course = CourseItem(
            id = "c-alarm",
            name = "智能电气设计",
            location = "ZL-302",
            dayOfWeek = 1,
            startPeriod = 5,
            endPeriod = 6,
            exactStartTime = "14:15",
            exactEndTime = "15:50",
            weeks = setOf(12, 13, 14),
            colorHex = CoursePalette.colors[0],
            alarmMinutesBefore = 20
        )

        // Before Week 12 alarm (13:55) -> schedules Week 12 at 13:55
        val beforeW12 = LocalDateTime.of(2026, 11, 23, 13, 0)
        val alarm1 = CourseAlarmScheduler.computeNextAlarm(course, baseConfig, now = beforeW12)
        assertNotNull(alarm1)
        assertEquals(12, alarm1!!.week)
        assertEquals(LocalDateTime.of(2026, 11, 23, 14, 15), alarm1.classStart)
        assertEquals(LocalDateTime.of(2026, 11, 23, 13, 55), alarm1.triggerTime)

        // Right after Week 12 alarm (13:56) -> skips to Week 13 Monday 2026-11-30 13:55
        val afterW12Trigger = LocalDateTime.of(2026, 11, 23, 13, 56)
        val alarm2 = CourseAlarmScheduler.computeNextAlarm(course, baseConfig, now = afterW12Trigger)
        assertNotNull(alarm2)
        assertEquals(13, alarm2!!.week)
        assertEquals(LocalDateTime.of(2026, 11, 30, 13, 55), alarm2.triggerTime)

        // After all weeks ended -> returns null
        val afterAll = LocalDateTime.of(2026, 12, 20, 10, 0)
        assertNull(CourseAlarmScheduler.computeNextAlarm(course, baseConfig, now = afterAll))
    }

    @Test
    fun computeNextAlarmReturnsNullWhenDisabled() {
        val course = CourseItem(
            id = "c-no-alarm",
            name = "形势与政策",
            dayOfWeek = 4,
            startPeriod = 3,
            endPeriod = 4,
            weeks = setOf(12, 13),
            colorHex = CoursePalette.colors[6],
            alarmMinutesBefore = null
        )
        assertNull(CourseAlarmScheduler.computeNextAlarm(course, baseConfig, LocalDateTime.of(2026, 11, 1, 8, 0)))
        assertFalse(course.hasCustomTime())
    }

    @Test
    fun computeAlarmClockTimeHandlesMidnightWrap() {
        assertEquals(LocalTime.of(7, 45), CourseAlarmScheduler.computeAlarmClockTime(LocalTime.of(8, 0), 15))
        assertEquals(LocalTime.of(23, 40), CourseAlarmScheduler.computeAlarmClockTime(LocalTime.of(0, 10), 30))
    }

    @Test
    fun icsExportIncludesValarmAndRoundTripsCleanly() {
        val course = CourseItem(
            id = "c-ics-alarm",
            name = "科技英语",
            location = "ZL-312",
            dayOfWeek = 2,
            startPeriod = 11,
            endPeriod = 12,
            exactStartTime = "20:00",
            exactEndTime = "21:30",
            weeks = setOf(12, 13),
            colorHex = CoursePalette.colors[7],
            alarmMinutesBefore = 25
        )
        val ics = IcsExporter.export(TimetableState(config = baseConfig, courses = listOf(course)))
        assertTrue(ics.contains("BEGIN:VALARM"))
        assertTrue(ics.contains("TRIGGER:-PT25M"))
        assertTrue(ics.contains("DTSTART;TZID=Asia/Shanghai:20261124T200000"))
        assertTrue(ics.contains("DTEND;TZID=Asia/Shanghai:20261124T213000"))

        val parsed = IcsParser.parse(ics, periods = baseConfig.periods)
        assertEquals(1, parsed.distinctCourseCount)
        assertEquals("20:00", parsed.courses.first().exactStartTime)
        assertEquals("21:30", parsed.courses.first().exactEndTime)
    }
}
