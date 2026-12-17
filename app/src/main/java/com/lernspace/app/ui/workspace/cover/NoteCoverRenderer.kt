package com.lernspace.app.ui.workspace.cover

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Reusable procedural vector & custom image notebook cover renderer.
 * Used both in the GoodNotes-style Workspace bookshelf grid and as Page 0 in NoteEditorScreen.
 */
@Composable
fun NotebookCoverCanvas(
    coverStyle: CoverStyle,
    accentColor: Color,
    title: String,
    subjectName: String,
    customImageBitmap: ImageBitmap? = null,
    showCoverTypography: Boolean = true,
    isEditorCanvas: Boolean = false,
    modifier: Modifier = Modifier
) {
    val baseBg = when (coverStyle) {
        CoverStyle.MINIMAL_SPINE -> Color(0xFFFAFAFA)
        CoverStyle.BAUHAUS_GEO -> Color(0xFFFDFBF7)
        CoverStyle.ACADEMIC_GRID -> Color(0xFFF8FAFC)
        CoverStyle.GRADIENT_WAVE -> accentColor.copy(alpha = 0.08f)
        CoverStyle.BOTANICAL_LINE -> Color(0xFFF7FAF8)
        CoverStyle.CLASSIC_SPINE -> accentColor
        CoverStyle.CUSTOM_IMAGE -> Color(0xFF18181B)
        CoverStyle.NONE -> Color.White
    }

    Box(
        modifier = modifier
            .background(baseBg)
    ) {
        if (coverStyle == CoverStyle.CUSTOM_IMAGE && customImageBitmap != null) {
            Image(
                bitmap = customImageBitmap,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Subtle left book spine shadow overlay
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(if (isEditorCanvas) 18.dp else 10.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.30f), Color.Transparent)
                        )
                    )
            )
            if (showCoverTypography) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.62f)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.56f),
                                    Color.Black.copy(alpha = 0.22f),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val spineW = if (isEditorCanvas) w * 0.045f else w * 0.075f

                when (coverStyle) {
                    CoverStyle.MINIMAL_SPINE -> {
                        // Left spine strip
                        drawRect(color = accentColor, size = Size(spineW, h))
                        // Subtle binding crease
                        drawLine(
                            color = Color.Black.copy(alpha = 0.12f),
                            start = Offset(spineW + 2f, 0f),
                            end = Offset(spineW + 2f, h),
                            strokeWidth = 2f
                        )
                        // Clean architectural label frame
                        val boxLeft = spineW + w * 0.10f
                        val boxTop = h * 0.16f
                        val boxW = w - boxLeft - w * 0.10f
                        val boxH = h * 0.30f
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(boxLeft, boxTop),
                            size = Size(boxW, boxH),
                            cornerRadius = CornerRadius(12f, 12f)
                        )
                        drawRoundRect(
                            color = Color(0xFFE4E4E7),
                            topLeft = Offset(boxLeft, boxTop),
                            size = Size(boxW, boxH),
                            cornerRadius = CornerRadius(12f, 12f),
                            style = Stroke(width = 2f)
                        )
                        // Minimal accent bar inside frame
                        drawRoundRect(
                            color = accentColor,
                            topLeft = Offset(boxLeft + boxW * 0.08f, boxTop + boxH * 0.22f),
                            size = Size(boxW * 0.20f, 6f),
                            cornerRadius = CornerRadius(3f, 3f)
                        )
                    }

                    CoverStyle.BAUHAUS_GEO -> {
                        // Left spine
                        drawRect(color = Color(0xFF18181B), size = Size(spineW * 0.7f, h))
                        // Large geometric circle
                        drawCircle(
                            color = accentColor.copy(alpha = 0.85f),
                            radius = w * 0.24f,
                            center = Offset(w * 0.72f, h * 0.28f)
                        )
                        // Soft secondary arc/circle
                        drawCircle(
                            color = Color(0xFFF59E0B).copy(alpha = 0.70f),
                            radius = w * 0.14f,
                            center = Offset(w * 0.36f, h * 0.72f)
                        )
                        // Bold dark block
                        drawRoundRect(
                            color = Color(0xFF18181B),
                            topLeft = Offset(w * 0.56f, h * 0.65f),
                            size = Size(w * 0.28f, h * 0.18f),
                            cornerRadius = CornerRadius(10f, 10f)
                        )
                        // Crisp horizontal rule
                        drawLine(
                            color = Color(0xFF18181B),
                            start = Offset(w * 0.16f, h * 0.52f),
                            end = Offset(w * 0.88f, h * 0.52f),
                            strokeWidth = 3f
                        )
                    }

                    CoverStyle.ACADEMIC_GRID -> {
                        val step = if (isEditorCanvas) 42f else 22f
                        var x = step
                        while (x < w) {
                            drawLine(
                                color = accentColor.copy(alpha = 0.10f),
                                start = Offset(x, 0f),
                                end = Offset(x, h),
                                strokeWidth = 1f
                            )
                            x += step
                        }
                        var y = step
                        while (y < h) {
                            drawLine(
                                color = accentColor.copy(alpha = 0.10f),
                                start = Offset(0f, y),
                                end = Offset(w, y),
                                strokeWidth = 1f
                            )
                            y += step
                        }
                        // Spine
                        drawRect(color = accentColor, size = Size(spineW, h))
                        // Title plate
                        val plateLeft = spineW + w * 0.12f
                        val plateTop = h * 0.20f
                        val plateW = w - plateLeft - w * 0.12f
                        val plateH = h * 0.26f
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(plateLeft, plateTop),
                            size = Size(plateW, plateH),
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                        drawRoundRect(
                            color = accentColor,
                            topLeft = Offset(plateLeft, plateTop),
                            size = Size(plateW, plateH),
                            cornerRadius = CornerRadius(8f, 8f),
                            style = Stroke(width = 2.5f)
                        )
                    }

                    CoverStyle.GRADIENT_WAVE -> {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    accentColor.copy(alpha = 0.22f),
                                    Color.White,
                                    accentColor.copy(alpha = 0.14f)
                                )
                            ),
                            size = Size(w, h)
                        )
                        val wavePath = Path().apply {
                            moveTo(0f, h * 0.62f)
                            cubicTo(
                                w * 0.30f, h * 0.52f,
                                w * 0.65f, h * 0.76f,
                                w, h * 0.58f
                            )
                            lineTo(w, h)
                            lineTo(0f, h)
                            close()
                        }
                        drawPath(path = wavePath, color = accentColor.copy(alpha = 0.26f))
                        drawRect(color = accentColor, size = Size(spineW * 0.8f, h))
                    }

                    CoverStyle.BOTANICAL_LINE -> {
                        drawRect(color = accentColor.copy(alpha = 0.85f), size = Size(spineW * 0.75f, h))
                        val stemPath = Path().apply {
                            moveTo(w * 0.65f, h * 0.92f)
                            cubicTo(w * 0.60f, h * 0.68f, w * 0.72f, h * 0.48f, w * 0.58f, h * 0.24f)
                        }
                        drawPath(
                            path = stemPath,
                            color = accentColor.copy(alpha = 0.45f),
                            style = Stroke(width = if (isEditorCanvas) 4f else 2.2f, cap = StrokeCap.Round)
                        )
                        // Leaves
                        val leafOffsets = listOf(
                            Triple(w * 0.62f, h * 0.70f, -w * 0.16f),
                            Triple(w * 0.64f, h * 0.54f, w * 0.16f),
                            Triple(w * 0.61f, h * 0.38f, -w * 0.14f)
                        )
                        leafOffsets.forEach { (lx, ly, dx) ->
                            val leaf = Path().apply {
                                moveTo(lx, ly)
                                quadraticTo(lx + dx, ly - h * 0.06f, lx + dx * 0.9f, ly - h * 0.12f)
                                quadraticTo(lx, ly - h * 0.06f, lx, ly)
                            }
                            drawPath(path = leaf, color = accentColor.copy(alpha = 0.28f))
                        }
                    }

                    CoverStyle.CLASSIC_SPINE -> {
                        // Darker leather spine
                        drawRect(color = Color.Black.copy(alpha = 0.24f), size = Size(spineW * 1.15f, h))
                        // Gold/cream border inset
                        val pad = w * 0.08f
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.35f),
                            topLeft = Offset(spineW * 1.15f + pad * 0.6f, pad),
                            size = Size(w - spineW * 1.15f - pad * 1.4f, h - pad * 2),
                            cornerRadius = CornerRadius(10f, 10f),
                            style = Stroke(width = if (isEditorCanvas) 3f else 1.5f)
                        )
                        // Elastic band on right
                        drawRect(
                            color = Color.Black.copy(alpha = 0.22f),
                            topLeft = Offset(w * 0.87f, 0f),
                            size = Size(w * 0.03f, h)
                        )
                    }

                    CoverStyle.NONE, CoverStyle.CUSTOM_IMAGE -> Unit
                }
            }
        }

        if (showCoverTypography && coverStyle != CoverStyle.NONE) {
            val isDarkCover = coverStyle == CoverStyle.CLASSIC_SPINE || coverStyle == CoverStyle.CUSTOM_IMAGE
            val titleColor = if (isDarkCover) Color.White else Color(0xFF09090B)
            val subColor = if (isDarkCover) Color.White.copy(alpha = 0.85f) else Color(0xFF52525B)
            val topPad: Dp = if (isEditorCanvas) 72.dp else 24.dp
            val startPad: Dp = if (isEditorCanvas) 64.dp else 22.dp

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = startPad,
                        end = if (isEditorCanvas) 48.dp else 14.dp,
                        top = topPad
                    ),
                verticalArrangement = Arrangement.spacedBy(if (isEditorCanvas) 8.dp else 4.dp)
            ) {
                if (subjectName.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isDarkCover) Color.White.copy(alpha = 0.20f) else accentColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = subjectName.uppercase(),
                            fontSize = if (isEditorCanvas) 12.sp else 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkCover) Color.White else accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(
                                horizontal = if (isEditorCanvas) 10.dp else 6.dp,
                                vertical = if (isEditorCanvas) 4.dp else 2.dp
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(if (isEditorCanvas) 4.dp else 2.dp))
                Text(
                    text = title,
                    fontSize = if (isEditorCanvas) 28.sp else 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = if (isEditorCanvas) 34.sp else 16.sp,
                    color = titleColor,
                    maxLines = if (isEditorCanvas) 3 else 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (isEditorCanvas) {
                    Text(
                        text = "Cover Page · Coret atau hias sesukamu",
                        fontSize = 12.sp,
                        color = subColor
                    )
                }
            }
        }
    }
}
