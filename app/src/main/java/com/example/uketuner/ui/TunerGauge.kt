// SPDX-License-Identifier: GPL-2.0-or-later
package com.example.uketuner.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
internal fun TunerGauge(
    centsDeviation: Double?,
    isInTune: Boolean
) {
    val needleColor = if (isInTune) TunerPalette.mint else TunerPalette.amber
    val movementGlow = remember { Animatable(0f) }
    var previousCents by remember { mutableStateOf<Double?>(null) }

    LaunchedEffect(centsDeviation) {
        val previous = previousCents
        if (
            centsDeviation != null &&
            previous != null &&
            abs(centsDeviation - previous) > NEEDLE_MOVEMENT_THRESHOLD_CENTS
        ) {
            movementGlow.snapTo(MAX_GLOW_ALPHA)
        }

        previousCents = centsDeviation
        movementGlow.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = GLOW_FADE_DURATION_MILLIS)
        )
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(GAUGE_HEIGHT_DP.dp)
    ) {
        val radius = min(size.width * 0.43f, size.height * 0.88f)
        val centerX = size.width / 2f
        val centerY = size.height * 0.92f
        val pivot = Offset(centerX, centerY)

        drawArc(
            color = TunerPalette.selectedPanel,
            startAngle = 180f,
            sweepAngle = -180f,
            useCenter = false,
            topLeft = Offset(centerX - radius, centerY - radius),
            size = Size(radius * 2, radius * 2),
            style = Stroke(12.dp.toPx(), cap = StrokeCap.Round)
        )

        drawGaugeTicks(centerX, centerY, radius)

        if (movementGlow.value > 0f) {
            drawMovementGlow(pivot, needleColor, movementGlow.value)
        }

        val boundedCents = (centsDeviation ?: 0.0).coerceIn(
            -MAX_DISPLAYED_CENTS,
            MAX_DISPLAYED_CENTS
        )
        val needleAngle = Math.toRadians(
            NEEDLE_NEUTRAL_ANGLE_DEGREES +
                boundedCents * (NEEDLE_RANGE_DEGREES / MAX_DISPLAYED_CENTS)
        )
        val needleEnd = Offset(
            x = centerX + cos(needleAngle).toFloat() * (radius - NEEDLE_LENGTH_OFFSET_DP.dp.toPx()),
            y = centerY + sin(needleAngle).toFloat() * (radius - NEEDLE_LENGTH_OFFSET_DP.dp.toPx())
        )

        drawLine(
            color = needleColor,
            start = pivot,
            end = needleEnd,
            strokeWidth = NEEDLE_STROKE_WIDTH_DP.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = needleColor,
            radius = PIVOT_RADIUS_DP.dp.toPx(),
            center = pivot
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawGaugeTicks(
    centerX: Float,
    centerY: Float,
    radius: Float
) {
    for (tick in -4..4) {
        val angle = Math.toRadians(
            (NEEDLE_NEUTRAL_ANGLE_DEGREES + tick * TICK_ANGLE_STEP_DEGREES).toDouble()
        )
        val innerRadius = radius - TICK_INNER_OFFSET_DP.dp.toPx()
        val outerRadius = radius - TICK_OUTER_OFFSET_DP.dp.toPx()

        drawLine(
            color = if (tick == 0) TunerPalette.mint else TunerPalette.muted,
            start = Offset(
                centerX + cos(angle).toFloat() * innerRadius,
                centerY + sin(angle).toFloat() * innerRadius
            ),
            end = Offset(
                centerX + cos(angle).toFloat() * outerRadius,
                centerY + sin(angle).toFloat() * outerRadius
            ),
            strokeWidth = TICK_STROKE_WIDTH_DP.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMovementGlow(
    pivot: Offset,
    color: androidx.compose.ui.graphics.Color,
    alpha: Float
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                color.copy(alpha = alpha),
                color.copy(alpha = 0f)
            ),
            center = pivot,
            radius = GLOW_RADIUS_DP.dp.toPx()
        ),
        radius = GLOW_RADIUS_DP.dp.toPx(),
        center = pivot
    )
}

private const val GAUGE_HEIGHT_DP = 150
private const val MAX_DISPLAYED_CENTS = 35.0
private const val NEEDLE_NEUTRAL_ANGLE_DEGREES = 270.0
private const val NEEDLE_RANGE_DEGREES = 90.0
private const val NEEDLE_MOVEMENT_THRESHOLD_CENTS = 0.8
private const val TICK_ANGLE_STEP_DEGREES = 22.5
private const val TICK_INNER_OFFSET_DP = 18
private const val TICK_OUTER_OFFSET_DP = 7
private const val TICK_STROKE_WIDTH_DP = 2
private const val NEEDLE_LENGTH_OFFSET_DP = 25
private const val NEEDLE_STROKE_WIDTH_DP = 3
private const val PIVOT_RADIUS_DP = 7
private const val GLOW_RADIUS_DP = 28
private const val MAX_GLOW_ALPHA = 0.38f
private const val GLOW_FADE_DURATION_MILLIS = 2_600
