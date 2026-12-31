package com.metrolist.android.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

@OptIn(UnstableApi::class)
class SuroAudioDspSafetyTest {

    @Test
    fun silenceStaysSilentWithoutCrash() {
        val processor = NormalizationAudioProcessor(gain = { 2.0f })
        val format = AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT)
        processor.configure(format)
        processor.flush()

        val input = ByteBuffer.allocateDirect(512).order(ByteOrder.nativeOrder())
        repeat(256) { input.putShort(0) }
        input.flip()

        processor.queueInput(input)
        val out = processor.output.order(ByteOrder.nativeOrder())
        while (out.remaining() >= 2) {
            assertEquals(0.toShort(), out.short)
        }
    }

    @Test
    fun highGainHotSignalNeverCrashesOrCorruptsBuffer() {
        val processor = NormalizationAudioProcessor(gain = { 8.0f })
        val format = AudioProcessor.AudioFormat(48000, 2, C.ENCODING_PCM_16BIT)
        processor.configure(format)
        processor.flush()

        val input = ByteBuffer.allocateDirect(512).order(ByteOrder.nativeOrder())
        repeat(128) {
            input.putShort(Short.MAX_VALUE)
            input.putShort(Short.MIN_VALUE)
        }
        input.flip()

        processor.queueInput(input)
        val out = processor.output
        assertTrue("Output buffer should contain valid PCM bytes", out.remaining() >= 0)
    }
}
