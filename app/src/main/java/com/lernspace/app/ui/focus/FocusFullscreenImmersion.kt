package com.lernspace.app.ui.focus

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.lernspace.app.data.repository.AcademicWorkspaceState
import com.lernspace.app.data.repository.FocusSessionPhase
import com.lernspace.app.data.repository.FocusTimerPreset
import com.lernspace.app.ui.theme.*
import java.util.Locale

@Composable
fun FocusFullscreenImmersion(
    onMinimize: () -> Unit,
    onFinishEarly: () -> Unit,
    modifier: Modifier = Modifier
) {
    val phase = AcademicWorkspaceState.focusPhase
    val isRunning = AcademicWorkspaceState.isFocusTimerRunning
    val remainingSeconds = AcademicWorkspaceState.focusTimeRemainingSeconds
    val elapsedSeconds = AcademicWorkspaceState.focusTimeElapsedSeconds
    val preset = AcademicWorkspaceState.focusPreset
    val subject = AcademicWorkspaceState.focusSelectedSubject
    val topic = AcademicWorkspaceState.focusSelectedTopic

    val isBreak = phase == FocusSessionPhase.BREAK

    val totalSeconds = if (isBreak) {
        preset.breakMinutes * 60
    } else {
        preset.focusMinutes * 60
    }

    val progress = if (preset == FocusTimerPreset.STOPWATCH || totalSeconds == 0) {
        1f
    } else {
        (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    }

    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 500),
        label = "FocusProgress"
    )

    val displayMinutes = if (preset == FocusTimerPreset.STOPWATCH) elapsedSeconds / 60 else remainingSeconds / 60
    val displaySeconds = if (preset == FocusTimerPreset.STOPWATCH) elapsedSeconds % 60 else remainingSeconds % 60
    val timeFormatted = String.format(Locale.US, "%02d:%02d", displayMinutes, displaySeconds)

    val ringColor = if (isBreak) AccentTeal else (subject?.color ?: AccentBlue)
    val trackColor = LernspaceBorder

    // True immersive fullscreen: hide status bar (clock, battery) & nav bar while in Focus Session
    val view = LocalView.current
    DisposableEffect(view) {
        var ctx: Context = view.context
        while (ctx is ContextWrapper && ctx !is Activity) {
            ctx = ctx.baseContext
        }
        val window = (ctx as? Activity)?.window
        val controller = if (window != null) WindowCompat.getInsetsController(window, view) else null
        controller?.apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(LernspaceSurface)
    ) {
        val ringSizeDp = (minOf(maxWidth, maxHeight) * 0.68f).coerceIn(220.dp, 310.dp)
        // ── Top Navigation Bar (Right-aligned clean actions only) ────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = LernspaceSurfaceCard,
                    border = BorderStroke(1.dp, LernspaceBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onMinimize)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.OpenInNew,
                            contentDescription = "Minimize",
                            tint = LernspaceTextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Minimize",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceTextPrimary
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AccentRedContainer,
                    border = BorderStroke(1.dp, AccentRed.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onFinishEarly)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Stop,
                            contentDescription = "Akhiri",
                            tint = AccentRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Selesai",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentRed
                        )
                    }
                }
            }
        }

        // ── Center Content: Subject Pill + Clean Timer Ring ──────────────────
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            if (subject != null || topic != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = LernspaceSurfaceCard,
                    border = BorderStroke(1.dp, LernspaceBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (subject != null) {
                            Text(
                                text = subject.name,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = ringColor
                            )
                        }
                        if (subject != null && topic != null) {
                            Text(
                                text = "•",
                                fontSize = 13.sp,
                                color = LernspaceTextSecondary
                            )
                        }
                        if (topic != null) {
                            Text(
                                text = topic.title,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LernspaceTextPrimary
                            )
                        }
                    }
                }
            }

            // Clean Circular Countdown Progress Ring (scales cleanly on Mobile & Tablet)
            Box(
                modifier = Modifier.size(ringSizeDp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeW = 14.dp.toPx()
                    val diameter = size.minDimension - strokeW
                    val topLeft = Offset(strokeW / 2f, strokeW / 2f)
                    val arcSize = Size(diameter, diameter)

                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )

                    val sweep = if (preset == FocusTimerPreset.STOPWATCH) 360f else (animatedProgress * 360f)
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = timeFormatted,
                        style = TextStyle(
                            fontFamily = LernspaceRoundedFontFamily,
                            fontSize = 74.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = LernspaceTextPrimary,
                            fontFeatureSettings = "tnum"
                        )
                    )
                    Text(
                        text = if (isBreak) "Istirahat" else preset.title,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LernspaceTextSecondary
                    )
                }
            }
        }

        // ── Bottom Control Deck ──────────────────────────────────────────────
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    if (isRunning) {
                        AcademicWorkspaceState.pauseFocusTimer()
                    } else {
                        AcademicWorkspaceState.resumeFocusTimer()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRunning) LernspaceDark else ringColor,
                    contentColor = LernspaceSurfaceCard
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp)
            ) {
                Icon(
                    imageVector = if (isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isRunning) "Jeda" else "Lanjut",
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isRunning) "Jeda" else "Lanjutkan",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedButton(
                onClick = {
                    if (!isBreak) {
                        AcademicWorkspaceState.focusPhase = FocusSessionPhase.BREAK
                        AcademicWorkspaceState.focusTimeRemainingSeconds = preset.breakMinutes * 60
                    } else {
                        AcademicWorkspaceState.focusPhase = FocusSessionPhase.FOCUS
                        AcademicWorkspaceState.focusTimeRemainingSeconds = preset.focusMinutes * 60
                    }
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, LernspaceBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = LernspaceSurfaceCard,
                    contentColor = LernspaceTextPrimary
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.SkipNext,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isBreak) "Lewati Istirahat" else "Istirahat",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

