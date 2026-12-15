package com.github.libretube.api

import android.util.Log
import org.schabi.newpipe.extractor.services.youtube.extractors.YoutubeStreamExtractor

/**
 * Reads the loudness YouTube reports for each audio format (`loudnessDb` in the player
 * response's `streamingData.adaptiveFormats`). The value is in dB relative to YouTube's loudness
 * target, and negative when the format is quieter than the target.
 *
 * The extractor parses the player responses but exposes neither the loudness nor the responses,
 * so they are read from its private fields, which `proguard-rules.pro` keeps. If an extractor
 * update renames them, no loudness is found and playback isn't adjusted.
 */
object YoutubeLoudnessReader {
    private const val TAG = "YoutubeLoudnessReader"

    /** Identifies an audio format within one video, as the extractor's audio streams do. */
    data class FormatKey(val itag: Int, val isDrc: Boolean, val audioTrackId: String?)

    /**
     * The extractor's fields holding each client's `streamingData`, in the order the extractor
     * collects streams from them, so that the first value found for a format is the one of the
     * stream the extractor kept.
     */
    internal val STREAMING_DATA_FIELDS =
        listOf("androidStreamingData", "visionOsStreamingData", "iosStreamingData")

    fun read(extractor: YoutubeStreamExtractor): Map<FormatKey, Float> {
        val loudness = mutableMapOf<FormatKey, Float>()
        for (fieldName in STREAMING_DATA_FIELDS) {
            val streamingData = try {
                YoutubeStreamExtractor::class.java.getDeclaredField(fieldName)
                    .apply { isAccessible = true }
                    .get(extractor) as? Map<*, *>
            } catch (e: ReflectiveOperationException) {
                Log.w(TAG, "Can't read $fieldName from the extractor", e)
                null
            } ?: continue

            parseAdaptiveFormats(streamingData["adaptiveFormats"] as? List<*>)
                .forEach { (key, value) -> loudness.putIfAbsent(key, value) }
        }
        return loudness
    }

    /**
     * Collects the loudness of each audio format in a `streamingData.adaptiveFormats` array,
     * skipping formats that report none.
     */
    fun parseAdaptiveFormats(adaptiveFormats: List<*>?): Map<FormatKey, Float> =
        adaptiveFormats.orEmpty()
            .filterIsInstance<Map<*, *>>()
            .filter { (it["mimeType"] as? String)?.startsWith("audio/") == true }
            .mapNotNull { format ->
                val itag = (format["itag"] as? Number)?.toInt() ?: return@mapNotNull null
                val loudnessDb = (format["loudnessDb"] as? Number)?.toFloat()
                    ?: return@mapNotNull null
                val key = FormatKey(
                    itag = itag,
                    isDrc = format["isDrc"] as? Boolean ?: false,
                    audioTrackId = (format["audioTrack"] as? Map<*, *>)?.get("id") as? String
                )
                key to loudnessDb
            }
            .toMap()
}
