package com.lernspace.app.ui.workspace.ai

import android.content.Context
import com.lernspace.app.core.ai.GeneratedFlashcard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Persists Mimo chat history per noteId as a lightweight JSON file in app-private storage.
 */
object MimoChatStorage {
    private const val DIR_NAME = "mimo_chat"
    private const val MAX_PERSISTED_MESSAGES = 60

    private fun fileForNote(context: Context, noteId: String): File {
        val dir = File(context.filesDir, DIR_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        val safeId = noteId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(dir, "$safeId.json")
    }

    suspend fun load(context: Context, noteId: String): List<AiChatMessage> = withContext(Dispatchers.IO) {
        if (noteId.isBlank()) return@withContext emptyList()
        val file = fileForNote(context, noteId)
        if (!file.exists()) return@withContext emptyList()
        try {
            val raw = file.readText(Charsets.UTF_8)
            if (raw.isBlank()) return@withContext emptyList()
            val arr = JSONArray(raw)
            val result = ArrayList<AiChatMessage>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val role = obj.optString("role", "")
                val content = obj.optString("content", "")
                if (role.isBlank()) continue

                val pageNumber = if (obj.has("pageNumber") && !obj.isNull("pageNumber")) {
                    obj.optInt("pageNumber")
                } else {
                    null
                }

                val usedToolsArr = obj.optJSONArray("usedTools")
                val usedTools = if (usedToolsArr != null) {
                    (0 until usedToolsArr.length()).mapNotNull { idx ->
                        usedToolsArr.optString(idx, "").takeIf { it.isNotBlank() }
                    }
                } else {
                    emptyList()
                }

                val flashcardsArr = obj.optJSONArray("flashcards")
                val flashcards = if (flashcardsArr != null && flashcardsArr.length() > 0) {
                    (0 until flashcardsArr.length()).mapNotNull { idx ->
                        val fc = flashcardsArr.optJSONObject(idx) ?: return@mapNotNull null
                        val front = fc.optString("front", "")
                        val back = fc.optString("back", "")
                        if (front.isBlank() && back.isBlank()) return@mapNotNull null
                        GeneratedFlashcard(
                            front = front,
                            back = back,
                            hint = fc.optString("hint", "")
                        )
                    }.takeIf { it.isNotEmpty() }
                } else {
                    null
                }

                result.add(
                    AiChatMessage(
                        id = obj.optString("id", "").ifBlank { java.util.UUID.randomUUID().toString() },
                        role = role,
                        content = content,
                        pageNumber = pageNumber,
                        isStreaming = false,
                        hasError = obj.optBoolean("hasError", false),
                        flashcards = flashcards,
                        attachedImage = null,
                        usedTools = usedTools,
                        agentActions = emptyList(),
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun save(context: Context, noteId: String, messages: List<AiChatMessage>) = withContext(Dispatchers.IO) {
        if (noteId.isBlank()) return@withContext
        val file = fileForNote(context, noteId)
        try {
            val toSave = messages
                .filter { !it.isStreaming && it.content.isNotBlank() }
                .takeLast(MAX_PERSISTED_MESSAGES)

            if (toSave.isEmpty()) {
                if (file.exists()) file.delete()
                return@withContext
            }

            val arr = JSONArray()
            for (msg in toSave) {
                val obj = JSONObject().apply {
                    put("id", msg.id)
                    put("role", msg.role)
                    put("content", msg.content)
                    if (msg.pageNumber != null) put("pageNumber", msg.pageNumber)
                    put("hasError", msg.hasError)
                    put("timestamp", msg.timestamp)
                    if (msg.usedTools.isNotEmpty()) {
                        put("usedTools", JSONArray(msg.usedTools))
                    }
                    if (!msg.flashcards.isNullOrEmpty()) {
                        val fcArr = JSONArray()
                        msg.flashcards.forEach { fc ->
                            fcArr.put(
                                JSONObject().apply {
                                    put("front", fc.front)
                                    put("back", fc.back)
                                    put("hint", fc.hint)
                                }
                            )
                        }
                        put("flashcards", fcArr)
                    }
                }
                arr.put(obj)
            }

            val tmpFile = File(file.parentFile, "${file.name}.tmp")
            tmpFile.writeText(arr.toString(), Charsets.UTF_8)
            if (!tmpFile.renameTo(file)) {
                file.writeText(arr.toString(), Charsets.UTF_8)
                tmpFile.delete()
            }
        } catch (_: Exception) {
            // Ignore storage write errors to avoid disrupting the editor
        }
    }
}
