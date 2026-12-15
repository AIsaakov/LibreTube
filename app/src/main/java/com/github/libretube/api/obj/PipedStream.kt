package com.github.libretube.api.obj

import android.os.Parcelable
import com.github.libretube.db.obj.DownloadItem
import com.github.libretube.enums.FileType
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable
import kotlin.io.path.Path

@Serializable
@Parcelize
data class PipedStream(
    var url: String? = null,
    val format: String? = null,
    val quality: String? = null,
    val mimeType: String? = null,
    val codec: String? = null,
    val videoOnly: Boolean? = null,
    val bitrate: Int? = null,
    val initStart: Int? = null,
    val initEnd: Int? = null,
    val indexStart: Int? = null,
    val indexEnd: Int? = null,
    val width: Int? = null,
    val height: Int? = null,
    val fps: Int? = null,
    val durationMs: Long? = null,
    val audioTrackName: String? = null,
    val audioTrackId: String? = null,
    val contentLength: Long = -1,
    val audioTrackType: String? = null,
    val audioTrackLocale: String? = null,
    val itag: Int? = null,
    val lastModified: Long? = null,
    val isDrc: Boolean? = null,
    val xtags: String? = null,
    /**
     * Loudness of an audio stream in dB relative to YouTube's loudness target, negative when
     * quieter, or null if YouTube didn't report it.
     */
    val loudnessDb: Float? = null,
): Parcelable {
    /**
     * Identifies an audio stream among the streams of one video. Set as the id of the stream's
     * [androidx.media3.common.Format], so that a format the player selected can be matched back
     * to its stream.
     */
    fun audioFormatId() = "$itag${if (isDrc == true) "-drc" else ""}:${audioTrackId.orEmpty()}"

    /**
     * Whether a format the player selected is this stream's, by [audioFormatId]. The player
     * prefixes the id with the index of the media source when it merges several sources
     * (`0:251:en.4`), as it does to add subtitles to a video.
     */
    fun hasAudioFormatId(formatId: String?): Boolean {
        val id = audioFormatId()
        return formatId == id || formatId?.substringAfter(':') == id
    }

    private fun getQualityString(videoId: String): String {
        return "${videoId}_${quality?.replace(" ", "_")}_$format." +
            mimeType?.split("/")?.last()
    }

    fun toDownloadItem(fileType: FileType, videoId: String) = DownloadItem(
        type = fileType,
        videoId = videoId,
        fileName = getQualityString(videoId),
        path = Path(""),
        format = format,
        quality = quality,
        language = audioTrackLocale,
        downloadSize = contentLength
    )
}
