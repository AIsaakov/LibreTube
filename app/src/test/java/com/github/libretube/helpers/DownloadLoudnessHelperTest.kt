package com.github.libretube.helpers

import com.github.libretube.api.obj.PipedStream
import com.github.libretube.db.obj.DownloadItem
import com.github.libretube.enums.FileType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.io.path.Path

class DownloadLoudnessHelperTest {
    private val audioStreams = listOf(
        PipedStream(format = "M4A", quality = "128 bits", audioTrackLocale = "en", loudnessDb = -2.04f),
        PipedStream(format = "WEBMA_OPUS", quality = "160 bits", audioTrackLocale = "en", loudnessDb = -2.05f),
        PipedStream(format = "WEBMA_OPUS", quality = "160 bits", audioTrackLocale = "de", loudnessDb = -9.5f)
    )

    private fun audioItem(format: String, quality: String, language: String?) = DownloadItem(
        type = FileType.AUDIO,
        videoId = "eRsGyueVLvQ",
        fileName = "audio",
        path = Path(""),
        format = format,
        quality = quality,
        language = language
    )

    @Test
    fun `finds the loudness of the stream the download was made from`() {
        assertEquals(
            -9.5f,
            DownloadLoudnessHelper.findLoudness(audioStreams, audioItem("WEBMA_OPUS", "160 bits", "de"))
        )
    }

    @Test
    fun `falls back to another format of the same audio track`() {
        assertEquals(
            -2.04f,
            DownloadLoudnessHelper.findLoudness(audioStreams, audioItem("M4A", "48 bits", "en"))
        )
    }

    @Test
    fun `finds nothing for an audio track the video no longer has`() {
        assertNull(DownloadLoudnessHelper.findLoudness(audioStreams, audioItem("M4A", "128 bits", "fr")))
    }
}
