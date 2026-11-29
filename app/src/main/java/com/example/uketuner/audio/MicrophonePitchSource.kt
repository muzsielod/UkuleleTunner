// SPDX-License-Identifier: GPL-2.0-or-later
package com.example.uketuner.audio

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import com.example.uketuner.data.PitchReading
import com.example.uketuner.data.centsBetween
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

class MicrophonePitchSource {
    suspend fun listen(
        onReading: (PitchReading?) -> Unit,
        onError: (String) -> Unit
    ) = withContext(Dispatchers.IO) {
        var recorder: AudioRecord? = null
        var recordingStarted = false

        try {
            val minimumBufferSize = AudioRecord.getMinBufferSize(
                SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )

            if (minimumBufferSize <= 0) {
                notifyError(onError, "Audio input is unavailable.")
                return@withContext
            }

            recorder = createRecorder(
                bufferSize = maxOf(minimumBufferSize, FRAME_SIZE * 2)
            )

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                notifyError(onError, "Could not start microphone.")
                return@withContext
            }

            val sampleBuffer = ShortArray(FRAME_SIZE)
            val stabilizer = PitchStabilizer()

            recorder.startRecording()
            recordingStarted = true
            if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                throw IllegalStateException("Microphone did not enter recording state.")
            }

            while (currentCoroutineContext().isActive) {
                val samplesRead = recorder.read(sampleBuffer, 0, FRAME_SIZE)
                when {
                    samplesRead == FRAME_SIZE -> Unit
                    samplesRead >= 0 -> continue
                    samplesRead == AudioRecord.ERROR_DEAD_OBJECT ->
                        throw IllegalStateException("Microphone connection was interrupted.")
                    else -> throw IllegalStateException("Microphone read failed (code $samplesRead).")
                }

                val samples = DoubleArray(FRAME_SIZE) {
                    sampleBuffer[it] / PCM_SCALE
                }
                val rmsLevel = sqrt(samples.sumOf { it * it } / FRAME_SIZE)
                val detectedFrequencyHz = if (rmsLevel > MIN_RMS_LEVEL) {
                    PitchDetector.estimateFrequencyHz(samples, SAMPLE_RATE_HZ.toDouble())
                } else {
                    null
                }

                val now = SystemClock.elapsedRealtime()
                if (detectedFrequencyHz != null) {
                    stabilizer.accept(detectedFrequencyHz, now)
                }

                val stableFrequencyHz = stabilizer.frequencyAt(now)
                val reading = stableFrequencyHz?.let { frequencyHz ->
                    val note = PitchDetector.describeNote(frequencyHz)
                    PitchReading(
                        frequencyHz = frequencyHz,
                        noteName = note.name,
                        noteCents = note.centsFromNote,
                        rmsLevel = rmsLevel
                    )
                }

                notifyReading(onReading, reading)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: SecurityException) {
            notifyError(onError, "Microphone permission is required.")
        } catch (failure: Exception) {
            notifyError(onError, failure.message ?: "Audio capture stopped.")
        } finally {
            recorder?.let { audioRecord ->
                if (recordingStarted) {
                    runCatching { audioRecord.stop() }
                }
                audioRecord.release()
            }
        }
    }

    private fun createRecorder(bufferSize: Int): AudioRecord {
        val unprocessedRecorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.UNPROCESSED,
                SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize
            )
        }.getOrNull()

        if (unprocessedRecorder?.state == AudioRecord.STATE_INITIALIZED) {
            return unprocessedRecorder
        }

        unprocessedRecorder?.release()

        return AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize
        )
    }

    private suspend fun notifyReading(
        callback: (PitchReading?) -> Unit,
        reading: PitchReading?
    ) {
        withContext(Dispatchers.Main.immediate) {
            callback(reading)
        }
    }

    private suspend fun notifyError(
        callback: (String) -> Unit,
        message: String
    ) {
        withContext(Dispatchers.Main.immediate) {
            callback(message)
        }
    }

    private class PitchStabilizer {
        private var stableFrequencyHz: Double? = null
        private var pendingFrequencyHz: Double? = null
        private var pendingReadingCount = 0
        private var lastValidReadingAt = 0L

        fun accept(rawFrequencyHz: Double, timestamp: Long) {
            var adjustedFrequencyHz = rawFrequencyHz
            val previousFrequencyHz = stableFrequencyHz

            if (previousFrequencyHz == null) {
                stableFrequencyHz = adjustedFrequencyHz
                clearPendingReading()
            } else {
                adjustedFrequencyHz = correctOctaveJump(
                    adjustedFrequencyHz,
                    previousFrequencyHz
                )

                val differenceInCents = centsBetween(
                    adjustedFrequencyHz,
                    previousFrequencyHz
                )

                if (abs(differenceInCents) <= MAX_SMOOTHING_DISTANCE_CENTS) {
                    stableFrequencyHz = smoothFrequency(
                        previousFrequencyHz,
                        adjustedFrequencyHz
                    )
                    clearPendingReading()
                } else {
                    trackConsistentNewFrequency(adjustedFrequencyHz)
                }
            }

            lastValidReadingAt = timestamp
        }

        fun frequencyAt(timestamp: Long): Double? {
            val frequency = stableFrequencyHz
            return if (frequency != null && timestamp - lastValidReadingAt < READING_HOLD_MILLIS) {
                frequency
            } else {
                reset()
                null
            }
        }

        private fun trackConsistentNewFrequency(frequencyHz: Double) {
            val pending = pendingFrequencyHz
            val matchesPending = pending != null &&
                abs(centsBetween(frequencyHz, pending)) < CONSISTENCY_DISTANCE_CENTS

            if (matchesPending) {
                pendingReadingCount++
            } else {
                pendingFrequencyHz = frequencyHz
                pendingReadingCount = 1
            }

            if (pendingReadingCount >= REQUIRED_CONSISTENT_READINGS) {
                stableFrequencyHz = pendingFrequencyHz
                clearPendingReading()
            }
        }

        private fun correctOctaveJump(
            frequencyHz: Double,
            previousFrequencyHz: Double
        ): Double {
            val octaveDifference = centsBetween(frequencyHz, previousFrequencyHz)

            return when {
                octaveDifference in OCTAVE_MIN_CENTS..OCTAVE_MAX_CENTS ->
                    frequencyHz / 2.0
                octaveDifference in -OCTAVE_MAX_CENTS..-OCTAVE_MIN_CENTS ->
                    frequencyHz * 2.0
                else -> frequencyHz
            }
        }

        private fun smoothFrequency(previousHz: Double, currentHz: Double): Double =
            exp(
                ln(previousHz) * PREVIOUS_FREQUENCY_WEIGHT +
                    ln(currentHz) * NEW_FREQUENCY_WEIGHT
            )

        private fun clearPendingReading() {
            pendingFrequencyHz = null
            pendingReadingCount = 0
        }

        private fun reset() {
            stableFrequencyHz = null
            clearPendingReading()
            lastValidReadingAt = 0L
        }
    }

    private companion object {
        const val SAMPLE_RATE_HZ = 44_100
        const val FRAME_SIZE = 4_096
        const val PCM_SCALE = 32_768.0
        const val MIN_RMS_LEVEL = 0.012

        const val READING_HOLD_MILLIS = 500L
        const val MAX_SMOOTHING_DISTANCE_CENTS = 90.0
        const val CONSISTENCY_DISTANCE_CENTS = 45.0
        const val REQUIRED_CONSISTENT_READINGS = 3

        const val PREVIOUS_FREQUENCY_WEIGHT = 0.72
        const val NEW_FREQUENCY_WEIGHT = 0.28
        const val OCTAVE_MIN_CENTS = 1_080.0
        const val OCTAVE_MAX_CENTS = 1_320.0
    }
}
