package com.course.schedule.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import com.course.schedule.R
import com.course.schedule.data.TimetableRepository

class CourseAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_COURSE_ALARM -> handleCourseAlarm(context, intent)
            ACTION_DISMISS_ALARM -> {
                val notifId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0)
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                if (notifId != 0) nm?.cancel(notifId)
            }
            ACTION_SNOOZE_ALARM -> {
                val notifId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0)
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                if (notifId != 0) nm?.cancel(notifId)
                CourseAlarmScheduler.scheduleSnooze(
                    context = context,
                    courseId = intent.getStringExtra(EXTRA_COURSE_ID).orEmpty(),
                    courseName = intent.getStringExtra(EXTRA_COURSE_NAME) ?: "课程提醒",
                    location = intent.getStringExtra(EXTRA_LOCATION).orEmpty(),
                    teacher = intent.getStringExtra(EXTRA_TEACHER).orEmpty(),
                    startTimeLabel = intent.getStringExtra(EXTRA_START_TIME).orEmpty(),
                    snoozeMinutes = 5
                )
            }
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                val state = TimetableRepository(context.applicationContext).load()
                CourseAlarmScheduler.rescheduleAll(context.applicationContext, state)
            }
        }
    }

    private fun handleCourseAlarm(context: Context, intent: Intent) {
        val courseId = intent.getStringExtra(EXTRA_COURSE_ID).orEmpty().ifBlank { "course_alarm" }
        val courseName = intent.getStringExtra(EXTRA_COURSE_NAME) ?: "课程提醒"
        val location = intent.getStringExtra(EXTRA_LOCATION).orEmpty()
        val teacher = intent.getStringExtra(EXTRA_TEACHER).orEmpty()
        val startTime = intent.getStringExtra(EXTRA_START_TIME).orEmpty()
        val minutesBefore = intent.getIntExtra(EXTRA_MINUTES_BEFORE, 15)
        val isSnooze = intent.getBooleanExtra(EXTRA_IS_SNOOZE, false)

        postAlarmNotification(
            context = context,
            courseId = courseId,
            courseName = courseName,
            location = location,
            teacher = teacher,
            startTime = startTime,
            minutesBefore = minutesBefore,
            isSnooze = isSnooze
        )

        // Automatically schedule the next upcoming week's occurrence
        if (!isSnooze) {
            val state = TimetableRepository(context.applicationContext).load()
            CourseAlarmScheduler.rescheduleAll(context.applicationContext, state)
        }
    }

    companion object {
        const val CHANNEL_ID = "course_alarm_channel"
        const val ACTION_COURSE_ALARM = "com.course.schedule.ACTION_COURSE_ALARM"
        const val ACTION_DISMISS_ALARM = "com.course.schedule.ACTION_DISMISS_ALARM"
        const val ACTION_SNOOZE_ALARM = "com.course.schedule.ACTION_SNOOZE_ALARM"

        const val EXTRA_COURSE_ID = "extra_course_id"
        const val EXTRA_COURSE_NAME = "extra_course_name"
        const val EXTRA_LOCATION = "extra_location"
        const val EXTRA_TEACHER = "extra_teacher"
        const val EXTRA_START_TIME = "extra_start_time"
        const val EXTRA_MINUTES_BEFORE = "extra_minutes_before"
        const val EXTRA_IS_SNOOZE = "extra_is_snooze"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"

        fun ensureChannel(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) != null) return

            val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val channel = NotificationChannel(
                CHANNEL_ID,
                "课前闹钟提醒",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "上课前定时闹钟与响铃提醒"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 300, 500, 300, 500)
                setSound(alarmUri, audioAttrs)
                setBypassDnd(true)
            }
            nm.createNotificationChannel(channel)
        }

        fun postAlarmNotification(
            context: Context,
            courseId: String,
            courseName: String,
            location: String,
            teacher: String,
            startTime: String,
            minutesBefore: Int,
            isSnooze: Boolean
        ) {
            ensureChannel(context)
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val notifId = CourseAlarmScheduler.notificationIdForCourse(courseId)

            val activityIntent = Intent(context, CourseAlarmActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_COURSE_ID, courseId)
                putExtra(EXTRA_COURSE_NAME, courseName)
                putExtra(EXTRA_LOCATION, location)
                putExtra(EXTRA_TEACHER, teacher)
                putExtra(EXTRA_START_TIME, startTime)
                putExtra(EXTRA_MINUTES_BEFORE, minutesBefore)
                putExtra(EXTRA_IS_SNOOZE, isSnooze)
                putExtra(EXTRA_NOTIFICATION_ID, notifId)
            }
            val fullScreenPendingIntent = PendingIntent.getActivity(
                context,
                notifId,
                activityIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val dismissIntent = Intent(context, CourseAlarmReceiver::class.java).apply {
                action = ACTION_DISMISS_ALARM
                putExtra(EXTRA_NOTIFICATION_ID, notifId)
            }
            val dismissPendingIntent = PendingIntent.getBroadcast(
                context,
                notifId xor 0x20000000,
                dismissIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val snoozeIntent = Intent(context, CourseAlarmReceiver::class.java).apply {
                action = ACTION_SNOOZE_ALARM
                putExtra(EXTRA_NOTIFICATION_ID, notifId)
                putExtra(EXTRA_COURSE_ID, courseId)
                putExtra(EXTRA_COURSE_NAME, courseName)
                putExtra(EXTRA_LOCATION, location)
                putExtra(EXTRA_TEACHER, teacher)
                putExtra(EXTRA_START_TIME, startTime)
            }
            val snoozePendingIntent = PendingIntent.getBroadcast(
                context,
                notifId xor 0x30000000,
                snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val title = if (isSnooze) "⏰ 再次提醒：$courseName" else "⏰ 上课提醒：$courseName"
            val locSuffix = if (location.isNotBlank()) " · @$location" else ""
            val body = if (isSnooze) {
                "上课时间 $startTime$locSuffix"
            } else {
                "${minutesBefore}分钟后上课 ($startTime)$locSuffix"
            }

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setContentIntent(fullScreenPendingIntent)
                .setFullScreenIntent(fullScreenPendingIntent, true)
                .addAction(0, "延迟5分钟", snoozePendingIntent)
                .addAction(0, "我知道了", dismissPendingIntent)
                .build()

            runCatching { nm.notify(notifId, notification) }
        }
    }
}
