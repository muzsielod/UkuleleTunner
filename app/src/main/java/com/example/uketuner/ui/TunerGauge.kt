// SPDX-License-Identifier: GPL-2.0-or-later
package com.example.uketuner.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

@Composable
internal fun TunerGauge(
    centsDeviation: Double?,
    isInTune: Boolean
) {
    val needleColor = if (isInTune) TunerPalette.mint else TunerPalette.amber
    val movementTrailAlpha = remember { Animatable(0f) }
    var previousCents by remember { mutableStateOf<Double?>(null) }
    var trailStartCents by remember { mutableStateOf<Double?>(null) }
    var trailEndCents by remember { mutableStateOf<Double?>(null) }

    LaunchedEffect(centsDeviation) {
        val previous = previousCents
        if (
            centsDeviation != null &&
            previous != null &&
            abs(centsDeviation - previous) > NEEDLE_MOVEMENT_THRESHOLD_CENTS
        ) {
            trailStartCents = previous
            trailEndCents = centsDeviation
            movementTrailAlpha.snapTo(MAX_TRAIL_ALPHA)
        }

        previousCents = centsDeviation
        movementTrailAlpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(
                durationMillis = TRAIL_FADE_DURATION_MILLIS,
                easing = LinearEasing
            )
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

        val boundedCents = (centsDeviation ?: 0.0).coerceIn(
            -MAX_DISPLAYED_CENTS,
            MAX_DISPLAYED_CENTS
        )

        // A soft, tapered shadow trails just behind the moving needle.
        val trailStart = trailStartCents
        val trailEnd = trailEndCents
        if (movementTrailAlpha.value > 0f && trailStart != null && trailEnd != null) {
            for (index in 1..TRAIL_GHOST_COUNT) {
                // Start immediately behind the needle and taper quickly with distance.
                val progress = index.toFloat() / TRAIL_GHOST_COUNT
                val ghostCents = (
                    trailEnd + (trailStart - trailEnd) * progress
                ).coerceIn(-MAX_DISPLAYED_CENTS, MAX_DISPLAYED_CENTS)
                val ghostAngle = Math.toRadians(
                    NEEDLE_NEUTRAL_ANGLE_DEGREES +
                        ghostCents * (NEEDLE_RANGE_DEGREES / MAX_DISPLAYED_CENTS)
                )
                val ghostEnd = Offset(
                    x = centerX + cos(ghostAngle).toFloat() *
                        (radius - NEEDLE_LENGTH_OFFSET_DP.dp.toPx()),
                    y = centerY + sin(ghostAngle).toFloat() *
                        (radius - NEEDLE_LENGTH_OFFSET_DP.dp.toPx())
                )
                val distanceFade = (-(TRAIL_DISTANCE_FADE_RATE * progress)).toDouble()
                    .let { kotlin.math.exp(it).toFloat() }
                val ghostAlpha = movementTrailAlpha.value *
                    TRAIL_NEAR_NEEDLE_OPACITY * distanceFade

                drawLine(
                    color = needleColor.copy(alpha = ghostAlpha),
                    start = pivot,
                    end = ghostEnd,
                    strokeWidth = NEEDLE_STROKE_WIDTH_DP.dp.toPx() + TRAIL_SHADOW_EXTRA_WIDTH_DP.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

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
private const val TRAIL_GHOST_COUNT = 8
private const val TRAIL_NEAR_NEEDLE_OPACITY = 0.14f
private const val TRAIL_DISTANCE_FADE_RATE = 5.0f
private const val TRAIL_SHADOW_EXTRA_WIDTH_DP = 2
private const val MAX_TRAIL_ALPHA = 0.9f
private const val TRAIL_FADE_DURATION_MILLIS = 1_900
