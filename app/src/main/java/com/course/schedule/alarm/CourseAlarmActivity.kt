package com.course.schedule.alarm

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.course.schedule.ui.CourseScheduleTheme
import com.course.schedule.ui.TimetableColors

class CourseAlarmActivity : ComponentActivity() {

    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )

        val courseId = intent.getStringExtra(CourseAlarmReceiver.EXTRA_COURSE_ID).orEmpty()
        val courseName = intent.getStringExtra(CourseAlarmReceiver.EXTRA_COURSE_NAME) ?: "上课提醒"
        val location = intent.getStringExtra(CourseAlarmReceiver.EXTRA_LOCATION).orEmpty()
        val teacher = intent.getStringExtra(CourseAlarmReceiver.EXTRA_TEACHER).orEmpty()
        val startTime = intent.getStringExtra(CourseAlarmReceiver.EXTRA_START_TIME).orEmpty()
        val minutesBefore = intent.getIntExtra(CourseAlarmReceiver.EXTRA_MINUTES_BEFORE, 15)
        val isSnooze = intent.getBooleanExtra(CourseAlarmReceiver.EXTRA_IS_SNOOZE, false)
        val notifId = intent.getIntExtra(CourseAlarmReceiver.EXTRA_NOTIFICATION_ID, 0)

        startAlarmFeedback()

        setContent {
            CourseScheduleTheme {
                CourseAlarmAlertScreen(
                    courseName = courseName,
                    location = location,
                    teacher = teacher,
                    startTime = startTime,
                    minutesBefore = minutesBefore,
                    isSnooze = isSnooze,
                    onSnooze = {
                        stopAlarmFeedback()
                        cancelNotification(notifId)
                        CourseAlarmScheduler.scheduleSnooze(
                            context = this,
                            courseId = courseId.ifBlank { "snooze_alarm" },
                            courseName = courseName,
                            location = location,
                            teacher = teacher,
                            startTimeLabel = startTime,
                            snoozeMinutes = 5
                        )
                        Toast.makeText(this, "将在 5 分钟后再次提醒", Toast.LENGTH_SHORT).show()
                        finish()
                    },
                    onDismiss = {
                        stopAlarmFeedback()
                        cancelNotification(notifId)
                        finish()
                    }
                )
            }
        }
    }

    private fun startAlarmFeedback() {
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ringtone = RingtoneManager.getRingtone(this, uri)?.apply {
                audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    isLooping = true
                }
                play()
            }
        }
        runCatching {
            vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            val pattern = longArrayOf(0, 500, 400, 500, 800)
            vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
        }
    }

    private fun stopAlarmFeedback() {
        runCatching { ringtone?.stop() }
        ringtone = null
        runCatching { vibrator?.cancel() }
        vibrator = null
    }

    private fun cancelNotification(notifId: Int) {
        if (notifId != 0) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(notifId)
        }
    }

    override fun onDestroy() {
        stopAlarmFeedback()
        super.onDestroy()
    }
}

@Composable
private fun CourseAlarmAlertScreen(
    courseName: String,
    location: String,
    teacher: String,
    startTime: String,
    minutesBefore: Int,
    isSnooze: Boolean,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TimetableColors.BackgroundBrush)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color.White.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, Color.White),
            shadowElevation = 10.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(TimetableColors.AccentPrimary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = TimetableColors.AccentPrimary,
                        modifier = Modifier.size(38.dp)
                    )
                }

                Spacer(Modifier.height(14.dp))

                Surface(
                    color = TimetableColors.AccentPrimary.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = if (isSnooze) "延迟上课提醒" else "课前 ${minutesBefore} 分钟闹钟提醒",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TimetableColors.AccentPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = courseName,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    color = TimetableColors.TextPrimary,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(16.dp))

                Surface(
                    color = Color(0xFFF3F6FC),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (startTime.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Schedule, null, tint = TimetableColors.AccentPrimary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("上课时间：$startTime", fontSize = 14.5.sp, fontWeight = FontWeight.Medium, color = TimetableColors.TextPrimary)
                            }
                        }
                        if (location.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.LocationOn, null, tint = TimetableColors.AccentPrimary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("上课教室：$location", fontSize = 14.5.sp, color = TimetableColors.TextPrimary)
                            }
                        }
                        if (teacher.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Person, null, tint = TimetableColors.AccentPrimary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("任课教师：$teacher", fontSize = 14.sp, color = TimetableColors.TextSecondary)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onSnooze,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) {
                        Text("延迟5分钟", fontSize = 14.5.sp)
                    }
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TimetableColors.AccentPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) {
                        Text("我知道了", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
