package com.course.schedule.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.AlarmClock
import com.course.schedule.MainActivity
import com.course.schedule.model.CourseItem
import com.course.schedule.model.PeriodSlot
import com.course.schedule.model.TimetableConfig
import com.course.schedule.model.TimetableState
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar

data class ScheduledCourseAlarm(
    val course: CourseItem,
    val week: Int,
    val classStart: LocalDateTime,
    val triggerTime: LocalDateTime,
    val minutesBefore: Int
)

object CourseAlarmScheduler {

    private const val PREFS_NAME = "course_alarms_meta"
    private const val KEY_SCHEDULED_IDS = "scheduled_course_ids"
    private val DATE_TIME_LABEL_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("MM月dd日 HH:mm")

    fun computeAlarmClockTime(classStartTime: LocalTime, minutesBefore: Int): LocalTime {
        return classStartTime.minusMinutes(minutesBefore.coerceAtLeast(0).toLong())
    }

    fun computeNextAlarm(
        course: CourseItem,
        config: TimetableConfig,
        now: LocalDateTime = LocalDateTime.now(),
        overrideMinutesBefore: Int? = null
    ): ScheduledCourseAlarm? {
        val minutes = overrideMinutesBefore ?: course.alarmMinutesBefore ?: return null
        if (minutes <= 0 || course.weeks.isEmpty()) return null

        val startTime = course.resolveStartTime(config.periods)
        for (week in course.weeks.sorted()) {
            val classDate = config.mondayOfWeek(week).plusDays((course.dayOfWeek - 1).toLong())
            val classStart = LocalDateTime.of(classDate, startTime)
            val trigger = classStart.minusMinutes(minutes.toLong())
            if (trigger.isAfter(now)) {
                return ScheduledCourseAlarm(
                    course = course,
                    week = week,
                    classStart = classStart,
                    triggerTime = trigger,
                    minutesBefore = minutes
                )
            }
        }
        return null
    }

    fun formatNextAlarmLabel(alarm: ScheduledCourseAlarm): String {
        val dayName = CourseItem.DAY_NAMES.getOrElse(alarm.triggerTime.dayOfWeek.value - 1) { "周一" }
        val datePart = alarm.triggerTime.format(DateTimeFormatter.ofPattern("MM月dd日"))
        val timePart = alarm.triggerTime.format(PeriodSlot.TIME_FMT)
        return "$datePart ($dayName) $timePart"
    }

    fun formatTriggerShort(triggerTime: LocalDateTime): String = triggerTime.format(DATE_TIME_LABEL_FMT)

    fun requestCodeForCourse(courseId: String): Int {
        val positive = courseId.hashCode() and 0x3FFFFFFF
        return if (positive == 0) 1001 else positive
    }

    fun notificationIdForCourse(courseId: String): Int = requestCodeForCourse(courseId)

    fun canUseExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return am.canScheduleExactAlarms()
    }

    fun rescheduleAll(
        context: Context,
        state: TimetableState,
        now: LocalDateTime = LocalDateTime.now()
    ): Int {
        val appCtx = context.applicationContext
        val am = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return 0
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val previousIds = prefs.getStringSet(KEY_SCHEDULED_IDS, emptySet()).orEmpty()

        val activeIds = mutableSetOf<String>()
        var scheduledCount = 0

        for (course in state.courses) {
            val minutes = course.alarmMinutesBefore
            if (minutes != null && minutes > 0) {
                val next = computeNextAlarm(course, state.config, now)
                if (next != null) {
                    scheduleSingleAlarm(appCtx, am, next)
                    activeIds += course.id
                    scheduledCount++
                } else {
                    cancelAlarmForId(appCtx, am, course.id)
                }
            } else if (course.id in previousIds) {
                cancelAlarmForId(appCtx, am, course.id)
            }
        }

        // Cancel alarms for courses that were removed
        for (oldId in previousIds) {
            if (oldId !in activeIds) {
                cancelAlarmForId(appCtx, am, oldId)
            }
        }

        prefs.edit().putStringSet(KEY_SCHEDULED_IDS, activeIds).apply()
        return scheduledCount
    }

    private fun scheduleSingleAlarm(
        context: Context,
        alarmManager: AlarmManager,
        alarm: ScheduledCourseAlarm
    ) {
        val reqCode = requestCodeForCourse(alarm.course.id)
        val broadcastIntent = Intent(context, CourseAlarmReceiver::class.java).apply {
            action = CourseAlarmReceiver.ACTION_COURSE_ALARM
            putExtra(CourseAlarmReceiver.EXTRA_COURSE_ID, alarm.course.id)
            putExtra(CourseAlarmReceiver.EXTRA_COURSE_NAME, alarm.course.name)
            putExtra(CourseAlarmReceiver.EXTRA_LOCATION, alarm.course.location)
            putExtra(CourseAlarmReceiver.EXTRA_TEACHER, alarm.course.teacher)
            putExtra(CourseAlarmReceiver.EXTRA_START_TIME, alarm.classStart.toLocalTime().format(PeriodSlot.TIME_FMT))
            putExtra(CourseAlarmReceiver.EXTRA_MINUTES_BEFORE, alarm.minutesBefore)
            putExtra(CourseAlarmReceiver.EXTRA_IS_SNOOZE, false)
        }
        val alarmPendingIntent = PendingIntent.getBroadcast(
            context,
            reqCode,
            broadcastIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val triggerMillis = alarm.triggerTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        scheduleAtMillis(context, alarmManager, triggerMillis, reqCode, alarmPendingIntent)
    }

    fun scheduleSnooze(
        context: Context,
        courseId: String,
        courseName: String,
        location: String,
        teacher: String,
        startTimeLabel: String,
        snoozeMinutes: Int = 5
    ) {
        val appCtx = context.applicationContext
        val am = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val reqCode = (requestCodeForCourse(courseId) xor 0x10000000)
        val broadcastIntent = Intent(appCtx, CourseAlarmReceiver::class.java).apply {
            action = CourseAlarmReceiver.ACTION_COURSE_ALARM
            putExtra(CourseAlarmReceiver.EXTRA_COURSE_ID, courseId)
            putExtra(CourseAlarmReceiver.EXTRA_COURSE_NAME, courseName)
            putExtra(CourseAlarmReceiver.EXTRA_LOCATION, location)
            putExtra(CourseAlarmReceiver.EXTRA_TEACHER, teacher)
            putExtra(CourseAlarmReceiver.EXTRA_START_TIME, startTimeLabel)
            putExtra(CourseAlarmReceiver.EXTRA_MINUTES_BEFORE, snoozeMinutes)
            putExtra(CourseAlarmReceiver.EXTRA_IS_SNOOZE, true)
        }
        val pi = PendingIntent.getBroadcast(
            appCtx,
            reqCode,
            broadcastIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val triggerMillis = System.currentTimeMillis() + snoozeMinutes * 60_000L
        scheduleAtMillis(appCtx, am, triggerMillis, reqCode, pi)
    }

    private fun scheduleAtMillis(
        context: Context,
        alarmManager: AlarmManager,
        triggerMillis: Long,
        reqCode: Int,
        pendingIntent: PendingIntent
    ) {
        val showIntent = PendingIntent.getActivity(
            context,
            reqCode,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()) {
                val clockInfo = AlarmManager.AlarmClockInfo(triggerMillis, showIntent)
                alarmManager.setAlarmClock(clockInfo, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
            }
        }.onFailure {
            runCatching {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
            }
        }
    }

    private fun cancelAlarmForId(context: Context, alarmManager: AlarmManager, courseId: String) {
        val reqCode = requestCodeForCourse(courseId)
        val intent = Intent(context, CourseAlarmReceiver::class.java).apply {
            action = CourseAlarmReceiver.ACTION_COURSE_ALARM
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    fun buildSystemClockAlarmIntent(
        course: CourseItem,
        periods: List<PeriodSlot>,
        minutesBefore: Int
    ): Intent {
        val classStart = course.resolveStartTime(periods)
        val totalStartMin = classStart.hour * 60 + classStart.minute
        val rawAlarmMin = totalStartMin - minutesBefore
        val dayShift = if (rawAlarmMin < 0) -1 else 0
        val alarmTime = computeAlarmClockTime(classStart, minutesBefore)

        val shiftedIsoDay = ((course.dayOfWeek - 1 + dayShift + 7) % 7) + 1 // 1=Mon .. 7=Sun
        val calendarDay = when (shiftedIsoDay) {
            1 -> Calendar.MONDAY
            2 -> Calendar.TUESDAY
            3 -> Calendar.WEDNESDAY
            4 -> Calendar.THURSDAY
            5 -> Calendar.FRIDAY
            6 -> Calendar.SATURDAY
            else -> Calendar.SUNDAY
        }

        val locPart = if (course.location.isNotBlank()) " @${course.location}" else ""
        val message = "${course.name}$locPart (${classStart.format(PeriodSlot.TIME_FMT)}上课)"

        return Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, alarmTime.hour)
            putExtra(AlarmClock.EXTRA_MINUTES, alarmTime.minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, message)
            putExtra(AlarmClock.EXTRA_DAYS, arrayListOf(calendarDay))
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        }
    }
}
