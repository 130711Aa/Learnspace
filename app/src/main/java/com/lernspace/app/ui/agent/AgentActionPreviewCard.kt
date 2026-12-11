package com.lernspace.app.ui.agent

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lernspace.app.R
import com.lernspace.app.core.ai.agent.AgentActionStatus
import com.lernspace.app.core.ai.agent.PendingAgentAction
import com.lernspace.app.ui.theme.AccentBlue
import com.lernspace.app.ui.theme.LernspaceBorder
import com.lernspace.app.ui.theme.LernspaceSurfaceLow
import com.lernspace.app.ui.theme.LernspaceTextPrimary
import com.lernspace.app.ui.theme.LernspaceTextSecondary

@Composable
fun AgentActionPreviewCard(
    action: PendingAgentAction,
    isApplying: Boolean = false,
    onApprove: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val iconRes: Int? = when (action.toolName) {
        "schedule_study_session", "compose_study_plan", "reschedule_study_session", "delete_schedule_items" -> R.drawable.ic_fn_planner
        "launch_quiz" -> R.drawable.ic_fn_quiz
        "create_doc_note", "update_doc_note" -> R.drawable.ic_fn_document
        "organize_note", "open_note", "insert_to_active_note" -> R.drawable.ic_fn_note
        "update_topic_status" -> R.drawable.ic_fn_learning
        else -> null
    }
    val icon = when (action.toolName) {
        "create_task", "update_task", "complete_task", "delete_task" -> Icons.Filled.TaskAlt
        "save_flashcards", "launch_flashcard_review" -> Icons.Filled.Style
        "start_focus_session" -> Icons.Filled.Timer
        else -> Icons.Filled.AutoStories
    }

    val borderColor = when (action.status) {
        AgentActionStatus.APPLIED -> Color(0xFF10B981).copy(alpha = 0.45f)
        AgentActionStatus.FAILED -> Color(0xFFEF4444).copy(alpha = 0.45f)
        AgentActionStatus.CANCELLED -> LernspaceBorder
        AgentActionStatus.PENDING -> AccentBlue.copy(alpha = 0.35f)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = when (action.status) {
            AgentActionStatus.APPLIED -> Color(0xFFECFDF5).copy(alpha = 0.65f)
            AgentActionStatus.FAILED -> Color(0xFFFEF2F2)
            AgentActionStatus.CANCELLED -> LernspaceSurfaceLow
            AgentActionStatus.PENDING -> Color(0xFFF8FAFC)
        },
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = when (action.status) {
                        AgentActionStatus.APPLIED -> Color(0xFF10B981).copy(alpha = 0.14f)
                        AgentActionStatus.FAILED -> Color(0xFFEF4444).copy(alpha = 0.14f)
                        else -> AccentBlue.copy(alpha = 0.12f)
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (iconRes != null) {
                            Icon(
                                painter = painterResource(iconRes),
                                contentDescription = null,
                                tint = when (action.status) {
                                    AgentActionStatus.APPLIED -> Color(0xFF059669)
                                    AgentActionStatus.FAILED -> Color(0xFFDC2626)
                                    else -> AccentBlue
                                },
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = when (action.status) {
                                    AgentActionStatus.APPLIED -> Color(0xFF059669)
                                    AgentActionStatus.FAILED -> Color(0xFFDC2626)
                                    else -> AccentBlue
                                },
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = action.title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceTextPrimary
                    )
                    if (action.summary.isNotBlank()) {
                        Text(
                            text = action.summary,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = LernspaceTextSecondary
                        )
                    }
                }
            }

            when (action.status) {
                AgentActionStatus.PENDING -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onCancel,
                            enabled = !isApplying,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, LernspaceBorder),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = null,
                                tint = LernspaceTextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Batal",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LernspaceTextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onApprove,
                            enabled = !isApplying,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentBlue,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            if (isApplying) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            } else {
                                Text(
                                    text = "Terapkan",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                AgentActionStatus.APPLIED -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF059669),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = action.resultMessage.ifBlank { "Berhasil diterapkan" },
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF047857)
                        )
                    }
                }

                AgentActionStatus.CANCELLED -> {
                    Text(
                        text = "Dibatalkan",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = LernspaceTextSecondary
                    )
                }

                AgentActionStatus.FAILED -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = Color(0xFFDC2626),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = action.resultMessage.ifBlank { "Gagal dijalankan" },
                                fontSize = 11.5.sp,
                                color = Color(0xFFB91C1C)
                            )
                        }
                        TextButton(onClick = onApprove, contentPadding = PaddingValues(horizontal = 8.dp)) {
                            Text("Coba Lagi", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
