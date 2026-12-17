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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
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
    var webPreviewThumb by remember(url) { mutableStateOf<Bitmap?>(null) }
    var webFavicon by remember(hostLabel) { mutableStateOf<Bitmap?>(null) }
    var inlineWebViewRef by remember(module.id) { mutableStateOf<WebView?>(null) }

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

    LaunchedEffect(url, youtubeId) {
        if (youtubeId == null && url.startsWith("http")) {
            if (webPreviewThumb == null) {
                webPreviewThumb = withContext(Dispatchers.IO) {
                    fetchOpenGraphPreviewBitmap(url)
                }
            }
            if (webFavicon == null && hostLabel.contains(".")) {
                webFavicon = withContext(Dispatchers.IO) {
                    try {
                        val favUrl = "https://www.google.com/s2/favicons?sz=64&domain=${Uri.encode(hostLabel)}"
                        val conn = (URL(favUrl).openConnection() as HttpURLConnection).apply {
                            connectTimeout = 4000
                            readTimeout = 4000
                        }
                        conn.inputStream.use { BitmapFactory.decodeStream(it) }
                    } catch (_: Exception) {
                        null
                    }
                }
            }
        }
    }

    val worldWidthDp = with(density) { worldWidth.toDp() }
    val worldHeightDp = with(density) { worldHeight.toDp() }
    val pillTopDp = 58.dp
    val handlePadDp = 14.dp
    val pillTopPx = with(density) { pillTopDp.toPx() }
    val handlePadPx = with(density) { handlePadDp.toPx() }
    val invScale = 1f / currentScaleProvider().coerceIn(0.4f, 3.5f)
    val canvaBlue = Color(0xFF2563EB)
    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color.White
    val cardBorder = if (module.isSelected) canvaBlue else if (isDarkTheme) Color(0xFF334155) else LernspaceBorder
    val titleColor = if (isDarkTheme) Color.White else LernspaceDark
    val subColor = if (isDarkTheme) Color(0xFF94A3B8) else LernspaceTextSecondary

    Box(
        modifier = modifier
            .graphicsLayer {
                val s = currentScaleProvider()
                scaleX = s
                scaleY = s
                transformOrigin = TransformOrigin(0f, 0f)
                translationX = (worldX - handlePadPx) * s + panXProvider()
                translationY = (worldY - pillTopPx - handlePadPx) * s + panYProvider()
            }
            .size(
                width = worldWidthDp + handlePadDp * 2,
                height = worldHeightDp + pillTopDp + handlePadDp * 2
            )
    ) {
        // Card Container centered inside handlePad
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = handlePadDp, top = pillTopDp + handlePadDp)
                .size(width = worldWidthDp, height = worldHeightDp)
        ) {
            Surface(
                shape = RoundedCornerShape(if (module.isSelected) 4.dp else 12.dp),
                color = if (youtubeId != null) Color.Black else cardBg,
                border = if (module.isSelected) null else BorderStroke(1.dp, cardBorder),
                shadowElevation = if (module.isSelected) 8.dp else 3.dp,
                modifier = Modifier.fillMaxSize()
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
                                        setOnTouchListener { v, event ->
                                            if (event.actionMasked == android.view.MotionEvent.ACTION_DOWN ||
                                                event.actionMasked == android.view.MotionEvent.ACTION_MOVE
                                            ) {
                                                v.parent?.requestDisallowInterceptTouchEvent(true)
                                            }
                                            false
                                        }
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
                        } else {
                            // Clean 16:9 Canva-style YouTube thumbnail
                            if (ytThumb != null) {
                                Image(
                                    bitmap = ytThumb!!.asImageBitmap(),
                                    contentDescription = displayTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            // Subtle dark scrim so title & play button pop
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.18f))
                            )
                        }
                    }
                } else {
                    if (isPlayingInline) {
                        // Pure headerless Live Interactive Embedded WebView right on the Note Canvas
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.loadWithOverviewMode = true
                                    settings.useWideViewPort = true
                                    settings.builtInZoomControls = true
                                    settings.displayZoomControls = false
                                    settings.mediaPlaybackRequiresUserGesture = false
                                    webViewClient = WebViewClient()
                                    webChromeClient = WebChromeClient()
                                    setOnTouchListener { v, _ ->
                                        v.parent?.requestDisallowInterceptTouchEvent(true)
                                        false
                                    }
                                    loadUrl(url)
                                    inlineWebViewRef = this
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        // Rich Visual Web Preview Card (OG cover image + favicon + title + snippet)
                        Column(modifier = Modifier.fillMaxSize()) {
                            if (webPreviewThumb != null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .background(if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF1F5F9))
                                ) {
                                    Image(
                                        bitmap = webPreviewThumb!!.asImageBitmap(),
                                        contentDescription = displayTitle,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (webPreviewThumb == null) Modifier.weight(1f) else Modifier)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (webFavicon != null) {
                                        Image(
                                            bitmap = webFavicon!!.asImageBitmap(),
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.Language,
                                            contentDescription = null,
                                            tint = subColor,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    Text(
                                        text = displayTitle,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = titleColor,
                                        maxLines = if (webPreviewThumb != null) 1 else 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (module.subtitle.isNotBlank()) {
                                    Text(
                                        text = module.subtitle,
                                        fontSize = 12.sp,
                                        color = subColor,
                                        maxLines = if (webPreviewThumb != null) 2 else 4,
                                        overflow = TextOverflow.Ellipsis,
                                        lineHeight = 17.sp
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = hostLabel,
                                        fontSize = 11.sp,
                                        color = subColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "Tap · Live Web",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = titleColor.copy(alpha = 0.7f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Unified gesture overlay on card body when NOT playing/interacting inline (instant tap-to-select & Canva-style drag anywhere!)
            if (!isPlayingInline) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(module.id, module.isLocked) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = true)
                                var dragging = false
                                val slop = viewConfiguration.touchSlop
                                var totalDragX = 0f
                                var totalDragY = 0f

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!ch.pressed) {
                                        if (!dragging) {
                                            currentOnSelect()
                                        } else if (!module.isLocked) {
                                            currentOnCommitMove(worldX, worldY)
                                        }
                                        break
                                    }
                                    val delta = ch.position - ch.previousPosition
                                    if (!dragging) {
                                        totalDragX += delta.x
                                        totalDragY += delta.y
                                        if (kotlin.math.hypot(totalDragX.toDouble(), totalDragY.toDouble()) > slop) {
                                            dragging = true
                                            currentOnSelect()
                                            if (!module.isLocked) {
                                                ch.consume()
                                                worldX += totalDragX
                                                worldY += totalDragY
                                            }
                                        }
                                    } else if (!module.isLocked) {
                                        ch.consume()
                                        worldX += delta.x
                                        worldY += delta.y
                                    }
                                }
                            }
                        }
                )
            }

            // Center YouTube Play Button ABOVE the gesture overlay so tapping Play always works!
            if (youtubeId != null && !isPlayingInline) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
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

            // Canva-style selection outline when selected
            if (module.isSelected) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeW = (2.dp.toPx() * invScale).coerceIn(1.5f, 4f)
                    val dashLen = (6.dp.toPx() * invScale).coerceIn(4f, 16f)
                    drawRect(
                        color = canvaBlue,
                        style = Stroke(
                            width = strokeW,
                            pathEffect = if (module.isLocked) {
                                PathEffect.dashPathEffect(floatArrayOf(dashLen, dashLen), 0f)
                            } else null
                        )
                    )
                }
            }
        }

        // Canva-style 4 Corner Resize Handles (when selected & unlocked)
        if (module.isSelected && !module.isLocked) {
            val dotVisualSize = (14.dp * invScale).coerceIn(10.dp, 22.dp)
            val hitSize = (24.dp * invScale).coerceIn(20.dp, 32.dp)

            @Composable
            fun CanvaCornerHandle(
                alignment: Alignment,
                signX: Float,
                signY: Float
            ) {
                Box(
                    modifier = Modifier
                        .align(alignment)
                        .padding(
                            top = if (alignment == Alignment.TopStart || alignment == Alignment.TopEnd) pillTopDp else 0.dp
                        )
                        .size(hitSize)
                        .pointerInput(module.id, signX, signY) {
                            detectDragGestures(
                                onDragEnd = {
                                    currentOnCommitMove(worldX, worldY)
                                    currentOnCommitResize(worldWidth, worldHeight)
                                },
                                onDragCancel = {
                                    worldX = module.x
                                    worldY = module.y
                                    worldWidth = module.width
                                    worldHeight = module.height
                                }
                            ) { change, dragAmount ->
                                change.consume()
                                val minW = 260f
                                val maxW = 1200f
                                val minH = 140f
                                val maxH = 900f
                                if (signX < 0f) {
                                    val newW = (worldWidth - dragAmount.x).coerceIn(minW, maxW)
                                    worldX += (worldWidth - newW)
                                    worldWidth = newW
                                } else {
                                    worldWidth = (worldWidth + dragAmount.x).coerceIn(minW, maxW)
                                }
                                if (signY < 0f) {
                                    val newH = (worldHeight - dragAmount.y).coerceIn(minH, maxH)
                                    worldY += (worldHeight - newH)
                                    worldHeight = newH
                                } else {
                                    worldHeight = (worldHeight + dragAmount.y).coerceIn(minH, maxH)
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(dotVisualSize)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(2.dp, canvaBlue, CircleShape)
                    )
                }
            }

            CanvaCornerHandle(Alignment.TopStart, signX = -1f, signY = -1f)
            CanvaCornerHandle(Alignment.TopEnd, signX = 1f, signY = -1f)
            CanvaCornerHandle(Alignment.BottomStart, signX = -1f, signY = 1f)
            CanvaCornerHandle(Alignment.BottomEnd, signX = 1f, signY = 1f)
        }

        // Canva-style Floating Pill Toolbar ABOVE the card when selected
        if (module.isSelected) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (isDarkTheme) Color(0xFF1E293B) else Color.White,
                border = BorderStroke(1.dp, if (isDarkTheme) Color(0xFF334155) else LernspaceBorder),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .wrapContentWidth(unbounded = true)
                    .padding(top = 2.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!module.isLocked) {
                        Row(
                            modifier = Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .pointerInput(module.id) {
                                    detectDragGestures(
                                        onDragEnd = { currentOnCommitMove(worldX, worldY) },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            worldX += dragAmount.x
                                            worldY += dragAmount.y
                                        }
                                    )
                                }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Filled.OpenWith, "Geser", tint = titleColor, modifier = Modifier.size(18.dp))
                            Text("Geser", fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = titleColor, maxLines = 1, softWrap = false)
                        }
                    }
                    if (youtubeId != null) {
                        Row(
                            modifier = Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { isPlayingInline = !isPlayingInline }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (isPlayingInline) Icons.Filled.StopCircle else Icons.Filled.PlayCircle,
                                contentDescription = if (isPlayingInline) "Tutup Player" else "Putar Video",
                                tint = if (isPlayingInline) subColor else Color(0xFFEF4444),
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = if (isPlayingInline) "Stop" else "Putar",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isPlayingInline) subColor else Color(0xFFEF4444),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { isPlayingInline = !isPlayingInline }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (isPlayingInline) Icons.Filled.CheckCircle else Icons.Filled.Language,
                                contentDescription = if (isPlayingInline) "Selesai Interaksi" else "Buka Live Web",
                                tint = titleColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isPlayingInline) "Selesai" else "Live Web",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = titleColor,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onOpenInBrowser(url) }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Buka di Browser",
                            tint = AccentBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("Buka", fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = AccentBlue, maxLines = 1, softWrap = false)
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onToggleLock),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (module.isLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                            contentDescription = "Lock",
                            tint = subColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onDelete),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Hapus",
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun fetchOpenGraphPreviewBitmap(pageUrl: String): Bitmap? {
    return try {
        val conn = (URL(pageUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 5000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
        }
        val htmlHead = conn.inputStream.bufferedReader().use { reader ->
            val buf = CharArray(32768)
            val read = reader.read(buf)
            if (read > 0) String(buf, 0, read) else ""
        }
        if (htmlHead.isBlank()) return null

        val patterns = listOf(
            Regex("""<meta[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+property=["']og:image["']""", RegexOption.IGNORE_CASE),
            Regex("""<meta[^>]+name=["']twitter:image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+name=["']twitter:image["']""", RegexOption.IGNORE_CASE)
        )
        var rawImgUrl: String? = null
        for (p in patterns) {
            val m = p.find(htmlHead)
            if (m != null) {
                rawImgUrl = m.groupValues[1].trim()
                break
            }
        }
        val resolvedImgUrl = when {
            rawImgUrl.isNullOrBlank() -> return null
            rawImgUrl.startsWith("//") -> "https:$rawImgUrl"
            rawImgUrl.startsWith("/") -> {
                val base = URL(pageUrl)
                "${base.protocol}://${base.host}$rawImgUrl"
            }
            else -> rawImgUrl
        }

        val imgConn = (URL(resolvedImgUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 5000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
        }
        val bytes = imgConn.inputStream.use { it.readBytes() }
        if (bytes.isEmpty()) return null

        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        val maxDim = maxOf(opts.outWidth, opts.outHeight)
        val sample = if (maxDim > 960) (maxDim / 960).coerceAtLeast(1) else 1
        BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample }
        )
    } catch (_: Exception) {
        null
    }
}
