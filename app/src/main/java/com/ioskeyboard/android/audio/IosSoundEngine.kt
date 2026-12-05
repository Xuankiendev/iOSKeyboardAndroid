package com.ioskeyboard.android.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Synthesizes crisp, ultra-short iPhone-style mechanical "tock" key clicks in memory.
 * Three subtle pitch variations: letter key, spacebar, and backspace/modifier.
 */
class IosSoundEngine {

    enum class ClickType {
        LETTER,
        SPACE,
        MODIFIER
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sampleRate = 44100

    private val letterPcm: ShortArray by lazy { generateClickPcm(freqHz = 1850.0, bodyHz = 520.0, durationMs = 11, amp = 0.28) }
    private val spacePcm: ShortArray by lazy { generateClickPcm(freqHz = 1250.0, bodyHz = 360.0, durationMs = 13, amp = 0.30) }
    private val modPcm: ShortArray by lazy { generateClickPcm(freqHz = 1480.0, bodyHz = 410.0, durationMs = 12, amp = 0.28) }

    fun play(type: ClickType) {
        scope.launch {
            val pcm = when (type) {
                ClickType.LETTER -> letterPcm
                ClickType.SPACE -> spacePcm
                ClickType.MODIFIER -> modPcm
            }
            playPcm(pcm)
        }
    }

    private fun generateClickPcm(
        freqHz: Double,
        bodyHz: Double,
        durationMs: Int,
        amp: Double
    ): ShortArray {
        val numSamples = (sampleRate * durationMs) / 1000
        val samples = ShortArray(numSamples)
        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            // Fast exponential decay for crisp iOS "tock" transient
            val envFast = exp(-t * 520.0)
            val envBody = exp(-t * 280.0)
            val highTransient = sin(2.0 * PI * freqHz * t) * envFast * 0.55
            val bodyTone = sin(2.0 * PI * bodyHz * t) * envBody * 0.45
            val sample = (highTransient + bodyTone) * amp
            samples[i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return samples
    }

    private fun playPcm(pcm: ShortArray) {
        try {
            val byteLen = pcm.size * 2
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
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
                .setBufferSizeInBytes(byteLen.coerceAtLeast(AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)))
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep(25)
            track.stop()
            track.release()
        } catch (_: Exception) {
            // Ignore audio hardware hiccups on some devices
        }
    }
}
