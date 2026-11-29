// SPDX-License-Identifier: GPL-2.0-or-later
package com.example.uketuner.data

import org.junit.Assert.assertEquals
import org.junit.Test

class TuningPresetsTest {
    @Test
    fun exposesFourExpectedTuningPresets() {
        assertEquals(
            listOf("Standard", "Low-G", "D tuning", "Baritone"),
            TuningPresets.all.map { it.name }
        )
    }

    @Test
    fun standardPresetUsesReentrantGceaFrequencies() {
        assertEquals(
            listOf(392.00, 261.63, 329.63, 440.00),
            TuningPresets.all.first().strings.map { it.frequencyHz }
        )
    }

    @Test
    fun dTuningUsesExpectedStringLabels() {
        assertEquals(
            listOf("A", "D", "F♯", "B"),
            TuningPresets.all.first { it.name == "D tuning" }.strings.map { it.label }
        )
    }
}
