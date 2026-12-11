package com.lernspace.app.core.ai.agent

import java.util.UUID

enum class MimoAutonomyMode(
    val label: String,
    val shortLabel: String,
    val description: String
) {
    ALWAYS_ASK(
        label = "Always Ask",
        shortLabel = "Always Ask",
        description = "Semua aksi (jadwal, tugas, flashcard, fokus, dokumen) minta persetujuan dulu."
    ),
    REVIEW_FOR_ME(
        label = "Review for Me",
        shortLabel = "Review",
        description = "Navigasi & baca data otomatis; perubahan jadwal, tugas, & catatan minta review."
    ),
    SKIP_ALL_APPROVALS(
        label = "Skip All Approvals",
        shortLabel = "Auto",
        description = "Mimo langsung mengeksekusi semua aksi secara otonom tanpa menunggu konfirmasi."
    )
}

enum class AgentActionStatus {
    PENDING,
    APPLIED,
    CANCELLED,
    FAILED
}

data class PendingAgentAction(
    val id: String = UUID.randomUUID().toString(),
    val toolName: String,
    val title: String,
    val summary: String,
    val argsJson: String,
    val isNavigationOnly: Boolean = false,
    val status: AgentActionStatus = AgentActionStatus.PENDING,
    val resultMessage: String = ""
)

data class MimoAgentMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: String, // "user" | "model"
    val content: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val usedTools: List<String> = emptyList(),
    val actions: List<PendingAgentAction> = emptyList()
)

data class MimoAgentSession(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Chat Baru",
    val updatedAt: Long = System.currentTimeMillis(),
    val autonomyMode: MimoAutonomyMode = MimoAutonomyMode.REVIEW_FOR_ME,
    val messages: List<MimoAgentMessage> = emptyList()
)
