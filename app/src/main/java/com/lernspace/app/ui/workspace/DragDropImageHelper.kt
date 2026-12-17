package com.lernspace.app.ui.workspace

import android.app.Activity
import android.content.ClipDescription
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Point
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import android.view.DragAndDropPermissions
import android.view.DragEvent
import android.view.View
import android.webkit.CookieManager
import com.lernspace.app.data.local.NoteStorageManager
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

data class DroppedImagePayload(
    val contentUris: List<Uri>,
    val candidateUrls: List<String>,
    val dataImageUris: List<String>,
    val dropX: Float,
    val dropY: Float
)

/**
 * Extracts and resolves dragged image payloads from external apps (Chrome, Gallery, Files)
 * and the in-app Study Browser WebView into internal PNG-backed Bitmaps.
 */
object DragDropImageHelper {
    private const val MAX_IMAGE_BYTES = 15 * 1024 * 1024
    private val previewCache = LruCache<String, Bitmap>(16)
    private val HTML_IMG_SRC_REGEX = Regex(
        pattern = """<img\b[^>]*\bsrc\s*=\s*["']([^"']+)["']""",
        options = setOf(RegexOption.IGNORE_CASE)
    )
    private val HTTP_URL_REGEX = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)

    fun canAcceptDrag(mimeTypes: Set<String>): Boolean {
        return mimeTypes.any { mime ->
            mime.startsWith("image/", ignoreCase = true) ||
                mime.equals(ClipDescription.MIMETYPE_TEXT_URILIST, ignoreCase = true) ||
                mime.equals(ClipDescription.MIMETYPE_TEXT_HTML, ignoreCase = true) ||
                mime.equals(ClipDescription.MIMETYPE_TEXT_PLAIN, ignoreCase = true)
        }
    }

    fun hasAnyCandidate(payload: DroppedImagePayload): Boolean {
        return payload.contentUris.isNotEmpty() ||
            payload.dataImageUris.isNotEmpty() ||
            payload.candidateUrls.isNotEmpty()
    }

    /**
     * Reads all image candidates synchronously from [dragEvent] before the OS recycles it.
     */
    fun extractPayload(dragEvent: DragEvent): DroppedImagePayload {
        val clipData = dragEvent.clipData
        val contentUris = LinkedHashSet<Uri>()
        val candidateUrls = LinkedHashSet<String>()
        val dataImageUris = LinkedHashSet<String>()

        fun classifyUrlString(raw: String?) {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) return
            val unescaped = trimmed.replace("&amp;", "&")
            when {
                unescaped.startsWith("data:image/", ignoreCase = true) -> dataImageUris.add(unescaped)
                unescaped.startsWith("http://", ignoreCase = true) ||
                    unescaped.startsWith("https://", ignoreCase = true) -> {
                    candidateUrls.add(unescaped)
                }
            }
        }

        if (clipData != null) {
            for (i in 0 until clipData.itemCount) {
                val item = clipData.getItemAt(i) ?: continue

                item.uri?.let { uri ->
                    when (uri.scheme?.lowercase()) {
                        "content", "file" -> contentUris.add(uri)
                        "http", "https" -> candidateUrls.add(uri.toString())
                        "data" -> classifyUrlString(uri.toString())
                    }
                }

                item.htmlText?.let { html ->
                    HTML_IMG_SRC_REGEX.findAll(html).forEach { match ->
                        classifyUrlString(match.groupValues.getOrNull(1))
                    }
                }

                item.text?.toString()?.trim()?.let { text ->
                    if (text.startsWith("data:image/", ignoreCase = true)) {
                        dataImageUris.add(text)
                    } else {
                        HTTP_URL_REGEX.findAll(text).forEach { match ->
                            val cleaned = match.value.trimEnd('.', ',', ';', ')', ']', '"', '\'')
                            classifyUrlString(cleaned)
                        }
                    }
                }
            }
        }

        return DroppedImagePayload(
            contentUris = contentUris.toList(),
            candidateUrls = candidateUrls.toList(),
            dataImageUris = dataImageUris.toList(),
            dropX = dragEvent.x,
            dropY = dragEvent.y
        )
    }

    fun resolveAndSaveImage(
        context: Context,
        payload: DroppedImagePayload,
        imageId: String,
        permissions: DragAndDropPermissions?
    ): Bitmap? {
        return try {
            for (uri in payload.contentUris) {
                val bmp = NoteStorageManager.copyImageToInternal(context, uri, imageId)
                if (bmp != null) return bmp
            }

            for (dataUri in payload.dataImageUris) {
                val bytes = decodeBase64DataUri(dataUri) ?: continue
                val bmp = NoteStorageManager.saveImageBytesToInternal(context, bytes, imageId)
                if (bmp != null) return bmp
            }

            for (url in payload.candidateUrls) {
                val bytes = downloadImageBytes(url) ?: continue
                val bmp = NoteStorageManager.saveImageBytesToInternal(context, bytes, imageId)
                if (bmp != null) return bmp
            }

            null
        } finally {
            try {
                permissions?.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun decodeBase64DataUri(dataUri: String): ByteArray? {
        val markerIdx = dataUri.indexOf("base64,", ignoreCase = true)
        if (markerIdx == -1) return null
        val payload = dataUri.substring(markerIdx + "base64,".length).trim()
        if (payload.isEmpty()) return null
        return try {
            Base64.decode(payload, Base64.DEFAULT)
        } catch (_: Exception) {
            null
        }
    }

    private fun downloadImageBytes(rawUrl: String, referer: String? = null): ByteArray? {
        var currentUrl = rawUrl
        var redirects = 0
        while (redirects < 5) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    instanceFollowRedirects = false
                    requestMethod = "GET"
                    setRequestProperty(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14; Tablet) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
                    )
                    setRequestProperty("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
                    if (!referer.isNullOrBlank()) {
                        setRequestProperty("Referer", referer)
                    }
                    val cookie = try {
                        CookieManager.getInstance().getCookie(currentUrl)
                    } catch (_: Exception) {
                        null
                    }
                    if (!cookie.isNullOrBlank()) {
                        setRequestProperty("Cookie", cookie)
                    }
                }

                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")?.takeIf { it.isNotBlank() } ?: return null
                    currentUrl = URL(URL(currentUrl), location).toString()
                    redirects++
                    continue
                }
                if (code !in 200..299) return null

                conn.inputStream.use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(16 * 1024)
                    var total = 0
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > MAX_IMAGE_BYTES) return null
                        out.write(buf, 0, n)
                    }
                    return out.toByteArray()
                }
            } catch (_: Exception) {
                return null
            } finally {
                conn?.disconnect()
            }
        }
        return null
    }

    fun findActivity(context: Context): Activity? {
        var cur: Context? = context
        while (cur is ContextWrapper) {
            if (cur is Activity) return cur
            cur = cur.baseContext
        }
        return null
    }

    fun getCachedPreview(key: String): Bitmap? = previewCache.get(key)

    fun decodePreviewFromDataUri(
        dataUri: String,
        maxPreviewPx: Int = 360,
        cacheKey: String? = null
    ): Bitmap? {
        val resolvedKey = cacheKey ?: "${dataUri.take(128)}:${dataUri.length}"
        previewCache.get(resolvedKey)?.let { return it }
        val bytes = decodeBase64DataUri(dataUri) ?: return null
        val bmp = decodeSampledBitmap(bytes, maxPreviewPx) ?: return null
        previewCache.put(resolvedKey, bmp)
        return bmp
    }

    fun fetchPreviewBitmap(url: String, maxPreviewPx: Int = 360, referer: String? = null): Bitmap? {
        if (url.isBlank()) return null
        previewCache.get(url)?.let { return it }
        if (url.startsWith("data:image/", ignoreCase = true)) {
            return decodePreviewFromDataUri(url, maxPreviewPx = maxPreviewPx, cacheKey = url)
        }
        val bytes = downloadImageBytes(url, referer = referer) ?: return null
        val bmp = decodeSampledBitmap(bytes, maxPreviewPx) ?: return null
        previewCache.put(url, bmp)
        return bmp
    }

    /**
     * Captures the exact visible rectangle of an <img> directly from the live WebView.
     * Works instantly (~3-5ms) even for cross-origin / CORS-protected / hotlink-blocked images.
     */
    fun captureWebViewRectPreview(
        webView: android.webkit.WebView,
        leftFrac: Float,
        topFrac: Float,
        rightFrac: Float,
        bottomFrac: Float,
        maxPreviewPx: Int = 360
    ): Bitmap? {
        return try {
            val wvW = webView.width
            val wvH = webView.height
            if (wvW <= 0 || wvH <= 0) return null

            val leftPx = (leftFrac * wvW).roundToInt().coerceIn(0, wvW - 1)
            val topPx = (topFrac * wvH).roundToInt().coerceIn(0, wvH - 1)
            val rightPx = (rightFrac * wvW).roundToInt().coerceIn(leftPx + 1, wvW)
            val bottomPx = (bottomFrac * wvH).roundToInt().coerceIn(topPx + 1, wvH)

            val cropW = rightPx - leftPx
            val cropH = bottomPx - topPx
            if (cropW < 16 || cropH < 16) return null

            val scale = (maxPreviewPx.toFloat() / maxOf(cropW, cropH).toFloat()).coerceAtMost(1f)
            val outW = (cropW * scale).roundToInt().coerceAtLeast(1)
            val outH = (cropH * scale).roundToInt().coerceAtLeast(1)

            val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.scale(scale, scale)
            canvas.translate(-leftPx.toFloat(), -topPx.toFloat())
            webView.draw(canvas)
            bmp
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeSampledBitmap(bytes: ByteArray, maxDimPx: Int): Bitmap? {
        if (bytes.isEmpty()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val rawW = bounds.outWidth
            val rawH = bounds.outHeight
            if (rawW <= 0 || rawH <= 0) return null

            var sampleSize = 1
            val maxRaw = maxOf(rawW, rawH)
            while (maxRaw / sampleSize > maxDimPx) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        } catch (_: Exception) {
            null
        }
    }

    fun createBitmapDragShadow(
        bitmap: Bitmap,
        density: Float
    ): View.DragShadowBuilder {
        val maxDimPx = (160f * density).roundToInt().coerceAtLeast(120)
        val minDimPx = (64f * density).roundToInt().coerceAtLeast(48)
        val srcW = bitmap.width.coerceAtLeast(1).toFloat()
        val srcH = bitmap.height.coerceAtLeast(1).toFloat()
        val maxSrc = maxOf(srcW, srcH)
        val scale = when {
            maxSrc > maxDimPx -> maxDimPx / maxSrc
            maxSrc < minDimPx -> minDimPx / maxSrc
            else -> 1f
        }
        val widthPx = (srcW * scale).roundToInt().coerceAtLeast(1)
        val heightPx = (srcH * scale).roundToInt().coerceAtLeast(1)

        return object : View.DragShadowBuilder() {
            override fun onProvideShadowMetrics(outShadowSize: Point, outShadowTouchPoint: Point) {
                outShadowSize.set(widthPx, heightPx)
                outShadowTouchPoint.set(widthPx / 2, heightPx / 2)
            }

            override fun onDrawShadow(canvas: Canvas) {
                val radius = 12f * density
                val rectF = RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat())
                val clipPath = Path().apply {
                    addRoundRect(rectF, radius, radius, Path.Direction.CW)
                }
                val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    alpha = 240
                }
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0x88FFFFFF.toInt()
                    style = Paint.Style.STROKE
                    strokeWidth = 1.5f * density
                }
                canvas.save()
                canvas.clipPath(clipPath)
                canvas.drawBitmap(
                    bitmap,
                    Rect(0, 0, bitmap.width, bitmap.height),
                    rectF,
                    bmpPaint
                )
                canvas.restore()
                canvas.drawRoundRect(
                    RectF(density, density, widthPx - density, heightPx - density),
                    radius,
                    radius,
                    borderPaint
                )
            }
        }
    }

    fun createCompactImageDragShadow(
        density: Float,
        label: String = "Gambar"
    ): View.DragShadowBuilder {
        val widthPx = (116f * density).roundToInt().coerceAtLeast(120)
        val heightPx = (42f * density).roundToInt().coerceAtLeast(48)
        return object : View.DragShadowBuilder() {
            override fun onProvideShadowMetrics(outShadowSize: Point, outShadowTouchPoint: Point) {
                outShadowSize.set(widthPx, heightPx)
                outShadowTouchPoint.set(widthPx / 2, heightPx / 2)
            }

            override fun onDrawShadow(canvas: Canvas) {
                val radius = heightPx / 2f
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xEB18181B.toInt()
                    style = Paint.Style.FILL
                }
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0x66FFFFFF.toInt()
                    style = Paint.Style.STROKE
                    strokeWidth = 1.25f * density
                }
                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFFFFFFF.toInt()
                    textSize = 13f * density
                    textAlign = Paint.Align.CENTER
                    isFakeBoldText = true
                }
                val rect = RectF(
                    1.5f * density,
                    1.5f * density,
                    widthPx - 1.5f * density,
                    heightPx - 1.5f * density
                )
                canvas.drawRoundRect(rect, radius, radius, bgPaint)
                canvas.drawRoundRect(rect, radius, radius, borderPaint)
                val textY = heightPx / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
                canvas.drawText(label, widthPx / 2f, textY, textPaint)
            }
        }
    }
}
