package com.lernspace.app.ui.workspace.cover

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.lernspace.app.core.supabase.SupabaseBankSoalClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class UnsplashCoverPhoto(
    val id: String,
    val color: String?,
    val description: String,
    val thumbUrl: String,
    val regularUrl: String,
    val downloadLocation: String,
    val photoUrl: String,
    val photographerName: String,
    val photographerUrl: String
)

/**
 * Client for the `unsplash-cover-proxy` Supabase Edge Function.
 */
object UnsplashCoverClient {

    private const val PROXY_ENDPOINT =
        "${SupabaseBankSoalClient.SUPABASE_URL}/functions/v1/unsplash-cover-proxy"

    private val thumbCache = LruCache<String, ImageBitmap>(48)

    suspend fun fetchFeatured(
        page: Int = 1,
        perPage: Int = 18
    ): Result<List<UnsplashCoverPhoto>> = requestPhotos(
        JSONObject().apply {
            put("action", "featured")
            put("page", page)
            put("perPage", perPage)
            put("orientation", "portrait")
        }
    )

    suspend fun searchPhotos(
        query: String,
        page: Int = 1,
        perPage: Int = 18
    ): Result<List<UnsplashCoverPhoto>> = requestPhotos(
        JSONObject().apply {
            put("action", "search")
            put("query", query.trim())
            put("page", page)
            put("perPage", perPage)
            put("orientation", "portrait")
        }
    )

    private suspend fun requestPhotos(payload: JSONObject): Result<List<UnsplashCoverPhoto>> =
        withContext(Dispatchers.IO) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(PROXY_ENDPOINT).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 12_000
                    readTimeout = 15_000
                    doOutput = true
                    setRequestProperty("apikey", SupabaseBankSoalClient.SUPABASE_ANON_KEY)
                    setRequestProperty("Authorization", "Bearer ${SupabaseBankSoalClient.SUPABASE_ANON_KEY}")
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }

                conn.outputStream.use { os ->
                    os.write(payload.toString().toByteArray(Charsets.UTF_8))
                }

                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

                if (code !in 200..299) {
                    val errMsg = runCatching {
                        val obj = JSONObject(raw)
                        obj.optJSONObject("error")?.optString("message")
                            ?.takeIf { it.isNotBlank() }
                            ?: obj.optString("message").takeIf { it.isNotBlank() }
                    }.getOrNull() ?: "HTTP $code saat memuat Unsplash"
                    return@withContext Result.failure(IllegalStateException(errMsg))
                }

                val root = JSONObject(raw)
                val arr = root.optJSONArray("photos")
                val photos = buildList {
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val item = arr.optJSONObject(i) ?: continue
                            val thumb = item.optString("thumbUrl")
                            val regular = item.optString("regularUrl")
                            if (thumb.isBlank() && regular.isBlank()) continue
                            add(
                                UnsplashCoverPhoto(
                                    id = item.optString("id"),
                                    color = item.optString("color").takeIf { it.isNotBlank() && it != "null" },
                                    description = item.optString("description"),
                                    thumbUrl = thumb.ifBlank { regular },
                                    regularUrl = regular.ifBlank { thumb },
                                    downloadLocation = item.optString("downloadLocation"),
                                    photoUrl = item.optString("photoUrl"),
                                    photographerName = item.optString("photographerName").ifBlank { "Unsplash" },
                                    photographerUrl = item.optString("photographerUrl").ifBlank { "https://unsplash.com" }
                                )
                            )
                        }
                    }
                }
                Result.success(photos)
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                conn?.disconnect()
            }
        }

    suspend fun loadThumbnailBitmap(url: String): ImageBitmap? {
        if (url.isBlank()) return null
        synchronized(thumbCache) {
            thumbCache.get(url)?.let { return it }
        }
        return withContext(Dispatchers.IO) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 12_000
                    instanceFollowRedirects = true
                }
                if (conn.responseCode !in 200..299) return@withContext null
                val bytes = conn.inputStream.use { it.readBytes() }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
                var sample = 1
                while (maxSide / sample > 640) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return@withContext null
                val img = bmp.asImageBitmap()
                synchronized(thumbCache) {
                    thumbCache.put(url, img)
                }
                img
            } catch (_: Exception) {
                null
            } finally {
                conn?.disconnect()
            }
        }
    }

    suspend fun downloadToTempUri(context: Context, photo: UnsplashCoverPhoto): Result<Uri> =
        withContext(Dispatchers.IO) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(photo.regularUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    instanceFollowRedirects = true
                }
                if (conn.responseCode !in 200..299) {
                    return@withContext Result.failure(
                        IllegalStateException("Gagal mengunduh gambar (${conn.responseCode})")
                    )
                }
                val safeId = photo.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                val outFile = File(context.cacheDir, "unsplash_cover_$safeId.jpg")
                conn.inputStream.use { input ->
                    FileOutputStream(outFile).use { output ->
                        input.copyTo(output)
                    }
                }
                if (!outFile.exists() || outFile.length() == 0L) {
                    return@withContext Result.failure(IllegalStateException("File gambar kosong"))
                }

                if (photo.downloadLocation.isNotBlank()) {
                    trackDownloadBestEffort(photo.downloadLocation)
                }
                Result.success(Uri.fromFile(outFile))
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                conn?.disconnect()
            }
        }

    private fun trackDownloadBestEffort(downloadLocation: String) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(PROXY_ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 6_000
                readTimeout = 6_000
                doOutput = true
                setRequestProperty("apikey", SupabaseBankSoalClient.SUPABASE_ANON_KEY)
                setRequestProperty("Authorization", "Bearer ${SupabaseBankSoalClient.SUPABASE_ANON_KEY}")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            val body = JSONObject().apply {
                put("action", "track_download")
                put("downloadLocation", downloadLocation)
            }.toString()
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            conn.responseCode
        } catch (_: Exception) {
        } finally {
            conn?.disconnect()
        }
    }
}
