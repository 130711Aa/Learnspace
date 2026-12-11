package com.lernspace.app.core.ai.agent

import android.content.Context
import com.lernspace.app.core.ai.GeminiApiClient
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

data class MimoAgentTurnResult(
    val reply: String,
    val usedTools: List<String>,
    val actions: List<PendingAgentAction>
)

/**
 * Orchestrates Mimo Agent's multi-step ReAct / tool-calling loop:
 * - Up to 3 read-tool iterations using zero-token local workspace/OCR data.
 * - Produces clean Markdown reply + structured PendingAgentAction cards governed by MimoAutonomyMode.
 */
object MimoAgentOrchestrator {

    private const val MAX_TOOL_HOPS = 3

    suspend fun runTurn(
        context: Context,
        userPrompt: String,
        history: List<MimoAgentMessage>,
        autonomyMode: MimoAutonomyMode,
        activeNoteContext: String? = null,
        onProgress: ((String) -> Unit)? = null,
        onNavigate: ((String) -> Unit)? = null,
        onInsertToActiveNote: ((String) -> Unit)? = null
    ): Result<MimoAgentTurnResult> {
        val today = LocalDate.now()
        val locale = Locale("id", "ID")
        val dayName = today.dayOfWeek.getDisplayName(TextStyle.FULL, locale)

        val systemPrompt = """
Kamu adalah **Mimo Agent**, AI Study Agent pintar di LearnSpace.
Tanggal hari ini: ${today} ($dayName, dayOfWeek=${today.dayOfWeek.value}, dayOffset=0).
Mode otonomi saat ini: ${autonomyMode.label}.

ATURAN WAJIB:
1. Kamu HARUS menjawab dalam format JSON valid SAJA (tanpa markdown fence ```json).
2. Jika kamu perlu membaca data workspace (catatan, jadwal, transkrip, tugas, mapel) sebelum menjawab atau sebelum menyusun jadwal belajar, keluarkan:
   {
     "tool_calls": [
       { "name": "nama_read_tool", "args": { ... } }
     ]
   }
3. Jika data sudah cukup (atau tidak perlu membaca data lagi), keluarkan jawaban akhir:
   {
     "reply": "Jawaban Bahasa Indonesia yang ramah, jelas, dan ringkas dalam Markdown.",
     "actions": [
       { "name": "nama_action_tool", "args": { ... } }
     ]
   }
   - Jika tidak ada aksi tulis/navigasi yang perlu dijalankan, isi "actions": [].
4. Saat user meminta "susunkan jadwal belajar" / "buatkan jadwal", WAJIB panggil `get_schedule_and_tasks` dulu agar tahu `weeklyClasses` & `plannerEvents` dan gunakan `compose_study_plan` (dengan `dayOffset` akurat dari `calendarReference`).
5. Saat user menanyakan isi catatan tertentu namun `read_note_pages` hanya menampilkan cuplikan placeholder (catatan tulisan tangan atau PDF gambar yang belum ter-index), panggil `scan_note_pages(noteId, maxPages=2)` agar halaman dipindai & ter-index permanen di cache lokal.
6. Untuk flashcard, isi minimal 5–10 kartu berkualitas jika materi tersedia. Untuk dokumen baru (`create_doc_note`), tulis `markdownContent` yang rapi & terstruktur.
7. Jangan pernah menuliskan UUID internal (`noteId`) mentah di dalam teks `"reply"` untuk user — sebutkan judul catatannya saja secara natural.

${MimoAgentTools.TOOL_CATALOG_PROMPT}
""".trimIndent()

        val recentHistory = history.takeLast(8).joinToString("\n") { msg ->
            val roleLabel = if (msg.role == "user") "USER" else "MIMO"
            "$roleLabel: ${msg.content.take(700)}"
        }

        val scratchpad = StringBuilder()
        if (recentHistory.isNotBlank()) {
            scratchpad.append("=== RIWAYAT SINGKAT ===\n").append(recentHistory).append("\n\n")
        }
        if (!activeNoteContext.isNullOrBlank()) {
            scratchpad.append("=== KONTEKS CATATAN YANG SEDANG DIBUKA ===\n")
                .append(activeNoteContext.take(2500))
                .append("\n\n")
        }
        scratchpad.append("=== PERMINTAAN USER SAAT INI ===\n").append(userPrompt)

        val usedTools = mutableListOf<String>()

        for (hop in 0..MAX_TOOL_HOPS) {
            val rawRes = GeminiApiClient.runAgentStep(
                systemPrompt = systemPrompt,
                prompt = scratchpad.toString()
            )
            if (rawRes.isFailure) {
                return Result.failure(rawRes.exceptionOrNull() ?: IllegalStateException("Mimo Agent gagal merespons."))
            }

            val rawText = rawRes.getOrNull().orEmpty()
            val obj = parseJsonObjectSafe(rawText)
            if (obj == null) {
                return Result.success(
                    MimoAgentTurnResult(
                        reply = rawText.ifBlank { "Maaf, aku kurang menangkap maksudmu." },
                        usedTools = usedTools.distinct(),
                        actions = emptyList()
                    )
                )
            }

            val toolCallsArr = obj.optJSONArray("tool_calls")
            val hasReadCalls = toolCallsArr != null && toolCallsArr.length() > 0 && hop < MAX_TOOL_HOPS
            if (hasReadCalls) {
                val resultsBlock = StringBuilder("\n=== HASIL READ TOOL (Putaran ${hop + 1}) ===\n")
                var executedAnyRead = false
                for (i in 0 until toolCallsArr!!.length()) {
                    val callObj = toolCallsArr.optJSONObject(i) ?: continue
                    val tName = callObj.optString("name").trim()
                    val tArgs = callObj.optJSONObject("args") ?: JSONObject()
                    if (tName in MimoAgentTools.READ_TOOL_NAMES) {
                        onProgress?.invoke("Membaca $tName...")
                        usedTools.add(tName)
                        val toolOut = MimoAgentTools.executeReadTool(context, tName, tArgs)
                        resultsBlock.append("Tool `$tName` result:\n").append(toolOut.take(5500)).append("\n\n")
                        executedAnyRead = true
                    }
                }
                if (executedAnyRead) {
                    scratchpad.append(resultsBlock)
                    continue
                }
            }

            // Final reply + optional write/nav actions
            val replyText = obj.optString("reply").trim().ifBlank {
                "Siap, ini yang sudah kusiapkan untukmu:"
            }
            val rawActions = obj.optJSONArray("actions") ?: JSONArray()
            val actions = mutableListOf<PendingAgentAction>()
            for (i in 0 until rawActions.length()) {
                val aObj = rawActions.optJSONObject(i) ?: continue
                val aName = aObj.optString("name").trim()
                if (aName.isBlank()) continue
                val aArgs = aObj.optJSONObject("args") ?: JSONObject()
                if (aName in MimoAgentTools.READ_TOOL_NAMES) continue

                var pending = MimoAgentTools.buildPendingAction(aName, aArgs)
                val shouldAutoRun = when (autonomyMode) {
                    MimoAutonomyMode.ALWAYS_ASK -> false
                    MimoAutonomyMode.REVIEW_FOR_ME -> pending.isNavigationOnly
                    MimoAutonomyMode.SKIP_ALL_APPROVALS -> true
                }
                if (shouldAutoRun) {
                    onProgress?.invoke("Menjalankan ${pending.title}...")
                    val execRes = MimoAgentTools.executePendingAction(
                        context = context,
                        action = pending,
                        onNavigate = onNavigate,
                        onInsertToActiveNote = onInsertToActiveNote
                    )
                    pending = execRes.fold(
                        onSuccess = { msg ->
                            pending.copy(status = AgentActionStatus.APPLIED, resultMessage = msg)
                        },
                        onFailure = { err ->
                            pending.copy(status = AgentActionStatus.FAILED, resultMessage = err.message ?: "Gagal")
                        }
                    )
                }
                actions.add(pending)
            }

            return Result.success(
                MimoAgentTurnResult(
                    reply = replyText,
                    usedTools = usedTools.distinct(),
                    actions = actions
                )
            )
        }

        return Result.success(
            MimoAgentTurnResult(
                reply = "Aku sudah membaca data workspace kamu, silakan perjelas instruksinya ya!",
                usedTools = usedTools.distinct(),
                actions = emptyList()
            )
        )
    }

    private fun parseJsonObjectSafe(raw: String): JSONObject? {
        val cleaned = raw.replace("```json", "").replace("```", "").trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val slice = cleaned.substring(start, end + 1)
        return try {
            JSONTokener(slice).nextValue() as? JSONObject
        } catch (_: Exception) {
            null
        }
    }
}
