package com.course.schedule.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object TimetableColors {
    val BgTop = Color(0xFFF2F0FA)
    val BgUpperMid = Color(0xFFECEFF9)
    val BgLowerMid = Color(0xFFDCE5F6)
    val BgBottom = Color(0xFFCFDDF2)

    val TextPrimary = Color(0xFF1A1C24)
    val TextSecondary = Color(0xFF474B5C)
    val TextMuted = Color(0xFF7B8094)
    val TodayPillBg = Color(0xFF2B2D38)
    val AccentPrimary = Color(0xFF6B8CE8)
    val GridLine = Color(0x28FFFFFF)
    val SheetSurface = Color(0xFFFAFBFD)

    val BackgroundBrush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.0f to BgTop,
            0.35f to BgUpperMid,
            0.72f to BgLowerMid,
            1.0f to BgBottom
        )
    )
}

private val LightColors = lightColorScheme(
    primary = TimetableColors.AccentPrimary,
    onPrimary = Color.White,
    secondary = Color(0xFFEB6F92),
    surface = TimetableColors.SheetSurface,
    background = TimetableColors.BgTop,
    onSurface = TimetableColors.TextPrimary,
    onBackground = TimetableColors.TextPrimary
)

@Composable
fun CourseScheduleTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        content = content
    )
}
