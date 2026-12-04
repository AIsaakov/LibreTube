package com.github.libretube.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin

@UnstableApi
class LoudnessNormalizerTest {
    private val sampleRate = 48000
    private val lookaheadFrames = sampleRate * LoudnessNormalizer.LOOKAHEAD_MS / 1000
    private val ceiling = 10f.pow(LoudnessNormalizer.CEILING_DBFS / 20)

    @Test
    fun `turns audio louder than the target down by the difference`() {
        assertEquals(-6.5f, LoudnessNormalizer.gainDb(6.5f), 0f)
    }

    @Test
    fun `turns audio quieter than the target up by the difference`() {
        assertEquals(17.42f, LoudnessNormalizer.gainDb(-17.42f), 0f)
    }

    @Test
    fun `turns quiet audio up by at most the maximum boost`() {
        assertEquals(10f, LoudnessNormalizer.gainDb(-17.42f, maxBoostDb = 10f), 0f)
    }

    @Test
    fun `turns loud audio down whatever the maximum boost`() {
        assertEquals(-6.5f, LoudnessNormalizer.gainDb(6.5f, maxBoostDb = 0f), 0f)
    }

    @Test
    fun `leaves audio of unknown loudness unchanged`() {
        assertEquals(0f, LoudnessNormalizer.gainDb(null), 0f)
    }

    @Test
    fun `passes audio through unchanged, only delayed, when disabled`() {
        val normalizer = configured(C.ENCODING_PCM_16BIT)
        normalizer.setLoudness(-20f)

        val input = ShortArray(1000) { (it * 37 % 20000 - 10000).toShort() }
        val output = process16Bit(normalizer, input)

        assertArrayEquals(ShortArray(lookaheadFrames), output.copyOfRange(0, lookaheadFrames))
        assertArrayEquals(
            input.copyOfRange(0, input.size - lookaheadFrames),
            output.copyOfRange(lookaheadFrames, output.size)
        )
    }

    @Test
    fun `turns loud audio down`() {
        val normalizer = configured(C.ENCODING_PCM_16BIT, enabled = true)
        normalizer.setLoudness(20f)

        val output = process16Bit(normalizer, ShortArray(2000) { 10000 })

        assertTrue(output.drop(lookaheadFrames).all { it == 1000.toShort() })
    }

    @Test
    fun `turns quiet audio up without limiting it while it stays below the ceiling`() {
        val normalizer = configured(C.ENCODING_PCM_FLOAT, enabled = true)
        normalizer.setLoudness(-17.42f)

        val output = processFloat(normalizer, sine(0.05f, sampleRate))

        val expectedPeak = 0.05f * 10f.pow(17.42f / 20)
        assertEquals(expectedPeak, output.maxOf { abs(it) }, 0.001f)
    }

    @Test
    fun `limits the peaks of audio turned up past the ceiling`() {
        val normalizer = configured(C.ENCODING_PCM_FLOAT, enabled = true)
        normalizer.setLoudness(-17.42f)

        val output = processFloat(normalizer, sine(0.5f, sampleRate))

        assertTrue(output.all { abs(it) <= ceiling + 1e-4f })
        // Once the limiter has settled, the peaks sit at the ceiling rather than far below it.
        val settled = output.copyOfRange(sampleRate / 2, sampleRate)
        assertEquals(ceiling, settled.maxOf { abs(it) }, 0.01f)
    }

    @Test
    fun `limits 16-bit audio without clipping it`() {
        val normalizer = configured(C.ENCODING_PCM_16BIT, enabled = true)
        normalizer.setLoudness(-17.42f)

        val input = sine(0.5f, sampleRate).map { (it * 32767).toInt().toShort() }.toShortArray()
        val output = process16Bit(normalizer, input)

        assertTrue(output.all { abs(it.toInt()) <= ceiling * 32768 + 1 })
    }

    @Test
    fun `lets quiet audio back up soon after a short loud peak`() {
        val normalizer = configured(C.ENCODING_PCM_FLOAT, enabled = true)
        normalizer.setLoudness(-10f)

        val input = sine(0.05f, sampleRate)
        for (i in 10000 until 10100) input[i] = if (i % 2 == 0) 0.9f else -0.9f
        val output = processFloat(normalizer, input)

        assertTrue(output.all { abs(it) <= ceiling + 1e-4f })
        val half = output.copyOfRange(sampleRate / 2, sampleRate)
        assertEquals(0.05f * 10f.pow(10f / 20), half.maxOf { abs(it) }, 0.002f)
    }

    @Test
    fun `limits audio of unknown loudness`() {
        val normalizer = configured(C.ENCODING_PCM_FLOAT, enabled = true)
        normalizer.setLoudness(null)

        val output = processFloat(normalizer, sine(1f, sampleRate))

        assertTrue(output.all { abs(it) <= ceiling + 1e-4f })
    }

    private fun configured(encoding: Int, enabled: Boolean = false) = LoudnessNormalizer().apply {
        configure(AudioProcessor.AudioFormat(sampleRate, 1, encoding))
        flush(AudioProcessor.StreamMetadata.DEFAULT)
        this.enabled = enabled
    }

    /** One second of a 1 kHz sine wave with the given peak, as float samples. */
    private fun sine(peak: Float, frames: Int) =
        FloatArray(frames) { peak * sin(2 * PI * 1000 * it / sampleRate).toFloat() }

    private fun process16Bit(normalizer: LoudnessNormalizer, samples: ShortArray): ShortArray {
        val input = ByteBuffer.allocateDirect(samples.size * 2).order(ByteOrder.nativeOrder())
        samples.forEach { input.putShort(it) }
        input.flip()
        normalizer.queueInput(input)

        val output = normalizer.output.asShortBuffer()
        return ShortArray(output.remaining()).also { output.get(it) }
    }

    private fun processFloat(normalizer: LoudnessNormalizer, samples: FloatArray): FloatArray {
        val input = ByteBuffer.allocateDirect(samples.size * 4).order(ByteOrder.nativeOrder())
        samples.forEach { input.putFloat(it) }
        input.flip()
        normalizer.queueInput(input)

        val output = normalizer.output.asFloatBuffer()
        return FloatArray(output.remaining()).also { output.get(it) }
    }
}
