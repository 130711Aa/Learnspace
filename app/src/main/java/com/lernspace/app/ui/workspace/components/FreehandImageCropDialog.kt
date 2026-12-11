package com.lernspace.app.ui.workspace.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lernspace.app.ui.theme.AccentBlue

data class ImageCropResult(
    val croppedBitmap: ImageBitmap,
    val offsetXRatio: Float,
    val offsetYRatio: Float,
    val widthRatio: Float,
    val heightRatio: Float
)

/**
 * Interactive Freehand & Rectangular Image Cropping dialog.
 * Allows students to cut out stickers, diagrams, or question snippets directly over an image.
 */
@Composable
fun FreehandImageCropDialog(
    sourceBitmap: ImageBitmap,
    onDismiss: () -> Unit,
    onCropApplied: (ImageCropResult) -> Unit
) {
    var isRectMode by remember { mutableStateOf(false) }
    val freehandPoints = remember { mutableStateListOf<Offset>() } // normalized [0..1]
    var rectStart by remember { mutableStateOf<Offset?>(null) }   // normalized [0..1]
    var rectEnd by remember { mutableStateOf<Offset?>(null) }     // normalized [0..1]

    val hasSelection = if (isRectMode) {
        val s = rectStart
        val e = rectEnd
        s != null && e != null && kotlin.math.abs(e.x - s.x) > 0.03f && kotlin.math.abs(e.y - s.y) > 0.03f
    } else {
        freehandPoints.size >= 5
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxSize(0.88f)
                .padding(12.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                // Clean Single-Line Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFF1F5F9))
                                .clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Close, "Tutup", tint = Color(0xFF334155), modifier = Modifier.size(18.dp))
                        }
                        Column {
                            Text(
                                text = "Crop Gambar",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                            Text(
                                text = if (isRectMode) "Tarik kotak pada area yang ingin diambil" else "Lingkari bagian gambar yang ingin dipotong",
                                fontSize = 11.5.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                    }

                    // Segmented Mode Toggle (Freehand | Rectangle)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFF1F5F9))
                            .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(10.dp))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(
                            Triple(false, Icons.Filled.Gesture, "Freehand"),
                            Triple(true, Icons.Filled.Crop, "Kotak")
                        ).forEach { (rectFlag, icon, label) ->
                            val selected = isRectMode == rectFlag
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) Color.White else Color.Transparent,
                                shadowElevation = if (selected) 1.dp else 0.dp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        isRectMode = rectFlag
                                        freehandPoints.clear()
                                        rectStart = null
                                        rectEnd = null
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        icon,
                                        null,
                                        tint = if (selected) AccentBlue else Color(0xFF64748B),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        label,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) AccentBlue else Color(0xFF475569)
                                    )
                                }
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color(0xFFE2E8F0))
                )

                // Crop Workspace Canvas (Clean Light Neutral)
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color(0xFFF8FAFC))
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val density = LocalDensity.current
                    val maxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                    val maxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                    val imgRatio = sourceBitmap.width.toFloat() / sourceBitmap.height.toFloat().coerceAtLeast(1f)
                    val boxRatio = maxW / maxH

                    val fitW: Float
                    val fitH: Float
                    if (imgRatio > boxRatio) {
                        fitW = maxW * 0.96f
                        fitH = fitW / imgRatio
                    } else {
                        fitH = maxH * 0.96f
                        fitW = fitH * imgRatio
                    }

                    val fitWDp = with(density) { fitW.toDp() }
                    val fitHDp = with(density) { fitH.toDp() }

                    Box(
                        modifier = Modifier
                            .size(fitWDp, fitHDp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(8.dp))
                            .pointerInput(isRectMode) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = true)
                                    val normStart = Offset(
                                        (down.position.x / fitW).coerceIn(0f, 1f),
                                        (down.position.y / fitH).coerceIn(0f, 1f)
                                    )
                                    if (isRectMode) {
                                        rectStart = normStart
                                        rectEnd = normStart
                                    } else {
                                        freehandPoints.clear()
                                        freehandPoints.add(normStart)
                                    }
                                    drag(down.id) { change ->
                                        change.consume()
                                        val normPt = Offset(
                                            (change.position.x / fitW).coerceIn(0f, 1f),
                                            (change.position.y / fitH).coerceIn(0f, 1f)
                                        )
                                        if (isRectMode) {
                                            rectEnd = normPt
                                        } else {
                                            val last = freehandPoints.lastOrNull()
                                            if (last == null || (normPt - last).getDistanceSquared() > 0.00015f) {
                                                freehandPoints.add(normPt)
                                            }
                                        }
                                    }
                                }
                            }
                    ) {
                        Image(
                            bitmap = sourceBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )

                        Canvas(modifier = Modifier.fillMaxSize()) {
                            if (isRectMode) {
                                val s = rectStart
                                val e = rectEnd
                                if (s != null && e != null) {
                                    val left = minOf(s.x, e.x) * size.width
                                    val top = minOf(s.y, e.y) * size.height
                                    val right = maxOf(s.x, e.x) * size.width
                                    val bottom = maxOf(s.y, e.y) * size.height
                                    drawRect(
                                        color = AccentBlue.copy(alpha = 0.16f),
                                        topLeft = Offset(left, top),
                                        size = Size(right - left, bottom - top),
                                        style = Fill
                                    )
                                    drawRect(
                                        color = AccentBlue,
                                        topLeft = Offset(left, top),
                                        size = Size(right - left, bottom - top),
                                        style = Stroke(
                                            width = 2.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                                        )
                                    )
                                    // Corner handles
                                    val handleR = 5.dp.toPx()
                                    listOf(
                                        Offset(left, top),
                                        Offset(right, top),
                                        Offset(left, bottom),
                                        Offset(right, bottom)
                                    ).forEach { corner ->
                                        drawCircle(color = Color.White, radius = handleR, center = corner)
                                        drawCircle(color = AccentBlue, radius = handleR, center = corner, style = Stroke(width = 2.dp.toPx()))
                                    }
                                }
                            } else if (freehandPoints.size >= 2) {
                                val path = Path().apply {
                                    moveTo(freehandPoints[0].x * size.width, freehandPoints[0].y * size.height)
                                    for (i in 1 until freehandPoints.size) {
                                        lineTo(freehandPoints[i].x * size.width, freehandPoints[i].y * size.height)
                                    }
                                    close()
                                }
                                drawPath(path = path, color = AccentBlue.copy(alpha = 0.16f), style = Fill)
                                drawPath(
                                    path = path,
                                    color = AccentBlue,
                                    style = Stroke(
                                        width = 2.5.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round,
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                                    )
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color(0xFFE2E8F0))
                )

                // Bottom Action Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            freehandPoints.clear()
                            rectStart = null
                            rectEnd = null
                        },
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Filled.Refresh, null, tint = Color(0xFF475569), modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset", color = Color(0xFF334155), fontWeight = FontWeight.SemiBold)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onDismiss,
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Batal", color = Color(0xFF475569), fontWeight = FontWeight.SemiBold)
                        }

                        Button(
                            enabled = hasSelection,
                            onClick = {
                                val src = sourceBitmap.asAndroidBitmap()
                                val result = if (isRectMode) {
                                    val s = rectStart!!
                                    val e = rectEnd!!
                                    val pts = listOf(
                                        Offset(minOf(s.x, e.x), minOf(s.y, e.y)),
                                        Offset(maxOf(s.x, e.x), minOf(s.y, e.y)),
                                        Offset(maxOf(s.x, e.x), maxOf(s.y, e.y)),
                                        Offset(minOf(s.x, e.x), maxOf(s.y, e.y))
                                    )
                                    cropAndroidBitmapByPolygon(src, pts)
                                } else {
                                    cropAndroidBitmapByPolygon(src, freehandPoints.toList())
                                }
                                if (result != null) {
                                    onCropApplied(result)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Terapkan", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

private fun cropAndroidBitmapByPolygon(
    src: Bitmap,
    normalizedPoints: List<Offset>
): ImageCropResult? {
    if (normalizedPoints.size < 3 || src.width <= 0 || src.height <= 0) return null

    val path = AndroidPath()
    val first = normalizedPoints[0]
    path.moveTo(first.x * src.width, first.y * src.height)
    for (i in 1 until normalizedPoints.size) {
        val pt = normalizedPoints[i]
        path.lineTo(pt.x * src.width, pt.y * src.height)
    }
    path.close()

    val bounds = RectF()
    path.computeBounds(bounds, true)
    val left = bounds.left.coerceIn(0f, src.width.toFloat() - 2f)
    val top = bounds.top.coerceIn(0f, src.height.toFloat() - 2f)
    val right = bounds.right.coerceIn(left + 2f, src.width.toFloat())
    val bottom = bounds.bottom.coerceIn(top + 2f, src.height.toFloat())

    val outW = (right - left).toInt().coerceAtLeast(4)
    val outH = (bottom - top).toInt().coerceAtLeast(4)
    val outBmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(outBmp)
    canvas.translate(-left, -top)
    canvas.clipPath(path)
    canvas.drawBitmap(src, 0f, 0f, AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG or AndroidPaint.FILTER_BITMAP_FLAG))

    return ImageCropResult(
        croppedBitmap = outBmp.asImageBitmap(),
        offsetXRatio = left / src.width.toFloat(),
        offsetYRatio = top / src.height.toFloat(),
        widthRatio = outW.toFloat() / src.width.toFloat(),
        heightRatio = outH.toFloat() / src.height.toFloat()
    )
}
