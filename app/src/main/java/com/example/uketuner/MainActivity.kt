// SPDX-License-Identifier: GPL-2.0-or-later
package com.example.uketuner

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.*

private val bg = Color(0xFF0B1020)
private val panel = Color(0xFF151D31)
private val muted = Color(0xFF91A0B8)
private val mint = Color(0xFF63E6BE)
private val amber = Color(0xFFFFC857)

private data class StringTarget(val label: String, val note: String, val hz: Double)
private data class Preset(val name: String, val strings: List<StringTarget>)
private val presets = listOf(
    Preset("Standard", listOf(StringTarget("G","G4",392.00), StringTarget("C","C4",261.63), StringTarget("E","E4",329.63), StringTarget("A","A4",440.00))),
    Preset("Low-G", listOf(StringTarget("G","G3",196.00), StringTarget("C","C4",261.63), StringTarget("E","E4",329.63), StringTarget("A","A4",440.00))),
    Preset("D tuning", listOf(StringTarget("A","A4",440.00), StringTarget("D","D4",293.66), StringTarget("F♯","F#4",369.99), StringTarget("B","B4",493.88))),
    Preset("Baritone", listOf(StringTarget("D","D3",146.83), StringTarget("G","G3",196.00), StringTarget("B","B3",246.94), StringTarget("E","E4",329.63)))
)
private data class Reading(val hz: Double, val note: String, val noteCents: Double, val rms: Double)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { UkeTunerScreen() }
    }
}

@Composable
private fun UkeTunerScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var permission by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) }
    val permissionRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permission = it }
    var presetIndex by remember { mutableIntStateOf(0) }
    var chromatic by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf<Reading?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun start() {
        if (!permission) { permissionRequest.launch(Manifest.permission.RECORD_AUDIO); return }
        if (running) return
        running = true
        error = null
        scope.launch(Dispatchers.IO) {
            val rate = 44100
            val frame = 4096
            val minSize = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            if (minSize <= 0) { error = "Audio input is unavailable."; running = false; return@launch }
            val recorder = try {
                AudioRecord(MediaRecorder.AudioSource.UNPROCESSED, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minSize, frame * 2))
            } catch (_: Exception) {
                AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minSize, frame * 2))
            }
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release(); error = "Could not start microphone."; running = false; return@launch
            }
            val buffer = ShortArray(frame)
            var stableHz: Double? = null
            var pendingHz: Double? = null
            var pendingCount = 0
            var lastValidAt = 0L
            try {
                recorder.startRecording()
                while (isActive && running) {
                    if (recorder.read(buffer, 0, frame) == frame) {
                        val samples = DoubleArray(frame) { buffer[it] / 32768.0 }
                        val rms = sqrt(samples.sumOf { it * it } / frame)
                        var hz = if (rms > 0.012) Pitch.detect(samples, rate.toDouble()) else null
                        val now = android.os.SystemClock.elapsedRealtime()
                        if (hz != null) {
                            val previous = stableHz
                            if (previous == null) {
                                stableHz = hz
                                pendingHz = null
                                pendingCount = 0
                            } else {
                                // Ignore octave/harmonic flips from the same vibrating string.
                                val octaveDelta = 1200.0 * ln(hz / previous) / ln(2.0)
                                if (octaveDelta in 1080.0..1320.0) hz /= 2.0
                                else if (octaveDelta in -1320.0..-1080.0) hz *= 2.0
                                val delta = 1200.0 * ln(hz / previous) / ln(2.0)
                                if (abs(delta) <= 90.0) {
                                    // Smooth in log-frequency space so the needle moves naturally in cents.
                                    stableHz = exp(ln(previous) * 0.72 + ln(hz) * 0.28)
                                    pendingHz = null
                                    pendingCount = 0
                                } else {
                                    // A different string must be detected consistently before switching.
                                    if (pendingHz != null && abs(1200.0 * ln(hz / pendingHz!!) / ln(2.0)) < 45.0) {
                                        pendingCount++
                                    } else {
                                        pendingHz = hz
                                        pendingCount = 1
                                    }
                                    if (pendingCount >= 3) {
                                        stableHz = pendingHz
                                        pendingHz = null
                                        pendingCount = 0
                                    }
                                }
                            }
                            lastValidAt = now
                        }
                        if (stableHz != null && now - lastValidAt < 500L) {
                            val value = stableHz!!
                            val note = Pitch.note(value)
                            reading = Reading(value, note.first, note.second, rms)
                        } else {
                            reading = null
                            stableHz = null
                            pendingHz = null
                            pendingCount = 0
                        }
                    }
                }
            } catch (_: SecurityException) { error = "Microphone permission is required." }
            catch (_: Exception) { error = "Audio capture stopped." }
            finally { try { recorder.stop() } catch (_: Exception) {}; recorder.release(); running = false }
        }
    }

    val detectedString = reading?.let { r ->
        if (chromatic) null else presets[presetIndex].strings.minByOrNull {
            abs(1200.0 * ln(r.hz / it.hz) / ln(2.0))
        }
    }
    val cents = reading?.let { r ->
        if (detectedString == null) r.noteCents else 1200.0 * ln(r.hz / detectedString.hz) / ln(2.0)
    }
    MaterialTheme(colorScheme = darkColorScheme(background = bg, surface = panel, primary = mint)) {
        Surface(Modifier.fillMaxSize(), color = bg) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 18.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("UKE TUNER", color = mint, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                Text("Automatic string detection • clear tuning guidance", color = muted, fontSize = 13.sp, modifier = Modifier.padding(top = 5.dp, bottom = 20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEachIndexed { i, p ->
                        val active = i == presetIndex && !chromatic
                        Box(Modifier.weight(1f).background(if (active) mint.copy(alpha=.15f) else panel, RoundedCornerShape(10.dp))
                            .border(1.dp, if (active) mint else panel, RoundedCornerShape(10.dp))
                            .clickable { presetIndex = i; chromatic = false }.padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center) {
                            Text(p.name, color = if (active) mint else muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth().background(panel, RoundedCornerShape(12.dp)).padding(4.dp)) {
                    listOf("Strings", "Chromatic").forEachIndexed { i, label ->
                        val active = chromatic == (i == 1)
                        Box(Modifier.weight(1f).background(if (active) Color(0xFF26334D) else panel, RoundedCornerShape(9.dp))
                            .clickable { chromatic = i == 1 }.padding(10.dp), contentAlignment = Alignment.Center) {
                            Text(label, color = if (active) Color.White else muted, fontSize = 13.sp)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(if (chromatic) "CHROMATIC MODE" else "${presets[presetIndex].name.uppercase()} TUNING", color = muted, fontSize = 11.sp, letterSpacing = 1.5.sp)
                Gauge(cents, cents != null && abs(cents) <= 3.0)
                Text(detectedString?.label ?: reading?.note ?: "—", color = Color.White, fontSize = 48.sp, fontWeight = FontWeight.Bold)
                Text(if (detectedString != null) "Detected string ${detectedString.label} • target ${detectedString.note}" else reading?.let { "${it.note} • %.2f Hz".format(it.hz) } ?: "Pluck one string at a time", color = muted, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                Text(when {
                    cents == null -> "LISTENING FOR A NOTE"
                    abs(cents) <= 3.0 -> "IN TUNE"
                    cents < 0 -> "TOO LOW  •  TIGHTEN STRING ↑"
                    else -> "TOO HIGH  •  LOOSEN STRING ↓"
                }, color = when { cents == null -> muted; abs(cents) <= 5.0 -> mint; else -> amber }, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 1.sp)
                Spacer(Modifier.height(18.dp))
                if (!chromatic) {
                    Text("AUTO-DETECTING: A • E • C • G", color = muted, fontSize = 11.sp, letterSpacing = 1.2.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        when {
                            detectedString == null -> "Pluck any one string — no selection needed"
                            cents != null && abs(cents) <= 3.0 -> "✓ ${detectedString.label} string is in tune"
                            cents != null && cents < 0 -> "Tighten the ${detectedString.label} string"
                            else -> "Loosen the ${detectedString.label} string"
                        },
                        color = if (cents != null && abs(cents) <= 3.0) mint else Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("The tuner identifies the closest string in the selected tuning.", color = muted, fontSize = 11.sp)
                } else Text("Chromatic mode detects any note from approximately D2 to F5.", color = muted, fontSize = 12.sp)
                Spacer(Modifier.height(14.dp))
                error?.let { Text(it, color = amber, fontSize = 12.sp); Spacer(Modifier.height(8.dp)) }
                Button(onClick = { if (running) running = false else start() }, modifier = Modifier.fillMaxWidth().height(54.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = if (running) Color(0xFF29354B) else mint, contentColor = if (running) Color.White else bg),
                    shape = RoundedCornerShape(14.dp)) {
                    Text(if (running) "STOP TUNER" else if (permission) "START TUNING" else "ALLOW MICROPHONE & START", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(9.dp))
                Text("Use a quiet room and pluck one string at a time.", color = muted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun Gauge(cents: Double?, inTune: Boolean) {
    val needleColor = if (inTune) mint else amber
    val movementGlow = remember { Animatable(0f) }
    var previousCents by remember { mutableStateOf<Double?>(null) }

    LaunchedEffect(cents) {
        val previous = previousCents
        if (cents != null && previous != null && abs(cents - previous) > 0.8) {
            movementGlow.snapTo(0.38f)
            movementGlow.animateTo(0f, animationSpec = tween(durationMillis = 2600))
        }
        previousCents = cents
    }

    Canvas(Modifier.fillMaxWidth().height(150.dp)) {
        val radius = minOf(size.width * 0.43f, size.height * 0.88f)
        val cx = size.width / 2f
        val cy = size.height * 0.92f
        // Upper semicircle: left through top to right.
        drawArc(Color(0xFF26334D), 180f, -180f, false, androidx.compose.ui.geometry.Offset(cx-radius, cy-radius),
            androidx.compose.ui.geometry.Size(radius*2, radius*2), style = Stroke(12.dp.toPx(), cap = StrokeCap.Round))
        for (tick in -4..4) {
            val a = Math.toRadians((270 + tick * 22.5).toDouble())
            val inner = radius - 18.dp.toPx()
            val outer = radius - 7.dp.toPx()
            drawLine(if (tick == 0) mint else muted, androidx.compose.ui.geometry.Offset(cx+cos(a).toFloat()*inner, cy+sin(a).toFloat()*inner),
                androidx.compose.ui.geometry.Offset(cx+cos(a).toFloat()*outer, cy+sin(a).toFloat()*outer), 2.dp.toPx(), cap = StrokeCap.Round)
        }
        // A soft halo briefly appears at the pivot while the needle is moving.
        if (movementGlow.value > 0f) {
            val haloRadius = 28.dp.toPx()
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(needleColor.copy(alpha = movementGlow.value), needleColor.copy(alpha = 0f)),
                    center = androidx.compose.ui.geometry.Offset(cx, cy),
                    radius = haloRadius
                ),
                radius = haloRadius,
                center = androidx.compose.ui.geometry.Offset(cx, cy)
            )
        }
        val bounded = (cents ?: 0.0).coerceIn(-35.0, 35.0)
        val a = Math.toRadians(270.0 + bounded * (90.0 / 35.0))
        val end = androidx.compose.ui.geometry.Offset(cx+cos(a).toFloat()*(radius-25.dp.toPx()), cy+sin(a).toFloat()*(radius-25.dp.toPx()))
        drawLine(needleColor, androidx.compose.ui.geometry.Offset(cx,cy), end, 3.dp.toPx(), cap = StrokeCap.Round)
        drawCircle(needleColor, 7.dp.toPx(), androidx.compose.ui.geometry.Offset(cx,cy))
    }
}

private object Pitch {
    fun detect(input: DoubleArray, sampleRate: Double): Double? {
        val n = input.size
        val mean = input.average()
        val x = DoubleArray(n) { input[it] - mean }
        if (x.sumOf { it*it } / n < 0.00002) return null
        val minLag = (sampleRate / 700.0).toInt()
        val maxLag = (sampleRate / 75.0).toInt().coerceAtMost(n/2)
        val corr = DoubleArray(maxLag + 1)
        for (lag in minLag..maxLag) {
            var sum = 0.0; var aa = 0.0; var bb = 0.0
            for (i in 0 until n-lag) { val a=x[i]; val b=x[i+lag]; sum+=a*b; aa+=a*a; bb+=b*b }
            corr[lag] = if (aa > 0 && bb > 0) sum / sqrt(aa*bb) else 0.0
        }
        var bestLag = -1; var best = 0.84
        for (lag in minLag..maxLag) if (corr[lag] > best && corr[lag] >= corr[lag-1] && (lag == maxLag || corr[lag] >= corr[lag+1])) {
            best = corr[lag]; bestLag = lag
        }
        if (bestLag < 0) return null
        val denom = corr[bestLag-1] - 2*corr[bestLag] + corr[min(bestLag+1,maxLag)]
        val offset = if (abs(denom) > 1e-12) .5*(corr[bestLag-1]-corr[min(bestLag+1,maxLag)])/denom else 0.0
        val hz = sampleRate / (bestLag + offset.coerceIn(-.5,.5))
        return hz.takeIf { it in 75.0..700.0 }
    }
    fun note(hz: Double): Pair<String,Double> {
        val midi = (69 + 12*ln(hz/440.0)/ln(2.0)).roundToInt()
        val target = 440.0 * 2.0.pow((midi-69)/12.0)
        val cents = 1200*ln(hz/target)/ln(2.0)
        val names = arrayOf("C","C♯","D","D♯","E","F","F♯","G","G♯","A","A♯","B")
        return names[Math.floorMod(midi,12)] + (midi/12-1) to cents
    }
}
