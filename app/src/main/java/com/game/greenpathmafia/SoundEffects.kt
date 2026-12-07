package com.game.greenpathmafia

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SoundEffects {
    var isMuted: Boolean = false

    fun playClick() = playTone(freqStart = 620.0, freqEnd = 740.0, durationMs = 55, volume = 0.25)

    fun playTaunt() = playTone(freqStart = 480.0, freqEnd = 860.0, durationMs = 130, volume = 0.35)

    fun playBell() {
        if (isMuted) return
        Thread {
            playRawWave(440.0, 436.0, 550, 0.5)
            Thread.sleep(160)
            playRawWave(554.0, 550.0, 650, 0.45)
        }.start()
    }

    fun playKill() = playTone(freqStart = 170.0, freqEnd = 55.0, durationMs = 240, volume = 0.6)

    fun playTreasure() {
        if (isMuted) return
        Thread {
            playRawWave(523.25, 523.25, 90, 0.35)
            playRawWave(659.25, 659.25, 90, 0.35)
            playRawWave(783.99, 1046.5, 220, 0.4)
        }.start()
    }

    fun playPhaseShift(isNight: Boolean) {
        if (isNight) {
            playTone(freqStart = 390.0, freqEnd = 220.0, durationMs = 340, volume = 0.35)
        } else {
            playTone(freqStart = 280.0, freqEnd = 520.0, durationMs = 340, volume = 0.35)
        }
    }

    private fun playTone(freqStart: Double, freqEnd: Double, durationMs: Int, volume: Double) {
        if (isMuted) return
        Thread {
            playRawWave(freqStart, freqEnd, durationMs, volume)
        }.start()
    }

    private fun playRawWave(freqStart: Double, freqEnd: Double, durationMs: Int, volume: Double) {
        try {
            val sampleRate = 22050
            val numSamples = (durationMs * sampleRate) / 1000
            val buffer = ShortArray(numSamples)

            for (i in 0 until numSamples) {
                val progress = i.toDouble() / numSamples
                val freq = freqStart + (freqEnd - freqStart) * progress
                val envelope = exp(-3.2 * progress)
                val sample = sin(2.0 * PI * i * freq / sampleRate) * volume * envelope
                buffer[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(
                    Short.MIN_VALUE.toInt(),
                    Short.MAX_VALUE.toInt()
                ).toShort()
            }

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(buffer.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(buffer, 0, buffer.size)
            track.play()
            Thread.sleep(durationMs.toLong() + 30)
            track.release()
        } catch (_: Exception) {
        }
    }
}
