package com.lernspace.app.ui.components

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import com.lernspace.app.ui.theme.LernspaceBorder
import com.lernspace.app.ui.theme.LernspaceSurfaceLow
import com.lernspace.app.ui.theme.LernspaceTextPrimary
import com.lernspace.app.ui.theme.LocalIsDarkTheme
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * In-app + Android clipboard store for partial screenshots (snips).
 * Works seamlessly across Note Editor, Study Browser, Labs, Planner, and any screen.
 */
object SnipClipboardManager {
    var copiedBitmap by mutableStateOf<Bitmap?>(null)
        private set
    var copiedTimestampMs by mutableStateOf(0L)
        private set

    fun hasClip(): Boolean = copiedBitmap != null

    fun setClip(context: Context, bitmap: Bitmap) {
        copiedBitmap = bitmap
        copiedTimestampMs = System.currentTimeMillis()
        // Also try copying image URI to Android system clipboard for cross-app compatibility
        try {
            val cacheDir = File(context.cacheDir, "snips").apply { mkdirs() }
            val outFile = File(cacheDir, "snip_${copiedTimestampMs}.png")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newUri(context.contentResolver, "Learnspace Snip", uri))
        } catch (_: Exception) {
            // In-app SnipClipboardManager still holds the full-resolution Bitmap safely
        }
    }
}

/**
 * Global state controller for launching the Partial Screenshot (Snip) overlay from anywhere in the app.
 */
object PartialScreenshotState {
    var capturedScreenBitmap by mutableStateOf<Bitmap?>(null)
        private set
    var directPasteCallback by mutableStateOf<((Bitmap) -> Unit)?>(null)
        private set

    val isActive: Boolean
        get() = capturedScreenBitmap != null

    private fun Context.findActivity(): Activity? {
        var ctx: Context? = this
        while (ctx is ContextWrapper) {
            if (ctx is Activity) return ctx
            ctx = ctx.baseContext
        }
        return null
    }

    fun startCapture(
        context: Context,
        onDirectPaste: ((Bitmap) -> Unit)? = null
    ) {
        val activity = context.findActivity() ?: return
        val window = activity.window ?: return
        val decorView = window.decorView
        val width = decorView.width
        val height = decorView.height
        if (width <= 0 || height <= 0) return

        val targetBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        directPasteCallback = onDirectPaste

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                PixelCopy.request(
                    window,
                    targetBitmap,
                    { copyResult ->
                        if (copyResult == PixelCopy.SUCCESS) {
                            capturedScreenBitmap = targetBitmap
                        } else {
                            // Fallback to software view draw
                            try {
                                val canvas = AndroidCanvas(targetBitmap)
                                decorView.draw(canvas)
                                capturedScreenBitmap = targetBitmap
                            } catch (_: Exception) {
                                Toast.makeText(context, "Gagal mengambil tangkapan layar", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    Handler(Looper.getMainLooper())
                )
            } catch (_: Exception) {
                try {
                    val canvas = AndroidCanvas(targetBitmap)
                    decorView.draw(canvas)
                    capturedScreenBitmap = targetBitmap
                } catch (_: Exception) {
                    Toast.makeText(context, "Gagal mengambil tangkapan layar", Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            try {
                val canvas = AndroidCanvas(targetBitmap)
                decorView.draw(canvas)
                capturedScreenBitmap = targetBitmap
            } catch (_: Exception) {
                Toast.makeText(context, "Gagal mengambil tangkapan layar", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun dismiss() {
        capturedScreenBitmap = null
        directPasteCallback = null
    }
}

@Composable
fun PartialScreenshotOverlayHost() {
    val screenBitmap = PartialScreenshotState.capturedScreenBitmap ?: return
    val directPaste = PartialScreenshotState.directPasteCallback
    val context = LocalContext.current
    val density = LocalDensity.current

    BackHandler {
        PartialScreenshotState.dismiss()
    }

    val imageBitmap = remember(screenBitmap) { screenBitmap.asImageBitmap() }
    var dragStart by remember(screenBitmap) { mutableStateOf<Offset?>(null) }
    var dragCurrent by remember(screenBitmap) { mutableStateOf<Offset?>(null) }
    var isDragging by remember(screenBitmap) { mutableStateOf(false) }

    val selectionRect: Rect? = remember(dragStart, dragCurrent) {
        val s = dragStart
        val e = dragCurrent
        if (s != null && e != null) {
            val left = min(s.x, e.x)
            val top = min(s.y, e.y)
            val right = max(s.x, e.x)
            val bottom = max(s.y, e.y)
            if (right - left >= 24f && bottom - top >= 24f) {
                Rect(left, top, right, bottom)
            } else null
        } else null
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(999f)
            .background(Color.Black)
    ) {
        val viewportWidthPx = with(density) { maxWidth.toPx() }
        val viewportHeightPx = with(density) { maxHeight.toPx() }

        fun cropSelectedBitmap(rect: Rect): Bitmap? {
            if (viewportWidthPx <= 0f || viewportHeightPx <= 0f) return null
            val scaleX = screenBitmap.width.toFloat() / viewportWidthPx
            val scaleY = screenBitmap.height.toFloat() / viewportHeightPx
            val x = (rect.left * scaleX).roundToInt().coerceIn(0, screenBitmap.width - 1)
            val y = (rect.top * scaleY).roundToInt().coerceIn(0, screenBitmap.height - 1)
            val w = (rect.width * scaleX).roundToInt().coerceIn(1, screenBitmap.width - x)
            val h = (rect.height * scaleY).roundToInt().coerceIn(1, screenBitmap.height - y)
            return try {
                Bitmap.createBitmap(screenBitmap, x, y, w, h)
            } catch (_: Exception) {
                null
            }
        }

        // Frozen live screen capture
        Image(
            bitmap = imageBitmap,
            contentDescription = "Screen capture",
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize()
        )

        // Interactive marquee selection canvas
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(screenBitmap) {
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            dragStart = startOffset
                            dragCurrent = startOffset
                            isDragging = true
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val clampedX = change.position.x.coerceIn(0f, viewportWidthPx)
                            val clampedY = change.position.y.coerceIn(0f, viewportHeightPx)
                            dragCurrent = Offset(clampedX, clampedY)
                        },
                        onDragEnd = {
                            isDragging = false
                        },
                        onDragCancel = {
                            isDragging = false
                        }
                    )
                }
        ) {
            val dimColor = Color.Black.copy(alpha = 0.48f)
            val sel = selectionRect
            if (sel == null) {
                drawRect(color = dimColor)
            } else {
                // Draw 4 dimmed bands around the selected region so the cutout stays 100% crisp & bright
                drawRect(
                    color = dimColor,
                    topLeft = Offset.Zero,
                    size = Size(size.width, sel.top)
                )
                drawRect(
                    color = dimColor,
                    topLeft = Offset(0f, sel.bottom),
                    size = Size(size.width, (size.height - sel.bottom).coerceAtLeast(0f))
                )
                drawRect(
                    color = dimColor,
                    topLeft = Offset(0f, sel.top),
                    size = Size(sel.left, sel.height)
                )
                drawRect(
                    color = dimColor,
                    topLeft = Offset(sel.right, sel.top),
                    size = Size((size.width - sel.right).coerceAtLeast(0f), sel.height)
                )

                // Crisp white border
                drawRect(
                    color = Color.White,
                    topLeft = Offset(sel.left, sel.top),
                    size = Size(sel.width, sel.height),
                    style = Stroke(width = 2.dp.toPx())
                )

                // Corner L-brackets
                val cornerLen = 14.dp.toPx().coerceAtMost(min(sel.width, sel.height) / 2.5f)
                val cornerStroke = 3.5.dp.toPx()
                // Top-left
                drawLine(Color.White, Offset(sel.left, sel.top), Offset(sel.left + cornerLen, sel.top), cornerStroke)
                drawLine(Color.White, Offset(sel.left, sel.top), Offset(sel.left, sel.top + cornerLen), cornerStroke)
                // Top-right
                drawLine(Color.White, Offset(sel.right, sel.top), Offset(sel.right - cornerLen, sel.top), cornerStroke)
                drawLine(Color.White, Offset(sel.right, sel.top), Offset(sel.right, sel.top + cornerLen), cornerStroke)
                // Bottom-left
                drawLine(Color.White, Offset(sel.left, sel.bottom), Offset(sel.left + cornerLen, sel.bottom), cornerStroke)
                drawLine(Color.White, Offset(sel.left, sel.bottom), Offset(sel.left, sel.bottom - cornerLen), cornerStroke)
                // Bottom-right
                drawLine(Color.White, Offset(sel.right, sel.bottom), Offset(sel.right - cornerLen, sel.bottom), cornerStroke)
                drawLine(Color.White, Offset(sel.right, sel.bottom), Offset(sel.right, sel.bottom - cornerLen), cornerStroke)
            }
        }

        // Top instruction pill (follows app Light/Dark theme)
        val isDark = LocalIsDarkTheme.current
        val pillBg = if (isDark) Color(0xF00F172A) else Color(0xFAFFFFFF)
        val pillBorder = if (isDark) Color.White.copy(alpha = 0.16f) else LernspaceBorder
        val pillFg = if (isDark) Color.White else LernspaceTextPrimary
        val primaryBtnBg = if (isDark) Color.White else Color.Black
        val primaryBtnFg = if (isDark) Color.Black else Color.White
        val secondaryBtnBg = if (isDark) Color.White.copy(alpha = 0.12f) else LernspaceSurfaceLow

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = pillBg,
            border = BorderStroke(1.dp, pillBorder),
            shadowElevation = 8.dp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp)
        ) {
            Row(
                modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Crop,
                    contentDescription = null,
                    tint = pillFg,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (selectionRect == null) {
                        "Seret layar untuk memilih area screenshot"
                    } else {
                        "${selectionRect.width.roundToInt()} × ${selectionRect.height.roundToInt()}"
                    },
                    color = pillFg,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(secondaryBtnBg)
                        .clickable { PartialScreenshotState.dismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Batal",
                        tint = pillFg,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        // Floating theme-aware action bar below selection once drag ends
        if (selectionRect != null && !isDragging) {
            val actionBarApproxWidthPx = with(density) { (if (directPaste != null) 300.dp else 210.dp).toPx() }
            val actionBarHeightPx = with(density) { 46.dp.toPx() }
            val marginPx = with(density) { 12.dp.toPx() }

            val targetX = (selectionRect.center.x - actionBarApproxWidthPx / 2f)
                .coerceIn(marginPx, (viewportWidthPx - actionBarApproxWidthPx - marginPx).coerceAtLeast(marginPx))
            val belowY = selectionRect.bottom + marginPx
            val aboveY = selectionRect.top - actionBarHeightPx - marginPx
            val targetY = when {
                belowY + actionBarHeightPx <= viewportHeightPx - marginPx -> belowY
                aboveY >= marginPx -> aboveY
                else -> (viewportHeightPx - actionBarHeightPx - marginPx).coerceAtLeast(marginPx)
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = pillBg,
                border = BorderStroke(1.dp, pillBorder),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .offset { IntOffset(targetX.roundToInt(), targetY.roundToInt()) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Copy to Clipboard
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = primaryBtnBg,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                val cropped = cropSelectedBitmap(selectionRect)
                                if (cropped != null) {
                                    SnipClipboardManager.setClip(context, cropped)
                                    Toast.makeText(
                                        context,
                                        "Tersalin — tahan kanvas untuk Paste",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                                PartialScreenshotState.dismiss()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Filled.ContentCopy, null, tint = primaryBtnFg, modifier = Modifier.size(14.dp))
                            Text("Copy", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = primaryBtnFg)
                        }
                    }

                    // Direct Paste (when triggered from Note Editor)
                    if (directPaste != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = secondaryBtnBg,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    val cropped = cropSelectedBitmap(selectionRect)
                                    if (cropped != null) {
                                        SnipClipboardManager.setClip(context, cropped)
                                        directPaste(cropped)
                                    }
                                    PartialScreenshotState.dismiss()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Filled.ContentPaste, null, tint = pillFg, modifier = Modifier.size(14.dp))
                                Text("Paste", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = pillFg)
                            }
                        }
                    }

                    // Reset selection
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable {
                                dragStart = null
                                dragCurrent = null
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Ulangi", tint = pillFg.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                    }

                    // Cancel
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable { PartialScreenshotState.dismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = pillFg.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
