package com.lernspace.app.ui.workspace.cover

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lernspace.app.ui.theme.AccentBlue
import com.lernspace.app.ui.theme.LernspaceBorder
import com.lernspace.app.ui.theme.LernspaceDark
import com.lernspace.app.ui.theme.LernspaceTextSecondary
import kotlinx.coroutines.launch

internal val UNSPLASH_COVER_TOPICS = listOf(
    "Minimalist",
    "Botanical",
    "Architecture",
    "Abstract",
    "Dark Texture",
    "Gradient",
    "Study",
    "Nature"
)

@Composable
fun UnsplashCoverPickerDialog(
    onDismiss: () -> Unit,
    onPhotoSelected: (Uri) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current

    var query by remember { mutableStateOf("") }
    var activeTopic by remember { mutableStateOf<String?>(null) }
    var photos by remember { mutableStateOf<List<UnsplashCoverPhoto>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var downloadingPhotoId by remember { mutableStateOf<String?>(null) }

    fun loadPhotos(searchText: String?) {
        coroutineScope.launch {
            isLoading = true
            errorMessage = null
            val res = if (searchText.isNullOrBlank()) {
                UnsplashCoverClient.fetchFeatured()
            } else {
                UnsplashCoverClient.searchPhotos(searchText)
            }
            res.onSuccess { list ->
                photos = list
                isLoading = false
            }.onFailure { err ->
                errorMessage = err.message ?: "Gagal memuat foto dari Unsplash"
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        loadPhotos(null)
    }

    Dialog(
        onDismissRequest = { if (downloadingPhotoId == null) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 640.dp)
                .heightIn(min = 420.dp, max = 640.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cover dari Unsplash",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceDark
                        )
                        Text(
                            text = "Foto portrait siap pakai untuk cover buku",
                            fontSize = 12.sp,
                            color = LernspaceTextSecondary
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        enabled = downloadingPhotoId == null,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Tutup")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = {
                            Text(
                                "Cari cover (mis. minimalist, botanical, dark)...",
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Search,
                                contentDescription = null,
                                tint = LernspaceTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboardController?.hide()
                                activeTopic = null
                                loadPhotos(query)
                            }
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            keyboardController?.hide()
                            activeTopic = null
                            loadPhotos(query)
                        },
                        enabled = !isLoading && downloadingPhotoId == null,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Text("Cari", fontWeight = FontWeight.SemiBold)
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(UNSPLASH_COVER_TOPICS) { topic ->
                        val selected = activeTopic == topic
                        FilterChip(
                            selected = selected,
                            onClick = {
                                activeTopic = topic
                                query = topic
                                keyboardController?.hide()
                                loadPhotos(topic)
                            },
                            label = { Text(topic, fontSize = 11.5.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentBlue.copy(alpha = 0.14f),
                                selectedLabelColor = AccentBlue
                            )
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        isLoading -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = AccentBlue,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = "Memuat template cover...",
                                    fontSize = 12.sp,
                                    color = LernspaceTextSecondary
                                )
                            }
                        }

                        errorMessage != null -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Text(
                                    text = errorMessage ?: "Terjadi kesalahan",
                                    fontSize = 13.sp,
                                    color = Color(0xFFDC2626)
                                )
                                Button(
                                    onClick = { loadPhotos(query.ifBlank { activeTopic }) },
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)
                                ) {
                                    Text("Coba Lagi")
                                }
                            }
                        }

                        photos.isEmpty() -> {
                            Text(
                                text = "Tidak ada foto ditemukan.",
                                fontSize = 13.sp,
                                color = LernspaceTextSecondary
                            )
                        }

                        else -> {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 136.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(photos, key = { it.id }) { photo ->
                                    UnsplashCoverGridItem(
                                        photo = photo,
                                        isDownloading = downloadingPhotoId == photo.id,
                                        enabled = downloadingPhotoId == null,
                                        onClick = {
                                            downloadingPhotoId = photo.id
                                            coroutineScope.launch {
                                                val result = UnsplashCoverClient.downloadToTempUri(context, photo)
                                                downloadingPhotoId = null
                                                result.onSuccess { uri ->
                                                    onPhotoSelected(uri)
                                                }.onFailure { err ->
                                                    Toast.makeText(
                                                        context,
                                                        err.message ?: "Gagal mengunduh cover",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Foto disediakan oleh Unsplash",
                        fontSize = 11.sp,
                        color = LernspaceTextSecondary
                    )
                    TextButton(
                        onClick = onDismiss,
                        enabled = downloadingPhotoId == null
                    ) {
                        Text("Tutup")
                    }
                }
            }
        }
    }
}

@Composable
private fun UnsplashCoverGridItem(
    photo: UnsplashCoverPhoto,
    isDownloading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val thumbBitmap by produceState<ImageBitmap?>(initialValue = null, photo.thumbUrl) {
        value = UnsplashCoverClient.loadThumbnailBitmap(photo.thumbUrl)
    }
    val placeholderColor = remember(photo.color) {
        parseHexColorOrDefault(photo.color, Color(0xFFE2E8F0))
    }
    val shape = RoundedCornerShape(
        topStart = 4.dp,
        bottomStart = 4.dp,
        topEnd = 10.dp,
        bottomEnd = 10.dp
    )

    Surface(
        shape = shape,
        border = BorderStroke(1.dp, LernspaceBorder),
        color = placeholderColor,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.75f)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (thumbBitmap != null) {
                Image(
                    bitmap = thumbBitmap!!,
                    contentDescription = photo.description.ifBlank { photo.photographerName },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                        )
                    )
                    .padding(horizontal = 6.dp, vertical = 5.dp)
            ) {
                Text(
                    text = photo.photographerName,
                    fontSize = 9.5.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isDownloading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

private fun parseHexColorOrDefault(hex: String?, fallback: Color): Color {
    if (hex.isNullOrBlank()) return fallback
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(fallback)
}
