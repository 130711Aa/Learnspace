package com.lernspace.app.ui.workspace.ai

import android.content.Context
import com.lernspace.app.core.ai.GeneratedFlashcard
import com.lernspace.app.core.ai.GeneratedQuizQuestion
import org.json.JSONArray
import org.json.JSONObject

data class TranscriptSegmentData(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

data class RecordingTranscriptData(
    val text: String = "",
    val segments: List<TranscriptSegmentData> = emptyList()
)

data class NoteLearnSessionData(
    val noteId: String,
    val summaryTitle: String = "",
    val summaryBullets: List<String> = emptyList(),
    val summaryFullMarkdown: String = "",
    val quizQuestions: List<GeneratedQuizQuestion> = emptyList(),
    val flashcards: List<GeneratedFlashcard> = emptyList(),
    val practiceAnswers: Map<Int, Int> = emptyMap(),
    val testAnswers: Map<Int, Int> = emptyMap(),
    val testSubmitted: Boolean = false,
    val flashcardRatings: Map<Int, String> = emptyMap(),
    val transcriptText: String = "",
    val transcriptSegments: List<TranscriptSegmentData> = emptyList(),
    val transcriptsByRecording: Map<String, RecordingTranscriptData> = emptyMap()
) {
    val hasContent: Boolean
        get() = summaryBullets.isNotEmpty() || summaryFullMarkdown.isNotBlank() ||
            quizQuestions.isNotEmpty() || flashcards.isNotEmpty()
}

/**
 * Persists Summary, Practice/Test quiz questions, Flashcards, and user progress
 * per noteId so closing & reopening a note or panel never loses state.
 */
object NoteLearnSessionStore {
    private const val PREFS_NAME = "note_learn_sessions_v1"

    fun load(context: Context, noteId: String): NoteLearnSessionData {
        if (noteId.isBlank()) return NoteLearnSessionData(noteId = noteId)
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("note_$noteId", null)
            ?: return NoteLearnSessionData(noteId = noteId)

        return try {
            val obj = JSONObject(raw)
            val bullets = mutableListOf<String>()
            obj.optJSONArray("summaryBullets")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i).trim()
                    if (item.isNotEmpty()) bullets.add(item)
                }
            }

            val questions = mutableListOf<GeneratedQuizQuestion>()
            obj.optJSONArray("quizQuestions")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val qObj = arr.optJSONObject(i) ?: continue
                    val opts = mutableListOf<String>()
                    qObj.optJSONArray("options")?.let { oArr ->
                        for (j in 0 until oArr.length()) {
                            opts.add(oArr.optString(j))
                        }
                    }
                    if (opts.size >= 2) {
                        questions.add(
                            GeneratedQuizQuestion(
                                question = qObj.optString("question"),
                                options = opts,
                                correctIndex = qObj.optInt("correctIndex", 0),
                                explanation = qObj.optString("explanation")
                            )
                        )
                    }
                }
            }

            val cards = mutableListOf<GeneratedFlashcard>()
            obj.optJSONArray("flashcards")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val cObj = arr.optJSONObject(i) ?: continue
                    cards.add(
                        GeneratedFlashcard(
                            front = cObj.optString("front"),
                            back = cObj.optString("back"),
                            hint = cObj.optString("hint")
                        )
                    )
                }
            }

            val practiceMap = mutableMapOf<Int, Int>()
            obj.optJSONObject("practiceAnswers")?.let { pObj ->
                pObj.keys().forEach { k ->
                    k.toIntOrNull()?.let { idx -> practiceMap[idx] = pObj.optInt(k) }
                }
            }

            val testMap = mutableMapOf<Int, Int>()
            obj.optJSONObject("testAnswers")?.let { tObj ->
                tObj.keys().forEach { k ->
                    k.toIntOrNull()?.let { idx -> testMap[idx] = tObj.optInt(k) }
                }
            }

            val ratingMap = mutableMapOf<Int, String>()
            obj.optJSONObject("flashcardRatings")?.let { rObj ->
                rObj.keys().forEach { k ->
                    k.toIntOrNull()?.let { idx -> ratingMap[idx] = rObj.optString(k) }
                }
            }

            val tSegs = mutableListOf<TranscriptSegmentData>()
            obj.optJSONArray("transcriptSegments")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val sObj = arr.optJSONObject(i) ?: continue
                    val t = sObj.optString("text").trim()
                    if (t.isNotEmpty()) {
                        tSegs.add(
                            TranscriptSegmentData(
                                startMs = sObj.optLong("startMs", 0L),
                                endMs = sObj.optLong("endMs", 0L),
                                text = t
                            )
                        )
                    }
                }
            }

            val tMap = mutableMapOf<String, RecordingTranscriptData>()
            obj.optJSONObject("transcriptsByRecording")?.let { recMapObj ->
                recMapObj.keys().forEach { recId ->
                    val recObj = recMapObj.optJSONObject(recId) ?: return@forEach
                    val segList = mutableListOf<TranscriptSegmentData>()
                    recObj.optJSONArray("segments")?.let { sArr ->
                        for (i in 0 until sArr.length()) {
                            val sObj = sArr.optJSONObject(i) ?: continue
                            val txt = sObj.optString("text").trim()
                            if (txt.isNotEmpty()) {
                                segList.add(
                                    TranscriptSegmentData(
                                        startMs = sObj.optLong("startMs", 0L),
                                        endMs = sObj.optLong("endMs", 0L),
                                        text = txt
                                    )
                                )
                            }
                        }
                    }
                    tMap[recId] = RecordingTranscriptData(
                        text = recObj.optString("text"),
                        segments = segList
                    )
                }
            }

            NoteLearnSessionData(
                noteId = noteId,
                summaryTitle = obj.optString("summaryTitle"),
                summaryBullets = bullets,
                summaryFullMarkdown = obj.optString("summaryFullMarkdown"),
                quizQuestions = questions,
                flashcards = cards,
                practiceAnswers = practiceMap,
                testAnswers = testMap,
                testSubmitted = obj.optBoolean("testSubmitted", false),
                flashcardRatings = ratingMap,
                transcriptText = obj.optString("transcriptText"),
                transcriptSegments = tSegs,
                transcriptsByRecording = tMap
            )
        } catch (_: Exception) {
            NoteLearnSessionData(noteId = noteId)
        }
    }

    fun save(context: Context, data: NoteLearnSessionData) {
        if (data.noteId.isBlank()) return
        val obj = JSONObject().apply {
            put("summaryTitle", data.summaryTitle)
            put("summaryBullets", JSONArray(data.summaryBullets))
            put("summaryFullMarkdown", data.summaryFullMarkdown)

            val qArr = JSONArray()
            data.quizQuestions.forEach { q ->
                qArr.put(
                    JSONObject().apply {
                        put("question", q.question)
                        put("options", JSONArray(q.options))
                        put("correctIndex", q.correctIndex)
                        put("explanation", q.explanation)
                    }
                )
            }
            put("quizQuestions", qArr)

            val cArr = JSONArray()
            data.flashcards.forEach { c ->
                cArr.put(
                    JSONObject().apply {
                        put("front", c.front)
                        put("back", c.back)
                        put("hint", c.hint)
                    }
                )
            }
            put("flashcards", cArr)

            put("practiceAnswers", JSONObject().apply {
                data.practiceAnswers.forEach { (k, v) -> put(k.toString(), v) }
            })
            put("testAnswers", JSONObject().apply {
                data.testAnswers.forEach { (k, v) -> put(k.toString(), v) }
            })
            put("testSubmitted", data.testSubmitted)
            put("flashcardRatings", JSONObject().apply {
                data.flashcardRatings.forEach { (k, v) -> put(k.toString(), v) }
            })
            put("transcriptText", data.transcriptText)
            val tArr = JSONArray()
            data.transcriptSegments.forEach { s ->
                tArr.put(
                    JSONObject().apply {
                        put("startMs", s.startMs)
                        put("endMs", s.endMs)
                        put("text", s.text)
                    }
                )
            }
            put("transcriptSegments", tArr)
            put("transcriptsByRecording", JSONObject().apply {
                data.transcriptsByRecording.forEach { (recId, recData) ->
                    put(recId, JSONObject().apply {
                        put("text", recData.text)
                        val segArr = JSONArray()
                        recData.segments.forEach { s ->
                            segArr.put(
                                JSONObject().apply {
                                    put("startMs", s.startMs)
                                    put("endMs", s.endMs)
                                    put("text", s.text)
                                }
                            )
                        }
                        put("segments", segArr)
                    })
                }
            })
        }

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("note_${data.noteId}", obj.toString())
            .apply()
    }
}
