package com.github.libretube.api.obj

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PipedStreamTest {
    @Test
    fun `audio format ids tell apart DRC copies and audio tracks of the same itag`() {
        val ids = listOf(
            PipedStream(itag = 251, audioTrackId = "en.4"),
            PipedStream(itag = 251, audioTrackId = "en.4", isDrc = true),
            PipedStream(itag = 251, audioTrackId = "de.3"),
            PipedStream(itag = 251)
        ).map { it.audioFormatId() }

        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun `matches the format id the player reports, with or without a media source prefix`() {
        val stream = PipedStream(itag = 251, audioTrackId = "en.4")

        assertTrue(stream.hasAudioFormatId("251:en.4"))
        assertTrue(stream.hasAudioFormatId("0:251:en.4"))
        assertFalse(stream.hasAudioFormatId("0:1251:en.4"))
        assertFalse(stream.hasAudioFormatId("0:251:de.3"))
        assertFalse(PipedStream(itag = 251).hasAudioFormatId("0:251:en.4"))
        assertFalse(stream.hasAudioFormatId(null))
    }
}
