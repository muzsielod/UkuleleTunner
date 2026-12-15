// SPDX-License-Identifier: GPL-2.0-or-later
package com.example.uketuner.audio

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

data class NoteDescription(
    val name: String,
    val centsFromNote: Double
)

data class PitchEstimate(
    val frequencyHz: Double,
    /** Periodicity confidence in the range 0..1. */
    val confidence: Double
)

/**
 * YIN fundamental-frequency detector.
 *
 * The cumulative-mean-normalized difference function is less likely than a
 * first-peak autocorrelation picker to lock onto a strong upper harmonic.
 * Frames with weak periodicity are rejected instead of being displayed as
 * plausible notes.
 */
object PitchDetector {
    private const val MIN_FREQUENCY_HZ = 70.0
    private const val MAX_FREQUENCY_HZ = 700.0
    private const val YIN_THRESHOLD = 0.15
    private const val MIN_CONFIDENCE = 0.82
    private const val MIN_SIGNAL_ENERGY = 0.00002

    private val noteNames = arrayOf(
        "C", "C♯", "D", "D♯", "E", "F",
        "F♯", "G", "G♯", "A", "A♯", "B"
    )

    fun estimatePitch(samples: DoubleArray, sampleRateHz: Double): PitchEstimate? {
        if (samples.size < 32 || !sampleRateHz.isFinite() || sampleRateHz <= 0.0) {
            return null
        }

        val centeredSamples = centerAroundMean(samples)
        val signalEnergy = centeredSamples.sumOf { it * it } / centeredSamples.size
        if (signalEnergy < MIN_SIGNAL_ENERGY) return null

        val minimumLag = (sampleRateHz / MAX_FREQUENCY_HZ)
            .toInt()
            .coerceAtLeast(2)
        val maximumLag = (sampleRateHz / MIN_FREQUENCY_HZ)
            .toInt()
            .coerceAtMost(centeredSamples.size / 2)

        if (maximumLag <= minimumLag) return null

        val difference = calculateDifferenceFunction(centeredSamples, maximumLag)
        val normalizedDifference = cumulativeMeanNormalize(difference, maximumLag)

        val bestLag = findFirstReliablePeriod(
            normalizedDifference,
            minimumLag,
            maximumLag
        ) ?: return null

        val confidence = (1.0 - normalizedDifference[bestLag]).coerceIn(0.0, 1.0)
        if (confidence < MIN_CONFIDENCE) return null

        val refinedLag = refineMinimum(normalizedDifference, bestLag, maximumLag)
        if (refinedLag <= 0.0) return null

        val frequencyHz = sampleRateHz / refinedLag
        if (!frequencyHz.isFinite() || frequencyHz !in MIN_FREQUENCY_HZ..MAX_FREQUENCY_HZ) {
            return null
        }

        return PitchEstimate(
            frequencyHz = frequencyHz,
            confidence = confidence
        )
    }

    /**
     * Compatibility helper for callers that only need the estimated frequency.
     */
    fun estimateFrequencyHz(samples: DoubleArray, sampleRateHz: Double): Double? =
        estimatePitch(samples, sampleRateHz)?.frequencyHz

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

    private fun calculateDifferenceFunction(
        samples: DoubleArray,
        maximumLag: Int
    ): DoubleArray {
        val difference = DoubleArray(maximumLag + 1)

        for (lag in 1..maximumLag) {
            var sum = 0.0
            val limit = samples.size - lag
            for (index in 0 until limit) {
                val delta = samples[index] - samples[index + lag]
                sum += delta * delta
            }
            difference[lag] = sum
        }

        return difference
    }

    private fun cumulativeMeanNormalize(
        difference: DoubleArray,
        maximumLag: Int
    ): DoubleArray {
        val normalized = DoubleArray(maximumLag + 1) { 1.0 }
        var runningDifference = 0.0

        for (lag in 1..maximumLag) {
            runningDifference += difference[lag]
            normalized[lag] = if (runningDifference > 0.0) {
                difference[lag] * lag / runningDifference
            } else {
                1.0
            }
        }

        return normalized
    }

    private fun findFirstReliablePeriod(
        normalizedDifference: DoubleArray,
        minimumLag: Int,
        maximumLag: Int
    ): Int? {
        var lag = minimumLag

        // Choose the first credible trough, then follow it to its local minimum.
        // This favours the true period over later integer multiples of the period.
        while (lag < maximumLag) {
            if (normalizedDifference[lag] < YIN_THRESHOLD) {
                while (
                    lag < maximumLag &&
                    normalizedDifference[lag + 1] < normalizedDifference[lag]
                ) {
                    lag++
                }
                return lag
            }
            lag++
        }

        // Some real plucked notes do not cross the stricter threshold. Accept the
        // best trough only when its resulting periodicity confidence is still high.
        var bestLag = minimumLag
        for (candidate in minimumLag + 1..maximumLag) {
            if (normalizedDifference[candidate] < normalizedDifference[bestLag]) {
                bestLag = candidate
            }
        }

        return bestLag.takeIf {
            1.0 - normalizedDifference[it] >= MIN_CONFIDENCE
        }
    }

    private fun refineMinimum(
        normalizedDifference: DoubleArray,
        lag: Int,
        maximumLag: Int
    ): Double {
        if (lag <= 1 || lag >= maximumLag) return lag.toDouble()

        val left = normalizedDifference[lag - 1]
        val center = normalizedDifference[lag]
        val right = normalizedDifference[lag + 1]
        val denominator = left - 2.0 * center + right

        val offset = if (abs(denominator) > 1e-12) {
            0.5 * (left - right) / denominator
        } else {
            0.0
        }

        return lag + offset.coerceIn(-0.5, 0.5)
    }

    private fun centsBetweenFrequencies(
        frequencyHz: Double,
        referenceHz: Double
    ): Double = 1200.0 * ln(frequencyHz / referenceHz) / ln(2.0)
}
