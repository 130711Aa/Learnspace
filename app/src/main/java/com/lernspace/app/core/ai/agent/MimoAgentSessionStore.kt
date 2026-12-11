package com.lernspace.app.core.ai.agent

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Persists multi-session Mimo Agent chat histories (create, rename, delete, autonomy mode, messages & action cards)
 * in files/mimo_agent_sessions_v1.json.
 */
object MimoAgentSessionStore {

    private fun storeFile(context: Context): File =
        File(context.filesDir, "mimo_agent_sessions_v1.json")

    fun loadAll(context: Context): List<MimoAgentSession> {
        val file = storeFile(context)
        if (!file.exists() || file.length() <= 0L) return emptyList()
        return try {
            val arr = JSONArray(file.readText())
            val sessions = mutableListOf<MimoAgentSession>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                val modeStr = obj.optString("autonomyMode", MimoAutonomyMode.REVIEW_FOR_ME.name)
                val mode = try {
                    MimoAutonomyMode.valueOf(modeStr)
                } catch (_: Exception) {
                    MimoAutonomyMode.REVIEW_FOR_ME
                }

                val msgList = mutableListOf<MimoAgentMessage>()
                obj.optJSONArray("messages")?.let { mArr ->
                    for (j in 0 until mArr.length()) {
                        val mObj = mArr.optJSONObject(j) ?: continue
                        val tools = mutableListOf<String>()
                        mObj.optJSONArray("usedTools")?.let { tArr ->
                            for (k in 0 until tArr.length()) {
                                tArr.optString(k).takeIf { it.isNotBlank() }?.let { tools.add(it) }
                            }
                        }

                        val actions = mutableListOf<PendingAgentAction>()
                        mObj.optJSONArray("actions")?.let { aArr ->
                            for (k in 0 until aArr.length()) {
                                val aObj = aArr.optJSONObject(k) ?: continue
                                val statusStr = aObj.optString("status", AgentActionStatus.PENDING.name)
                                val status = try {
                                    AgentActionStatus.valueOf(statusStr)
                                } catch (_: Exception) {
                                    AgentActionStatus.PENDING
                                }
                                actions.add(
                                    PendingAgentAction(
                                        id = aObj.optString("id").ifBlank { UUID.randomUUID().toString() },
                                        toolName = aObj.optString("toolName"),
                                        title = aObj.optString("title"),
                                        summary = aObj.optString("summary"),
                                        argsJson = aObj.optString("argsJson"),
                                        isNavigationOnly = aObj.optBoolean("isNavigationOnly", false),
                                        status = status,
                                        resultMessage = aObj.optString("resultMessage")
                                    )
                                )
                            }
                        }

                        msgList.add(
                            MimoAgentMessage(
                                id = mObj.optString("id").ifBlank { UUID.randomUUID().toString() },
                                role = mObj.optString("role", "model"),
                                content = mObj.optString("content"),
                                timestampMs = mObj.optLong("timestampMs", 0L),
                                usedTools = tools,
                                actions = actions
                            )
                        )
                    }
                }

                sessions.add(
                    MimoAgentSession(
                        id = id,
                        title = obj.optString("title").ifBlank { "Chat Baru" },
                        updatedAt = obj.optLong("updatedAt", 0L),
                        autonomyMode = mode,
                        messages = msgList
                    )
                )
            }
            sessions.sortedByDescending { it.updatedAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveAll(context: Context, sessions: List<MimoAgentSession>) {
        try {
            val arr = JSONArray()
            sessions.forEach { s ->
                arr.put(
                    JSONObject().apply {
                        put("id", s.id)
                        put("title", s.title)
                        put("updatedAt", s.updatedAt)
                        put("autonomyMode", s.autonomyMode.name)
                        val mArr = JSONArray()
                        s.messages.forEach { m ->
                            mArr.put(
                                JSONObject().apply {
                                    put("id", m.id)
                                    put("role", m.role)
                                    put("content", m.content)
                                    put("timestampMs", m.timestampMs)
                                    put("usedTools", JSONArray(m.usedTools))
                                    val aArr = JSONArray()
                                    m.actions.forEach { a ->
                                        aArr.put(
                                            JSONObject().apply {
                                                put("id", a.id)
                                                put("toolName", a.toolName)
                                                put("title", a.title)
                                                put("summary", a.summary)
                                                put("argsJson", a.argsJson)
                                                put("isNavigationOnly", a.isNavigationOnly)
                                                put("status", a.status.name)
                                                put("resultMessage", a.resultMessage)
                                            }
                                        )
                                    }
                                    put("actions", aArr)
                                }
                            )
                        }
                        put("messages", mArr)
                    }
                )
            }
            storeFile(context).writeText(arr.toString())
        } catch (_: Exception) {}
    }

    fun upsertSession(context: Context, session: MimoAgentSession): List<MimoAgentSession> {
        val current = loadAll(context).toMutableList()
        val idx = current.indexOfFirst { it.id == session.id }
        if (idx != -1) current[idx] = session else current.add(0, session)
        val sorted = current.sortedByDescending { it.updatedAt }
        saveAll(context, sorted)
        return sorted
    }

    fun updateSessionById(
        context: Context,
        sessionId: String,
        transform: (MimoAgentSession) -> MimoAgentSession
    ): List<MimoAgentSession> {
        val current = loadAll(context).toMutableList()
        val idx = current.indexOfFirst { it.id == sessionId }
        if (idx == -1) return current
        val updated = transform(current[idx]).copy(updatedAt = System.currentTimeMillis())
        current[idx] = updated
        val sorted = current.sortedByDescending { it.updatedAt }
        saveAll(context, sorted)
        return sorted
    }

    fun renameSession(context: Context, sessionId: String, newTitle: String): List<MimoAgentSession> {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return loadAll(context)
        val updated = loadAll(context).map {
            if (it.id == sessionId) it.copy(title = clean) else it
        }
        saveAll(context, updated)
        return updated
    }

    fun deleteSession(context: Context, sessionId: String): List<MimoAgentSession> {
        val updated = loadAll(context).filterNot { it.id == sessionId }
        saveAll(context, updated)
        return updated
    }

    fun createNewSession(
        autonomyMode: MimoAutonomyMode = MimoAutonomyMode.REVIEW_FOR_ME,
        title: String = "Chat Baru"
    ): MimoAgentSession {
        return MimoAgentSession(
            id = UUID.randomUUID().toString(),
            title = title,
            updatedAt = System.currentTimeMillis(),
            autonomyMode = autonomyMode,
            messages = emptyList()
        )
    }
}
