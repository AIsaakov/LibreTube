package com.github.libretube.api

import com.github.libretube.api.YoutubeLoudnessReader.FormatKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.extractor.services.youtube.extractors.YoutubeStreamExtractor

class YoutubeLoudnessReaderTest {
    // Trimmed from the visionOS player response for Sintel (eRsGyueVLvQ). The extractor's
    // JsonObject and JsonArray are a Map and a List, so plain Kotlin collections stand in for them.
    private val adaptiveFormats = listOf(
        mapOf("itag" to 399, "mimeType" to "video/mp4; codecs=\"av01.0.08M.08\""),
        mapOf(
            "itag" to 140,
            "mimeType" to "audio/mp4; codecs=\"mp4a.40.2\"",
            "loudnessDb" to -2.040001
        ),
        mapOf(
            "itag" to 140,
            "mimeType" to "audio/mp4; codecs=\"mp4a.40.2\"",
            "isDrc" to true,
            "loudnessDb" to -4.1499996
        ),
        mapOf(
            "itag" to 251,
            "mimeType" to "audio/webm; codecs=\"opus\"",
            "loudnessDb" to -2.0499992,
            "audioTrack" to mapOf("id" to "en.4", "displayName" to "English original")
        ),
        mapOf("itag" to 250, "mimeType" to "audio/webm; codecs=\"opus\"")
    )

    @Test
    fun `reads the loudness of each audio format by itag, DRC flag and audio track`() {
        val loudness = YoutubeLoudnessReader.parseAdaptiveFormats(adaptiveFormats)

        assertEquals(
            mapOf(
                FormatKey(140, isDrc = false, audioTrackId = null) to -2.040001f,
                FormatKey(140, isDrc = true, audioTrackId = null) to -4.1499996f,
                FormatKey(251, isDrc = false, audioTrackId = "en.4") to -2.0499992f
            ),
            loudness
        )
    }

    @Test
    fun `returns nothing when there are no adaptive formats`() {
        assertEquals(emptyMap<FormatKey, Float>(), YoutubeLoudnessReader.parseAdaptiveFormats(null))
    }

    // Fails when an extractor update renames the fields the reader depends on, which would
    // otherwise silently turn loudness normalization off.
    @Test
    fun `the extractor still has the streaming data fields`() {
        for (fieldName in YoutubeLoudnessReader.STREAMING_DATA_FIELDS) {
            val field = YoutubeStreamExtractor::class.java.getDeclaredField(fieldName)
            assertTrue(
                "$fieldName holds ${field.type}",
                Map::class.java.isAssignableFrom(field.type)
            )
        }
    }
}
