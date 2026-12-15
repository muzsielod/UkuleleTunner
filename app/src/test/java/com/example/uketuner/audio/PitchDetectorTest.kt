// SPDX-License-Identifier: GPL-2.0-or-later
package com.example.uketuner.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

class PitchDetectorTest {
    @Test
    fun detectsStandardUkuleleAString() = assertFrequencyDetected(440.0)

    @Test
    fun detectsLowGString() = assertFrequencyDetected(196.0)

    @Test
    fun detectsBaritoneD3String() = assertFrequencyDetected(146.83)

    @Test
    fun detectsLowD2ChromaticBoundary() = assertFrequencyDetected(73.416)

    @Test
    fun detectsFundamentalWhenSecondHarmonicIsStronger() {
        val sampleRate = 44_100.0
        val fundamentalHz = 196.0
        val samples = DoubleArray(SAMPLE_COUNT) { index ->
            val time = index / sampleRate
            0.25 * sin(2.0 * PI * fundamentalHz * time) +
                0.95 * sin(2.0 * PI * fundamentalHz * 2.0 * time) +
                0.25 * sin(2.0 * PI * fundamentalHz * 3.0 * time)
        }

        val estimate = PitchDetector.estimatePitch(samples, sampleRate)
        assertNotNull("Expected the fundamental rather than the dominant harmonic", estimate)
        assertEquals(fundamentalHz, estimate!!.frequencyHz, 1.5)
        assertTrue("A clean harmonic signal should have high confidence", estimate.confidence >= 0.82)
    }

    @Test
    fun rejectsBroadbandNoise() {
        val random = Random(42)
        val samples = DoubleArray(SAMPLE_COUNT) {
            (random.nextDouble() * 2.0 - 1.0) * 0.15
        }

        assertNull(PitchDetector.estimatePitch(samples, 44_100.0))
    }

    @Test
    fun rejectsSilence() {
        assertNull(PitchDetector.estimatePitch(DoubleArray(SAMPLE_COUNT), 44_100.0))
    }

    @Test
    fun describesConcertAAsA4() {
        val note = PitchDetector.describeNote(440.0)
        assertEquals("A4", note.name)
        assertEquals(0.0, note.centsFromNote, 0.01)
    }

    private fun assertFrequencyDetected(expectedHz: Double) {
        val sampleRate = 44_100.0
        val samples = DoubleArray(SAMPLE_COUNT) { index ->
            sin(2.0 * PI * expectedHz * index / sampleRate)
        }
        val estimate = PitchDetector.estimatePitch(samples, sampleRate)

        assertNotNull("Expected a pitch near $expectedHz Hz", estimate)
        assertEquals(expectedHz, estimate!!.frequencyHz, 1.5)
        assertTrue("Clear tones should have confidence above the rejection threshold", estimate.confidence >= 0.82)
    }

    private companion object {
        const val SAMPLE_COUNT = 8_192
    }
}
