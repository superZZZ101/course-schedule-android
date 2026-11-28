package com.course.schedule

import com.course.schedule.ics.IcsExporter
import com.course.schedule.model.CourseItem
import com.course.schedule.model.CoursePalette
import com.course.schedule.model.PeriodSlot
import com.course.schedule.model.TimetableConfig
import com.course.schedule.model.TimetableState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class PeriodScheduleTest {

    @Test
    fun updateStartTimeKeepDurationPreservesClassLength() {
        val slot = PeriodSlot(1, LocalTime.of(8, 0), LocalTime.of(8, 45))
        val updated = PeriodSlot.updateStartTime(slot, LocalTime.of(8, 30), keepDuration = true)
        assertEquals(LocalTime.of(8, 30), updated.startTime)
        assertEquals(LocalTime.of(9, 15), updated.endTime)
        assertEquals(45L, updated.durationMinutes())
        assertTrue(updated.isValid())
    }

    @Test
    fun updateStartTimeWithoutKeepDurationLeavesEndUntouched() {
        val slot = PeriodSlot(1, LocalTime.of(8, 0), LocalTime.of(8, 45))
        val updatedValid = PeriodSlot.updateStartTime(slot, LocalTime.of(8, 10), keepDuration = false)
        assertEquals(LocalTime.of(8, 10), updatedValid.startTime)
        assertEquals(LocalTime.of(8, 45), updatedValid.endTime)
        assertTrue(updatedValid.isValid())

        val updatedInvalid = PeriodSlot.updateStartTime(slot, LocalTime.of(9, 0), keepDuration = false)
        assertEquals(LocalTime.of(9, 0), updatedInvalid.startTime)
        assertEquals(LocalTime.of(8, 45), updatedInvalid.endTime)
        assertFalse(updatedInvalid.isValid())
    }

    @Test
    fun updateStartTimeClampsNearMidnightWithoutWrap() {
        val slot = PeriodSlot(14, LocalTime.of(21, 0), LocalTime.of(21, 45))
        val clamped = PeriodSlot.updateStartTime(slot, LocalTime.of(23, 30), keepDuration = true)
        assertEquals(LocalTime.of(23, 30), clamped.startTime)
        assertEquals(LocalTime.of(23, 59), clamped.endTime)
        assertTrue(clamped.isValid())
    }

    @Test
    fun invalidIndicesDetectsEqualAndReversedTimes() {
        val periods = listOf(
            PeriodSlot(1, LocalTime.of(8, 0), LocalTime.of(8, 45)),
            PeriodSlot(2, LocalTime.of(9, 0), LocalTime.of(9, 0)),
            PeriodSlot(3, LocalTime.of(10, 0), LocalTime.of(9, 50))
        )
        assertEquals(listOf(2, 3), PeriodSlot.invalidIndices(periods))
    }

    @Test
    fun applyUniformDurationUpdatesAllEndTimes() {
        val defaults = PeriodSlot.defaultPeriods()
        val updated = PeriodSlot.applyUniformDuration(defaults, 50)
        assertEquals(LocalTime.of(8, 0), updated[0].startTime)
        assertEquals(LocalTime.of(8, 50), updated[0].endTime)
        assertEquals(LocalTime.of(14, 0), updated[4].startTime)
        assertEquals(LocalTime.of(14, 50), updated[4].endTime)
        assertTrue(PeriodSlot.invalidIndices(updated).isEmpty())
    }

    @Test
    fun shiftPeriodsShiftsOnlyTargetRangeAndClampsBounds() {
        val defaults = PeriodSlot.defaultPeriods()
        val shifted = PeriodSlot.shiftPeriods(defaults, fromIndex = 5, deltaMinutes = 30)

        // Morning periods 1..4 unchanged
        assertEquals(LocalTime.of(8, 0), shifted[0].startTime)
        assertEquals(LocalTime.of(11, 30), shifted[3].endTime)

        // Afternoon period 5 shifted +30 min (14:00-14:45 -> 14:30-15:15)
        assertEquals(LocalTime.of(14, 30), shifted[4].startTime)
        assertEquals(LocalTime.of(15, 15), shifted[4].endTime)

        // Shifting early slot by -1000 min clamps cleanly to 00:00 while preserving duration
        val clampedEarly = PeriodSlot.shiftPeriods(
            listOf(PeriodSlot(1, LocalTime.of(8, 0), LocalTime.of(8, 45))),
            fromIndex = 1,
            deltaMinutes = -1000
        )
        assertEquals(LocalTime.of(0, 0), clampedEarly[0].startTime)
        assertEquals(LocalTime.of(0, 45), clampedEarly[0].endTime)
    }

    @Test
    fun updatedPeriodTimesPropagateToCourseSummaryAndIcsExport() {
        val customPeriods = PeriodSlot.defaultPeriods().map { slot ->
            when (slot.index) {
                1 -> slot.copy(startTime = LocalTime.of(8, 15), endTime = LocalTime.of(9, 0))
                2 -> slot.copy(startTime = LocalTime.of(9, 10), endTime = LocalTime.of(9, 55))
                else -> slot
            }
        }
        val course = CourseItem(
            id = "test-1",
            name = "自动控制原理",
            location = "ZL-302",
            dayOfWeek = 1,
            startPeriod = 1,
            endPeriod = 2,
            weeks = setOf(1, 2),
            colorHex = CoursePalette.colors.first()
        )

        assertEquals("周一 第1-2节 (08:15 - 09:55)", course.formatTimeSummary(customPeriods))

        val exported = IcsExporter.export(
            TimetableState(
                config = TimetableConfig(
                    semesterStartMonday = LocalDate.of(2026, 9, 7),
                    periods = customPeriods
                ),
                courses = listOf(course)
            )
        )
        assertTrue(exported.contains("DTSTART;TZID=Asia/Shanghai:20260907T081500"))
        assertTrue(exported.contains("DTEND;TZID=Asia/Shanghai:20260907T095500"))
    }
}
