package com.course.schedule

import com.course.schedule.ics.IcsExporter
import com.course.schedule.ics.IcsParser
import com.course.schedule.model.PeriodSlot
import com.course.schedule.model.TimetableConfig
import com.course.schedule.model.TimetableState
import com.course.schedule.ui.GridLayoutHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class IcsParserTest {

    private val sampleIcs = """
        BEGIN:VCALENDAR
        VERSION:2.0
        PRODID:-//CourseScheduleApp//TestFixture//ZH
        BEGIN:VTIMEZONE
        TZID:Asia/Shanghai
        BEGIN:STANDARD
        TZNAME:CST
        TZOFFSETFROM:+0800
        TZOFFSETTO:+0800
        DTSTART:19700101T000000
        END:STANDARD
        END:VTIMEZONE
        BEGIN:VEVENT
        UID:sample-mon-1
        SUMMARY:自动控制原理
        DTSTART;TZID=Asia/Shanghai:20260907T095500
        DTEND;TZID=Asia/Shanghai:20260907T113000
        RRULE:FREQ=WEEKLY;UNTIL=20261227T155959Z;INTERVAL=1
        LOCATION:ZL-301 张老师
        DESCRIPTION:第3 - 4节\nZL-301\n张老师
        END:VEVENT
        BEGIN:VEVENT
        UID:sample-mon-2
        SUMMARY:智能电气设计（校企）
        DTSTART;TZID=Asia/Shanghai:20261116T140000
        DTEND;TZID=Asia/Shanghai:20261116T153500
        RRULE:FREQ=WEEKLY;COUNT=4;INTERVAL=1
        LOCATION:ZL-302 李老师
        DESCRIPTION:第5 - 6节\nZL-302\n李老师
        END:VEVENT
        BEGIN:VEVENT
        UID:sample-mon-3
        SUMMARY:机器人驱动技术技能训练（校企）
        DTSTART;TZID=Asia/Shanghai:20261207T183000
        DTEND;TZID=Asia/Shanghai:20261207T220000
        RRULE:FREQ=WEEKLY;COUNT=2;INTERVAL=1
        LOCATION:实验楼201 王老师
        DESCRIPTION:第9 - 12节\n实验楼201\n王老师
        END:VEVENT
        BEGIN:VEVENT
        UID:sample-tue-exact
        SUMMARY:科技英语
        DTSTART;TZID=Asia/Shanghai:20261103T200000
        DTEND;TZID=Asia/Shanghai:20261103T213000
        RRULE:FREQ=WEEKLY;COUNT=8;INTERVAL=1
        LOCATION:ZL-312 陈老师
        DESCRIPTION:ZL-312\n陈老师
        BEGIN:VALARM
        ACTION:DISPLAY
        DESCRIPTION:提醒
        TRIGGER:-PT15M
        END:VALARM
        END:VEVENT
        BEGIN:VEVENT
        UID:sample-thu-active
        SUMMARY:工业机器人与PLC控制
        DTSTART;TZID=Asia/Shanghai:20261105T140000
        DTEND;TZID=Asia/Shanghai:20261105T173000
        RRULE:FREQ=WEEKLY;COUNT=6;INTERVAL=1
        LOCATION:校区二实验楼411 周老师
        DESCRIPTION:第5 - 8节\n校区二实验楼411\n周老师
        END:VEVENT
        BEGIN:VEVENT
        UID:sample-thu-inactive
        SUMMARY:机器人驱动技术技能训练（校企）
        DTSTART;TZID=Asia/Shanghai:20261210T140000
        DTEND;TZID=Asia/Shanghai:20261210T173000
        RRULE:FREQ=WEEKLY;COUNT=2;INTERVAL=1
        LOCATION:实验楼201 王老师
        DESCRIPTION:第5 - 8节\n实验楼201\n王老师
        END:VEVENT
        END:VCALENDAR
    """.trimIndent()

    @Test
    fun parseSampleIcsMatchesWeek12ScheduleAndRoundTrips() {
        val result = IcsParser.parse(sampleIcs)

        // Earliest event is 2026-09-07 (Monday) -> Week 1
        assertEquals(LocalDate.of(2026, 9, 7), result.semesterStartMonday)
        assertEquals(6, result.parsedEventCount)
        assertEquals(5, result.distinctCourseCount)

        val config = TimetableConfig(
            semesterStartMonday = result.semesterStartMonday,
            totalWeeks = result.suggestedTotalWeeks
        )
        // 2026-11-28 is Saturday of Week 12
        assertEquals(12, config.weekNumberForDate(LocalDate.of(2026, 11, 28)))

        val periods = PeriodSlot.defaultPeriods()

        // Monday Week 12: active courses + non-current evening course
        val monCards = GridLayoutHelper.computeDayPlacements(
            dayCourses = result.courses.filter { it.dayOfWeek == 1 },
            week = 12,
            showNonCurrentWeek = true,
            periods = periods
        )
        val monActiveNames = monCards.filter { it.isCurrentWeek }.map { it.course.name }.toSet()
        assertTrue("自动控制原理" in monActiveNames)
        assertTrue("智能电气设计（校企）" in monActiveNames)
        val monInactive = monCards.filterNot { it.isCurrentWeek }
        assertTrue(monInactive.any { it.course.name == "机器人驱动技术技能训练（校企）" && it.course.startPeriod == 9 && it.course.endPeriod == 12 })

        // Tuesday Week 12: non-period-aligned exact time (20:00-21:30) fractional placement
        val tueCards = GridLayoutHelper.computeDayPlacements(
            dayCourses = result.courses.filter { it.dayOfWeek == 2 },
            week = 12,
            showNonCurrentWeek = true,
            periods = periods
        )
        val techEng = tueCards.find { it.course.name == "科技英语" }
        assertNotNull(techEng)
        assertTrue(techEng!!.isCurrentWeek)
        assertEquals("ZL-312", techEng.course.location)
        assertEquals("20:00", techEng.course.exactStartTime)
        assertEquals("21:30", techEng.course.exactEndTime)
        assertTrue("Expected topSlot near 9.89, got ${techEng.topSlot}", techEng.topSlot in 9.5f..10.1f)
        assertTrue("Expected bottomSlot near 11.33, got ${techEng.bottomSlot}", techEng.bottomSlot in 11.1f..12.0f)

        // Thursday Week 12: active P5-8 takes priority over non-current P5-8
        val thuCards = GridLayoutHelper.computeDayPlacements(
            dayCourses = result.courses.filter { it.dayOfWeek == 4 },
            week = 12,
            showNonCurrentWeek = true,
            periods = periods
        )
        val thuP5 = thuCards.find { it.course.startPeriod == 5 }
        assertNotNull(thuP5)
        assertEquals("工业机器人与PLC控制", thuP5!!.course.name)
        assertTrue(thuP5.isCurrentWeek)
        assertEquals("校区二实验楼411", thuP5.course.location)

        // Round-trip export -> parse preserves all courses
        val exported = IcsExporter.export(TimetableState(config = config, courses = result.courses))
        val reParsed = IcsParser.parse(exported)
        assertEquals(result.distinctCourseCount, reParsed.distinctCourseCount)
        assertFalse(reParsed.courses.isEmpty())
    }
}
