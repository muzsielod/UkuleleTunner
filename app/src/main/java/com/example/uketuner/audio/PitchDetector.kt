// SPDX-License-Identifier: GPL-2.0-or-later
package com.example.uketuner.audio

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class NoteDescription(
    val name: String,
    val centsFromNote: Double
)

object PitchDetector {
    private const val MIN_FREQUENCY_HZ = 70.0
    private const val MAX_FREQUENCY_HZ = 700.0
    private const val MIN_CONFIDENCE = 0.84
    private const val MIN_SIGNAL_ENERGY = 0.00002

    private val noteNames = arrayOf(
        "C", "C♯", "D", "D♯", "E", "F",
        "F♯", "G", "G♯", "A", "A♯", "B"
    )

    fun estimateFrequencyHz(samples: DoubleArray, sampleRateHz: Double): Double? {
        if (samples.size < 3 || sampleRateHz <= 0.0) return null

        val centeredSamples = centerAroundMean(samples)
        val signalEnergy = centeredSamples.sumOf { it * it } / centeredSamples.size
        if (signalEnergy < MIN_SIGNAL_ENERGY) return null

        val minimumLag = (sampleRateHz / MAX_FREQUENCY_HZ).toInt()
        val maximumLag = (sampleRateHz / MIN_FREQUENCY_HZ)
            .toInt()
            .coerceAtMost(centeredSamples.size / 2)

        if (maximumLag <= minimumLag) return null

        val correlations = calculateNormalizedCorrelations(
            samples = centeredSamples,
            minimumLag = minimumLag,
            maximumLag = maximumLag
        )

        val bestLag = findBestPeak(correlations, minimumLag, maximumLag) ?: return null
        val refinedLag = refinePeak(correlations, bestLag, maximumLag)
        val frequencyHz = sampleRateHz / refinedLag

        return frequencyHz.takeIf { it in MIN_FREQUENCY_HZ..MAX_FREQUENCY_HZ }
    }

    fun describeNote(frequencyHz: Double): NoteDescription {
        require(frequencyHz > 0.0 && frequencyHz.isFinite()) {
            "Frequency must be a positive finite number."
        }

        val midiNote = (69 + 12 * ln(frequencyHz / 440.0) / ln(2.0))
            .roundToInt()
        val referenceFrequencyHz = 440.0 * 2.0.pow((midiNote - 69) / 12.0)
        val cents = centsBetweenFrequencies(frequencyHz, referenceFrequencyHz)
        val noteName = noteNames[Math.floorMod(midiNote, noteNames.size)]
        val octave = midiNote / 12 - 1

        return NoteDescription(
            name = noteName + octave,
            centsFromNote = cents
        )
    }

    private fun centerAroundMean(samples: DoubleArray): DoubleArray {
        val mean = samples.average()
        return DoubleArray(samples.size) { index -> samples[index] - mean }
    }

    private fun calculateNormalizedCorrelations(
        samples: DoubleArray,
        minimumLag: Int,
        maximumLag: Int
    ): DoubleArray {
        val correlations = DoubleArray(maximumLag + 1)

        for (lag in minimumLag..maximumLag) {
            var crossProduct = 0.0
            var firstEnergy = 0.0
            var secondEnergy = 0.0

            for (index in 0 until samples.size - lag) {
                val first = samples[index]
                val second = samples[index + lag]
                crossProduct += first * second
                firstEnergy += first * first
                secondEnergy += second * second
            }

            correlations[lag] = if (firstEnergy > 0.0 && secondEnergy > 0.0) {
                crossProduct / sqrt(firstEnergy * secondEnergy)
            } else {
                0.0
            }
        }

        return correlations
    }

    private fun findBestPeak(
        correlations: DoubleArray,
        minimumLag: Int,
        maximumLag: Int
    ): Int? {
        for (lag in minimumLag..maximumLag) {
            val isLocalPeak = correlations[lag] >= correlations[lag - 1] &&
                (lag == maximumLag || correlations[lag] >= correlations[lag + 1])

            // Prefer the first confident periodic peak. Later multiples of the
            // same period can also correlate strongly and would report a subharmonic.
            if (isLocalPeak && correlations[lag] > MIN_CONFIDENCE) {
                return lag
            }
        }

        return null
    }

    private fun refinePeak(
        correlations: DoubleArray,
        peakLag: Int,
        maximumLag: Int
    ): Double {
        val left = correlations[peakLag - 1]
        val center = correlations[peakLag]
        val right = correlations[minOf(peakLag + 1, maximumLag)]
        val denominator = left - 2.0 * center + right

        val offset = if (abs(denominator) > 1e-12) {
            0.5 * (left - right) / denominator
        } else {
            0.0
        }

        return peakLag + offset.coerceIn(-0.5, 0.5)
    }

    private fun centsBetweenFrequencies(
        frequencyHz: Double,
        referenceHz: Double
    ): Double = 1200.0 * ln(frequencyHz / referenceHz) / ln(2.0)
}
