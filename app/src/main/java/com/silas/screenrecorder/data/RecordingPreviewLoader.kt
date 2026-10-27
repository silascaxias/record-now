package com.silas.screenrecorder.data

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import androidx.collection.LruCache
import androidx.core.graphics.scale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** What the gallery shows for a video besides its file attributes. */
class RecordingPreview(val durationMillis: Long, val thumbnail: Bitmap?)

fun interface PreviewSource {
    suspend fun load(recording: Recording): RecordingPreview
}

/**
 * Reads duration and a still frame from a video. Decoding is limited to a couple of videos at
 * a time so opening a long list does not starve the device, and results are cached.
 */
class RecordingPreviewLoader(
    context: Context,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val thumbnailWidthPx: Int = THUMBNAIL_WIDTH_PX,
) : PreviewSource {
    private val appContext = context.applicationContext
    private val permits = Semaphore(MAX_PARALLEL_DECODES)
    private val cache =
        object : LruCache<String, RecordingPreview>(CACHE_BYTES) {
            override fun sizeOf(
                key: String,
                value: RecordingPreview,
            ): Int = value.thumbnail?.byteCount ?: 1
        }

    override suspend fun load(recording: Recording): RecordingPreview {
        val key = "${recording.id}|${recording.lastModified}|${recording.sizeBytes}"
        cache[key]?.let { return it }
        return permits.withPermit {
            cache[key] ?: withContext(io) { decode(recording) }?.also { cache.put(key, it) }
                ?: RecordingPreview(durationMillis = 0, thumbnail = null)
        }
    }

    /** Null when the file cannot be read, so a failure is not cached. */
    private fun decode(recording: Recording): RecordingPreview? {
        val retriever = MediaMetadataRetriever()
        return try {
            if (recording.isDocument()) {
                retriever.setDataSource(appContext, recording.contentUri())
            } else {
                retriever.setDataSource(recording.id)
            }
            val duration =
                retriever
                    .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
            val frameTimeUs = minOf(FRAME_TIME_US, duration * 1_000 / 2)
            val frame = retriever.getFrameAtTime(frameTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            RecordingPreview(duration, frame?.scaledToWidth(thumbnailWidthPx))
        } catch (_: RuntimeException) {
            null
        } finally {
            retriever.release()
        }
    }

    private fun Bitmap.scaledToWidth(targetWidth: Int): Bitmap {
        if (width <= targetWidth) return this
        val scaled = scale(targetWidth, height * targetWidth / width)
        if (scaled !== this) recycle()
        return scaled
    }

    private companion object {
        const val MAX_PARALLEL_DECODES = 2
        const val CACHE_BYTES = 12 * 1024 * 1024
        const val FRAME_TIME_US = 1_000_000L
        const val THUMBNAIL_WIDTH_PX = 360
    }
}
