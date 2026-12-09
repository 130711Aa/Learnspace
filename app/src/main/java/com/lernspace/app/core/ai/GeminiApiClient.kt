package com.lernspace.app.core.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.lernspace.app.core.supabase.SupabaseBankSoalClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Lightweight, zero-dependency AI REST client routed through Learnspace's
 * self-hosted GCP proxy (`https://34-168-192-235.sslip.io/v1/ai`) with unified
 * Qwen Vision + GPT-OSS 120B (primary) and Gemini Vision + DeepSeek (backup)
 * routing across all app AI features — no user API key required.
 */
object GeminiApiClient {

    private const val PREFS_NAME = "lernspace_gemini_prefs"
    private const val KEY_MODEL_ID = "gemini_model_id"
    private const val KEY_PREFER_ONLINE = "prefer_gemini_online"
    private const val PROXY_ENDPOINT = "https://34-168-192-235.sslip.io/v1/ai"

    val availableModels = listOf(
        "gemini-3.5-flash-lite" to "Learnspace Cloud AI (Qwen Vision + GPT-OSS 120B · Lite)",
        "gemini-3.5-flash" to "Learnspace Cloud AI (Qwen Vision + GPT-OSS 120B)"
    )

    var selectedModelId by mutableStateOf("gemini-3.5-flash-lite")
        private set
    var preferGeminiWhenOnline by mutableStateOf(true)
        private set

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_MODEL_ID, "gemini-3.5-flash-lite") ?: "gemini-3.5-flash-lite"
        selectedModelId = if (saved.startsWith("gemini-2.5") || saved.startsWith("gemini-2.0")) {
            "gemini-3.5-flash-lite".also {
                prefs.edit().putString(KEY_MODEL_ID, it).apply()
            }
        } else {
            saved
        }
        preferGeminiWhenOnline = prefs.getBoolean(KEY_PREFER_ONLINE, true)
    }

    fun updateModelId(context: Context, modelId: String) {
        selectedModelId = modelId
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_MODEL_ID, modelId).apply()
    }

    fun setPreferGemini(context: Context, prefer: Boolean) {
        preferGeminiWhenOnline = prefer
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_PREFER_ONLINE, prefer).apply()
    }

    fun isConfigured(): Boolean = true

    suspend fun testConnection(): Result<String> {
        return generateText(
            systemPrompt = "Jawab singkat dalam 1 kalimat Bahasa Indonesia.",
            userPrompt = "Balas dengan: Koneksi Learnspace Cloud AI siap!"
        )
    }

    suspend fun generateFlashcards(
        sourceText: String,
        topicTitle: String,
        maxCards: Int
    ): Result<List<GeneratedFlashcard>> = withContext(Dispatchers.IO) {
        val trimmed = sourceText.trim().take(4_500)
        if (trimmed.length < 15) {
            return@withContext Result.failure(IllegalArgumentException("Teks materi terlalu pendek untuk dirangkum."))
        }

        val systemPrompt = """
            Kamu adalah asisten belajar mahasiswa yang membuat kartu Active Recall (Flashcards) dalam Bahasa Indonesia.
            Buat TEPAT $maxCards kartu tanya-jawab berkualitas tinggi HANYA berdasarkan fakta di materi yang diberikan.
            Jangan mencampur konsep yang berbeda dan jangan mengarang informasi di luar materi.
            Balas dalam JSON valid sesuai format:
            {"cards":[{"front":"Pertanyaan singkat dan jelas","back":"Jawaban padat dan akurat","hint":"Petunjuk singkat opsional"}]}
        """.trimIndent()

        val userPrompt = """
            Topik: $topicTitle
            Materi:
            $trimmed
        """.trimIndent()

        val responseResult = callGenerateContent(
            systemPrompt = systemPrompt,
            parts = JSONArray().put(JSONObject().put("text", userPrompt)),
            expectJson = true,
            temperature = 0.25
        )

        responseResult.fold(
            onSuccess = { text ->
                val cards = parseCardsJson(text)
                if (cards.isEmpty()) {
                    Result.failure(IllegalStateException("Learnspace AI tidak mengembalikan kartu yang valid."))
                } else {
                    Result.success(cards.take(maxCards))
                }
            },
            onFailure = { err -> Result.failure(err) }
        )
    }

    suspend fun generateQuizQuestions(
        sourceText: String,
        topicTitle: String,
        maxQuestions: Int,
        existingTaxonomy: List<String> = emptyList()
    ): Result<GeneratedQuizResult> = withContext(Dispatchers.IO) {
        val trimmed = sourceText.trim().take(3_600)
        if (trimmed.length < 15) {
            return@withContext Result.failure(IllegalArgumentException("Teks materi terlalu pendek untuk dijadikan kuis."))
        }

        val taxonomyContext = if (existingTaxonomy.isNotEmpty()) {
            """
            
            DAFTAR TAKSONOMI RESMI DI DATABASE SAAT INI (Gunakan Sebagai Rujukan Utama):
            ${existingTaxonomy.take(25).joinToString("\n") { "- $it" }}
            
            ATURAN KONSISTENSI TAKSONOMI (MUTLAK):
            - Jika konsep atau materi ini cocok dengan salah satu Subtopic yang ada di atas, KAMU WAJIB MENGGUNAKAN PERSIS nama 'canonicalSubject', 'canonicalTopic', dan 'canonicalSubtopic' dari daftar tersebut.
            - DILARANG MEMBUAT SINONIM, VARIASI KATA, SINGKATAN, ATAU TYPO (contoh: JANGAN buat "Sel Volta dan Elektrolisis" jika di database sudah terdaftar "Sel Volta dan Sel Elektrolisis").
            - HANYA JIKA materi benar-benar baru dan belum tercakup pada daftar di atas, kamu boleh membuat nama baru yang baku, rapi, dan Title Case.
            """.trimIndent()
        } else ""

        val systemPrompt = """
            Kamu adalah AI pembuat kuis sekaligus Kurator Taksonomi Akademik Bahasa Indonesia.
            TUGAS UTAMA:
            1. Analisis konten materi yang diberikan secara mendalam, ABAIKAN judul file/catatan mentah user, dan lakukan NORMALISASI TAKSONOMI AKADEMIK RESMI:
               - canonicalSubject: Nama Mata Pelajaran / Mata Kuliah baku resmi (contoh: "Kalkulus", "Fisika Dasar", "Algoritma & Pemrograman", "Kimia Dasar", "Biologi", "Ekonomi", "Statistika", "Bahasa Inggris", dll).
               - canonicalTopic: Bab / Materi Pokok baku resmi (contoh: "Turunan & Aturan Rantai", "Hukum Gerak Newton", "Struktur Data Tree", "Stoikiometri Larutan", dll).
               - canonicalSubtopic: Sub-bab spesifik dari materi ini (contoh: "Aturan Rantai Fungsi Trigonometri", "Hukum II Newton & Gaya Gesek", "Binary Tree Depth", dll).
               - difficulty: "EASY", "MEDIUM", atau "HARD" sesuai tingkat kedalaman soal.
            $taxonomyContext
            2. Buat TEPAT $maxQuestions soal pilihan ganda (4 opsi: index 0..3) yang STANDALONE (berdiri sendiri layaknya soal ujian/Bank Soal resmi):
               - Jadikan catatan/materi user HANYA sebagai **referensi topik, ruang lingkup, dan tingkat kedalaman**, BUKAN sebagai wacana bacaan atau satu-satunya sumber fakta.
               - DILARANG KERAS (MUTLAK) menulis frasa seperti "Berdasarkan catatan...", "Menurut catatan...", "Dari materi di atas...", "Pada teks tersebut...", atau merujuk ke catatan/dokumen user.
               - Kembangkan pertanyaan yang satu aliran dan relevan dengan topik/sub-bab tersebut (misalnya penerapan konsep, variasi angka/kasus/senyawa baru, analisis sebab-akibat, penalaran konseptual, atau prediksi hasil reaksi/perhitungan — tidak harus mengulang contoh yang sama persis di catatan).
               - Buat 4 opsi jawaban yang masuk akal, tidak ambigu, serta sertakan explanation yang ringkas dan jelas.
               - Distribusikan `correctIndex` secara acak dan merata di antara 0, 1, 2, dan 3 (JANGAN selalu menaruh jawaban benar di index 0/A), serta hindari opsi posisional seperti "Semua jawaban benar" atau "A dan B benar".
               - Gunakan LaTeX standar (${'$'}...${'$'}) jika ada rumus matematika atau simbol sains.
            3. Balas dalam JSON valid sesuai format skema yang diminta.
        """.trimIndent()

        val userPrompt = """
            Topik: $topicTitle
            Catatan Referensi (gunakan sebagai acuan topik & tingkat kesulitan, buat soal mandiri yang bervariasi dalam satu aliran topik):
            $trimmed
        """.trimIndent()

        val quizSchema = JSONObject().apply {
            put("type", "OBJECT")
            put(
                "properties",
                JSONObject().apply {
                    put("canonicalSubject", JSONObject().put("type", "STRING"))
                    put("canonicalTopic", JSONObject().put("type", "STRING"))
                    put("canonicalSubtopic", JSONObject().put("type", "STRING"))
                    put("difficulty", JSONObject().put("type", "STRING"))
                    put(
                        "questions",
                        JSONObject().apply {
                        put("type", "ARRAY")
                        put(
                            "items",
                            JSONObject().apply {
                                put("type", "OBJECT")
                                put(
                                    "properties",
                                    JSONObject()
                                        .put("question", JSONObject().put("type", "STRING"))
                                        .put(
                                            "options",
                                            JSONObject()
                                                .put("type", "ARRAY")
                                                .put("items", JSONObject().put("type", "STRING"))
                                        )
                                        .put("correctIndex", JSONObject().put("type", "INTEGER"))
                                        .put("explanation", JSONObject().put("type", "STRING"))
                                )
                                put("required", JSONArray().put("question").put("options").put("correctIndex").put("explanation"))
                            }
                        )
                        }
                    )
                }
            )
            put("required", JSONArray().put("canonicalSubject").put("canonicalTopic").put("canonicalSubtopic").put("questions"))
        }

        val responseResult = callGenerateContent(
            systemPrompt = systemPrompt,
            parts = JSONArray().put(JSONObject().put("text", userPrompt)),
            expectJson = true,
            temperature = 0.5,
            customSchema = quizSchema
        )

        responseResult.fold(
            onSuccess = { text ->
                val quizResult = parseQuizResult(text, topicTitle)
                if (quizResult.questions.isEmpty()) {
                    Result.failure(IllegalStateException("Learnspace AI tidak mengembalikan soal kuis yang valid."))
                } else {
                    Result.success(quizResult.copy(questions = quizResult.questions.take(maxQuestions)))
                }
            },
            onFailure = { err -> Result.failure(err) }
        )
    }

    suspend fun generateText(
        systemPrompt: String,
        userPrompt: String,
        imageBitmap: Bitmap? = null
    ): Result<String> {
        return generateTextFromImages(
            systemPrompt = systemPrompt,
            userPrompt = userPrompt,
            imageBitmaps = if (imageBitmap != null) listOf(imageBitmap) else emptyList()
        )
    }

    private fun buildPartsWithImages(
        userPrompt: String,
        imageBitmaps: List<Bitmap>,
        jpegQuality: Int = 78
    ): JSONArray {
        val parts = JSONArray()
        for (bmp in imageBitmaps) {
            val baos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, jpegQuality, baos)
            val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            parts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject()
                        .put("mime_type", "image/jpeg")
                        .put("data", b64)
                )
            )
        }
        parts.put(JSONObject().put("text", userPrompt))
        return parts
    }

    suspend fun generateTextFromImages(
        systemPrompt: String,
        userPrompt: String,
        imageBitmaps: List<Bitmap>
    ): Result<String> = withContext(Dispatchers.IO) {
        val parts = buildPartsWithImages(userPrompt, imageBitmaps, jpegQuality = 82)
        callGenerateContent(
            systemPrompt = systemPrompt,
            parts = parts,
            expectJson = false,
            temperature = 0.25
        )
    }

    /**
     * Transcribes a clean full-page handwriting bitmap line-by-line with normalized 0..1000
     * [ymin, xmin, ymax, xmax] bounding boxes so client-side vector WordBoxes can snap to exact strokes.
     */
    suspend fun transcribeHandwritingWithBoxes(
        bitmap: Bitmap
    ): Result<String> = withContext(Dispatchers.IO) {
        val schema = JSONObject().apply {
            put("type", "OBJECT")
            put(
                "properties",
                JSONObject().put(
                    "lines",
                    JSONObject().apply {
                        put("type", "ARRAY")
                        put(
                            "items",
                            JSONObject().apply {
                                put("type", "OBJECT")
                                put(
                                    "properties",
                                    JSONObject()
                                        .put("text", JSONObject().put("type", "STRING"))
                                        .put(
                                            "box_2d",
                                            JSONObject().apply {
                                                put("type", "ARRAY")
                                                put("items", JSONObject().put("type", "INTEGER"))
                                            }
                                        )
                                )
                                put("required", JSONArray().put("text").put("box_2d"))
                            }
                        )
                    }
                )
            )
            put("required", JSONArray().put("lines"))
        }
        val parts = buildPartsWithImages(
            userPrompt = "Transkripsikan setiap baris atau kolom tulisan tangan secara terpisah beserta koordinat box_2d [ymin, xmin, ymax, xmax] (skala 0-1000).",
            imageBitmaps = listOf(bitmap),
            jpegQuality = 80
        )
        callGenerateContent(
            systemPrompt = """
                Kamu adalah mesin OCR tulisan tangan yang sangat akurat.
                Baca setiap baris atau frasa tulisan tangan pada gambar ini (Bahasa Indonesia, Inggris, istilah sains, angka, rumus kimia/matematika).
                Jika ada kolom kiri dan kanan pada baris yang sama, pisahkan menjadi item tersendiri sesuai letaknya masing-masing.
                Kembalikan JSON dengan array "lines". Setiap item memiliki:
                - "text": teks persis yang tertulis pada baris/frasa tersebut
                - "box_2d": [ymin, xmin, ymax, xmax] dalam koordinat normalisasi 0..1000 relatif terhadap gambar.
                Jangan mengarang teks yang tidak ada di gambar.
            """.trimIndent(),
            parts = parts,
            expectJson = true,
            temperature = 0.1,
            customSchema = schema
        )
    }

    /**
     * Streams Gemini response tokens via SSE (`streamGenerateContent?alt=sse`) so the UI
     * renders the first words within ~1-2 seconds instead of waiting for full completion.
     */
    suspend fun streamGenerateTextFromImages(
        systemPrompt: String,
        userPrompt: String,
        imageBitmaps: List<Bitmap>,
        thinkingBudget: Int = 256,
        maxOutputTokens: Int = 8192,
        onPartialText: suspend (String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        val parts = buildPartsWithImages(userPrompt, imageBitmaps, jpegQuality = 72)
        val firstTry = executeStreamCall(
            systemPrompt = systemPrompt,
            parts = parts,
            thinkingBudget = thinkingBudget,
            maxOutputTokens = maxOutputTokens,
            onPartialText = onPartialText
        )
        // Fallback without thinkingConfig if a model rejects it with HTTP 400
        if (firstTry.isFailure && (firstTry.exceptionOrNull() as? GeminiHttpException)?.statusCode == 400 && thinkingBudget >= 0) {
            executeStreamCall(
                systemPrompt = systemPrompt,
                parts = parts,
                thinkingBudget = -1,
                maxOutputTokens = maxOutputTokens,
                onPartialText = onPartialText
            )
        } else {
            firstTry
        }
    }

    data class ChatTurn(
        val role: String, // "user" or "model"
        val text: String,
        val images: List<Bitmap> = emptyList()
    )

    /**
     * Streams multi-turn conversation tokens via SSE with optional page snapshots or images.
     */
    suspend fun streamChat(
        systemPrompt: String,
        history: List<ChatTurn>,
        newUserPrompt: String,
        newImages: List<Bitmap> = emptyList(),
        thinkingBudget: Int = 256,
        maxOutputTokens: Int = 8192,
        onPartialText: suspend (String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        val contents = JSONArray()
        for (turn in history) {
            val parts = JSONArray()
            if (turn.images.isNotEmpty()) {
                for (bmp in turn.images) {
                    try {
                        val baos = ByteArrayOutputStream()
                        bmp.compress(Bitmap.CompressFormat.JPEG, 70, baos)
                        val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                        parts.put(
                            JSONObject().put(
                                "inline_data",
                                JSONObject().put("mime_type", "image/jpeg").put("data", b64)
                            )
                        )
                    } catch (_: Exception) {}
                }
            }
            if (turn.text.isNotBlank()) {
                parts.put(JSONObject().put("text", turn.text))
            }
            if (parts.length() > 0) {
                contents.put(
                    JSONObject()
                        .put("role", if (turn.role == "model" || turn.role == "assistant") "model" else "user")
                        .put("parts", parts)
                )
            }
        }

        // Current turn
        val currentParts = JSONArray()
        if (newImages.isNotEmpty()) {
            for (bmp in newImages) {
                try {
                    val baos = ByteArrayOutputStream()
                    bmp.compress(Bitmap.CompressFormat.JPEG, 72, baos)
                    val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                    currentParts.put(
                        JSONObject().put(
                            "inline_data",
                            JSONObject().put("mime_type", "image/jpeg").put("data", b64)
                        )
                    )
                } catch (_: Exception) {}
            }
        }
        currentParts.put(JSONObject().put("text", newUserPrompt))
        contents.put(
            JSONObject()
                .put("role", "user")
                .put("parts", currentParts)
        )

        val firstTry = executeStreamContents(
            systemPrompt = systemPrompt,
            contents = contents,
            thinkingBudget = thinkingBudget,
            maxOutputTokens = maxOutputTokens,
            onPartialText = onPartialText
        )
        if (firstTry.isFailure && (firstTry.exceptionOrNull() as? GeminiHttpException)?.statusCode == 400 && thinkingBudget >= 0) {
            executeStreamContents(
                systemPrompt = systemPrompt,
                contents = contents,
                thinkingBudget = -1,
                maxOutputTokens = maxOutputTokens,
                onPartialText = onPartialText
            )
        } else {
            firstTry
        }
    }

    private suspend fun executeStreamCall(
        systemPrompt: String,
        parts: JSONArray,
        thinkingBudget: Int,
        maxOutputTokens: Int = 8192,
        onPartialText: suspend (String) -> Unit
    ): Result<String> {
        val contents = JSONArray().put(
            JSONObject()
                .put("role", "user")
                .put("parts", parts)
        )
        return executeStreamContents(
            systemPrompt = systemPrompt,
            contents = contents,
            thinkingBudget = thinkingBudget,
            maxOutputTokens = maxOutputTokens,
            onPartialText = onPartialText
        )
    }

    private suspend fun executeStreamContents(
        systemPrompt: String,
        contents: JSONArray,
        thinkingBudget: Int,
        maxOutputTokens: Int = 8192,
        onPartialText: suspend (String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(PROXY_ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 60_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "text/event-stream")
                setRequestProperty("apikey", SupabaseBankSoalClient.SUPABASE_ANON_KEY)
                setRequestProperty("Authorization", "Bearer ${SupabaseBankSoalClient.SUPABASE_ANON_KEY}")
            }

            val genConfig = JSONObject().apply {
                put("temperature", 0.2)
                put("maxOutputTokens", maxOutputTokens)
                if (thinkingBudget >= 0) {
                    put("thinkingConfig", JSONObject().put("thinkingBudget", thinkingBudget))
                }
            }

            val geminiPayload = JSONObject().apply {
                put(
                    "system_instruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
                )
                put("contents", contents)
                put("generationConfig", genConfig)
            }

            val proxyEnvelope = JSONObject().apply {
                put("model", selectedModelId)
                put("stream", true)
                put("payload", geminiPayload)
            }

            conn.outputStream.use { os ->
                os.write(proxyEnvelope.toString().toByteArray(Charsets.UTF_8))
                os.flush()
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                Log.e("GeminiApiClient", "Stream HTTP $code body=${errBody.take(500)}")
                val apiMsg = try {
                    JSONObject(errBody).optJSONObject("error")?.optString("message")
                } catch (_: Exception) {
                    null
                }
                val friendly = when (code) {
                    429 -> "Batas pemakaian AI server sementara tercapai (HTTP 429). Coba lagi sebentar."
                    401, 403 -> "Akses Learnspace Cloud AI ditolak (HTTP $code)"
                    else -> apiMsg ?: "HTTP $code"
                }
                return@withContext Result.failure(GeminiHttpException(code, friendly))
            }

            val accumulated = StringBuilder()
            var lastEmitMs = 0L
            var hasPendingEmit = false
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val raw = line?.trim() ?: continue
                    if (!raw.startsWith("data:")) continue
                    val jsonStr = raw.removePrefix("data:").trim()
                    if (jsonStr.isEmpty() || jsonStr == "[DONE]") continue
                    try {
                        val chunkObj = JSONObject(jsonStr)
                        val cand0 = chunkObj.optJSONArray("candidates")?.optJSONObject(0)
                        val partsArr = cand0?.optJSONObject("content")?.optJSONArray("parts") ?: continue
                        var added = false
                        for (i in 0 until partsArr.length()) {
                            val part = partsArr.optJSONObject(i) ?: continue
                            if (part.optBoolean("thought", false)) continue
                            val t = part.optString("text")
                            if (t.isNotEmpty()) {
                                accumulated.append(t)
                                added = true
                            }
                        }
                        if (added) {
                            hasPendingEmit = true
                            val now = System.currentTimeMillis()
                            if (now - lastEmitMs >= 75L) {
                                lastEmitMs = now
                                hasPendingEmit = false
                                withContext(Dispatchers.Main) {
                                    onPartialText(accumulated.toString())
                                }
                            }
                        }
                    } catch (_: Exception) {
                        // Ignore malformed partial SSE frames
                    }
                }
            }

            if (hasPendingEmit && accumulated.isNotEmpty()) {
                withContext(Dispatchers.Main) {
                    onPartialText(accumulated.toString())
                }
            }

            val finalStr = accumulated.toString().trim()
            if (finalStr.isBlank()) {
                Result.failure(IllegalStateException("Respons Learnspace AI kosong."))
            } else {
                Result.success(finalStr)
            }
        } catch (e: Exception) {
            Log.e("GeminiApiClient", "Stream error: ${e.message}", e)
            val isTimeout = e is java.net.SocketTimeoutException ||
                (e.message?.contains("timeout", ignoreCase = true) == true) ||
                (e.message?.contains("Socket closed", ignoreCase = true) == true)
            if (isTimeout) {
                Result.failure(java.net.SocketTimeoutException("Koneksi ke Learnspace AI timeout. Periksa internet atau coba ulangi."))
            } else {
                Result.failure(e)
            }
        } finally {
            conn?.disconnect()
        }
    }

    private suspend fun callGenerateContent(
        systemPrompt: String,
        parts: JSONArray,
        expectJson: Boolean,
        temperature: Double,
        customSchema: JSONObject? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val first = callGenerateContentOnce(systemPrompt, parts, expectJson, temperature, customSchema)
        val firstErr = first.exceptionOrNull() as? GeminiHttpException
        if (first.isFailure && (firstErr?.statusCode == 429 || firstErr?.statusCode == 503)) {
            delay(2500L)
            callGenerateContentOnce(systemPrompt, parts, expectJson, temperature, customSchema)
        } else {
            first
        }
    }

    private fun callGenerateContentOnce(
        systemPrompt: String,
        parts: JSONArray,
        expectJson: Boolean,
        temperature: Double,
        customSchema: JSONObject? = null
    ): Result<String> {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(PROXY_ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 90_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("apikey", SupabaseBankSoalClient.SUPABASE_ANON_KEY)
                setRequestProperty("Authorization", "Bearer ${SupabaseBankSoalClient.SUPABASE_ANON_KEY}")
            }

            val genConfig = JSONObject().apply {
                put("temperature", temperature)
                put("maxOutputTokens", 8192)
                if (expectJson) {
                    put("responseMimeType", "application/json")
                    put(
                        "responseSchema",
                        customSchema ?: JSONObject().apply {
                            put("type", "OBJECT")
                            put(
                                "properties",
                                JSONObject().put(
                                    "cards",
                                    JSONObject().apply {
                                        put("type", "ARRAY")
                                        put(
                                            "items",
                                            JSONObject().apply {
                                                put("type", "OBJECT")
                                                put(
                                                    "properties",
                                                    JSONObject()
                                                        .put("front", JSONObject().put("type", "STRING"))
                                                        .put("back", JSONObject().put("type", "STRING"))
                                                        .put("hint", JSONObject().put("type", "STRING"))
                                                )
                                                put("required", JSONArray().put("front").put("back"))
                                            }
                                        )
                                    }
                                )
                            )
                            put("required", JSONArray().put("cards"))
                        }
                    )
                }
            }

            val geminiPayload = JSONObject().apply {
                put(
                    "system_instruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
                )
                put(
                    "contents",
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put("parts", parts)
                    )
                )
                put("generationConfig", genConfig)
            }

            val proxyEnvelope = JSONObject().apply {
                put("model", selectedModelId)
                put("stream", false)
                put("payload", geminiPayload)
            }

            conn.outputStream.use { os ->
                os.write(proxyEnvelope.toString().toByteArray(Charsets.UTF_8))
                os.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            Log.d("GeminiApiClient", "model=$selectedModelId code=$code len=${body.length}")

            if (code !in 200..299) {
                Log.e("GeminiApiClient", "HTTP $code body=${body.take(500)}")
                val apiMsg = try {
                    JSONObject(body).optJSONObject("error")?.optString("message")
                } catch (_: Exception) {
                    null
                }
                val friendly = when (code) {
                    429 -> "Batas pemakaian AI server sementara tercapai (HTTP 429). Coba lagi sebentar."
                    401, 403 -> "Akses Learnspace Cloud AI ditolak (HTTP $code)"
                    else -> apiMsg ?: "HTTP $code"
                }
                return Result.failure(GeminiHttpException(code, friendly))
            }

            val root = JSONObject(body)
            val cand0 = root.optJSONArray("candidates")?.optJSONObject(0)
            val partsArr = cand0?.optJSONObject("content")?.optJSONArray("parts")
            val textBuilder = StringBuilder()
            if (partsArr != null) {
                for (i in 0 until partsArr.length()) {
                    val part = partsArr.optJSONObject(i) ?: continue
                    if (part.optBoolean("thought", false)) continue
                    val t = part.optString("text")
                    if (t.isNotBlank()) textBuilder.append(t)
                }
            }
            val text = textBuilder.toString().trim()
            Log.d("GeminiApiClient", "callGenerateContent success text='${text.take(200)}'")

            if (text.isBlank()) {
                val finishReason = cand0?.optString("finishReason").orEmpty()
                Log.e("GeminiApiClient", "Empty text. finishReason=$finishReason body=${body.take(400)}")
                val reasonSuffix = if (finishReason.isNotBlank()) " ($finishReason)" else ""
                Result.failure(IllegalStateException("Respons Learnspace AI kosong$reasonSuffix."))
            } else {
                Result.success(text)
            }
        } catch (e: Exception) {
            Log.e("GeminiApiClient", "Request error: ${e.message}", e)
            val isTimeout = e is java.net.SocketTimeoutException ||
                (e.message?.contains("timeout", ignoreCase = true) == true) ||
                (e.message?.contains("Socket closed", ignoreCase = true) == true)
            if (isTimeout) {
                Result.failure(java.net.SocketTimeoutException("Koneksi ke Learnspace AI timeout. Periksa internet atau coba ulangi."))
            } else {
                Result.failure(e)
            }
        } finally {
            conn?.disconnect()
        }
    }

    private fun parseCardsJson(raw: String): List<GeneratedFlashcard> {
        val cleaned = raw.replace("```json", "").replace("```", "").trim()
        val jsonCandidate = extractJsonPayload(cleaned) ?: cleaned
        val results = mutableListOf<GeneratedFlashcard>()
        try {
            val parsed = JSONTokener(jsonCandidate).nextValue()
            val arr = when (parsed) {
                is JSONObject -> parsed.optJSONArray("cards")
                    ?: parsed.optJSONArray("flashcards")
                    ?: parsed.optJSONArray("items")
                is JSONArray -> parsed
                else -> null
            } ?: return emptyList()

            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val front = item.optString("front")
                    .ifBlank { item.optString("question") }
                    .trim()
                val back = item.optString("back")
                    .ifBlank { item.optString("answer") }
                    .trim()
                val hint = item.optString("hint", "").trim()
                if (front.isNotBlank() && back.isNotBlank()) {
                    results.add(GeneratedFlashcard(front = front, back = back, hint = hint))
                }
            }
        } catch (e: Exception) {
            Log.e("GeminiApiClient", "JSON parse failed: ${e.message} raw=${raw.take(300)}")
        }
        return results
    }

    private fun parseQuizResult(raw: String, fallbackTopic: String): GeneratedQuizResult {
        val cleaned = raw.replace("```json", "").replace("```", "").trim()
        val jsonCandidate = extractJsonPayload(cleaned) ?: cleaned
        val results = mutableListOf<GeneratedQuizQuestion>()
        var canonicalSubject = "Umum"
        var canonicalTopic = fallbackTopic.ifBlank { "Materi Umum" }
        var canonicalSubtopic = "Latihan Mandiri"
        var difficulty = "MEDIUM"

        try {
            val parsed = JSONTokener(jsonCandidate).nextValue()
            val obj = parsed as? JSONObject
            if (obj != null) {
                val subj = obj.optString("canonicalSubject", "").trim()
                if (subj.isNotBlank()) canonicalSubject = subj

                val top = obj.optString("canonicalTopic", "").trim()
                if (top.isNotBlank()) canonicalTopic = top

                val subtop = obj.optString("canonicalSubtopic", "").trim()
                if (subtop.isNotBlank()) canonicalSubtopic = subtop

                val diff = obj.optString("difficulty", "MEDIUM").uppercase().trim()
                if (diff in listOf("EASY", "MEDIUM", "HARD")) difficulty = diff
            }

            val arr = when (parsed) {
                is JSONObject -> parsed.optJSONArray("questions") ?: parsed.optJSONArray("items")
                is JSONArray -> parsed
                else -> null
            } ?: return GeneratedQuizResult(emptyList(), canonicalSubject, canonicalTopic, canonicalSubtopic, difficulty)

            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val question = item.optString("question").trim()
                val optsArr = item.optJSONArray("options") ?: continue
                val options = buildList {
                    for (j in 0 until optsArr.length()) {
                        val opt = optsArr.optString(j).trim()
                        if (opt.isNotEmpty()) add(opt)
                    }
                }
                if (question.isNotBlank() && options.size >= 2) {
                    val rawOptions = options.take(4)
                    val rawCorrectIdx = item.optInt("correctIndex", 0).coerceIn(0, rawOptions.lastIndex)
                    val hasPositionalRef = rawOptions.any { opt ->
                        val l = opt.lowercase()
                        l.contains("semua jawaban") || l.contains("semua benar") || l.contains("di atas") ||
                            l.contains("a dan b") || l.contains("b dan c")
                    }
                    val (finalOptions, finalCorrectIdx) = if (!hasPositionalRef && rawOptions.size >= 2) {
                        val indexed = rawOptions.mapIndexed { idx, opt -> opt to (idx == rawCorrectIdx) }.shuffled()
                        indexed.map { it.first } to indexed.indexOfFirst { it.second }.coerceAtLeast(0)
                    } else {
                        rawOptions to rawCorrectIdx
                    }
                    val explanation = item.optString("explanation", "").trim()
                    results.add(
                        GeneratedQuizQuestion(
                            question = question,
                            options = finalOptions,
                            correctIndex = finalCorrectIdx,
                            explanation = explanation
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.e("GeminiApiClient", "Quiz JSON parse failed: ${e.message} raw=${raw.take(300)}")
        }

        return GeneratedQuizResult(
            questions = results,
            canonicalSubject = canonicalSubject,
            canonicalTopic = canonicalTopic,
            canonicalSubtopic = canonicalSubtopic,
            difficulty = difficulty
        )
    }

    private fun parseQuizJson(raw: String): List<GeneratedQuizQuestion> {
        val cleaned = raw.replace("```json", "").replace("```", "").trim()
        val jsonCandidate = extractJsonPayload(cleaned) ?: cleaned
        val results = mutableListOf<GeneratedQuizQuestion>()
        try {
            val parsed = JSONTokener(jsonCandidate).nextValue()
            val arr = when (parsed) {
                is JSONObject -> parsed.optJSONArray("questions") ?: parsed.optJSONArray("items")
                is JSONArray -> parsed
                else -> null
            } ?: return emptyList()

            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val question = item.optString("question").trim()
                val optsArr = item.optJSONArray("options") ?: continue
                val options = buildList {
                    for (j in 0 until optsArr.length()) {
                        val opt = optsArr.optString(j).trim()
                        if (opt.isNotEmpty()) add(opt)
                    }
                }
                if (question.isNotBlank() && options.size >= 2) {
                    val rawOptions = options.take(4)
                    val rawCorrectIdx = item.optInt("correctIndex", 0).coerceIn(0, rawOptions.lastIndex)
                    val hasPositionalRef = rawOptions.any { opt ->
                        val l = opt.lowercase()
                        l.contains("semua jawaban") || l.contains("semua benar") || l.contains("di atas") ||
                            l.contains("a dan b") || l.contains("b dan c")
                    }
                    val (finalOptions, finalCorrectIdx) = if (!hasPositionalRef && rawOptions.size >= 2) {
                        val indexed = rawOptions.mapIndexed { idx, opt -> opt to (idx == rawCorrectIdx) }.shuffled()
                        indexed.map { it.first } to indexed.indexOfFirst { it.second }.coerceAtLeast(0)
                    } else {
                        rawOptions to rawCorrectIdx
                    }
                    val explanation = item.optString("explanation", "").trim()
                    results.add(
                        GeneratedQuizQuestion(
                            question = question,
                            options = finalOptions,
                            correctIndex = finalCorrectIdx,
                            explanation = explanation
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.e("GeminiApiClient", "Quiz JSON parse failed: ${e.message} raw=${raw.take(300)}")
        }
        return results
    }

    private fun extractJsonPayload(text: String): String? {
        val objStart = text.indexOf('{')
        val arrStart = text.indexOf('[')
        val start = when {
            objStart >= 0 && arrStart >= 0 -> minOf(objStart, arrStart)
            objStart >= 0 -> objStart
            arrStart >= 0 -> arrStart
            else -> return null
        }
        val endChar = if (text[start] == '{') '}' else ']'
        val end = text.lastIndexOf(endChar)
        return if (end > start) text.substring(start, end + 1) else null
    }
}

data class GeneratedQuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class GeneratedQuizResult(
    val questions: List<GeneratedQuizQuestion>,
    val canonicalSubject: String,
    val canonicalTopic: String,
    val canonicalSubtopic: String,
    val difficulty: String = "MEDIUM"
)

class GeminiHttpException(val statusCode: Int, message: String) : Exception(message)
