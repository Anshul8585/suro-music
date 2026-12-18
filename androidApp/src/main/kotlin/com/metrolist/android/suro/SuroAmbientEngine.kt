package com.metrolist.android.suro

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sin
import kotlin.random.Random

enum class SuroAmbientMode(
    val label: String,
) {
    OFF("Off"),
    RAIN("Rain"),
    VINYL("Vinyl"),
    FIREPLACE("Fireplace"),
}

data class SuroAmbientState(
    val mode: SuroAmbientMode = SuroAmbientMode.OFF,
    val volume: Float = 0.35f,
)

object SuroAmbientEngine {
    private const val SAMPLE_RATE = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playJob: Job? = null

    private val _state = MutableStateFlow(SuroAmbientState())
    val state: StateFlow<SuroAmbientState> = _state.asStateFlow()

    fun setMode(mode: SuroAmbientMode) {
        if (_state.value.mode == mode) return
        _state.value = _state.value.copy(mode = mode)
        if (mode == SuroAmbientMode.OFF) {
            stop()
        } else {
            start(mode)
        }
    }

    fun setVolume(volume: Float) {
        _state.value = _state.value.copy(volume = volume.coerceIn(0f, 1f))
    }

    private fun start(mode: SuroAmbientMode) {
        playJob?.cancel()
        playJob =
            scope.launch {
                val minBuf =
                    AudioTrack.getMinBufferSize(
                        SAMPLE_RATE,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                    )
                val bufferSize = maxOf(minBuf, 4096)
                val track =
                    AudioTrack
                        .Builder()
                        .setAudioAttributes(
                            AudioAttributes
                                .Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build(),
                        ).setAudioFormat(
                            AudioFormat
                                .Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(SAMPLE_RATE)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build(),
                        ).setBufferSizeInBytes(bufferSize)
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build()

                val pcm = ShortArray(1024)
                var lp = 0f
                var lp2 = 0f
                var phase = 0.0

                try {
                    track.play()
                    while (isActive) {
                        val vol = _state.value.volume * 0.42f
                        for (i in pcm.indices) {
                            val white = Random.nextFloat() * 2f - 1f
                            val sample =
                                when (mode) {
                                    SuroAmbientMode.RAIN -> {
                                        lp += 0.14f * (white - lp)
                                        lp2 += 0.04f * (lp - lp2)
                                        (lp * 0.65f + lp2 * 0.85f)
                                    }

                                    SuroAmbientMode.VINYL -> {
                                        lp += 0.06f * (white - lp)
                                        phase += 2.0 * Math.PI * 55.0 / SAMPLE_RATE
                                        val hum = (sin(phase) * 0.04).toFloat()
                                        val pop = if (Random.nextFloat() < 0.0018f) (Random.nextFloat() * 1.4f - 0.7f) else 0f
                                        lp * 0.28f + hum + pop
                                    }

                                    SuroAmbientMode.FIREPLACE -> {
                                        lp += 0.035f * (white - lp)
                                        val crackle =
                                            if (Random.nextFloat() < 0.0024f) (Random.nextFloat() * 1.3f - 0.65f) else 0f
                                        lp * 1.15f + crackle
                                    }

                                    SuroAmbientMode.OFF -> 0f
                                }
                            val scaled = (sample * vol * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            pcm[i] = scaled.toShort()
                        }
                        track.write(pcm, 0, pcm.size)
                    }
                } finally {
                    runCatching {
                        track.stop()
                        track.release()
                    }
                }
            }
    }

    fun stop() {
        playJob?.cancel()
        playJob = null
    }
}
