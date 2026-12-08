package com.lernspace.app.ui.workspace.elements

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.lernspace.app.data.local.NoteThumbnailCache
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.ink.strokes.StrokeInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ElementsLibraryDialog(
    isDarkTheme: Boolean = false,
    onDismiss: () -> Unit,
    onInsertElement: (SavedElementStamp) -> Unit
) {
    val context = LocalContext.current
    var selectedCategory by remember { mutableStateOf(ElementCategory.ALL) }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var allElements by remember { mutableStateOf<List<SavedElementStamp>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(refreshTrigger) {
        isLoading = true
        allElements = withContext(Dispatchers.IO) {
            ElementStampManager.loadAllElements(context)
        }
        isLoading = false
    }

    val filteredElements = remember(allElements, selectedCategory) {
        when (selectedCategory) {
            ElementCategory.ALL -> allElements
            ElementCategory.CUSTOM -> allElements.filter { !it.isBuiltIn }
            else -> allElements.filter { it.category == selectedCategory.name }
        }
    }

    val bgColor = if (isDarkTheme) Color(0xFF141414) else Color(0xFFFFFFFF)
    val cardBg = if (isDarkTheme) Color(0xFF1E1E1E) else Color(0xFFFAFAFA)
    val borderColor = if (isDarkTheme) Color(0xFF2E2E2E) else Color(0xFFE5E7EB)
    val textPrimary = if (isDarkTheme) Color(0xFFFAFAFA) else Color(0xFF0A0A0A)
    val textSecondary = if (isDarkTheme) Color(0xFFA3A3A3) else Color(0xFF6B7280)
    val accentPrimary = if (isDarkTheme) Color(0xFFFAFAFA) else Color(0xFF111827)
    val onAccentPrimary = if (isDarkTheme) Color(0xFF0A0A0A) else Color(0xFFFFFFFF)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.74f)
                .height(540.dp),
            shape = RoundedCornerShape(18.dp),
            color = bgColor,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = 16.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, borderColor),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.Layers,
                                    contentDescription = null,
                                    tint = textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Elements & Stamps",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            Text(
                                text = "Tempel ulang sumbu, diagram, atau coretan favorit ke kanvas",
                                fontSize = 11.5.sp,
                                color = textSecondary
                            )
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Tutup",
                            tint = textSecondary
                        )
                    }
                }

                HorizontalDivider(color = borderColor)

                // Category Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ElementCategory.entries.forEach { cat ->
                        val isSelected = selectedCategory == cat
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (isSelected) accentPrimary else cardBg,
                            border = BorderStroke(1.dp, if (isSelected) accentPrimary else borderColor),
                            modifier = Modifier.clickable { selectedCategory = cat }
                        ) {
                            Text(
                                text = cat.label,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) onAccentPrimary else textSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Grid Content
                if (isLoading) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("Memuat Elements...", fontSize = 13.sp, color = textSecondary)
                    }
                } else if (filteredElements.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Belum ada Element di kategori ini",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textPrimary
                            )
                            Text(
                                text = "Lingkari coretan atau rumus dengan Lasso lalu pilih \"Simpan Element\"",
                                fontSize = 12.sp,
                                color = textSecondary
                            )
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(155.dp),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        items(filteredElements, key = { it.id }) { stamp ->
                            ElementStampCard(
                                stamp = stamp,
                                isDarkTheme = isDarkTheme,
                                cardBg = cardBg,
                                borderColor = borderColor,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                onClick = { onInsertElement(stamp) },
                                onDelete = if (!stamp.isBuiltIn) {
                                    {
                                        ElementStampManager.deleteElement(context, stamp.id)
                                        refreshTrigger++
                                    }
                                } else null
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ElementStampCard(
    stamp: SavedElementStamp,
    isDarkTheme: Boolean,
    cardBg: Color,
    borderColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val thumbBitmap: ImageBitmap? by produceState<ImageBitmap?>(
        initialValue = null,
        stamp.thumbnailPath
    ) {
        val path = stamp.thumbnailPath
        value = if (!path.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                val file = File(path)
                if (file.exists()) {
                    NoteThumbnailCache.getOrLoad(
                        cacheKey = "stamp_${path}_${file.lastModified()}",
                        file = file,
                        maxDim = 320
                    )
                } else {
                    null
                }
            }
        } else {
            null
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = cardBg,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isDarkTheme) Color(0xFF111111) else Color.White),
                contentAlignment = Alignment.Center
            ) {
                val bmp = thumbBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = stamp.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp)
                    )
                } else {
                    // Live vector preview for built-in stamps
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp)
                    ) {
                        val availW = size.width.coerceAtLeast(1f)
                        val availH = size.height.coerceAtLeast(1f)
                        val scale = minOf(availW / stamp.width.coerceAtLeast(1f), availH / stamp.height.coerceAtLeast(1f))
                        val dx = (availW - stamp.width * scale) / 2f
                        val dy = (availH - stamp.height * scale) / 2f
                        val temp = StrokeInput()
                        val fallbackColor = if (isDarkTheme) Color(0xFFE5E7EB) else Color(0xFF111827)

                        for (st in stamp.strokes) {
                            val count = st.inputs.size
                            if (count < 2) continue
                            val path = Path()
                            st.inputs.populate(0, temp)
                            path.moveTo(dx + temp.x * scale, dy + temp.y * scale)
                            for (i in 1 until count) {
                                st.inputs.populate(i, temp)
                                path.lineTo(dx + temp.x * scale, dy + temp.y * scale)
                            }
                            drawPath(
                                path = path,
                                color = if (stamp.isBuiltIn) fallbackColor else Color(st.brush.colorIntArgb),
                                style = Stroke(
                                    width = (st.brush.size * scale).coerceIn(1.5f, 5f),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }
                }

                if (onDelete != null) {
                    Surface(
                        shape = CircleShape,
                        color = cardBg.copy(alpha = 0.9f),
                        border = BorderStroke(0.8.dp, borderColor),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(24.dp)
                            .clickable(onClick = onDelete)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = "Hapus Element",
                                tint = textSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            Text(
                text = stamp.name,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (stamp.isBuiltIn) "Bawaan" else "${stamp.itemCount} item",
                fontSize = 10.sp,
                color = textSecondary
            )
        }
    }
}

@Composable
fun SaveElementDialog(
    isDarkTheme: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (name: String, category: String) -> Unit
) {
    val defaultName = remember {
        val time = SimpleDateFormat("HHmm", Locale.getDefault()).format(Date())
        "Element $time"
    }
    var name by remember { mutableStateOf(defaultName) }
    var selectedCategory by remember { mutableStateOf(ElementCategory.CUSTOM) }

    val bgColor = if (isDarkTheme) Color(0xFF141414) else Color(0xFFFFFFFF)
    val borderColor = if (isDarkTheme) Color(0xFF2E2E2E) else Color(0xFFE5E7EB)
    val textPrimary = if (isDarkTheme) Color(0xFFFAFAFA) else Color(0xFF0A0A0A)
    val textSecondary = if (isDarkTheme) Color(0xFFA3A3A3) else Color(0xFF6B7280)
    val accentPrimary = if (isDarkTheme) Color(0xFFFAFAFA) else Color(0xFF111827)
    val onAccentPrimary = if (isDarkTheme) Color(0xFF0A0A0A) else Color(0xFFFFFFFF)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = bgColor,
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(
                text = "Simpan ke Elements",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Simpan seleksi Lasso ini sebagai stiker yang bisa ditempel ulang di catatan mana saja.",
                    fontSize = 12.sp,
                    color = textSecondary
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Element", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(ElementCategory.CUSTOM, ElementCategory.MATH, ElementCategory.DIAGRAM).forEach { cat ->
                        val isSelected = selectedCategory == cat
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) accentPrimary else Color.Transparent,
                            border = BorderStroke(1.dp, if (isSelected) accentPrimary else borderColor),
                            modifier = Modifier.clickable { selectedCategory = cat }
                        ) {
                            Text(
                                text = cat.label,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) onAccentPrimary else textSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim().ifBlank { defaultName }, selectedCategory.name) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentPrimary,
                    contentColor = onAccentPrimary
                ),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Simpan", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.dp, borderColor),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Batal", color = textPrimary, fontSize = 12.5.sp)
            }
        }
    )
}
