// SPDX-License-Identifier: GPL-2.0-or-later
package com.example.uketuner.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class PitchDetectorTest {
    @Test
    fun detectsStandardUkuleleAString() = assertFrequencyDetected(440.0)

    @Test
    fun detectsLowD2ChromaticBoundary() = assertFrequencyDetected(73.416)

    @Test
    fun describesConcertAAsA4() {
        val note = PitchDetector.describeNote(440.0)
        assertEquals("A4", note.name)
        assertEquals(0.0, note.centsFromNote, 0.01)
    }

    private fun assertFrequencyDetected(expectedHz: Double) {
        val sampleRate = 44_100.0
        val samples = DoubleArray(8_192) { index ->
            sin(2.0 * PI * expectedHz * index / sampleRate)
        }
        val actual = PitchDetector.estimateFrequencyHz(samples, sampleRate)
        assertNotNull("Expected a pitch near $expectedHz Hz", actual)
        assertEquals(expectedHz, actual!!, 1.5)
    }
}
