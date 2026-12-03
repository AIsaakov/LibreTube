package com.github.libretube.helpers

import android.content.Context
import androidx.core.content.edit
import com.github.libretube.LibreTubeApp
import com.github.libretube.api.obj.PipedStream
import com.github.libretube.db.obj.DownloadItem

/**
 * The loudness of each downloaded video's audio (`PipedStream.loudnessDb`), used to normalize
 * its volume when it's played offline.
 *
 * The values are kept in their own preferences file rather than the database, so the fork needs
 * no database migration that could clash with upstream's, and they stay out of the settings
 * that backups export.
 */
object DownloadLoudnessHelper {
    private const val PREFERENCES_NAME = "download_loudness"

    private val preferences by lazy {
        LibreTubeApp.instance.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    }

    fun get(videoId: String): Float? =
        if (preferences.contains(videoId)) preferences.getFloat(videoId, 0f) else null

    fun save(videoId: String, loudnessDb: Float) {
        preferences.edit { putFloat(videoId, loudnessDb) }
    }

    fun remove(videoId: String) {
        preferences.edit { remove(videoId) }
    }

    /**
     * The loudness of the stream a downloaded audio file was made from, or of another format of
     * the same audio track if that stream is gone, since all of a track's formats report nearly
     * the same loudness.
     */
    fun findLoudness(audioStreams: List<PipedStream>, audioItem: DownloadItem): Float? {
        val sameTrack = audioStreams.filter { it.audioTrackLocale == audioItem.language }
        val sameStream = sameTrack.find {
            it.format == audioItem.format && it.quality == audioItem.quality
        }
        return sameStream?.loudnessDb ?: sameTrack.firstNotNullOfOrNull { it.loudnessDb }
    }
}
