package com.github.libretube.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.UnhandledAudioFormatException
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Evens out the volume between videos using the loudness YouTube reports for each audio format
 * (`PipedStream.loudnessDb`): turns the audio up or down to YouTube's loudness target, then
 * limits its peaks to [CEILING_DBFS]. Add it to the player's audio sink.
 *
 * The limiter keeps loud moments, and quiet audio that was turned up a lot, from clipping or
 * jumping far above the target. It looks [LOOKAHEAD_MS] ahead, so it starts turning the audio
 * down smoothly before a peak, which delays the audio by that much, and it lets the audio back up
 * over about [RELEASE_MS].
 *
 * The gain and [enabled] may be changed at any time from another thread. This doesn't change the
 * player's volume, which the sleep timer fades out.
 */
@UnstableApi
class LoudnessNormalizer : BaseAudioProcessor() {
    /** Whether to change the audio at all. Otherwise it only passes through the lookahead delay. */
    @Volatile
    var enabled = false

    @Volatile
    private var gainDb = 0f

    private var channelCount = 0
    private var lookaheadFrames = 0
    private var releaseCoefficient = 0f

    /** The last [lookaheadFrames] input frames, as a ring buffer. */
    private var delayLine = FloatArray(0)
    private var delayPosition = 0

    /** The current frame's delayed samples, one per channel. */
    private var delayedFrame = FloatArray(0)

    private var windowMinimum = SlidingMinimum(1)
    private var releasedGain = 1f

    /** The last values of [releasedGain], averaged so that the gain changes smoothly. */
    private var smoothingWindow = FloatArray(0)
    private var smoothingPosition = 0
    private var smoothingSum = 0.0

    /**
     * Applies the gain that brings audio of the given loudness to the target, turning it up by
     * at most [maxBoostDb] if that isn't null.
     */
    fun setLoudness(loudnessDb: Float?, maxBoostDb: Float? = null) {
        gainDb = gainDb(loudnessDb, maxBoostDb)
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            throw UnhandledAudioFormatException(inputAudioFormat)
        }
        return inputAudioFormat
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        val sampleRate = inputAudioFormat.sampleRate
        channelCount = inputAudioFormat.channelCount
        lookaheadFrames = (sampleRate * LOOKAHEAD_MS / 1000).coerceAtLeast(1)
        releaseCoefficient = 1 - exp(-1000f / (RELEASE_MS * sampleRate))

        delayLine = FloatArray(lookaheadFrames * channelCount)
        delayedFrame = FloatArray(channelCount)
        delayPosition = 0

        // A peak is held for the lookahead and its average for as long again, so that the
        // averaged gain is at its lowest when the peak leaves the delay line.
        val windowFrames = lookaheadFrames + 1
        windowMinimum = SlidingMinimum(windowFrames)
        releasedGain = 1f
        smoothingWindow = FloatArray(windowFrames) { 1f }
        smoothingPosition = 0
        smoothingSum = windowFrames.toDouble()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val is16Bit = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT
        val frameCount = inputBuffer.remaining() / inputAudioFormat.bytesPerFrame
        val output = replaceOutputBuffer(frameCount * inputAudioFormat.bytesPerFrame)

        val enabled = enabled
        val gain = if (enabled) 10f.pow(gainDb / 20) else 1f
        val ceiling = 10f.pow(CEILING_DBFS / 20)

        repeat(frameCount) {
            var peak = 0f
            val frameStart = delayPosition * channelCount
            for (channel in 0 until channelCount) {
                val sample = if (is16Bit) inputBuffer.getShort() / 32768f else inputBuffer.getFloat()
                // Swap the new sample into the delay line and take out the one from a lookahead ago.
                val delayed = delayLine[frameStart + channel]
                delayLine[frameStart + channel] = sample
                delayedFrame[channel] = delayed
                peak = maxOf(peak, abs(sample))
            }
            delayPosition = (delayPosition + 1) % lookaheadFrames

            val boostedPeak = peak * gain
            val neededGain = if (enabled && boostedPeak > ceiling) ceiling / boostedPeak else 1f
            val heldGain = windowMinimum.add(neededGain)
            releasedGain = if (heldGain < releasedGain) {
                heldGain
            } else {
                releasedGain + (heldGain - releasedGain) * releaseCoefficient
            }

            smoothingSum += releasedGain - smoothingWindow[smoothingPosition]
            smoothingWindow[smoothingPosition] = releasedGain
            smoothingPosition = (smoothingPosition + 1) % smoothingWindow.size
            val limiterGain = (smoothingSum / smoothingWindow.size).toFloat().coerceAtMost(1f)

            for (channel in 0 until channelCount) {
                val sample = delayedFrame[channel] * gain * limiterGain
                if (is16Bit) {
                    output.putShort((sample * 32768f).roundToInt().coerceIn(-32768, 32767).toShort())
                } else {
                    output.putFloat(sample)
                }
            }
        }
        output.flip()
    }

    /** The minimum of the last few values added, in constant time per value. */
    private class SlidingMinimum(private val size: Int) {
        // One more slot than the window, for the value added before the oldest one is dropped.
        private val capacity = size + 1
        private val values = FloatArray(capacity)
        private val indices = LongArray(capacity)
        private var head = 0
        private var count = 0
        private var nextIndex = 0L

        fun add(value: Float): Float {
            // Drop values that can no longer be the minimum: older ones that aren't smaller.
            while (count > 0 && values[(head + count - 1) % capacity] >= value) count--
            val tail = (head + count) % capacity
            values[tail] = value
            indices[tail] = nextIndex
            count++
            // Drop the oldest value once it has left the window.
            if (indices[head] <= nextIndex - size) {
                head = (head + 1) % capacity
                count--
            }
            nextIndex++
            return values[head]
        }
    }

    companion object {
        /**
         * The highest level the limiter lets samples reach, in dB relative to full scale. Audio
         * at YouTube's loudness target of -14 LKFS typically peaks about 1 to 6 dB below full
         * scale, so this turns the loudest peaks of ordinary audio down by a few dB at most, while
         * it holds back the much higher peaks of quiet, dynamic audio that was turned up a lot.
         */
        const val CEILING_DBFS = -3f

        const val LOOKAHEAD_MS = 5
        const val RELEASE_MS = 100f

        /**
         * The gain in dB that brings audio of the given loudness to YouTube's loudness target,
         * at most [maxBoostDb] if that isn't null, or 0 if the loudness isn't known.
         */
        fun gainDb(loudnessDb: Float?, maxBoostDb: Float? = null): Float {
            if (loudnessDb == null) return 0f
            val gainDb = -loudnessDb
            return if (maxBoostDb == null) gainDb else gainDb.coerceAtMost(maxBoostDb)
        }
    }
}
