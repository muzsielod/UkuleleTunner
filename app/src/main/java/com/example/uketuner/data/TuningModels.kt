// SPDX-License-Identifier: GPL-2.0-or-later
package com.example.uketuner.data

import kotlin.math.ln

data class StringTarget(
    val label: String,
    val note: String,
    val frequencyHz: Double
)

data class TuningPreset(
    val name: String,
    val strings: List<StringTarget>
)

data class PitchReading(
    val frequencyHz: Double,
    val noteName: String,
    val noteCents: Double,
    val rmsLevel: Double,
    val confidence: Double = 0.0
)

object TuningPresets {
    val all = listOf(
        TuningPreset(
            name = "Standard",
            strings = listOf(
                StringTarget("G", "G4", 392.00),
                StringTarget("C", "C4", 261.63),
                StringTarget("E", "E4", 329.63),
                StringTarget("A", "A4", 440.00)
            )
        ),
        TuningPreset(
            name = "Low-G",
            strings = listOf(
                StringTarget("G", "G3", 196.00),
                StringTarget("C", "C4", 261.63),
                StringTarget("E", "E4", 329.63),
                StringTarget("A", "A4", 440.00)
            )
        ),
        TuningPreset(
            name = "D tuning",
            strings = listOf(
                StringTarget("A", "A4", 440.00),
                StringTarget("D", "D4", 293.66),
                StringTarget("F♯", "F#4", 369.99),
                StringTarget("B", "B4", 493.88)
            )
        ),
        TuningPreset(
            name = "Baritone",
            strings = listOf(
                StringTarget("D", "D3", 146.83),
                StringTarget("G", "G3", 196.00),
                StringTarget("B", "B3", 246.94),
                StringTarget("E", "E4", 329.63)
            )
        )
    )
}

fun centsBetween(frequencyHz: Double, referenceHz: Double): Double =
    1200.0 * ln(frequencyHz / referenceHz) / ln(2.0)
