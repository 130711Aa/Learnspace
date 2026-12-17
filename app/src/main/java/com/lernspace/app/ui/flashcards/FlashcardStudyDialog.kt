package com.lernspace.app.ui.flashcards

import android.net.Uri
import com.lernspace.app.data.local.AcademicDatabaseManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lernspace.app.R
import com.lernspace.app.core.ai.GeminiApiClient
import com.lernspace.app.core.ai.GeneratedFlashcard
import com.lernspace.app.core.ai.HandwrittenNoteRecognizer
import com.lernspace.app.core.ai.HybridStudyAiRouter
import com.lernspace.app.core.document.DocumentTextExtractor
import com.lernspace.app.core.document.ExtractedDocumentResult
import com.lernspace.app.data.local.NoteStorageManager
import com.lernspace.app.ui.workspace.model.NoteCanvasType
import com.lernspace.app.data.repository.*
import com.lernspace.app.ui.learning.SubjectUi
import com.lernspace.app.ui.learning.TopicUi
import com.lernspace.app.ui.theme.*
import com.lernspace.app.ui.workspace.components.MarkdownLatexContent
import com.lernspace.app.ui.workspace.model.NoteUiModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.UUID


@Composable
internal fun FlashcardStudyDialog(
    deck: FlashcardDeckUi,
    initialCards: List<FlashcardUi>,
    onReviewCard: (String, FlashcardRating) -> Unit,
    onDismiss: () -> Unit
) {
    val queue = remember { mutableStateListOf<FlashcardUi>().apply { addAll(initialCards) } }
    var currentIndex by remember { mutableIntStateOf(0) }
    var isFlipped by remember { mutableStateOf(false) }
    var showHint by remember { mutableStateOf(false) }
    var goodCount by remember { mutableIntStateOf(0) }
    var againCount by remember { mutableIntStateOf(0) }

    val density = LocalDensity.current.density
    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "flashcard_flip"
    )

    val isFinished = currentIndex >= queue.size
    val currentCard = if (!isFinished) queue[currentIndex] else null

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val isCompact = maxWidth < 600.dp
            Surface(
                modifier = if (isCompact) {
                    Modifier
                        .fillMaxWidth(0.95f)
                        .fillMaxHeight(0.92f)
                } else {
                    Modifier
                        .fillMaxWidth(0.76f)
                        .fillMaxHeight(0.84f)
                },
                shape = RoundedCornerShape(if (isCompact) 20.dp else 24.dp),
                color = LernspaceSurface,
                border = BorderStroke(1.dp, LernspaceBorder),
                shadowElevation = 12.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(if (isCompact) 16.dp else 28.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                // Header & Progress
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = deck.title,
                                style = if (isCompact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = LernspaceDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isFinished) "Sesi Selesai" else "Kartu ${currentIndex + 1} dari ${queue.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = LernspaceTextSecondary
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = LernspaceDark)
                        }
                    }

                    LinearProgressIndicator(
                        progress = {
                            if (queue.isEmpty()) 1f
                            else (currentIndex.toFloat() / queue.size.toFloat()).coerceIn(0f, 1f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = LernspaceDark,
                        trackColor = LernspaceBorder
                    )
                }

                // Center Card or Completion View
                if (isFinished) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = LernspaceSurfaceLow,
                            border = BorderStroke(1.dp, LernspaceBorder),
                            modifier = Modifier.size(72.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.CheckCircle, null, tint = LernspaceDark, modifier = Modifier.size(40.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Review Sesi Selesai!",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceDark
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "$goodCount kartu diingat dengan baik • $againCount perlu diulang",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LernspaceTextSecondary
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(
                                onClick = {
                                    queue.clear()
                                    queue.addAll(initialCards)
                                    currentIndex = 0
                                    isFlipped = false
                                    showHint = false
                                    goodCount = 0
                                    againCount = 0
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ulangi Sesi")
                            }
                            Button(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark)
                            ) {
                                Text("Kembali ke Deck")
                            }
                        }
                    }
                } else if (currentCard != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(vertical = if (isCompact) 12.dp else 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(if (isCompact) 16.dp else 20.dp),
                            color = LernspaceSurfaceCard,
                            border = BorderStroke(
                                1.5.dp,
                                if (rotation > 90f) LernspaceDark.copy(alpha = 0.45f) else LernspaceBorder
                            ),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    rotationY = rotation
                                    cameraDistance = 14f * density
                                }
                                .clickable { isFlipped = !isFlipped }
                        ) {
                            if (rotation <= 90f) {
                                // Front Side
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(if (isCompact) 18.dp else 32.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = LernspaceSurfaceLow
                                    ) {
                                        Text(
                                            text = "PERTANYAAN",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = LernspaceTextSecondary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                            .verticalScroll(rememberScrollState())
                                            .padding(vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        MarkdownLatexContent(
                                            markdown = currentCard.front,
                                            baseFontSize = if (isCompact) 16.sp else 18.sp,
                                            textColor = LernspaceDark,
                                            accentColor = LernspaceDark,
                                            defaultBold = true,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        if (currentCard.hint.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(10.dp))
                                            if (showHint) {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = LernspaceSurfaceLow,
                                                    border = BorderStroke(1.dp, LernspaceBorder)
                                                ) {
                                                    Text(
                                                        text = "Hint: ${currentCard.hint}",
                                                        fontSize = 13.sp,
                                                        color = LernspaceTextPrimary,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                    )
                                                }
                                            } else {
                                                TextButton(onClick = { showHint = true }) {
                                                    Icon(Icons.Filled.Lightbulb, null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Tampilkan Hint")
                                                }
                                            }
                                        }
                                    }

                                    Text(
                                        text = "Ketuk kartu untuk melihat jawaban",
                                        fontSize = 12.sp,
                                        color = LernspaceTextSecondary
                                    )
                                }
                            } else {
                                // Back Side (counter-mirrored so text reads normally)
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { rotationY = 180f }
                                        .padding(if (isCompact) 18.dp else 32.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = LernspaceDark
                                    ) {
                                        Text(
                                            text = "JAWABAN",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = LernspaceSurfaceCard,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                            .verticalScroll(rememberScrollState())
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        MarkdownLatexContent(
                                            markdown = currentCard.back,
                                            baseFontSize = if (isCompact) 15.5.sp else 17.sp,
                                            textColor = LernspaceDark,
                                            accentColor = LernspaceDark,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }

                                    Text(
                                        text = "Apakah kamu mengingatnya?",
                                        fontSize = 12.sp,
                                        color = LernspaceTextSecondary
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Action Controls
                    if (!isFlipped) {
                        Button(
                            onClick = { isFlipped = true },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Lihat Jawaban", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    } else {
                        data class RatingOption(
                            val rating: FlashcardRating,
                            val label: String,
                            val icon: androidx.compose.ui.graphics.vector.ImageVector,
                            val tint: Color
                        )
                        val ratings = listOf(
                            RatingOption(FlashcardRating.AGAIN, "Again", Icons.Filled.Refresh, LernspaceTextSecondary),
                            RatingOption(FlashcardRating.HARD, "Hard", Icons.Filled.QuestionMark, LernspaceTextPrimary),
                            RatingOption(FlashcardRating.GOOD, "Good", Icons.Filled.Check, LernspaceDark),
                            RatingOption(FlashcardRating.EASY, "Easy", Icons.Filled.DoneAll, LernspaceDark)
                        )

                        @Composable
                        fun RowScope.RatingTile(opt: RatingOption) {
                            val intervalText = previewIntervalLabel(currentCard, opt.rating)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = LernspaceSurfaceCard,
                                border = BorderStroke(1.dp, LernspaceBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onReviewCard(currentCard.id, opt.rating)
                                        if (opt.rating == FlashcardRating.AGAIN) {
                                            againCount++
                                        } else {
                                            goodCount++
                                        }
                                        isFlipped = false
                                        showHint = false
                                        currentIndex++
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = opt.icon,
                                            contentDescription = null,
                                            tint = opt.tint,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = opt.label,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = LernspaceTextPrimary,
                                            maxLines = 1
                                        )
                                    }
                                    Text(
                                        text = intervalText,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = LernspaceTextSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        if (isCompact) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    RatingTile(ratings[0])
                                    RatingTile(ratings[1])
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    RatingTile(ratings[2])
                                    RatingTile(ratings[3])
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ratings.forEach { opt -> RatingTile(opt) }
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

