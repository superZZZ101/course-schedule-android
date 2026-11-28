package com.course.schedule.ics

import com.course.schedule.model.CourseItem
import com.course.schedule.model.CoursePalette
import com.course.schedule.model.PeriodSlot
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.UUID

data class IcsImportResult(
    val courses: List<CourseItem>,
    val semesterStartMonday: LocalDate,
    val suggestedTotalWeeks: Int,
    val parsedEventCount: Int,
    val distinctCourseCount: Int
)

object IcsParser {
    private val DEFAULT_ZONE: ZoneId = ZoneId.of("Asia/Shanghai")
    private val PERIOD_REGEX = Regex("""第\s*(\d+)\s*(?:[-~～到至]\s*(\d+)\s*)?节""")
    private val COMPACT_DATE = DateTimeFormatter.ofPattern("yyyyMMdd")
    private val COMPACT_DATETIME = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")

    private data class IcsProp(
        val name: String,
        val params: Map<String, String>,
        val value: String
    )

    private data class RawEvent(
        val uid: String,
        val summary: String,
        val start: LocalDateTime,
        val end: LocalDateTime,
        val zone: ZoneId,
        val rrule: Map<String, String>,
        val exDates: Set<LocalDate>,
        val rDates: List<LocalDate>,
        val location: String,
        val description: String
    )

    fun parse(
        icsContent: String,
        periods: List<PeriodSlot> = PeriodSlot.defaultPeriods(),
        existingColors: Map<String, Long> = emptyMap(),
        fallbackZone: ZoneId = DEFAULT_ZONE
    ): IcsImportResult {
        val unfoldedLines = unfoldLines(icsContent)
        var calendarZone = fallbackZone
        val rawEvents = mutableListOf<RawEvent>()

        var inEvent = false
        var inAlarm = false
        var inTimezone = false
        val currentProps = mutableListOf<IcsProp>()

        for (line in unfoldedLines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue

            when (trimmed.uppercase()) {
                "BEGIN:VTIMEZONE" -> inTimezone = true
                "END:VTIMEZONE" -> inTimezone = false
                "BEGIN:VEVENT" -> {
                    inEvent = true
                    inAlarm = false
                    currentProps.clear()
                }
                "END:VEVENT" -> {
                    if (inEvent) {
                        buildRawEvent(currentProps, calendarZone)?.let { rawEvents += it }
                    }
                    inEvent = false
                    inAlarm = false
                    currentProps.clear()
                }
                "BEGIN:VALARM" -> if (inEvent) inAlarm = true
                "END:VALARM" -> if (inEvent) inAlarm = false
                else -> {
                    val prop = parsePropertyLine(line) ?: continue
                    if (inTimezone && prop.name == "TZID") {
                        parseZoneId(prop.value)?.let { calendarZone = it }
                    } else if (inEvent && !inAlarm) {
                        currentProps += prop
                    }
                }
            }
        }

        if (rawEvents.isEmpty()) {
            throw IllegalArgumentException("未在 .ics 文件中找到任何课程事件 (VEVENT)")
        }

        // Expand all occurrences to compute exact earliest date & week numbers
        val expanded = rawEvents.map { ev ->
            ev to expandOccurrences(ev)
        }.filter { it.second.isNotEmpty() }

        if (expanded.isEmpty()) {
            throw IllegalArgumentException("无法从 .ics 事件中解析出有效的上课日期")
        }

        val earliestDate = expanded.minOf { (_, dates) -> dates.min() }
        val semesterStartMonday = earliestDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

        // Assign stable harmonious colors per distinct course name
        val colorMap = LinkedHashMap<String, Long>(existingColors)
        var nextColorIdx = colorMap.size

        var maxWeek = 20
        val courses = mutableListOf<CourseItem>()

        for ((ev, occurrenceDates) in expanded) {
            val color = colorMap.getOrPut(ev.summary) {
                CoursePalette.colorForIndex(nextColorIdx++)
            }

            // Group occurrences by dayOfWeek (handles RRULEs with multiple BYDAY entries cleanly)
            val datesByDay = occurrenceDates.groupBy { it.dayOfWeek.value }
            for ((dayOfWeek, dayDates) in datesByDay) {
                val weeks = dayDates.map { d ->
                    (ChronoUnit.DAYS.between(semesterStartMonday, d) / 7L).toInt() + 1
                }.filter { it >= 1 }.toSet()

                if (weeks.isEmpty()) continue
                maxWeek = maxOf(maxWeek, weeks.max())

                val (cleanLocation, teacher, note) = extractLocationAndTeacher(ev.location, ev.description)
                val timeMapping = mapEventTimesToPeriods(
                    startTime = ev.start.toLocalTime(),
                    endTime = ev.end.toLocalTime(),
                    description = ev.description,
                    periods = periods
                )

                courses += CourseItem(
                    id = UUID.randomUUID().toString(),
                    name = ev.summary,
                    location = cleanLocation,
                    teacher = teacher,
                    dayOfWeek = dayOfWeek,
                    startPeriod = timeMapping.startPeriod,
                    endPeriod = timeMapping.endPeriod,
                    exactStartTime = timeMapping.exactStartTime,
                    exactEndTime = timeMapping.exactEndTime,
                    weeks = weeks,
                    colorHex = color,
                    note = note
                )
            }
        }

        val mergedCourses = mergeIdenticalSlots(courses)
        val distinctNames = mergedCourses.map { it.name }.toSet().size

        return IcsImportResult(
            courses = mergedCourses,
            semesterStartMonday = semesterStartMonday,
            suggestedTotalWeeks = maxOf(20, maxWeek),
            parsedEventCount = rawEvents.size,
            distinctCourseCount = distinctNames
        )
    }

    private fun mergeIdenticalSlots(courses: List<CourseItem>): List<CourseItem> {
        data class SlotKey(
            val name: String,
            val location: String,
            val teacher: String,
            val dayOfWeek: Int,
            val startPeriod: Int,
            val endPeriod: Int,
            val exactStartTime: String?,
            val exactEndTime: String?
        )

        val grouped = LinkedHashMap<SlotKey, MutableList<CourseItem>>()
        for (c in courses) {
            val key = SlotKey(
                c.name, c.location, c.teacher, c.dayOfWeek,
                c.startPeriod, c.endPeriod, c.exactStartTime, c.exactEndTime
            )
            grouped.getOrPut(key) { mutableListOf() }.add(c)
        }
        return grouped.values.map { list ->
            if (list.size == 1) list.first()
            else list.first().copy(weeks = list.flatMap { it.weeks }.toSet())
        }
    }

    private data class TimeMapping(
        val startPeriod: Int,
        val endPeriod: Int,
        val exactStartTime: String?,
        val exactEndTime: String?
    )

    private fun mapEventTimesToPeriods(
        startTime: LocalTime,
        endTime: LocalTime,
        description: String,
        periods: List<PeriodSlot>
    ): TimeMapping {
        // 1. Prefer explicit "第X - Y节" in DESCRIPTION (standard WakeUp / Chinese campus format)
        val match = PERIOD_REGEX.find(description)
        if (match != null) {
            val s = match.groupValues[1].toIntOrNull()
            val e = match.groupValues[2].toIntOrNull() ?: s
            if (s != null && e != null && s >= 1 && e >= s) {
                val maxP = periods.maxOfOrNull { it.index } ?: 14
                return TimeMapping(
                    startPeriod = s.coerceIn(1, maxP),
                    endPeriod = e.coerceIn(1, maxP),
                    exactStartTime = null,
                    exactEndTime = null
                )
            }
        }

        // 2. Check if startTime & endTime closely match standard period boundaries (within 5 min)
        val matchedStart = periods.minByOrNull { kotlin.math.abs(Duration.between(it.startTime, startTime).toMinutes()) }
        val matchedEnd = periods.minByOrNull { kotlin.math.abs(Duration.between(it.endTime, endTime).toMinutes()) }
        if (matchedStart != null && matchedEnd != null && matchedStart.index <= matchedEnd.index) {
            val startDiff = kotlin.math.abs(Duration.between(matchedStart.startTime, startTime).toMinutes())
            val endDiff = kotlin.math.abs(Duration.between(matchedEnd.endTime, endTime).toMinutes())
            if (startDiff <= 5 && endDiff <= 5) {
                return TimeMapping(
                    startPeriod = matchedStart.index,
                    endPeriod = matchedEnd.index,
                    exactStartTime = null,
                    exactEndTime = null
                )
            }
        }

        // 3. Non-aligned custom time (e.g. 20:00 - 21:30): preserve exact times AND compute covering period indices
        val startIdx = periods.lastOrNull { !it.startTime.isAfter(startTime) }?.index ?: 1
        val endIdx = periods.firstOrNull { !it.endTime.isBefore(endTime) }?.index
            ?: periods.lastOrNull()?.index ?: startIdx
        val safeEnd = maxOf(startIdx, endIdx)
        return TimeMapping(
            startPeriod = startIdx,
            endPeriod = safeEnd,
            exactStartTime = startTime.format(PeriodSlot.TIME_FMT),
            exactEndTime = endTime.format(PeriodSlot.TIME_FMT)
        )
    }

    private fun extractLocationAndTeacher(
        rawLocation: String,
        rawDescription: String
    ): Triple<String, String, String> {
        val descLines = rawDescription
            .replace("\r\n", "\n")
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val nonPeriodLines = descLines.filterNot { PERIOD_REGEX.matches(it) }
        val locTrim = rawLocation.trim()

        var location = locTrim
        var teacher = ""
        val extraNotes = mutableListOf<String>()

        if (nonPeriodLines.size >= 2) {
            // WakeUp pattern: line 0 = room (e.g. "ZL-302"), line 1 = teacher (e.g. "李占友")
            val candidateRoom = nonPeriodLines[0]
            val candidateTeacher = nonPeriodLines[1]
            if (locTrim.isEmpty() || locTrim.startsWith(candidateRoom)) {
                location = candidateRoom
                teacher = candidateTeacher
                if (nonPeriodLines.size > 2) {
                    extraNotes += nonPeriodLines.drop(2)
                }
            } else {
                extraNotes += nonPeriodLines
            }
        } else if (nonPeriodLines.size == 1) {
            val single = nonPeriodLines[0]
            if (locTrim.isEmpty()) {
                location = single
            } else if (locTrim != single && !locTrim.contains(single)) {
                teacher = single
            }
        } else if (locTrim.contains(" ")) {
            // Heuristic fallback if LOCATION is "ZL-302 李占友" with empty description
            val firstSpace = locTrim.indexOf(' ')
            if (firstSpace > 0) {
                location = locTrim.substring(0, firstSpace).trim()
                teacher = locTrim.substring(firstSpace + 1).trim()
            }
        }

        return Triple(location, teacher, extraNotes.joinToString("\n"))
    }

    private fun expandOccurrences(ev: RawEvent): List<LocalDate> {
        val startDate = ev.start.toLocalDate()
        val result = linkedSetOf<LocalDate>()

        if (ev.rrule.isEmpty()) {
            if (startDate !in ev.exDates) result += startDate
        } else {
            val freq = ev.rrule["FREQ"]?.uppercase() ?: "WEEKLY"
            val interval = ev.rrule["INTERVAL"]?.toIntOrNull()?.coerceAtLeast(1) ?: 1
            val countLimit = ev.rrule["COUNT"]?.toIntOrNull()
            val untilDateTime = ev.rrule["UNTIL"]?.let { parseUntil(it, ev.zone) }
            val byDays = ev.rrule["BYDAY"]
                ?.split(",")
                ?.mapNotNull { parseIcsDayOfWeek(it.trim()) }
                ?.takeIf { it.isNotEmpty() }

            val maxOccurrences = minOf(countLimit ?: 200, 365)
            val hardEndDate = untilDateTime?.toLocalDate() ?: startDate.plusYears(1)

            when (freq) {
                "WEEKLY" -> {
                    val targetDays = byDays ?: listOf(startDate.dayOfWeek)
                    var weekStart = startDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    var produced = 0
                    var guard = 0
                    while (produced < maxOccurrences && guard < 120) {
                        guard++
                        val sortedDays = targetDays.sortedBy { it.value }
                        var anyBeforeEnd = false
                        for (dow in sortedDays) {
                            val candidate = weekStart.with(dow)
                            if (candidate.isBefore(startDate)) continue
                            val candidateDateTime = LocalDateTime.of(candidate, ev.start.toLocalTime())
                            if (untilDateTime != null && candidateDateTime.isAfter(untilDateTime)) {
                                continue
                            }
                            if (candidate.isAfter(hardEndDate)) {
                                continue
                            }
                            anyBeforeEnd = true
                            if (candidate !in ev.exDates) {
                                result += candidate
                            }
                            produced++
                            if (produced >= maxOccurrences) break
                        }
                        if (!anyBeforeEnd && weekStart.isAfter(hardEndDate)) break
                        weekStart = weekStart.plusWeeks(interval.toLong())
                        if (weekStart.isAfter(hardEndDate.plusDays(7))) break
                    }
                }
                "DAILY" -> {
                    var current = startDate
                    var produced = 0
                    while (produced < maxOccurrences && !current.isAfter(hardEndDate)) {
                        val candidateDateTime = LocalDateTime.of(current, ev.start.toLocalTime())
                        if (untilDateTime != null && candidateDateTime.isAfter(untilDateTime)) break
                        if (current !in ev.exDates) result += current
                        produced++
                        current = current.plusDays(interval.toLong())
                    }
                }
                else -> {
                    if (startDate !in ev.exDates) result += startDate
                }
            }
        }

        for (rd in ev.rDates) {
            if (rd !in ev.exDates) result += rd
        }
        return result.sorted()
    }

    private fun buildRawEvent(props: List<IcsProp>, calendarZone: ZoneId): RawEvent? {
        val summary = unescapeIcsText(props.firstOrNull { it.name == "SUMMARY" }?.value ?: "").trim()
        if (summary.isEmpty()) return null

        val dtStartProp = props.firstOrNull { it.name == "DTSTART" } ?: return null
        val (startDt, zone) = parseDateTimeProp(dtStartProp, calendarZone) ?: return null

        val dtEndProp = props.firstOrNull { it.name == "DTEND" }
        val endDt = if (dtEndProp != null) {
            parseDateTimeProp(dtEndProp, zone)?.first ?: startDt.plusMinutes(90)
        } else {
            val durProp = props.firstOrNull { it.name == "DURATION" }
            val duration = durProp?.value?.let { parseIsoDuration(it) } ?: Duration.ofMinutes(90)
            startDt.plus(duration)
        }

        val uid = props.firstOrNull { it.name == "UID" }?.value ?: UUID.randomUUID().toString()
        val location = unescapeIcsText(props.firstOrNull { it.name == "LOCATION" }?.value ?: "")
        val description = unescapeIcsText(props.firstOrNull { it.name == "DESCRIPTION" }?.value ?: "")

        val rruleMap = mutableMapOf<String, String>()
        props.firstOrNull { it.name == "RRULE" }?.value?.split(";")?.forEach { part ->
            val idx = part.indexOf('=')
            if (idx > 0) {
                rruleMap[part.substring(0, idx).trim().uppercase()] = part.substring(idx + 1).trim()
            }
        }

        val exDates = mutableSetOf<LocalDate>()
        props.filter { it.name == "EXDATE" }.forEach { p ->
            p.value.split(",").forEach { token ->
                parseDateTimeValue(token.trim(), p.params["TZID"], zone)?.first?.toLocalDate()?.let {
                    exDates += it
                }
            }
        }

        val rDates = mutableListOf<LocalDate>()
        props.filter { it.name == "RDATE" }.forEach { p ->
            p.value.split(",").forEach { token ->
                parseDateTimeValue(token.trim(), p.params["TZID"], zone)?.first?.toLocalDate()?.let {
                    rDates += it
                }
            }
        }

        return RawEvent(
            uid = uid,
            summary = summary,
            start = startDt,
            end = if (endDt.isAfter(startDt)) endDt else startDt.plusMinutes(45),
            zone = zone,
            rrule = rruleMap,
            exDates = exDates,
            rDates = rDates,
            location = location,
            description = description
        )
    }

    private fun parseDateTimeProp(prop: IcsProp, defaultZone: ZoneId): Pair<LocalDateTime, ZoneId>? {
        return parseDateTimeValue(prop.value.trim(), prop.params["TZID"], defaultZone)
    }

    private fun parseDateTimeValue(
        raw: String,
        tzidParam: String?,
        defaultZone: ZoneId
    ): Pair<LocalDateTime, ZoneId>? {
        if (raw.isEmpty()) return null
        val targetZone = tzidParam?.let { parseZoneId(it) } ?: defaultZone

        return runCatching {
            when {
                raw.endsWith("Z", ignoreCase = true) -> {
                    val clean = raw.dropLast(1)
                    val utcLdt = LocalDateTime.parse(clean, COMPACT_DATETIME)
                    val instant = utcLdt.atZone(ZoneId.of("UTC")).toInstant()
                    instant.atZone(defaultZone).toLocalDateTime() to defaultZone
                }
                raw.length == 8 && raw.all { it.isDigit() } -> {
                    val date = LocalDate.parse(raw, COMPACT_DATE)
                    date.atTime(8, 0) to targetZone
                }
                raw.contains("T") -> {
                    val clean = raw.substring(0, minOf(15, raw.length))
                    val ldt = LocalDateTime.parse(clean, COMPACT_DATETIME)
                    if (tzidParam != null && targetZone != defaultZone) {
                        val converted = ZonedDateTime.of(ldt, targetZone)
                            .withZoneSameInstant(defaultZone)
                            .toLocalDateTime()
                        converted to defaultZone
                    } else {
                        ldt to targetZone
                    }
                }
                else -> null
            }
        }.getOrNull()
    }

    private fun parseUntil(raw: String, targetZone: ZoneId): LocalDateTime? {
        return parseDateTimeValue(raw.trim(), null, targetZone)?.first
            ?: runCatching {
                if (raw.length == 8 && raw.all { it.isDigit() }) {
                    LocalDate.parse(raw, COMPACT_DATE).atTime(23, 59, 59)
                } else null
            }.getOrNull()
    }

    private fun parseIsoDuration(raw: String): Duration? {
        return runCatching { Duration.parse(raw.trim()) }.getOrNull()
    }

    private fun parseZoneId(tzid: String): ZoneId? {
        val cleaned = tzid.trim().removeSurrounding("\"")
        return runCatching { ZoneId.of(cleaned) }.getOrNull()
    }

    private fun parseIcsDayOfWeek(code: String): DayOfWeek? {
        val suffix = code.takeLast(2).uppercase()
        return when (suffix) {
            "MO" -> DayOfWeek.MONDAY
            "TU" -> DayOfWeek.TUESDAY
            "WE" -> DayOfWeek.WEDNESDAY
            "TH" -> DayOfWeek.THURSDAY
            "FR" -> DayOfWeek.FRIDAY
            "SA" -> DayOfWeek.SATURDAY
            "SU" -> DayOfWeek.SUNDAY
            else -> null
        }
    }

    private fun unfoldLines(content: String): List<String> {
        val normalized = content
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace("\r", "\n")
        val rawLines = normalized.split("\n")
        val unfolded = mutableListOf<String>()
        for (line in rawLines) {
            if ((line.startsWith(" ") || line.startsWith("\t")) && unfolded.isNotEmpty()) {
                unfolded[unfolded.lastIndex] = unfolded.last() + line.substring(1)
            } else {
                unfolded += line
            }
        }
        return unfolded
    }

    private fun parsePropertyLine(line: String): IcsProp? {
        // Split on first ':' outside quotes
        var inQuotes = false
        var colonIdx = -1
        for (i in line.indices) {
            val ch = line[i]
            if (ch == '"') inQuotes = !inQuotes
            else if (ch == ':' && !inQuotes) {
                colonIdx = i
                break
            }
        }
        if (colonIdx <= 0) return null
        val left = line.substring(0, colonIdx)
        val value = line.substring(colonIdx + 1)

        val segments = left.split(";")
        val propName = segments[0].trim().uppercase()
        val params = mutableMapOf<String, String>()
        for (i in 1 until segments.size) {
            val seg = segments[i]
            val eq = seg.indexOf('=')
            if (eq > 0) {
                params[seg.substring(0, eq).trim().uppercase()] =
                    seg.substring(eq + 1).trim().removeSurrounding("\"")
            }
        }
        return IcsProp(propName, params, value)
    }

    private fun unescapeIcsText(text: String): String {
        val sb = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (ch == '\\' && i + 1 < text.length) {
                when (val next = text[i + 1]) {
                    'n', 'N' -> sb.append('\n')
                    ',' -> sb.append(',')
                    ';' -> sb.append(';')
                    '\\' -> sb.append('\\')
                    else -> {
                        sb.append(ch)
                        sb.append(next)
                    }
                }
                i += 2
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }
}
