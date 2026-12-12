package com.lernspace.app.ui.workspace.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.lernspace.app.ui.theme.AccentBlue
import com.lernspace.app.ui.theme.LernspaceBorder
import com.lernspace.app.ui.theme.LernspaceDark
import com.lernspace.app.ui.theme.LernspaceTextSecondary
import com.lernspace.app.ui.workspace.model.InteractiveModuleElement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

fun extractYouTubeVideoId(url: String): String? {
    val trimmed = url.trim()
    if (trimmed.isBlank()) return null
    val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return null
    val host = uri.host?.lowercase().orEmpty()
    if (host.contains("youtu.be")) {
        return uri.lastPathSegment?.takeIf { it.length >= 6 }
    }
    if (host.contains("youtube.com")) {
        val v = uri.getQueryParameter("v")
        if (!v.isNullOrBlank()) return v
        val segs = uri.pathSegments
        val embedIdx = segs.indexOf("embed")
        if (embedIdx != -1 && embedIdx + 1 < segs.size) return segs[embedIdx + 1]
        val shortsIdx = segs.indexOf("shorts")
        if (shortsIdx != -1 && shortsIdx + 1 < segs.size) return segs[shortsIdx + 1]
    }
    return null
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun EmbeddedLinkModule(
    module: InteractiveModuleElement,
    isDarkTheme: Boolean = false,
    scaleProvider: () -> Float = { 1f },
    panXProvider: () -> Float = { 0f },
    panYProvider: () -> Float = { 0f },
    onCommitMove: (Float, Float) -> Unit,
    onCommitResize: (Float, Float) -> Unit,
    onSelect: () -> Unit,
    onToggleLock: () -> Unit = {},
    onDelete: () -> Unit,
    onOpenInBrowser: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var worldX by remember(module.id) { mutableFloatStateOf(module.x) }
    var worldY by remember(module.id) { mutableFloatStateOf(module.y) }
    var worldWidth by remember(module.id) { mutableFloatStateOf(module.width) }
    var worldHeight by remember(module.id) { mutableFloatStateOf(module.height) }

    LaunchedEffect(module.x, module.y) { worldX = module.x; worldY = module.y }
    LaunchedEffect(module.width, module.height) { worldWidth = module.width; worldHeight = module.height }

    val currentScaleProvider by rememberUpdatedState(scaleProvider)
    val currentOnCommitMove by rememberUpdatedState(onCommitMove)
    val currentOnCommitResize by rememberUpdatedState(onCommitResize)
    val currentOnSelect by rememberUpdatedState(onSelect)

    val url = module.equation.trim()
    val youtubeId = remember(url) { extractYouTubeVideoId(url) }
    val hostLabel = remember(url) {
        runCatching { Uri.parse(url).host?.removePrefix("www.") }.getOrNull().orEmpty().ifBlank { "Web Link" }
    }
    val displayTitle = module.title.ifBlank { if (youtubeId != null) "Video YouTube" else hostLabel }

    var isPlayingInline by remember(module.id) { mutableStateOf(false) }
    var ytThumb by remember(youtubeId) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(youtubeId) {
        if (youtubeId != null && ytThumb == null) {
            ytThumb = withContext(Dispatchers.IO) {
                try {
                    val conn = (URL("https://img.youtube.com/vi/$youtubeId/hqdefault.jpg").openConnection() as HttpURLConnection).apply {
                        connectTimeout = 5000
                        readTimeout = 5000
                    }
                    conn.inputStream.use { BitmapFactory.decodeStream(it) }
                } catch (_: Exception) {
                    null
                }
            }
        }
    }

    val worldWidthDp = with(density) { worldWidth.toDp() }
    val worldHeightDp = with(density) { worldHeight.toDp() }
    val pillTopDp = if (module.isSelected) 50.dp else 0.dp
    val handlePadDp = if (module.isSelected && !module.isLocked) 12.dp else 0.dp
    val pillTopPx = with(density) { pillTopDp.toPx() }
    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color.White
    val cardBorder = if (module.isSelected) AccentBlue else if (isDarkTheme) Color(0xFF334155) else LernspaceBorder
    val titleColor = if (isDarkTheme) Color.White else LernspaceDark
    val subColor = if (isDarkTheme) Color(0xFF94A3B8) else LernspaceTextSecondary

    Box(
        modifier = modifier
            .wrapContentSize(Alignment.TopStart, unbounded = true)
            .graphicsLayer {
                val s = currentScaleProvider()
                scaleX = s
                scaleY = s
                transformOrigin = TransformOrigin(0f, 0f)
                translationX = worldX * s + panXProvider()
                translationY = (worldY - pillTopPx) * s + panYProvider()
            }
            .requiredSize(width = worldWidthDp + handlePadDp, height = worldHeightDp + pillTopDp + handlePadDp)
    ) {
        Surface(
            shape = RoundedCornerShape(if (module.isSelected) 4.dp else 12.dp),
            color = if (youtubeId != null) Color.Black else cardBg,
            border = BorderStroke(if (module.isSelected) 2.dp else 1.dp, cardBorder),
            shadowElevation = if (module.isSelected) 6.dp else 2.dp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = pillTopDp)
                .size(width = worldWidthDp, height = worldHeightDp)
                .then(
                    if (!module.isLocked && (!isPlayingInline || youtubeId == null)) {
                        Modifier.pointerInput(module.id, isPlayingInline) {
                            detectDragGestures(
                                onDragStart = { currentOnSelect() },
                                onDragEnd = { currentOnCommitMove(worldX, worldY) },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    worldX += dragAmount.x
                                    worldY += dragAmount.y
                                }
                            )
                        }
                    } else Modifier
                )
                .then(
                    if (!isPlayingInline || youtubeId == null) {
                        Modifier.clickable { currentOnSelect() }
                    } else Modifier
                )
        ) {
            if (youtubeId != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    if (isPlayingInline) {
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.mediaPlaybackRequiresUserGesture = false
                                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                    webViewClient = WebViewClient()
                                    webChromeClient = WebChromeClient()
                                    val embedHtml = """
                                        <!DOCTYPE html>
                                        <html>
                                        <head>
                                        <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
                                        <style>
                                            html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #000; overflow: hidden; }
                                            iframe { position: fixed; inset: 0; width: 100%; height: 100%; border: 0; }
                                        </style>
                                        </head>
                                        <body>
                                            <iframe
                                                src="https://www.youtube.com/embed/$youtubeId?playsinline=1&autoplay=1&rel=0&enablejsapi=1&origin=https://com.lernspace.app"
                                                allow="autoplay; encrypted-media; picture-in-picture; fullscreen"
                                                allowfullscreen
                                                referrerpolicy="strict-origin-when-cross-origin">
                                            </iframe>
                                        </body>
                                        </html>
                                    """.trimIndent()
                                    loadDataWithBaseURL(
                                        "https://com.lernspace.app",
                                        embedHtml,
                                        "text/html",
                                        "utf-8",
                                        null
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        // Corner drag handle when playing & unlocked so card can still be moved/selected
                        if (!module.isLocked) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(8.dp)
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.65f))
                                    .pointerInput(module.id) {
                                        detectDragGestures(
                                            onDragStart = { currentOnSelect() },
                                            onDragEnd = { currentOnCommitMove(worldX, worldY) },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                worldX += dragAmount.x
                                                worldY += dragAmount.y
                                            }
                                        )
                                    }
                                    .clickable { currentOnSelect() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.OpenWith,
                                    contentDescription = "Geser Video",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    } else {
                        // Clean 16:9 Canva-style YouTube thumbnail + center Play button
                        if (ytThumb != null) {
                            Image(
                                bitmap = ytThumb!!.asImageBitmap(),
                                contentDescription = displayTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(width = 68.dp, height = 46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFFF0000).copy(alpha = 0.94f))
                                .clickable {
                                    currentOnSelect()
                                    isPlayingInline = true
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Putar Video",
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }
            } else {
                // Web Article Card (clean, compact)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Language,
                            contentDescription = null,
                            tint = AccentBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = displayTitle,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = titleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = module.subtitle.ifBlank { url },
                        fontSize = 12.sp,
                        color = subColor,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 17.sp
                    )
                    Text(
                        text = hostLabel,
                        fontSize = 10.5.sp,
                        color = AccentBlue,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Canva-style Floating Pill Toolbar ABOVE the card when selected
        if (module.isSelected) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (isDarkTheme) Color(0xFF1E293B) else Color.White,
                border = BorderStroke(1.dp, if (isDarkTheme) Color(0xFF334155) else LernspaceBorder),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp, end = handlePadDp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = url.removePrefix("https://").removePrefix("www.").take(26),
                        fontSize = 11.sp,
                        color = AccentBlue,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { onOpenInBrowser(url) }
                    )
                    if (!module.isLocked) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .pointerInput(module.id) {
                                    detectDragGestures(
                                        onDragEnd = { currentOnCommitMove(worldX, worldY) },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            worldX += dragAmount.x
                                            worldY += dragAmount.y
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.OpenWith, "Geser", tint = titleColor, modifier = Modifier.size(15.dp))
                        }
                    }
                    if (youtubeId != null && isPlayingInline) {
                        Icon(
                            imageVector = Icons.Filled.StopCircle,
                            contentDescription = "Tutup Player",
                            tint = subColor,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { isPlayingInline = false }
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.OpenInNew,
                        contentDescription = "Buka di Browser",
                        tint = AccentBlue,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { onOpenInBrowser(url) }
                    )
                    Icon(
                        imageVector = if (module.isLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                        contentDescription = "Lock",
                        tint = subColor,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable(onClick = onToggleLock)
                    )
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Hapus",
                        tint = Color(0xFFEF4444),
                        modifier = Modifier
                            .size(16.dp)
                            .clickable(onClick = onDelete)
                    )
                }
            }
        }

        // Bottom-Right Resize Handle (when selected & unlocked)
        if (module.isSelected && !module.isLocked) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 2.dp, bottom = 2.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(2.dp, AccentBlue, CircleShape)
                    .pointerInput(module.id) {
                        detectDragGestures(
                            onDragEnd = { currentOnCommitResize(worldWidth, worldHeight) }
                        ) { change, dragAmount ->
                            change.consume()
                            worldWidth = (worldWidth + dragAmount.x).coerceIn(280f, 1200f)
                            worldHeight = (worldHeight + dragAmount.y).coerceIn(140f, 900f)
                        }
                    }
            )
        }
    }
}
