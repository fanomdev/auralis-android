// VocalCancelAudioProcessor.kt

package com.mochyy.mochymusic.playback.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/**
 * Vocal reduction for stereo songs: center-panned material (usually the lead vocal) is cancelled
 * by keeping the difference between the two channels. This is a karaoke trick, not AI separation:
 * it only works when the vocal sits in the middle and the music is wide. Mono and surround tracks
 * pass through untouched.
 */
@UnstableApi
@Suppress("DEPRECATION")
class VocalCancelAudioProcessor(
    private val enabled: () -> Boolean,
    private val strength: () -> Float,
) : AudioProcessor {

    private var inputFormat = AudioProcessor.AudioFormat.NOT_SET
    private var work: ByteBuffer = ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
    private var outputBuffer: ByteBuffer = EMPTY_BUFFER
    private var inputEnded = false

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount != 2) {
            inputFormat = AudioProcessor.AudioFormat.NOT_SET
            return AudioProcessor.AudioFormat.NOT_SET
        }
        inputFormat = inputAudioFormat
        return inputAudioFormat
    }

    override fun isActive(): Boolean = inputFormat != AudioProcessor.AudioFormat.NOT_SET && enabled()

    fun canBypass(): Boolean = inputFormat == AudioProcessor.AudioFormat.NOT_SET || !enabled()

    override fun queueInput(inputBuffer: ByteBuffer) {
        val bytes = inputBuffer.remaining()
        if (bytes == 0) return
        val frames = bytes / 4
        if (frames == 0) {
            inputBuffer.position(inputBuffer.limit())
            return
        }
        if (work.capacity() < bytes) {
            work = ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder())
        } else {
            work.clear()
        }

        val amount = strength().coerceIn(0f, 1f)
        val keep = 1f - amount
        val source = inputBuffer.asShortBuffer()
        val target = work.asShortBuffer()
        for (frame in 0 until frames) {
            val left = source.get(frame * 2).toInt()
            val right = source.get(frame * 2 + 1).toInt()
            val side = (left - right) / 2f
            val newLeft = (left * keep + side * amount).roundToInt().coerceIn(-32768, 32767)
            val newRight = (right * keep - side * amount).roundToInt().coerceIn(-32768, 32767)
            target.put(frame * 2, newLeft.toShort())
            target.put(frame * 2 + 1, newRight.toShort())
        }
        inputBuffer.position(inputBuffer.position() + frames * 4)
        work.position(0)
        work.limit(frames * 4)
        outputBuffer = work
    }

    override fun queueEndOfStream() {
        inputEnded = true
    }

    override fun getOutput(): ByteBuffer {
        val out = outputBuffer
        outputBuffer = EMPTY_BUFFER
        return out
    }

    override fun isEnded(): Boolean = inputEnded && outputBuffer === EMPTY_BUFFER

    @Deprecated("Deprecated in Java")
    override fun flush() {
        outputBuffer = EMPTY_BUFFER
        inputEnded = false
    }

    override fun reset() {
        outputBuffer = EMPTY_BUFFER
        inputEnded = false
        inputFormat = AudioProcessor.AudioFormat.NOT_SET
    }

    private companion object {
        val EMPTY_BUFFER: ByteBuffer = ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
    }
}
