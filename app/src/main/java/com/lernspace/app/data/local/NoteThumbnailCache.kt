package com.lernspace.app.data.local

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File

/**
 * Shared in-memory LRU cache and downsampling decoder for note covers, page thumbnails,
 * cover stroke overlays, and element stamp previews.
 */
object NoteThumbnailCache {

    private const val MAX_CACHE_BYTES = 16 * 1024 * 1024 // 16 MB

    private val cache = object : LruCache<String, ImageBitmap>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            return (value.width * value.height * 4).coerceAtLeast(1)
        }
    }

    private fun computeInSampleSize(rawWidth: Int, rawHeight: Int, maxDim: Int): Int {
        var sampleSize = 1
        val largest = maxOf(rawWidth, rawHeight)
        while (largest / sampleSize > maxDim) {
            sampleSize *= 2
        }
        return sampleSize.coerceAtLeast(1)
    }

    fun decodeSampledFile(file: File, maxDim: Int): ImageBitmap? {
        if (!file.exists() || !file.isFile) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val rawW = bounds.outWidth
            val rawH = bounds.outHeight
            if (rawW <= 0 || rawH <= 0) return null

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(rawW, rawH, maxDim)
            }
            BitmapFactory.decodeFile(file.absolutePath, decodeOpts)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    fun decodeSampledUri(context: Context, uri: Uri, maxDim: Int): ImageBitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val rawW = bounds.outWidth
            val rawH = bounds.outHeight
            if (rawW <= 0 || rawH <= 0) return null

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(rawW, rawH, maxDim)
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)?.asImageBitmap()
            }
        } catch (_: Exception) {
            null
        }
    }

    fun getOrLoad(cacheKey: String, file: File, maxDim: Int): ImageBitmap? {
        cache.get(cacheKey)?.let { return it }
        val decoded = decodeSampledFile(file, maxDim) ?: return null
        cache.put(cacheKey, decoded)
        return decoded
    }

    fun invalidateNote(noteId: String) {
        if (noteId.isBlank()) return
        val keysToRemove = cache.snapshot().keys.filter { it.contains(noteId) }
        keysToRemove.forEach { cache.remove(it) }
    }
}
