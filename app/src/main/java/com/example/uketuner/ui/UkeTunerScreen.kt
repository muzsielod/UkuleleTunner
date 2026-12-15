// SPDX-License-Identifier: GPL-2.0-or-later
package com.example.uketuner.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.core.content.ContextCompat
import com.example.uketuner.audio.MicrophonePitchSource
import com.example.uketuner.data.PitchReading
import com.example.uketuner.data.StringTarget
import com.example.uketuner.data.TuningPreset
import com.example.uketuner.data.TuningPresets
import com.example.uketuner.data.centsBetween
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun UkeTunerScreen() {
    val context = LocalContext.current
    val composeView = LocalView.current
    val microphoneSource = remember { MicrophonePitchSource() }
    val coroutineScope = rememberCoroutineScope()
    val tuningPresets = TuningPresets.all

    var hasMicrophonePermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicrophonePermission = granted
    }

    var selectedPresetIndex by remember { mutableIntStateOf(0) }
    var isChromaticMode by remember { mutableStateOf(false) }
    var isListening by remember { mutableStateOf(false) }
    var pitchReading by remember { mutableStateOf<PitchReading?>(null) }
    var inputLevel by remember { mutableStateOf(0.0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var recordingJob by remember { mutableStateOf<Job?>(null) }
    var recordingSession by remember { mutableIntStateOf(0) }

    // Keep the display awake only for an active tuning session. View.keepScreenOn
    // is window-scoped; no permanent wake lock or background battery drain is used.
    DisposableEffect(composeView, isListening) {
        composeView.keepScreenOn = isListening
        onDispose {
            composeView.keepScreenOn = false
        }
    }

    val selectedPreset = tuningPresets[selectedPresetIndex]
    val detectedString = findDetectedString(
        reading = pitchReading,
        preset = selectedPreset,
        chromaticMode = isChromaticMode
    )
    val centsDeviation = calculateCentsDeviation(pitchReading, detectedString)
    val isInTune = centsDeviation != null && abs(centsDeviation) <= IN_TUNE_TOLERANCE_CENTS

    fun startListening() {
        if (!hasMicrophonePermission) {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        if (isListening) return

        errorMessage = null
        pitchReading = null
        inputLevel = 0.0
        isListening = true
        recordingSession += 1
        val activeSession = recordingSession

        recordingJob = coroutineScope.launch {
            try {
                microphoneSource.listen(
                    onReading = { pitchReading = it },
                    onError = { errorMessage = it },
                    onSignalLevel = { inputLevel = it }
                )
            } finally {
                if (recordingSession == activeSession) {
                    isListening = false
                    pitchReading = null
                    inputLevel = 0.0
                    recordingJob = null
                }
            }
        }
    }

    fun stopListening() {
        recordingSession += 1
        recordingJob?.cancel()
        recordingJob = null
        isListening = false
        pitchReading = null
        inputLevel = 0.0
    }

    // Stop microphone capture when the activity is no longer visible (Home,
    // app switch, screen lock, or leaving the activity).
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        stopListening()
    }

    DisposableEffect(Unit) {
        onDispose {
            recordingJob?.cancel()
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = TunerPalette.background,
            surface = TunerPalette.panel,
            primary = TunerPalette.mint
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = TunerPalette.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ScreenHeader()

                PresetSelector(
                    presets = tuningPresets,
                    selectedIndex = selectedPresetIndex,
                    chromaticMode = isChromaticMode,
                    onPresetSelected = { index ->
                        selectedPresetIndex = index
                        isChromaticMode = false
                    }
                )

                Spacer(Modifier.height(14.dp))

                ModeSelector(
                    chromaticMode = isChromaticMode,
                    onModeSelected = { isChromaticMode = it }
                )

                Spacer(Modifier.height(16.dp))

                Text(
                    text = if (isChromaticMode) {
                        "CHROMATIC MODE"
                    } else {
                        selectedPreset.name.uppercase() + " TUNING"
                    },
                    color = TunerPalette.muted,
                    fontSize = 11.sp,
                    letterSpacing = 1.5.sp
                )

                TunerGauge(
                    centsDeviation = centsDeviation,
                    isInTune = isInTune
                )

                PitchReadout(
                    reading = pitchReading,
                    detectedString = detectedString,
                    centsDeviation = centsDeviation,
                    isListening = isListening
                )

                TuningGuidance(
                    detectedString = detectedString,
                    centsDeviation = centsDeviation,
                    chromaticMode = isChromaticMode,
                    preset = selectedPreset
                )

                Spacer(Modifier.height(14.dp))

                SignalLevelIndicator(
                    isListening = isListening,
                    rmsLevel = inputLevel,
                    pitchConfidence = pitchReading?.confidence
                )

                Spacer(Modifier.height(12.dp))

                errorMessage?.let { message ->
                    Text(
                        text = message,
                        color = TunerPalette.amber,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(8.dp))
                }

                TuningButton(
                    isListening = isListening,
                    hasPermission = hasMicrophonePermission,
                    onClick = {
                        if (isListening) stopListening() else startListening()
                    }
                )

                Spacer(Modifier.height(9.dp))

                Text(
                    text = "Use a quiet room and pluck one string at a time.",
                    color = TunerPalette.muted,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun ScreenHeader() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "UKE TUNER",
            color = TunerPalette.mint,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 3.sp
        )
        Text(
            text = "Automatic string detection • clear tuning guidance",
            color = TunerPalette.muted,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 5.dp, bottom = 20.dp)
        )
    }
}

@Composable
private fun PitchReadout(
    reading: PitchReading?,
    detectedString: StringTarget?,
    centsDeviation: Double?,
    isListening: Boolean
) {
    Text(
        text = detectedString?.note ?: reading?.noteName ?: "—",
        color = Color.White,
        fontSize = 48.sp,
        fontWeight = FontWeight.Bold
    )

    Text(
        text = when {
            detectedString != null ->
                "String ${detectedString.label} • target ${detectedString.note} • " +
                    "${String.format(Locale.US, "%.1f", reading?.frequencyHz ?: 0.0)} Hz"
            reading != null ->
                "${reading.noteName} • ${String.format(Locale.US, "%.1f", reading.frequencyHz)} Hz"
            else -> "Pluck one string at a time"
        },
        color = TunerPalette.muted,
        fontSize = 13.sp
    )

    Spacer(Modifier.height(8.dp))

    Text(
        text = when {
            centsDeviation == null && isListening -> "LISTENING FOR A NOTE"
            centsDeviation == null -> "PRESS START TO TUNE"
            abs(centsDeviation) <= IN_TUNE_TOLERANCE_CENTS -> "IN TUNE"
            centsDeviation < 0.0 -> "TOO LOW  •  TIGHTEN STRING ↑"
            else -> "TOO HIGH  •  LOOSEN STRING ↓"
        },
        color = when {
            centsDeviation == null -> TunerPalette.muted
            abs(centsDeviation) <= STATUS_HIGHLIGHT_TOLERANCE_CENTS -> TunerPalette.mint
            else -> TunerPalette.amber
        },
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        letterSpacing = 1.sp
    )

    centsDeviation?.let { cents ->
        val roundedCents = cents.roundToInt()
        val centsText = when {
            roundedCents == 0 -> "0¢"
            roundedCents > 0 -> "+${roundedCents}¢"
            else -> "${roundedCents}¢"
        }
        Text(
            text = centsText,
            color = if (abs(cents) <= IN_TUNE_TOLERANCE_CENTS) {
                TunerPalette.mint
            } else {
                TunerPalette.muted
            },
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun TuningGuidance(
    detectedString: StringTarget?,
    centsDeviation: Double?,
    chromaticMode: Boolean,
    preset: TuningPreset
) {
    Spacer(Modifier.height(18.dp))

    if (!chromaticMode) {
        Text(
            text = "AUTO-DETECTING: " + preset.strings.joinToString(" • ") { it.label },
            color = TunerPalette.muted,
            fontSize = 11.sp,
            letterSpacing = 1.2.sp
        )
        Spacer(Modifier.height(8.dp))

        val instruction = when {
            detectedString == null -> "Pluck any one string — no selection needed"
            centsDeviation != null && abs(centsDeviation) <= IN_TUNE_TOLERANCE_CENTS ->
                "✓ " + detectedString.label + " string is in tune"
            centsDeviation != null && centsDeviation < 0.0 ->
                "Tighten the " + detectedString.label + " string"
            else -> "Loosen the " + detectedString.label + " string"
        }

        Text(
            text = instruction,
            color = if (centsDeviation != null && abs(centsDeviation) <= IN_TUNE_TOLERANCE_CENTS) {
                TunerPalette.mint
            } else {
                Color.White
            },
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "The tuner identifies the closest string in the selected tuning.",
            color = TunerPalette.muted,
            fontSize = 11.sp
        )
    } else {
        Text(
            text = "Chromatic mode detects any note from approximately D2 to F5.",
            color = TunerPalette.muted,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun SignalLevelIndicator(
    isListening: Boolean,
    rmsLevel: Double,
    pitchConfidence: Double?
) {
    val normalizedLevel = (rmsLevel / SIGNAL_METER_FULL_SCALE_RMS)
        .toFloat()
        .coerceIn(0f, 1f)
    val signalColor = when {
        !isListening -> TunerPalette.muted
        rmsLevel < MIN_SIGNAL_RMS -> TunerPalette.amber
        pitchConfidence != null && pitchConfidence >= MIN_DISPLAY_CONFIDENCE -> TunerPalette.mint
        else -> TunerPalette.amber
    }
    val signalLabel = when {
        !isListening -> "OFF"
        rmsLevel < MIN_SIGNAL_RMS -> "QUIET INPUT"
        pitchConfidence != null && pitchConfidence >= MIN_DISPLAY_CONFIDENCE -> "CLEAR SIGNAL"
        else -> "NO CLEAR NOTE"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "MIC",
            color = TunerPalette.muted,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
        Spacer(Modifier.width(9.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(TunerPalette.selectedPanel)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(normalizedLevel)
                    .fillMaxHeight()
                    .background(signalColor)
            )
        }
        Spacer(Modifier.width(9.dp))
        Text(
            text = signalLabel,
            color = signalColor,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun TuningButton(
    isListening: Boolean,
    hasPermission: Boolean,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isListening) {
                TunerPalette.stopButton
            } else {
                TunerPalette.mint
            },
            contentColor = if (isListening) Color.White else TunerPalette.background
        ),
        shape = RoundedCornerShape(14.dp)
    ) {
        Text(
            text = when {
                isListening -> "STOP TUNER"
                hasPermission -> "START TUNING"
                else -> "ALLOW MICROPHONE & START"
            },
            fontWeight = FontWeight.Bold
        )
    }
}

private fun findDetectedString(
    reading: PitchReading?,
    preset: TuningPreset,
    chromaticMode: Boolean
): StringTarget? {
    if (reading == null || chromaticMode) return null

    return preset.strings.minByOrNull { target ->
        abs(centsBetween(reading.frequencyHz, target.frequencyHz))
    }
}

private fun calculateCentsDeviation(
    reading: PitchReading?,
    detectedString: StringTarget?
): Double? {
    if (reading == null) return null

    return if (detectedString == null) {
        reading.noteCents
    } else {
        centsBetween(reading.frequencyHz, detectedString.frequencyHz)
    }
}

private const val IN_TUNE_TOLERANCE_CENTS = 3.0
private const val STATUS_HIGHLIGHT_TOLERANCE_CENTS = 5.0
private const val MIN_SIGNAL_RMS = 0.0065
private const val SIGNAL_METER_FULL_SCALE_RMS = 0.06
private const val MIN_DISPLAY_CONFIDENCE = 0.82
