package com.lernspace.app.ui.workspace.ai

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lernspace.app.core.ai.GeminiApiClient
import com.lernspace.app.core.audio.NoteAudioController
import com.lernspace.app.ui.theme.AccentBlue
import com.lernspace.app.ui.theme.LernspaceBorder
import com.lernspace.app.ui.theme.LernspaceSurfaceCard
import com.lernspace.app.ui.theme.LernspaceSurfaceLow
import com.lernspace.app.ui.theme.LernspaceTextPrimary
import com.lernspace.app.ui.theme.LernspaceTextSecondary
import kotlinx.coroutines.launch

@Composable
fun NoteTranscriptPanelContent(
    noteId: String,
    audioController: NoteAudioController?,
    onOpenAudioRecorder: () -> Unit,
    onInsertToNote: (String) -> Unit,
    onAskMimoAboutTranscript: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sessionData by remember(noteId) { mutableStateOf(NoteLearnSessionStore.load(context, noteId)) }
    var isTranscribing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val recordings = audioController?.recordings.orEmpty()
    val activeRec = audioController?.activeRecording
    val activeRecId = activeRec?.id ?: "legacy_$noteId"
    val hasAudio = audioController?.hasExistingRecording == true
    val isRecording = audioController?.recordingState?.isRecording == true
    val durationMs = audioController?.playbackState?.totalDurationMs ?: (activeRec?.durationMs ?: 0)
    val playbackPosMs = audioController?.playbackState?.currentPositionMs?.toLong() ?: -1L
    val isPlaying = audioController?.playbackState?.isPlaying == true

    val activeTranscript = sessionData.transcriptsByRecording[activeRecId]
        ?: if (activeRecId == "legacy_$noteId" && sessionData.transcriptSegments.isNotEmpty()) {
            RecordingTranscriptData(
                text = sessionData.transcriptText,
                segments = sessionData.transcriptSegments
            )
        } else {
            RecordingTranscriptData()
        }

    val segments = activeTranscript.segments
    val filteredSegments = remember(segments, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) segments
        else segments.filter { it.text.contains(q, ignoreCase = true) }
    }

    fun startTranscription() {
        val controller = audioController ?: return
        if (!controller.checkExistingAudio()) {
            errorMessage = "Rekaman audio belum tersedia."
            return
        }
        val targetRecId = controller.activeRecording?.id ?: "legacy_$noteId"
        isTranscribing = true
        errorMessage = null
        scope.launch {
            val result = GeminiApiClient.transcribeAudio(controller.audioFile)
            isTranscribing = false
            result.onSuccess { res ->
                val mapped = res.segments.map {
                    TranscriptSegmentData(startMs = it.startMs, endMs = it.endMs, text = it.text)
                }
                val latest = NoteLearnSessionStore.load(context, noteId)
                val updatedMap = latest.transcriptsByRecording.toMutableMap().apply {
                    put(targetRecId, RecordingTranscriptData(text = res.text, segments = mapped))
                }
                val updated = latest.copy(
                    transcriptText = res.text,
                    transcriptSegments = mapped,
                    transcriptsByRecording = updatedMap
                )
                NoteLearnSessionStore.save(context, updated)
                sessionData = updated
                if (mapped.isEmpty() && res.text.isBlank()) {
                    errorMessage = "Audio tidak mengandung ucapan yang terdeteksi."
                }
            }.onFailure { err ->
                errorMessage = err.message ?: "Gagal mentranskrip audio."
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LernspaceSurfaceCard)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Multi-Recording Selector Chips (when recordings exist)
        if (recordings.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                recordings.forEach { rec ->
                    val isSelected = rec.id == activeRec?.id
                    val hasTranscript = sessionData.transcriptsByRecording[rec.id]?.segments?.isNotEmpty() == true
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = if (isSelected) AccentBlue.copy(alpha = 0.12f) else LernspaceSurfaceLow,
                        border = BorderStroke(1.dp, if (isSelected) AccentBlue else LernspaceBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .clickable(enabled = !isRecording && !isTranscribing) {
                                errorMessage = null
                                audioController?.selectRecording(rec.id)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = rec.title,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) AccentBlue else LernspaceTextPrimary
                            )
                            if (hasTranscript) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(Color(0xFF10B981))
                                )
                            }
                        }
                    }
                }

                if (!isRecording) {
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = LernspaceSurfaceLow,
                        border = BorderStroke(1.dp, LernspaceBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .clickable { onOpenAudioRecorder() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Rekam Baru",
                                tint = AccentBlue,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Rekam Baru",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AccentBlue
                            )
                        }
                    }
                }
            }
        }

        // Header / Status Card
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = LernspaceSurfaceLow,
            border = BorderStroke(1.dp, LernspaceBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(AccentBlue.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Filled.GraphicEq else Icons.Filled.Mic,
                        contentDescription = null,
                        tint = AccentBlue,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            isRecording -> "Sedang Merekam..."
                            hasAudio -> "${activeRec?.title ?: "Rekaman"} · ${NoteAudioController.formatDuration(durationMs.toLong())}"
                            else -> "Belum Ada Rekaman"
                        },
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceTextPrimary
                    )
                    Text(
                        text = when {
                            isRecording -> "Selesaikan rekaman dulu untuk transkrip AI"
                            segments.isNotEmpty() -> "${segments.size} segmen transkrip tersimpan"
                            hasAudio -> "Tap Transkrip AI untuk ubah suara ke teks"
                            else -> "Rekam penjelasan kelas dari bar Audio"
                        },
                        fontSize = 11.sp,
                        color = LernspaceTextSecondary
                    )
                }

                if (hasAudio && !isRecording) {
                    Button(
                        onClick = { startTranscription() },
                        enabled = !isTranscribing,
                        shape = RoundedCornerShape(9.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentBlue,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        if (isTranscribing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        } else {
                            Icon(
                                imageVector = if (segments.isNotEmpty()) Icons.Filled.Refresh else Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (segments.isNotEmpty()) "Ulang" else "Transkrip",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else if (!isRecording) {
                    OutlinedButton(
                        onClick = onOpenAudioRecorder,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, LernspaceBorder),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = null,
                            tint = AccentBlue,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Rekam",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AccentBlue
                        )
                    }
                }
            }
        }

        if (errorMessage != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFFEF2F2),
                border = BorderStroke(1.dp, Color(0xFFFECACA)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = errorMessage!!,
                    fontSize = 11.5.sp,
                    color = Color(0xFFB91C1C),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        if (segments.isNotEmpty()) {
            // Search & Quick Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = LernspaceSurfaceLow,
                    border = BorderStroke(1.dp, LernspaceBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = LernspaceTextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Cari kata di transkrip...",
                                    fontSize = 11.5.sp,
                                    color = LernspaceTextSecondary
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontSize = 12.sp,
                                    color = LernspaceTextPrimary
                                ),
                                cursorBrush = SolidColor(AccentBlue),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                TranscriptActionChip(
                    icon = Icons.Filled.ContentCopy,
                    label = "Salin",
                    onClick = {
                        val full = activeTranscript.text.ifBlank {
                            segments.joinToString("\n") { "[${NoteAudioController.formatDuration(it.startMs)}] ${it.text}" }
                        }
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cb.setPrimaryClip(ClipData.newPlainText("Transcript", full))
                        Toast.makeText(context, "Transkrip disalin", Toast.LENGTH_SHORT).show()
                    }
                )
                TranscriptActionChip(
                    icon = Icons.Filled.NoteAdd,
                    label = "Sisipkan",
                    onClick = {
                        val header = activeRec?.title?.let { "### Transkrip $it\n" } ?: ""
                        val formatted = header + segments.joinToString("\n") {
                            "• **[${NoteAudioController.formatDuration(it.startMs)}]** ${it.text}"
                        }
                        onInsertToNote(formatted)
                        Toast.makeText(context, "Transkrip disisipkan ke catatan", Toast.LENGTH_SHORT).show()
                    }
                )
                TranscriptActionChip(
                    icon = Icons.Filled.AutoAwesome,
                    label = "Ringkas",
                    accent = true,
                    onClick = {
                        val full = activeTranscript.text.ifBlank {
                            segments.joinToString(" ") { it.text }
                        }
                        onAskMimoAboutTranscript(full)
                    }
                )
            }

            // Segments List
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(filteredSegments) { _, seg ->
                    val isCurrentSeg = isPlaying && playbackPosMs in seg.startMs..seg.endMs.coerceAtLeast(seg.startMs + 500L)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isCurrentSeg) AccentBlue.copy(alpha = 0.08f) else Color.White,
                        border = BorderStroke(
                            width = if (isCurrentSeg) 1.5.dp else 1.dp,
                            color = if (isCurrentSeg) AccentBlue else LernspaceBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = hasAudio) {
                                audioController?.seekAndPlay(seg.startMs.toInt())
                                onOpenAudioRecorder()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (isCurrentSeg) AccentBlue else AccentBlue.copy(alpha = 0.10f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        tint = if (isCurrentSeg) Color.White else AccentBlue,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = NoteAudioController.formatDuration(seg.startMs),
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCurrentSeg) Color.White else AccentBlue
                                    )
                                }
                            }

                            Text(
                                text = seg.text,
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp,
                                color = LernspaceTextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        } else if (!isTranscribing) {
            // Empty State
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = LernspaceTextSecondary.copy(alpha = 0.45f),
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = if (hasAudio) "Siap ditranskrip" else "Belum ada transkrip",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceTextPrimary
                    )
                    Text(
                        text = if (hasAudio) {
                            "Tekan tombol Transkrip di atas untuk mengubah rekaman audio menjadi teks lengkap dengan timestamp."
                        } else {
                            "Mulai rekam suara di catatan ini terlebih dahulu, lalu ubah menjadi transkrip otomatis."
                        },
                        fontSize = 11.5.sp,
                        color = LernspaceTextSecondary,
                        lineHeight = 16.sp
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = AccentBlue, modifier = Modifier.size(28.dp))
                    Text(
                        text = "Mentranskrip audio dengan Whisper AI...",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = LernspaceTextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun TranscriptActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (accent) AccentBlue.copy(alpha = 0.10f) else LernspaceSurfaceLow,
        border = BorderStroke(1.dp, if (accent) AccentBlue.copy(alpha = 0.30f) else LernspaceBorder),
        modifier = Modifier
            .height(34.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (accent) AccentBlue else LernspaceTextPrimary,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (accent) AccentBlue else LernspaceTextPrimary
            )
        }
    }
}
