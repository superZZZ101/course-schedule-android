package com.course.schedule.data

import android.content.Context
import com.course.schedule.model.CourseItem
import com.course.schedule.model.PeriodSlot
import com.course.schedule.model.TimetableConfig
import com.course.schedule.model.TimetableState
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

class TimetableRepository(private val context: Context) {
    private val storageFile: File
        get() = File(context.filesDir, "timetable_v1.json")

    fun load(): TimetableState {
        val file = storageFile
        if (!file.exists()) return TimetableState()
        return runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val cfgObj = root.optJSONObject("config")
            val periods = mutableListOf<PeriodSlot>()
            val periodsArr = cfgObj?.optJSONArray("periods")
            if (periodsArr != null && periodsArr.length() > 0) {
                for (i in 0 until periodsArr.length()) {
                    val p = periodsArr.getJSONObject(i)
                    periods += PeriodSlot(
                        index = p.getInt("index"),
                        startTime = LocalTime.parse(p.getString("startTime"), PeriodSlot.TIME_FMT),
                        endTime = LocalTime.parse(p.getString("endTime"), PeriodSlot.TIME_FMT)
                    )
                }
            }
            val config = TimetableConfig(
                title = cfgObj?.optString("title", "我的课表") ?: "我的课表",
                semesterStartMonday = cfgObj?.optString("semesterStartMonday")
                    ?.takeIf { it.isNotBlank() }
                    ?.let { LocalDate.parse(it) }
                    ?: TimetableConfig().semesterStartMonday,
                totalWeeks = cfgObj?.optInt("totalWeeks", 20) ?: 20,
                showNonCurrentWeek = cfgObj?.optBoolean("showNonCurrentWeek", true) ?: true,
                showWeekend = cfgObj?.optBoolean("showWeekend", true) ?: true,
                periods = periods.ifEmpty { PeriodSlot.defaultPeriods() }
            )

            val courses = mutableListOf<CourseItem>()
            val coursesArr = root.optJSONArray("courses")
            if (coursesArr != null) {
                for (i in 0 until coursesArr.length()) {
                    val c = coursesArr.getJSONObject(i)
                    val weeksSet = mutableSetOf<Int>()
                    val weeksArr = c.optJSONArray("weeks")
                    if (weeksArr != null) {
                        for (j in 0 until weeksArr.length()) {
                            weeksSet += weeksArr.getInt(j)
                        }
                    }
                    courses += CourseItem(
                        id = c.getString("id"),
                        name = c.getString("name"),
                        location = c.optString("location", ""),
                        teacher = c.optString("teacher", ""),
                        dayOfWeek = c.getInt("dayOfWeek"),
                        startPeriod = c.getInt("startPeriod"),
                        endPeriod = c.getInt("endPeriod"),
                        exactStartTime = c.optString("exactStartTime").takeIf { it.isNotBlank() },
                        exactEndTime = c.optString("exactEndTime").takeIf { it.isNotBlank() },
                        weeks = weeksSet,
                        colorHex = c.getLong("colorHex"),
                        note = c.optString("note", ""),
                        alarmMinutesBefore = if (c.has("alarmMinutesBefore") && !c.isNull("alarmMinutesBefore")) {
                            c.optInt("alarmMinutesBefore", -1).takeIf { it > 0 }
                        } else {
                            null
                        }
                    )
                }
            }
            TimetableState(config = config, courses = courses)
        }.getOrElse { TimetableState() }
    }

    fun save(state: TimetableState) {
        val root = JSONObject()
        val cfgObj = JSONObject().apply {
            put("title", state.config.title)
            put("semesterStartMonday", state.config.semesterStartMonday.toString())
            put("totalWeeks", state.config.totalWeeks)
            put("showNonCurrentWeek", state.config.showNonCurrentWeek)
            put("showWeekend", state.config.showWeekend)
            val periodsArr = JSONArray()
            for (p in state.config.periods) {
                periodsArr.put(
                    JSONObject().apply {
                        put("index", p.index)
                        put("startTime", p.startLabel())
                        put("endTime", p.endLabel())
                    }
                )
            }
            put("periods", periodsArr)
        }
        root.put("config", cfgObj)

        val coursesArr = JSONArray()
        for (c in state.courses) {
            coursesArr.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("location", c.location)
                    put("teacher", c.teacher)
                    put("dayOfWeek", c.dayOfWeek)
                    put("startPeriod", c.startPeriod)
                    put("endPeriod", c.endPeriod)
                    if (c.exactStartTime != null) put("exactStartTime", c.exactStartTime)
                    if (c.exactEndTime != null) put("exactEndTime", c.exactEndTime)
                    val weeksArr = JSONArray()
                    c.weeks.sorted().forEach { weeksArr.put(it) }
                    put("weeks", weeksArr)
                    put("colorHex", c.colorHex)
                    put("note", c.note)
                    if (c.alarmMinutesBefore != null && c.alarmMinutesBefore > 0) {
                        put("alarmMinutesBefore", c.alarmMinutesBefore)
                    }
                }
            )
        }
        root.put("courses", coursesArr)

        val tmp = File(context.filesDir, "timetable_v1.json.tmp")
        tmp.writeText(root.toString(2), Charsets.UTF_8)
        tmp.renameTo(storageFile)
    }
}
