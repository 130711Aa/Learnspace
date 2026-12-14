package com.lernspace.app.ui.workspace.components

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.lernspace.app.core.audio.AudioRecordingItem
import com.lernspace.app.core.audio.NoteAudioController
import com.lernspace.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ln

private val AudioAccentPink = Color(0xFFEC4899)

/**
 * Cardless inline audio player bar rendered directly inside the expanded top bar.
 * Matches the sleek Notability-style pill scrubber with speed control and custom recording picker.
 */
@Composable
fun InlineAudioPlayerStrip(
    audioController: NoteAudioController,
    onStartNewRecording: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val playState = audioController.playbackState
    val recordings = audioController.recordings
    val activeRecording = audioController.activeRecording
    val totalMs = playState.totalDurationMs.coerceAtLeast(1)
    val speedLabel = remember(audioController.playbackSpeed) {
        val s = audioController.playbackSpeed
        if (s == 1.0f || s == 2.0f) "${s.toInt()}.0X" else "${s}X"
    }
    var showRecordingPicker by remember(audioController) { mutableStateOf(false) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color(0xFF0F172A).copy(alpha = 0.055f))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Subtle Close [×] Circle
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .border(1.dp, Color(0xFFCBD5E1), CircleShape)
                    .clickable {
                        audioController.pausePlayback()
                        onClose()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Tutup Pemutar Audio",
                    tint = Color(0xFF94A3B8),
                    modifier = Modifier.size(13.dp)
                )
            }

            // 2. Play / Pause Icon Button
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable { audioController.togglePlayback() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (playState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (playState.isPlaying) "Jeda" else "Putar",
                    tint = Color(0xFF334155),
                    modifier = Modifier.size(20.dp)
                )
            }

            // 3. Sleek Slim Pink Scrubber
            var scrubberWidthPx by remember { mutableFloatStateOf(1f) }
            val progress = (playState.currentPositionMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .widthIn(min = 140.dp, max = 240.dp)
                    .height(24.dp)
                    .onSizeChanged { scrubberWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                    .pointerInput(audioController, totalMs) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / scrubberWidthPx).coerceIn(0f, 1f)
                            audioController.seekTo((frac * totalMs).toInt())
                        }
                    }
                    .pointerInput(audioController, totalMs) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val frac = (change.position.x / scrubberWidthPx).coerceIn(0f, 1f)
                            audioController.seekTo((frac * totalMs).toInt())
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxWidth().height(16.dp)) {
                    val trackH = 3.5.dp.toPx()
                    val cy = size.height * 0.5f
                    val trackTop = cy - trackH * 0.5f
                    val thumbR = 6.dp.toPx()
                    val usableW = (size.width - thumbR * 2f).coerceAtLeast(1f)
                    val thumbCx = thumbR + usableW * progress

                    drawRoundRect(
                        color = Color(0xFFCBD5E1).copy(alpha = 0.7f),
                        topLeft = Offset(thumbR, trackTop),
                        size = Size(usableW, trackH),
                        cornerRadius = CornerRadius(trackH, trackH)
                    )
                    if (thumbCx > thumbR) {
                        drawRoundRect(
                            color = AudioAccentPink,
                            topLeft = Offset(thumbR, trackTop),
                            size = Size(thumbCx - thumbR, trackH),
                            cornerRadius = CornerRadius(trackH, trackH)
                        )
                    }
                    drawCircle(
                        color = Color(0x22000000),
                        radius = thumbR + 1.dp.toPx(),
                        center = Offset(thumbCx, cy + 0.5.dp.toPx())
                    )
                    drawCircle(
                        color = Color.White,
                        radius = thumbR,
                        center = Offset(thumbCx, cy)
                    )
                }
            }

            // 4. Elapsed / Total Time
            val timeText = if (playState.isPlaying || playState.currentPositionMs > 0) {
                NoteAudioController.formatDuration(playState.currentPositionMs.toLong())
            } else {
                NoteAudioController.formatDuration(playState.totalDurationMs.toLong())
            }
            Text(
                text = timeText,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF64748B)
            )

            // 5. Playback Speed Chip
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { audioController.cyclePlaybackSpeed() }
                    .padding(horizontal = 5.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = speedLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF475569)
                )
            }

            // 6. More / Recordings Picker Trigger (Custom Styled Dropdown)
            Box {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (showRecordingPicker) Color(0xFFE2E8F0) else Color.Transparent)
                        .clickable { showRecordingPicker = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreHoriz,
                        contentDescription = "Pilih & Kelola Rekaman",
                        tint = Color(0xFF475569),
                        modifier = Modifier.size(18.dp)
                    )
                }

                StyledRecordingPickerDropdown(
                    expanded = showRecordingPicker,
                    recordings = recordings,
                    activeRecordingId = activeRecording?.id,
                    onDismiss = { showRecordingPicker = false },
                    onSelectRecording = { recId ->
                        showRecordingPicker = false
                        audioController.selectRecording(recId)
                    },
                    onDeleteRecording = { recId ->
                        audioController.deleteRecording(recId)
                        if (audioController.recordings.isEmpty()) {
                            showRecordingPicker = false
                            onClose()
                        }
                    },
                    onStartNewRecording = {
                        showRecordingPicker = false
                        onStartNewRecording()
                    }
                )
            }
        }
    }
}

@Composable
private fun StyledRecordingPickerDropdown(
    expanded: Boolean,
    recordings: List<AudioRecordingItem>,
    activeRecordingId: String?,
    onDismiss: () -> Unit,
    onSelectRecording: (String) -> Unit,
    onDeleteRecording: (String) -> Unit,
    onStartNewRecording: () -> Unit
) {
    val dateFmt = remember { SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault()) }

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(16.dp),
        containerColor = Color.White,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Column(
            modifier = Modifier
                .width(292.dp)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Rekaman Suara",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFFF1F5F9)
                    ) {
                        Text(
                            text = "${recordings.size}",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF475569),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFF1F5F9),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onStartNewRecording)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Rekam Baru",
                            tint = Color(0xFF0F172A),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Rekam Baru",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF0F172A)
                        )
                    }
                }
            }

            HorizontalDivider(color = Color(0xFFF1F5F9))

            recordings.forEach { rec ->
                val isSel = rec.id == activeRecordingId
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSel) Color(0xFFF8FAFC) else Color.Transparent,
                    border = if (isSel) BorderStroke(1.dp, Color(0xFFE2E8F0)) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectRecording(rec.id) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSel) AudioAccentPink.copy(alpha = 0.12f)
                                    else Color(0xFFF1F5F9)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isSel) Icons.Filled.GraphicEq else Icons.Filled.MicNone,
                                contentDescription = null,
                                tint = if (isSel) AudioAccentPink else Color(0xFF64748B),
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rec.title,
                                fontSize = 12.5.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSel) Color(0xFF0F172A) else Color(0xFF334155),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${NoteAudioController.formatDuration(rec.durationMs.toLong())} · ${dateFmt.format(Date(rec.createdAtMs))}",
                                fontSize = 10.5.sp,
                                color = Color(0xFF64748B),
                                maxLines = 1
                            )
                        }

                        if (isSel) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Aktif",
                                tint = AudioAccentPink,
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .clickable { onDeleteRecording(rec.id) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Hapus Rekaman",
                                tint = Color(0xFF94A3B8),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact, elegant Audio Lecture Recording & Player Bar.
 * Appears below the topbar when recording or playing audio lectures.
 */
@Composable
fun AudioLectureBar(
    audioController: NoteAudioController,
    isAudioSyncTapMode: Boolean = false,
    onToggleAudioSyncTapMode: () -> Unit = {},
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val recState = audioController.recordingState
    val playState = audioController.playbackState
    val hasAudio = audioController.hasExistingRecording
    val recordings = audioController.recordings
    val activeRecording = audioController.activeRecording
    var showRecordingPicker by remember(audioController) { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            val started = audioController.startRecording()
            if (!started) {
                Toast.makeText(context, "Gagal memulai perekaman audio", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Izin mikrofon diperlukan untuk merekam suara pelajaran", Toast.LENGTH_SHORT).show()
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.82f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_pulse"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = LernspaceSurfaceCard,
        border = BorderStroke(1.dp, LernspaceBorder),
        shadowElevation = 4.dp,
        modifier = modifier.wrapContentSize()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.DragIndicator,
                contentDescription = "Geser Audio Bar",
                tint = LernspaceTextSecondary.copy(alpha = 0.7f),
                modifier = Modifier.size(16.dp)
            )
            when {
                // ── RECORDING IN PROGRESS ──
                recState.isRecording -> {
                    // Breathing red / amber indicator dot
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .graphicsLayer {
                                if (!recState.isPaused) {
                                    scaleX = pulseScale
                                    scaleY = pulseScale
                                }
                            }
                            .clip(CircleShape)
                            .background(if (recState.isPaused) AccentAmber else AccentRed)
                    )

                    // Dynamic multi-bar scrolling audio waveform
                    LiveWaveformVisualizer(
                        amplitude = recState.amplitude,
                        isPaused = recState.isPaused
                    )

                    // Elapsed Time
                    Text(
                        text = NoteAudioController.formatDuration(recState.elapsedMs),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark
                    )

                    // Pause / Resume Recording (clear pill button)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (recState.isPaused) AccentAmber.copy(alpha = 0.16f) else LernspaceSurfaceLow,
                        border = BorderStroke(1.dp, if (recState.isPaused) AccentAmber else LernspaceBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                if (recState.isPaused) {
                                    audioController.resumeRecording()
                                } else {
                                    audioController.pauseRecording()
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (recState.isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                contentDescription = if (recState.isPaused) "Lanjutkan" else "Jeda",
                                tint = if (recState.isPaused) AccentAmber else LernspaceDark,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (recState.isPaused) "Lanjut" else "Jeda",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (recState.isPaused) AccentAmber else LernspaceDark
                            )
                        }
                    }

                    // Stop & Save Recording
                    Surface(
                        shape = CircleShape,
                        color = AccentRed.copy(alpha = 0.15f),
                        modifier = Modifier
                            .size(32.dp)
                            .clickable { audioController.stopRecording() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = "Simpan Rekaman",
                                tint = AccentRed,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // ── PLAYBACK READY / PLAYING ──
                hasAudio -> {
                    // Recording Picker (when >= 1 recording)
                    if (recordings.isNotEmpty()) {
                        Box {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = LernspaceSurfaceLow,
                                border = BorderStroke(1.dp, LernspaceBorder),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showRecordingPicker = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = activeRecording?.title ?: "Rekaman",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = LernspaceDark
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.ArrowDropDown,
                                        contentDescription = "Pilih Rekaman",
                                        tint = LernspaceTextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            StyledRecordingPickerDropdown(
                                expanded = showRecordingPicker,
                                recordings = recordings,
                                activeRecordingId = activeRecording?.id,
                                onDismiss = { showRecordingPicker = false },
                                onSelectRecording = { recId ->
                                    showRecordingPicker = false
                                    audioController.selectRecording(recId)
                                },
                                onDeleteRecording = { recId ->
                                    audioController.deleteRecording(recId)
                                    if (audioController.recordings.isEmpty()) {
                                        showRecordingPicker = false
                                        onClose()
                                    }
                                },
                                onStartNewRecording = {
                                    showRecordingPicker = false
                                    val hasMicPermission = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasMicPermission) {
                                        audioController.startNewRecording()
                                    } else {
                                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            )
                        }
                    }

                    // Play / Pause Button
                    Surface(
                        shape = CircleShape,
                        color = AccentBlue.copy(alpha = 0.15f),
                        modifier = Modifier
                            .size(34.dp)
                            .clickable { audioController.togglePlayback() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (playState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (playState.isPlaying) "Jeda" else "Putar Rekaman",
                                tint = AccentBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Playback Progress & Durations
                    Column(
                        modifier = Modifier.widthIn(min = 120.dp, max = 220.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Slider(
                            value = playState.currentPositionMs.toFloat(),
                            onValueChange = { audioController.seekTo(it.toInt()) },
                            valueRange = 0f..(playState.totalDurationMs.toFloat().coerceAtLeast(1f)),
                            colors = SliderDefaults.colors(
                                thumbColor = AccentBlue,
                                activeTrackColor = AccentBlue,
                                inactiveTrackColor = LernspaceBorder
                            ),
                            modifier = Modifier.fillMaxWidth().height(18.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = NoteAudioController.formatDuration(playState.currentPositionMs.toLong()),
                                fontSize = 10.sp,
                                color = LernspaceTextSecondary
                            )
                            Text(
                                text = NoteAudioController.formatDuration(playState.totalDurationMs.toLong()),
                                fontSize = 10.sp,
                                color = LernspaceTextSecondary
                            )
                        }
                    }

                    // Ink Sync (Tap stroke to jump audio playback to exact timestamp)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isAudioSyncTapMode) AccentBlue else LernspaceSurfaceLow,
                        border = BorderStroke(1.dp, if (isAudioSyncTapMode) AccentBlue else LernspaceBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onToggleAudioSyncTapMode)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.TouchApp,
                                contentDescription = "Ink Sync",
                                tint = if (isAudioSyncTapMode) Color.White else AccentBlue,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Ink Sync",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isAudioSyncTapMode) Color.White else LernspaceDark
                            )
                        }
                    }

                    // Record New Audio Clip (keeps previous recordings)
                    Surface(
                        shape = CircleShape,
                        color = AccentRed.copy(alpha = 0.12f),
                        modifier = Modifier
                            .size(32.dp)
                            .clickable {
                                val hasMicPermission = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasMicPermission) {
                                    if (!audioController.startNewRecording()) {
                                        Toast.makeText(context, "Gagal memulai perekaman baru", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = "Rekam Baru",
                                tint = AccentRed,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    // Delete active recording
                    Surface(
                        shape = CircleShape,
                        color = LernspaceSurfaceLow,
                        modifier = Modifier
                            .size(32.dp)
                            .clickable {
                                audioController.deleteRecording()
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Hapus Rekaman",
                                tint = AccentRed,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    // Close Bar
                    Surface(
                        shape = CircleShape,
                        color = LernspaceSurfaceLow,
                        modifier = Modifier
                            .size(32.dp)
                            .clickable {
                                audioController.stopPlayback()
                                onClose()
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Tutup Player",
                                tint = LernspaceTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // ── READY TO RECORD (Fresh) ──
                else -> {
                    Text(
                        text = "Rekam Suara Pelajaran",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = LernspaceDark
                    )

                    Surface(
                        shape = CircleShape,
                        color = AccentRed,
                        modifier = Modifier
                            .size(32.dp)
                            .clickable {
                                val hasMicPermission = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED

                                if (hasMicPermission) {
                                    val started = audioController.startRecording()
                                    if (!started) {
                                        Toast.makeText(context, "Gagal memulai perekaman audio", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.FiberManualRecord,
                                contentDescription = "Mulai Merekam",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = LernspaceSurfaceLow,
                        modifier = Modifier
                            .size(32.dp)
                            .clickable(onClick = onClose)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Batal",
                                tint = LernspaceTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Modern, organic audio waveform visualizer.
 * Renders a rolling sequence of soundwave bars driven by logarithmic loudness.
 */
@Composable
private fun LiveWaveformVisualizer(
    amplitude: Int,
    isPaused: Boolean,
    modifier: Modifier = Modifier
) {
    val barCount = 14
    val history = remember {
        mutableStateListOf<Float>().apply {
            repeat(barCount) { add(0.12f) }
        }
    }

    val currentAmplitude by rememberUpdatedState(amplitude)
    val currentIsPaused by rememberUpdatedState(isPaused)

    // Continuous 50ms (20 FPS) animation loop: runs continuously so bars ALWAYS scroll smoothly
    LaunchedEffect(Unit) {
        var smoothedPeak = 0.12f
        while (isActive) {
            delay(50L) // 20 updates per second

            if (currentIsPaused) {
                smoothedPeak = maxOf(0.08f, smoothedPeak * 0.80f)
                if (history.size >= barCount) {
                    history.removeAt(0)
                }
                history.add(0.08f)
            } else {
                val amp = currentAmplitude.coerceAtLeast(0)
                // Logarithmic conversion: ln(1 + amp) / ln(1 + 32767)
                // Maps 0..32767 to 0.0..1.0 with high sensitivity for normal human speech (800 - 8000)
                val rawNorm = (ln(1.0 + amp) / ln(1.0 + 32767.0)).toFloat()
                val targetLoudness = (rawNorm * 1.50f).coerceIn(0.12f, 1.0f)

                // Instant attack (spikes up immediately on syllable), smooth exponential decay
                smoothedPeak = if (targetLoudness > smoothedPeak) {
                    targetLoudness
                } else {
                    maxOf(0.12f, smoothedPeak * 0.74f)
                }

                // Add subtle organic micro-frequency flutter (±10%) so bars ripple like a real audio wave
                val flutter = 0.90f + (kotlin.random.Random.nextFloat() * 0.20f)
                val finalSample = (smoothedPeak * flutter).coerceIn(0.12f, 1.0f)

                if (history.size >= barCount) {
                    history.removeAt(0)
                }
                history.add(finalSample)
            }
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        modifier = modifier
            .width(68.dp)
            .height(20.dp)
    ) {
        history.forEachIndexed { index, targetHeightFraction ->
            val animatedHeight by animateFloatAsState(
                targetValue = targetHeightFraction,
                animationSpec = spring(
                    dampingRatio = 0.70f,
                    stiffness = 700f
                ),
                label = "bar_$index"
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(animatedHeight.coerceIn(0.10f, 1f))
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(if (isPaused) AccentAmber else AccentRed)
            )
        }
    }
}
