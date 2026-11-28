package com.course.schedule.ui

import com.course.schedule.model.CourseItem
import com.course.schedule.model.PeriodSlot
import java.time.Duration
import java.time.LocalTime

data class PlacedCourseCard(
    val course: CourseItem,
    val isCurrentWeek: Boolean,
    val topSlot: Float,    // 0-based fractional period coordinate
    val bottomSlot: Float, // 0-based fractional period coordinate
    val subColumn: Int = 0,
    val subColumnCount: Int = 1
)

object GridLayoutHelper {

    fun computeDayPlacements(
        dayCourses: List<CourseItem>,
        week: Int,
        showNonCurrentWeek: Boolean,
        periods: List<PeriodSlot>
    ): List<PlacedCourseCard> {
        val active = dayCourses.filter { it.isInWeek(week) }
        val activeCards = active.map { c ->
            val (top, bottom) = resolveSlotSpan(c, periods)
            PlacedCourseCard(c, isCurrentWeek = true, topSlot = top, bottomSlot = bottom)
        }

        // Layout overlapping active courses side-by-side if any exist
        val positionedActive = assignSubColumns(activeCards)

        if (!showNonCurrentWeek) return positionedActive

        // Non-current-week courses: prefer upcoming weeks closest to current week, then most recently ended
        val inactiveSorted = dayCourses
            .filterNot { it.isInWeek(week) }
            .sortedWith(
                compareBy<CourseItem>(
                    { item -> if (item.weeks.any { it > week }) 0 else 1 },
                    { item ->
                        val nextUp = item.weeks.filter { it > week }.minOrNull()
                        if (nextUp != null) nextUp - week
                        else week - (item.weeks.filter { it < week }.maxOrNull() ?: 0)
                    },
                    { it.startPeriod }
                )
            )

        val acceptedInactive = mutableListOf<PlacedCourseCard>()
        for (item in inactiveSorted) {
            val (top, bottom) = resolveSlotSpan(item, periods)
            val collidesActive = positionedActive.any { overlaps(it.topSlot, it.bottomSlot, top, bottom) }
            if (collidesActive) continue
            val collidesInactive = acceptedInactive.any { overlaps(it.topSlot, it.bottomSlot, top, bottom) }
            if (collidesInactive) continue
            acceptedInactive += PlacedCourseCard(item, isCurrentWeek = false, topSlot = top, bottomSlot = bottom)
        }

        return acceptedInactive + positionedActive
    }

    fun resolveSlotSpan(course: CourseItem, periods: List<PeriodSlot>): Pair<Float, Float> {
        val exactStart = course.exactStartTime?.let {
            runCatching { LocalTime.parse(it, PeriodSlot.TIME_FMT) }.getOrNull()
        }
        val exactEnd = course.exactEndTime?.let {
            runCatching { LocalTime.parse(it, PeriodSlot.TIME_FMT) }.getOrNull()
        }
        if (exactStart != null && exactEnd != null && periods.isNotEmpty()) {
            val top = timeToSlot(exactStart, periods)
            val bottom = maxOf(top + 0.85f, timeToSlot(exactEnd, periods))
            return top to bottom
        }
        val top = (course.startPeriod - 1).coerceAtLeast(0).toFloat()
        val bottom = course.endPeriod.coerceAtLeast(course.startPeriod).toFloat()
        return top to bottom
    }

    private fun timeToSlot(time: LocalTime, periods: List<PeriodSlot>): Float {
        // Use monotonic periods (e.g. periods 1..12 where times strictly advance) for smooth interpolation
        val monotonic = mutableListOf<PeriodSlot>()
        for (p in periods) {
            if (monotonic.isEmpty() || !p.startTime.isBefore(monotonic.last().startTime)) {
                monotonic += p
            }
        }
        if (monotonic.isEmpty()) return 0f

        if (!time.isAfter(monotonic.first().startTime)) {
            return (monotonic.first().index - 1).toFloat()
        }
        for (i in monotonic.indices) {
            val slot = monotonic[i]
            val slotStart = (slot.index - 1).toFloat()
            if (!time.isBefore(slot.startTime) && !time.isAfter(slot.endTime)) {
                val totalMin = Duration.between(slot.startTime, slot.endTime).toMinutes().coerceAtLeast(1)
                val offsetMin = Duration.between(slot.startTime, time).toMinutes()
                return slotStart + (offsetMin.toFloat() / totalMin.toFloat())
            }
            if (i + 1 < monotonic.size) {
                val next = monotonic[i + 1]
                if (time.isAfter(slot.endTime) && time.isBefore(next.startTime)) {
                    // In break between slot and next -> snap cleanly to boundary
                    return slot.index.toFloat()
                }
            }
        }
        return monotonic.last().index.toFloat()
    }

    private fun overlaps(aTop: Float, aBottom: Float, bTop: Float, bBottom: Float): Boolean {
        return aTop < bBottom - 0.05f && bTop < aBottom - 0.05f
    }

    private fun assignSubColumns(cards: List<PlacedCourseCard>): List<PlacedCourseCard> {
        if (cards.size <= 1) return cards
        val sorted = cards.sortedBy { it.topSlot }
        val result = mutableListOf<PlacedCourseCard>()
        var group = mutableListOf<PlacedCourseCard>()
        var groupEnd = -1f

        fun flushGroup() {
            if (group.isEmpty()) return
            if (group.size == 1) {
                result += group[0]
            } else {
                val colEnds = mutableListOf<Float>()
                val assigned = mutableListOf<Pair<PlacedCourseCard, Int>>()
                for (c in group) {
                    val colIdx = colEnds.indexOfFirst { it <= c.topSlot + 0.05f }
                    if (colIdx >= 0) {
                        colEnds[colIdx] = c.bottomSlot
                        assigned += c to colIdx
                    } else {
                        colEnds += c.bottomSlot
                        assigned += c to (colEnds.size - 1)
                    }
                }
                val totalCols = colEnds.size
                for ((c, col) in assigned) {
                    result += c.copy(subColumn = col, subColumnCount = totalCols)
                }
            }
            group = mutableListOf()
            groupEnd = -1f
        }

        for (c in sorted) {
            if (group.isEmpty() || c.topSlot < groupEnd - 0.05f) {
                group += c
                groupEnd = maxOf(groupEnd, c.bottomSlot)
            } else {
                flushGroup()
                group += c
                groupEnd = c.bottomSlot
            }
        }
        flushGroup()
        return result
    }
}
