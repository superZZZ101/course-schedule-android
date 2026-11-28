package com.course.schedule.web

import com.course.schedule.ics.IcsImportResult
import com.course.schedule.model.CourseItem
import com.course.schedule.model.CoursePalette
import com.course.schedule.model.PeriodSlot
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters
import java.util.UUID

/**
 * Parses timetable JSON responses from Northeast Petroleum University (jwcwx.nepu.edu.cn)
 * teaching service platform (entss_app):
 *  - POST /dev-api/appapi/Studentkb/data  (flat full-semester kbList)
 *  - POST /dev-api/appapi/Studentkb/index (7-day grouped JSON-string kbList + stillWeek/rq/maxzc)
 *  - Or combined bridge payload: { "dataResp": {...}, "indexResp": {...}, "sourceUrl": "..." }
 */
object NepuWebParser {

    const val DEFAULT_TIMETABLE_URL = "http://jwcwx.nepu.edu.cn/#/appTimetable"
    const val NEPU_HOST = "jwcwx.nepu.edu.cn"

    private data class RawOccurrence(
        val name: String,
        val location: String,
        val teacher: String,
        val dayOfWeek: Int,
        val startPeriod: Int,
        val endPeriod: Int,
        val exactStartTime: String?,
        val exactEndTime: String?,
        val weeks: Set<Int>,
        val sampleDate: LocalDate?,
        val note: String
    )

    fun parseCombinedPayload(
        rawJson: String,
        periods: List<PeriodSlot> = PeriodSlot.defaultPeriods(),
        existingColors: Map<String, Long> = emptyMap()
    ): IcsImportResult {
        val root = JSONObject(rawJson)

        val dataResp = root.optJSONObject("dataResp")
        val indexResp = root.optJSONObject("indexResp")

        // Support passing either a combined envelope OR a direct single API response
        val resolvedDataResp = when {
            dataResp != null -> dataResp
            root.opt("kbList") is JSONArray -> root
            else -> null
        }
        val resolvedIndexResp = when {
            indexResp != null -> indexResp
            root.opt("kbList") is String -> root
            else -> null
        }

        val occurrences = mutableListOf<RawOccurrence>()
        var rawRecordCount = 0

        // Prefer Studentkb/data (contains every single occurrence across the entire semester)
        if (resolvedDataResp != null && isSuccessCode(resolvedDataResp)) {
            val arr = resolvedDataResp.optJSONArray("kbList")
            if (arr != null && arr.length() > 0) {
                rawRecordCount = arr.length()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    parseOccurrenceObject(obj, periods)?.let { occurrences += it }
                }
            }
        }

        // Fallback to Studentkb/index if Studentkb/data returned empty or unavailable
        if (occurrences.isEmpty() && resolvedIndexResp != null && isSuccessCode(resolvedIndexResp)) {
            val kbListRaw = resolvedIndexResp.opt("kbList")
            val dayArray = when (kbListRaw) {
                is String -> runCatching { JSONArray(kbListRaw) }.getOrNull()
                is JSONArray -> kbListRaw
                else -> null
            }
            if (dayArray != null) {
                val extracted = extractFromIndexDayArray(dayArray, periods)
                rawRecordCount = extracted.size
                occurrences += extracted
            }
        }

        if (occurrences.isEmpty()) {
            val apiMsg = resolvedDataResp?.optString("msg").takeUnless { it.isNullOrBlank() }
                ?: resolvedIndexResp?.optString("msg").takeUnless { it.isNullOrBlank() }
            if (!apiMsg.isNullOrBlank()) {
                throw IllegalArgumentException("教务接口返回：$apiMsg")
            }
            throw IllegalArgumentException("未读取到课表数据，请确认已成功登录教务系统并进入课表页面")
        }

        val semesterStartMonday = inferSemesterStartMonday(resolvedIndexResp, occurrences)
        val maxZcFromApi = resolvedIndexResp?.optInt("maxzc", 0) ?: 0

        // Merge occurrences across weeks into CourseItem slots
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

        val grouped = LinkedHashMap<SlotKey, MutableList<RawOccurrence>>()
        for (occ in occurrences) {
            val key = SlotKey(
                name = occ.name,
                location = occ.location,
                teacher = occ.teacher,
                dayOfWeek = occ.dayOfWeek,
                startPeriod = occ.startPeriod,
                endPeriod = occ.endPeriod,
                exactStartTime = occ.exactStartTime,
                exactEndTime = occ.exactEndTime
            )
            grouped.getOrPut(key) { mutableListOf() }.add(occ)
        }

        val colorMap = LinkedHashMap<String, Long>(existingColors)
        var nextColorIdx = colorMap.size
        var maxWeek = maxOf(20, maxZcFromApi)

        val courses = grouped.entries.map { (key, list) ->
            val weeks = list.flatMap { it.weeks }.filter { it >= 1 }.toSet().ifEmpty { setOf(1) }
            maxWeek = maxOf(maxWeek, weeks.max())
            val color = colorMap.getOrPut(key.name) {
                CoursePalette.colorForIndex(nextColorIdx++)
            }
            val mergedNote = list
                .flatMap { it.note.split("\n") }
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .joinToString("\n")
            CourseItem(
                id = UUID.randomUUID().toString(),
                name = key.name,
                location = key.location,
                teacher = key.teacher,
                dayOfWeek = key.dayOfWeek,
                startPeriod = key.startPeriod,
                endPeriod = key.endPeriod,
                exactStartTime = key.exactStartTime,
                exactEndTime = key.exactEndTime,
                weeks = weeks,
                colorHex = color,
                note = mergedNote
            )
        }

        val distinctCourseCount = courses.map { it.name }.toSet().size
        return IcsImportResult(
            courses = courses,
            semesterStartMonday = semesterStartMonday,
            suggestedTotalWeeks = maxWeek,
            parsedEventCount = rawRecordCount.coerceAtLeast(courses.size),
            distinctCourseCount = distinctCourseCount
        )
    }

    private fun extractFromIndexDayArray(
        dayArray: JSONArray,
        periods: List<PeriodSlot>
    ): List<RawOccurrence> {
        val result = mutableListOf<RawOccurrence>()
        val seenIds = mutableSetOf<String>()
        for (dIdx in 0 until dayArray.length()) {
            val dayObj = dayArray.optJSONObject(dIdx) ?: continue
            val keys = dayObj.keys()
            while (keys.hasNext()) {
                val slotKey = keys.next()
                val slotArr = dayObj.optJSONArray(slotKey) ?: continue
                for (i in 0 until slotArr.length()) {
                    val obj = slotArr.optJSONObject(i) ?: continue
                    val dm = obj.optString("dm", "")
                    if (dm.isNotBlank() && !seenIds.add(dm)) continue
                    parseOccurrenceObject(obj, periods, fallbackDayOfWeek = dIdx + 1)?.let {
                        result += it
                    }
                }
            }
        }
        return result
    }

    private fun parseOccurrenceObject(
        obj: JSONObject,
        periods: List<PeriodSlot>,
        fallbackDayOfWeek: Int? = null
    ): RawOccurrence? {
        val name = obj.optString("kcmc", "").trim()
        if (name.isEmpty()) return null

        val dayOfWeek = obj.optString("xq", "").trim().toIntOrNull()
            ?: obj.optInt("xq", -1).takeIf { it in 1..7 }
            ?: fallbackDayOfWeek
            ?: return null
        if (dayOfWeek !in 1..7) return null

        val jcdm = obj.optString("jcdm", "").trim()
        val qssj = normalizeTime(obj.optString("qssj", ""))
        val jssj = normalizeTime(obj.optString("jssj", ""))

        val (startP, endP, exactStart, exactEnd) = resolvePeriodsAndExactTimes(jcdm, qssj, jssj, periods)

        val weeks = parseWeeksField(obj.opt("zc")?.toString() ?: "")
            .ifEmpty { parseWeeksField(obj.optString("zcs", "")) }
            .ifEmpty { setOf(1) }

        val dateStr = obj.optString("skrq", "").ifBlank { obj.optString("qsrq", "") }
        val sampleDate = parseLocalDate(dateStr)

        val room = obj.optString("jxcdmc", "").trim()
        val teacher = obj.optString("teaxms", "").trim()

        val noteParts = mutableListOf<String>()
        val jxbmc = obj.optString("jxbmc", "").trim()
        val jzwmc = obj.optString("jzwmc", "").trim()
        val szxqmc = obj.optString("szxqmc", "").trim()
        val sknrjj = obj.optString("sknrjj", "").trim()
        if (jzwmc.isNotEmpty() && !room.contains(jzwmc)) {
            val campus = if (szxqmc.isNotEmpty()) "[$szxqmc]" else ""
            noteParts += "教学楼：$jzwmc$campus"
        }
        if (jxbmc.isNotEmpty()) noteParts += "班级：$jxbmc"
        if (sknrjj.isNotEmpty()) noteParts += "内容：$sknrjj"

        return RawOccurrence(
            name = name,
            location = room,
            teacher = teacher,
            dayOfWeek = dayOfWeek,
            startPeriod = startP,
            endPeriod = endP,
            exactStartTime = exactStart,
            exactEndTime = exactEnd,
            weeks = weeks,
            sampleDate = sampleDate,
            note = noteParts.joinToString("\n")
        )
    }

    internal fun parseJcdm(jcdm: String): Pair<Int, Int>? {
        val trimmed = jcdm.trim()
        if (trimmed.isEmpty()) return null

        // Standard entss_app 2-digit concatenated format: "0102", "05060708", "09101112"
        if (trimmed.all { it.isDigit() } && trimmed.length >= 2 && trimmed.length % 2 == 0) {
            val nums = trimmed.chunked(2).mapNotNull { it.toIntOrNull() }.filter { it >= 1 }
            if (nums.isNotEmpty()) {
                return nums.min() to nums.max()
            }
        }

        // Single digit like "5"
        if (trimmed.all { it.isDigit() }) {
            val n = trimmed.toIntOrNull()
            if (n != null && n >= 1) return n to n
        }

        // Range or comma-separated format like "5-8", "05-06", "1,2,3"
        val nums = Regex("""\d+""").findAll(trimmed).mapNotNull { it.value.toIntOrNull() }.filter { it >= 1 }.toList()
        if (nums.isNotEmpty()) {
            return nums.min() to nums.max()
        }
        return null
    }

    internal fun parseWeeksField(raw: String): Set<Int> {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return emptySet()
        val result = mutableSetOf<Int>()
        for (segment in cleaned.split(",", "，", ";", "、")) {
            val part = segment.trim()
            if (part.isEmpty()) continue
            val isOdd = part.contains("单")
            val isEven = part.contains("双")
            val rangeMatch = Regex("""(\d+)\s*[-~～至到]\s*(\d+)""").find(part)
            if (rangeMatch != null) {
                val s = rangeMatch.groupValues[1].toIntOrNull() ?: continue
                val e = rangeMatch.groupValues[2].toIntOrNull() ?: continue
                for (w in minOf(s, e)..maxOf(s, e)) {
                    if (isOdd && w % 2 == 0) continue
                    if (isEven && w % 2 == 1) continue
                    if (w >= 1) result += w
                }
            } else {
                val single = Regex("""\d+""").find(part)?.value?.toIntOrNull()
                if (single != null && single >= 1) result += single
            }
        }
        return result
    }

    private data class PeriodResolution(
        val startPeriod: Int,
        val endPeriod: Int,
        val exactStart: String?,
        val exactEnd: String?
    )

    private fun resolvePeriodsAndExactTimes(
        jcdm: String,
        qssj: String?,
        jssj: String?,
        periods: List<PeriodSlot>
    ): PeriodResolution {
        val maxP = periods.maxOfOrNull { it.index } ?: 14
        val parsedJc = parseJcdm(jcdm)
        val startLocalTime = qssj?.let { runCatching { LocalTime.parse(it, PeriodSlot.TIME_FMT) }.getOrNull() }
        val endLocalTime = jssj?.let { runCatching { LocalTime.parse(it, PeriodSlot.TIME_FMT) }.getOrNull() }

        if (parsedJc != null) {
            val sp = parsedJc.first.coerceIn(1, maxP)
            val ep = parsedJc.second.coerceIn(sp, maxP)
            // Check if explicit clock times diverge significantly from standard period slots
            if (startLocalTime != null && endLocalTime != null) {
                val sSlot = periods.find { it.index == sp }
                val eSlot = periods.find { it.index == ep }
                val diverges = sSlot == null || eSlot == null ||
                    kotlin.math.abs(Duration.between(sSlot.startTime, startLocalTime).toMinutes()) > 10 ||
                    kotlin.math.abs(Duration.between(eSlot.endTime, endLocalTime).toMinutes()) > 10
                if (diverges) {
                    return PeriodResolution(sp, ep, qssj, jssj)
                }
            }
            return PeriodResolution(sp, ep, null, null)
        }

        if (startLocalTime != null && endLocalTime != null && periods.isNotEmpty()) {
            val sp = periods.lastOrNull { !it.startTime.isAfter(startLocalTime) }?.index ?: 1
            val ep = periods.firstOrNull { !it.endTime.isBefore(endLocalTime) }?.index
                ?: periods.last().index
            return PeriodResolution(sp, maxOf(sp, ep), qssj, jssj)
        }

        return PeriodResolution(1, 2, null, null)
    }

    private fun inferSemesterStartMonday(
        indexResp: JSONObject?,
        occurrences: List<RawOccurrence>
    ): LocalDate {
        // 1. Exact calculation from Studentkb/index: rq ("2026-11-28") & stillWeek (12)
        if (indexResp != null) {
            val rqDate = parseLocalDate(indexResp.optString("rq", ""))
            val stillWeek = indexResp.opt("stillWeek")?.toString()?.trim()?.toIntOrNull()
            if (rqDate != null && stillWeek != null && stillWeek in 1..40) {
                val rqMonday = rqDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                return rqMonday.minusWeeks((stillWeek - 1).toLong())
            }
        }

        // 2. Exact calculation from any occurrence that has both a concrete date (skrq/qsrq) and single week number
        val anchored = occurrences.firstOrNull { it.sampleDate != null && it.weeks.size == 1 }
        if (anchored != null) {
            val monday = anchored.sampleDate!!.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            return monday.minusWeeks((anchored.weeks.first() - 1).toLong())
        }

        // 3. Earliest occurrence date's Monday
        val earliest = occurrences.mapNotNull { it.sampleDate }.minOrNull()
        if (earliest != null) {
            return earliest.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        }

        return LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }

    private fun isSuccessCode(obj: JSONObject): Boolean {
        val codeStr = obj.opt("code")?.toString()?.trim() ?: return true
        return codeStr == "200" || codeStr == "0"
    }

    private fun normalizeTime(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val m = Regex("""(\d{1,2}):(\d{2})""").find(trimmed) ?: return null
        val h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2].toIntOrNull() ?: return null
        if (h !in 0..23 || min !in 0..59) return null
        return "%02d:%02d".format(h, min)
    }

    private fun parseLocalDate(raw: String): LocalDate? {
        val cleaned = raw.trim().take(10)
        if (cleaned.length < 8) return null
        return runCatching {
            LocalDate.parse(cleaned.replace('/', '-'))
        }.getOrNull()
    }
}
