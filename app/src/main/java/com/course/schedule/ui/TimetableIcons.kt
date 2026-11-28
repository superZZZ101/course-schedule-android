package com.course.schedule.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Minimalist '+' icon matching reference header style */
@Composable
fun AddCourseIcon(
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    tint: Color = TimetableColors.TextPrimary
) {
    Canvas(modifier = modifier.size(size)) {
        val stroke = this.size.minDimension * 0.095f
        val pad = this.size.minDimension * 0.14f
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        drawLine(tint, Offset(cx, pad), Offset(cx, this.size.height - pad), stroke, StrokeCap.Round)
        drawLine(tint, Offset(pad, cy), Offset(this.size.width - pad, cy), stroke, StrokeCap.Round)
    }
}

/** Box with inward downward-left arrow matching the reference import icon */
@Composable
fun ImportIcsIcon(
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    tint: Color = TimetableColors.TextPrimary
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.092f

        // Open-top-right rounded tray box
        val path = Path().apply {
            moveTo(w * 0.56f, h * 0.22f)
            lineTo(w * 0.24f, h * 0.22f)
            quadraticTo(w * 0.16f, h * 0.22f, w * 0.16f, h * 0.30f)
            lineTo(w * 0.16f, h * 0.78f)
            quadraticTo(w * 0.16f, h * 0.86f, w * 0.24f, h * 0.86f)
            lineTo(w * 0.76f, h * 0.86f)
            quadraticTo(w * 0.84f, h * 0.86f, w * 0.84f, h * 0.78f)
            lineTo(w * 0.84f, h * 0.48f)
        }
        drawPath(path, tint, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))

        // Inward arrow
        drawLine(tint, Offset(w * 0.82f, h * 0.18f), Offset(w * 0.46f, h * 0.54f), stroke, StrokeCap.Round)
        val arrowHead = Path().apply {
            moveTo(w * 0.46f, h * 0.33f)
            lineTo(w * 0.46f, h * 0.54f)
            lineTo(w * 0.67f, h * 0.54f)
        }
        drawPath(arrowHead, tint, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Curved forward/share arrow matching the reference share icon */
@Composable
fun ShareExportIcon(
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    tint: Color = TimetableColors.TextPrimary
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.092f

        val arrow = Path().apply {
            moveTo(w * 0.14f, h * 0.76f)
            quadraticTo(w * 0.22f, h * 0.42f, w * 0.54f, h * 0.42f)
            lineTo(w * 0.54f, h * 0.22f)
            lineTo(w * 0.88f, h * 0.50f)
            lineTo(w * 0.54f, h * 0.76f)
            lineTo(w * 0.54f, h * 0.58f)
            quadraticTo(w * 0.30f, h * 0.58f, w * 0.14f, h * 0.76f)
            close()
        }
        drawPath(arrow, tint, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Horizontal 3-dot more menu icon matching reference */
@Composable
fun MoreDotsIcon(
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    tint: Color = TimetableColors.TextPrimary
) {
    Canvas(modifier = modifier.size(size)) {
        val cy = this.size.height / 2f
        val r = this.size.minDimension * 0.075f
        drawCircle(tint, r, Offset(this.size.width * 0.20f, cy))
        drawCircle(tint, r, Offset(this.size.width * 0.50f, cy))
        drawCircle(tint, r, Offset(this.size.width * 0.80f, cy))
    }
}
