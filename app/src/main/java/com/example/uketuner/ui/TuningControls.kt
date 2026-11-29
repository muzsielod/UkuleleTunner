// SPDX-License-Identifier: GPL-2.0-or-later
package com.example.uketuner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.uketuner.data.TuningPreset

@Composable
internal fun PresetSelector(
    presets: List<TuningPreset>,
    selectedIndex: Int,
    chromaticMode: Boolean,
    onPresetSelected: (Int) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        presets.forEachIndexed { index, preset ->
            val isSelected = index == selectedIndex && !chromaticMode
            val accentColor = if (isSelected) TunerPalette.mint else TunerPalette.panel

            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(
                        color = if (isSelected) {
                            TunerPalette.mint.copy(alpha = 0.15f)
                        } else {
                            TunerPalette.panel
                        },
                        shape = RoundedCornerShape(10.dp)
                    )
                    .border(1.dp, accentColor, RoundedCornerShape(10.dp))
                    .clickable { onPresetSelected(index) }
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = preset.name,
                    color = if (isSelected) TunerPalette.mint else TunerPalette.muted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
internal fun ModeSelector(
    chromaticMode: Boolean,
    onModeSelected: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(TunerPalette.panel, RoundedCornerShape(12.dp))
            .padding(4.dp)
    ) {
        listOf("Strings", "Chromatic").forEachIndexed { index, label ->
            val isSelected = chromaticMode == (index == 1)

            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(
                        color = if (isSelected) {
                            TunerPalette.selectedPanel
                        } else {
                            TunerPalette.panel
                        },
                        shape = RoundedCornerShape(9.dp)
                    )
                    .clickable { onModeSelected(index == 1) }
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (isSelected) {
                        androidx.compose.ui.graphics.Color.White
                    } else {
                        TunerPalette.muted
                    },
                    fontSize = 13.sp
                )
            }
        }
    }
}
