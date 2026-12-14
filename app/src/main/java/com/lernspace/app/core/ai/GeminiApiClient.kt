package com.lernspace.app.core.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.lernspace.app.core.supabase.SupabaseBankSoalClient
import com.lernspace.app.data.local.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

enum class AiProviderType(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val defaultModel: String,
    val defaultVisionModel: String
) {
    LEARNSPACE_CLOUD(
        id = "learnspace_cloud",
        displayName = "Learnspace Cloud Proxy",
        subtitle = "Default server (tanpa API key)",
        defaultModel = "gemini-3.5-flash-lite",
        defaultVisionModel = "gemini-3.5-flash-lite"
    ),
    GEMINI_DIRECT(
        id = "gemini_direct",
        displayName = "Google Gemini (Direct)",
        subtitle = "generativelanguage.googleapis.com",
        defaultModel = "gemini-2.5-flash",
        defaultVisionModel = "gemini-2.5-flash"
    ),
    GROQ_DIRECT(
        id = "groq_direct",
        displayName = "Groq (Direct)",
        subtitle = "api.groq.com (Llama 3.3 & Llama 4 Vision)",
        defaultModel = "llama-3.3-70b-versatile",
        defaultVisionModel = "meta-llama/llama-4-scout-17b-16e-instruct"
    ),
    OPENROUTER(
        id = "openrouter",
        displayName = "OpenRouter",
        subtitle = "openrouter.ai (Gateway multi-model)",
        defaultModel = "google/gemini-2.5-flash",
        defaultVisionModel = "google/gemini-2.5-flash"
    );

    companion object {
        fun fromId(id: String?): AiProviderType =
            entries.firstOrNull { it.id == id } ?: LEARNSPACE_CLOUD
    }
}

/**
 * Lightweight, zero-dependency AI REST client with multi-provider routing and auto-fallback:
 * Learnspace Cloud Proxy (default), Google Gemini Direct, Groq Direct, and OpenRouter.
 */
object GeminiApiClient {

    private const val PREFS_NAME = "lernspace_gemini_prefs"
    private const val KEY_MODEL_ID = "gemini_model_id"
    private const val KEY_PREFER_ONLINE = "prefer_gemini_online"
    private const val KEY_PRIMARY_PROVIDER = "ai_primary_provider"
    private const val KEY_AUTO_FALLBACK = "ai_auto_fallback"
    private const val PROXY_ENDPOINT = "https://34-168-192-235.sslip.io/v1/ai"
    private const val AUDIO_TRANSCRIPT_ENDPOINT = "https://34-168-192-235.sslip.io/v1/audio/transcriptions"

    val availableModels = listOf(
        "gemini-3.5-flash-lite" to "Learnspace Cloud AI (Qwen Vision + GPT-OSS 120B · Lite)",
        "gemini-3.5-flash" to "Learnspace Cloud AI (Qwen Vision + GPT-OSS 120B)"
    )

    var selectedModelId by mutableStateOf("gemini-3.5-flash-lite")
        private set
    var preferGeminiWhenOnline by mutableStateOf(true)
        private set
    var primaryProvider by mutableStateOf(AiProviderType.LEARNSPACE_CLOUD)
        private set
    var autoFallbackEnabled by mutableStateOf(true)
        private set
    val providerApiKeys = mutableStateMapOf<AiProviderType, String>()
    val providerModels = mutableStateMapOf<AiProviderType, String>()
    var lastUsedProviderLabel by mutableStateOf("")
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
        primaryProvider = AiProviderType.fromId(prefs.getString(KEY_PRIMARY_PROVIDER, AiProviderType.LEARNSPACE_CLOUD.id))
        autoFallbackEnabled = prefs.getBoolean(KEY_AUTO_FALLBACK, true)
        AiProviderType.entries.forEach { p ->
            if (p != AiProviderType.LEARNSPACE_CLOUD) {
                providerApiKeys[p] = prefs.getString("key_${p.id}", "")?.trim().orEmpty()
                providerModels[p] = prefs.getString("model_${p.id}", p.defaultModel)?.trim().orEmpty().ifBlank { p.defaultModel }
            }
        }
    }

    fun updatePrimaryProvider(context: Context, provider: AiProviderType) {
        primaryProvider = provider
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_PRIMARY_PROVIDER, provider.id).apply()
    }

    fun setAutoFallback(context: Context, enabled: Boolean) {
        autoFallbackEnabled = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AUTO_FALLBACK, enabled).apply()
    }

    fun updateProviderConfig(context: Context, provider: AiProviderType, apiKey: String, model: String) {
        val cleanKey = apiKey.trim()
        val cleanModel = model.trim().ifBlank { provider.defaultModel }
        providerApiKeys[provider] = cleanKey
        providerModels[provider] = cleanModel
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString("key_${provider.id}", cleanKey)
            .putString("model_${provider.id}", cleanModel)
            .apply()
    }

    fun isProviderConfigured(provider: AiProviderType): Boolean =
        provider == AiProviderType.LEARNSPACE_CLOUD || !providerApiKeys[provider].isNullOrBlank()

    fun getConfiguredProviders(): List<AiProviderType> =
        AiProviderType.entries.filter { isProviderConfigured(it) }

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

    data class GeneratedNoteLearnSuite(
        val summaryTitle: String,
        val summaryBullets: List<String>,
        val summaryFullMarkdown: String,
        val questions: List<GeneratedQuizQuestion>,
        val cards: List<GeneratedFlashcard>
    )

    suspend fun streamNoteLearnSuite(
        topicTitle: String,
        sourceText: String,
        imageBitmaps: List<Bitmap>,
        maxQuestions: Int = 8,
        maxCards: Int = 8,
        onProgress: suspend (GeneratedNoteLearnSuite) -> Unit
    ): Result<GeneratedNoteLearnSuite> = withContext(Dispatchers.IO) {
        val trimmed = sourceText.trim().take(5_000)
        if (trimmed.length < 15 && imageBitmaps.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Catatan masih terlalu sedikit untuk dibuatkan Summary & Practice."))
        }

        val systemPrompt = """
            Kamu adalah asisten belajar LearnSpace AI dalam Bahasa Indonesia.
            Baca SELURUH materi dari teks dan semua gambar halaman catatan, lalu hasilkan paket belajar lengkap dengan format TAG BERURUTAN PERSIS seperti di bawah ini (JANGAN bungkus dengan ```markdown atau JSON besar):

            [TITLE]
            <Judul singkat topik>

            [BULLETS]
            - <Poin inti 1 yang padat & jelas>
            - <Poin inti 2 yang padat & jelas>
            - <Poin inti 3 yang padat & jelas>
            - <Poin inti 4 yang padat & jelas>

            [SUMMARY]
            <Ringkasan KOMPREHENSIF, MENDALAM, dan RINCI dalam Markdown + KaTeX (${'$'}...${'$'}).
            Jelaskan seluruh sub-bab, definisi, aturan, rumus, langkah penyelesaian, dan contoh kasus/reaksi yang ada di semua halaman catatan secara terstruktur dengan heading `##` dan bullet points.
            Untuk persamaan reaksi atau aljabar, tulis dalam satu baris lurus tanpa `\\`.>

            [QUIZ]
            <Tepat $maxQuestions baris JSON terpisah (1 baris = 1 objek JSON valid, TANPA array `[` `]` atau koma di akhir baris). Acak posisi `correctIndex` merata di 0..3:>
            {"question":"...","options":["...","...","...","..."],"correctIndex":0,"explanation":"..."}

            [CARDS]
            <Tepat $maxCards baris JSON terpisah (1 baris = 1 objek JSON valid, TANPA array `[` `]` atau koma di akhir baris):>
            {"front":"...","back":"...","hint":"..."}
        """.trimIndent()

        val userPrompt = buildString {
            append("Topik: $topicTitle\n")
            if (imageBitmaps.isNotEmpty()) {
                append("Jumlah halaman gambar terlampir: ${imageBitmaps.size} halaman. Baca seluruh halaman.\n")
            }
            if (trimmed.isNotBlank()) {
                append("\nTeks catatan:\n$trimmed")
            }
        }

        val res = streamGenerateTextFromImages(
            systemPrompt = systemPrompt,
            userPrompt = userPrompt,
            imageBitmaps = imageBitmaps,
            thinkingBudget = 0,
            maxOutputTokens = 8192
        ) { partialText ->
            onProgress(parseProgressiveLearnStream(partialText, topicTitle, maxQuestions, maxCards))
        }

        res.map { finalText ->
            parseProgressiveLearnStream(finalText, topicTitle, maxQuestions, maxCards)
        }
    }

    private fun parseProgressiveLearnStream(
        raw: String,
        fallbackTitle: String,
        maxQuestions: Int,
        maxCards: Int
    ): GeneratedNoteLearnSuite {
        fun extractSection(tag: String, nextTags: List<String>): String {
            val startIdx = raw.indexOf(tag)
            if (startIdx == -1) return ""
            val contentStart = startIdx + tag.length
            val endIdx = nextTags
                .map { raw.indexOf(it, contentStart) }
                .filter { it != -1 }
                .minOrNull() ?: raw.length
            return raw.substring(contentStart, endIdx).trim()
        }

        val allTags = listOf("[TITLE]", "[BULLETS]", "[SUMMARY]", "[QUIZ]", "[CARDS]")
        val titleSec = extractSection("[TITLE]", allTags.drop(1))
        val title = titleSec.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
            .ifBlank { fallbackTitle }

        val bulletsSec = extractSection("[BULLETS]", allTags.drop(2))
        val bullets = bulletsSec.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("-") || it.startsWith("•") || it.startsWith("*") }
            .map { it.removePrefix("-").removePrefix("•").removePrefix("*").trim() }
            .filter { it.isNotBlank() }
            .take(5)
            .toList()

        val summaryMd = extractSection("[SUMMARY]", listOf("[QUIZ]", "[CARDS]"))
            .ifBlank { bullets.joinToString("\n") { "- $it" } }

        val quizSec = extractSection("[QUIZ]", listOf("[CARDS]"))
        val questions = mutableListOf<GeneratedQuizQuestion>()
        if (quizSec.isNotBlank()) {
            quizSec.lineSequence().forEach { line ->
                val clean = line.trim().removeSuffix(",")
                if (clean.startsWith("{") && clean.endsWith("}")) {
                    try {
                        val qObj = JSONObject(clean)
                        val opts = mutableListOf<String>()
                        qObj.optJSONArray("options")?.let { oArr ->
                            for (j in 0 until oArr.length()) opts.add(oArr.optString(j))
                        }
                        if (opts.size >= 2) {
                            questions.add(
                                GeneratedQuizQuestion(
                                    question = qObj.optString("question"),
                                    options = opts,
                                    correctIndex = qObj.optInt("correctIndex", 0).coerceIn(0, opts.lastIndex),
                                    explanation = qObj.optString("explanation")
                                )
                            )
                        }
                    } catch (_: Exception) {
                        // Partial/incomplete JSON line while streaming — skip until complete
                    }
                }
            }
        }

        val cardsSec = extractSection("[CARDS]", emptyList())
        val cards = mutableListOf<GeneratedFlashcard>()
        if (cardsSec.isNotBlank()) {
            cardsSec.lineSequence().forEach { line ->
                val clean = line.trim().removeSuffix(",")
                if (clean.startsWith("{") && clean.endsWith("}")) {
                    try {
                        val cObj = JSONObject(clean)
                        val front = cObj.optString("front").trim()
                        val back = cObj.optString("back").trim()
                        if (front.isNotEmpty() && back.isNotEmpty()) {
                            cards.add(
                                GeneratedFlashcard(
                                    front = front,
                                    back = back,
                                    hint = cObj.optString("hint").trim()
                                )
                            )
                        }
                    } catch (_: Exception) {
                    }
                }
            }
        }

        return GeneratedNoteLearnSuite(
            summaryTitle = title,
            summaryBullets = bullets,
            summaryFullMarkdown = summaryMd,
            questions = questions.take(maxQuestions),
            cards = cards.take(maxCards)
        )
    }

    suspend fun generateNoteLearnSuite(
        topicTitle: String,
        sourceText: String,
        imageBitmaps: List<Bitmap>,
        maxQuestions: Int = 8,
        maxCards: Int = 8
    ): Result<GeneratedNoteLearnSuite> = withContext(Dispatchers.IO) {
        val trimmed = sourceText.trim().take(4_500)
        if (trimmed.length < 15 && imageBitmaps.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Catatan masih terlalu sedikit untuk dibuatkan Summary & Practice."))
        }

        val systemPrompt = """
            Kamu adalah asisten belajar LearnSpace AI dalam Bahasa Indonesia.
            Berdasarkan SELURUH materi dari teks dan semua gambar halaman catatan yang diberikan, hasilkan satu paket belajar lengkap dalam JSON valid:
            1. summaryTitle: judul topik yang singkat & jelas.
            2. summaryBullets: tepat 4 poin ringkasan inti (masing-masing 1 kalimat padat).
            3. summaryFullMarkdown: ringkasan lengkap terstruktur dalam Markdown + KaTeX (${'$'}...${'$'}). Untuk persamaan reaksi/aljabar, tulis dalam satu baris tanpa `\\`.
            4. questions: tepat $maxQuestions soal pilihan ganda (4 opsi: index 0..3) yang relevan dengan materi catatan. Acak posisi `correctIndex` secara merata (0..3) dan sertakan `explanation` singkat.
            5. cards: tepat $maxCards kartu flashcard (`front`, `back`, `hint`) untuk active recall.
        """.trimIndent()

        val userPrompt = buildString {
            append("Topik: $topicTitle\n")
            if (imageBitmaps.isNotEmpty()) {
                append("Jumlah halaman gambar terlampir: ${imageBitmaps.size} halaman. Baca seluruh halaman.\n")
            }
            if (trimmed.isNotBlank()) {
                append("\nTeks catatan:\n$trimmed")
            }
        }

        val suiteSchema = JSONObject().apply {
            put("type", "OBJECT")
            put(
                "properties",
                JSONObject().apply {
                    put("summaryTitle", JSONObject().put("type", "STRING"))
                    put(
                        "summaryBullets",
                        JSONObject().apply {
                            put("type", "ARRAY")
                            put("items", JSONObject().put("type", "STRING"))
                        }
                    )
                    put("summaryFullMarkdown", JSONObject().put("type", "STRING"))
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
                                                JSONObject().apply {
                                                    put("type", "ARRAY")
                                                    put("items", JSONObject().put("type", "STRING"))
                                                }
                                            )
                                            .put("correctIndex", JSONObject().put("type", "INTEGER"))
                                            .put("explanation", JSONObject().put("type", "STRING"))
                                    )
                                    put("required", JSONArray().put("question").put("options").put("correctIndex"))
                                }
                            )
                        }
                    )
                    put(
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
                }
            )
            put("required", JSONArray().put("summaryTitle").put("summaryBullets").put("summaryFullMarkdown").put("questions").put("cards"))
        }

        val parts = buildPartsWithImages(userPrompt, imageBitmaps, jpegQuality = 68)
        val res = callGenerateContent(
            systemPrompt = systemPrompt,
            parts = parts,
            expectJson = true,
            temperature = 0.25,
            customSchema = suiteSchema
        )

        res.fold(
            onSuccess = { jsonText ->
                try {
                    val obj = JSONObject(jsonText)
                    val title = obj.optString("summaryTitle").ifBlank { topicTitle }
                    val bullets = mutableListOf<String>()
                    obj.optJSONArray("summaryBullets")?.let { arr ->
                        for (i in 0 until arr.length()) {
                            arr.optString(i).trim().takeIf { it.isNotEmpty() }?.let { bullets.add(it) }
                        }
                    }
                    val fullMd = obj.optString("summaryFullMarkdown").trim()
                        .ifBlank { bullets.joinToString("\n") { "- $it" } }

                    val questions = mutableListOf<GeneratedQuizQuestion>()
                    obj.optJSONArray("questions")?.let { qArr ->
                        for (i in 0 until qArr.length()) {
                            val qObj = qArr.optJSONObject(i) ?: continue
                            val opts = mutableListOf<String>()
                            qObj.optJSONArray("options")?.let { oArr ->
                                for (j in 0 until oArr.length()) opts.add(oArr.optString(j))
                            }
                            if (opts.size >= 2) {
                                questions.add(
                                    GeneratedQuizQuestion(
                                        question = qObj.optString("question"),
                                        options = opts,
                                        correctIndex = qObj.optInt("correctIndex", 0).coerceIn(0, opts.lastIndex),
                                        explanation = qObj.optString("explanation")
                                    )
                                )
                            }
                        }
                    }

                    val cards = parseCardsJson(jsonText)
                    Result.success(
                        GeneratedNoteLearnSuite(
                            summaryTitle = title,
                            summaryBullets = bullets.take(5),
                            summaryFullMarkdown = fullMd,
                            questions = questions.take(maxQuestions),
                            cards = cards.take(maxCards)
                        )
                    )
                } catch (e: Exception) {
                    Result.failure(IllegalStateException("Gagal memparsing hasil Learn AI: ${e.message}"))
                }
            },
            onFailure = { Result.failure(it) }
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
        imageBitmaps: List<Bitmap>,
        jpegQuality: Int = 78,
        readTimeoutMs: Int = 90_000,
        retryOnRateLimit: Boolean = true
    ): Result<String> = withContext(Dispatchers.IO) {
        val parts = buildPartsWithImages(userPrompt, imageBitmaps, jpegQuality = jpegQuality)
        callGenerateContent(
            systemPrompt = systemPrompt,
            parts = parts,
            expectJson = false,
            temperature = 0.25,
            readTimeoutMs = readTimeoutMs,
            retryOnRateLimit = retryOnRateLimit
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
     * Evaluates a Line-Numbered Snapshot (`[L1]`, `[L2]`, ...) for Socratic Red Pen step checking.
     * Forces explicit transcription (`readText`) and step-by-step arithmetic `verification` before `severity`.
     */
    suspend fun analyzeStepsWithRedPen(
        numberedSnapshot: Bitmap,
        lineCount: Int,
        subjectHint: String,
        language: AppLanguage,
        extraTextContext: String = ""
    ): Result<String> = withContext(Dispatchers.IO) {
        val redPenSchema = JSONObject().apply {
            put("type", "OBJECT")
            put(
                "properties",
                JSONObject()
                    .put("overallVerdict", JSONObject().put("type", "STRING"))
                    .put("summary", JSONObject().put("type", "STRING"))
                    .put(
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
                                            .put("lineNumber", JSONObject().put("type", "INTEGER"))
                                            .put("readText", JSONObject().put("type", "STRING"))
                                            .put("verification", JSONObject().put("type", "STRING"))
                                            .put("severity", JSONObject().put("type", "STRING"))
                                            .put("shortLabel", JSONObject().put("type", "STRING"))
                                            .put("socraticHint", JSONObject().put("type", "STRING"))
                                            .put("deeperHint", JSONObject().put("type", "STRING"))
                                            .put("conceptTag", JSONObject().put("type", "STRING"))
                                    )
                                    put(
                                        "required",
                                        JSONArray()
                                            .put("lineNumber")
                                            .put("readText")
                                            .put("verification")
                                            .put("severity")
                                            .put("shortLabel")
                                            .put("socraticHint")
                                    )
                                }
                            )
                        }
                    )
            )
            put("required", JSONArray().put("overallVerdict").put("summary").put("lines"))
        }

        val isIndonesian = language == AppLanguage.INDONESIAN
        val systemPrompt = if (isIndonesian) {
            """
                Kamu adalah "Socratic Red Pen", asisten pemeriksa langkah pengerjaan matematika, fisika, kimia, dan logika yang objektif dan sangat akurat dalam Bahasa Indonesia.
                ATURAN INPUT:
                - Setiap baris solusi diberi label `[L1]`, `[L2]`, ..., `[L$lineCount]` di sisi kiri baris tersebut.
                - Garis horizontal panjang dengan tanda `-` atau `+` di antara dua persamaan yang sejajar (tanpa label `L#`) adalah operasi **eliminasi vertikal** (kurangkan atau jumlahkan baris atas dengan baris bawahnya).
                - Teks tanpa label adalah konteks soal atau garis operasi.
                ATURAN PENILAIAN (MUTLAK — ANTI-HALUSINASI):
                1. Untuk SETIAP baris `1..$lineCount`, isi dulu `readText` (HANYA satu ekspresi ringkas yang tertulis di baris `L#` itu saja, jangan salin baris lain atau garis pemisah) lalu isi `verification` (1 kalimat bukti hitungan aljabar/aritmatika/kalkulus: apakah persamaan ini ekuivalen atau hasil operasi yang sah dari baris sebelumnya).
                2. BARIS DIANGGAP BENAR SAMPAI TERBUKTI SALAH: JANGAN PERNAH mengarang kesalahan atau memberi `WARNING` pada langkah yang sah!
                3. Persamaan soal awal (*given*), penulisan ulang persamaan soal untuk substitusi, atau penyederhanaan sah (seperti mengurangi kedua ruas dengan angka yang sama) WAJIB diberi `severity`: `"CORRECT"`.
                4. Hanya beri `"ERROR"` jika `verification` membuktikan adanya kesalahan hitung, tanda, atau logika yang nyata pada baris itu.
                5. JANGAN memberi `"WARNING"` pada baris awal atau langkah antara yang benar. Gunakan `"WARNING"` HANYA untuk dua kasus sah berikut:
                   (a) **Error merambat** pada baris SETELAH `ERROR` `Lk` yang salah semata-mata karena meneruskan angka keliru dari `Lk`.
                   (b) **Ketidaklengkapan penulisan** pada langkah/hasil akhir yang sebenarnya benar secara hitungan: misalnya **lupa konstanta integrasi `+ C` pada hasil akhir integral tak tentu** (`shortLabel`: `"Lupa konstanta + C"`), lupa tanda `±` saat menyelesaikan `x² = k` tanpa batas positif, atau lupa satuan fisika pada hasil akhir jika soal mencantumkan satuan. Jika hanya ada warning kelengkapan ini (tanpa `ERROR`), isi `overallVerdict` dengan `"INCOMPLETE"` (BUKAN `"ALL_CORRECT"`).
                6. Jika semua langkah `L1..L$lineCount` valid dan lengkap, `overallVerdict` WAJIB `"ALL_CORRECT"` dan seluruh `lines[]` berstatus `"CORRECT"`.
                7. `overallVerdict` hanya boleh: `ALL_CORRECT`, `NEEDS_FIX`, `INCOMPLETE`, atau `UNCLEAR`.
                8. Untuk `ERROR`/`WARNING`, tulis `shortLabel` (2-5 kata) dan `socraticHint` dalam Bahasa Indonesia yang menunjuk slip spesifik serta mengajukan 1 pertanyaan pemandu singkat TANPA membocorkan jawaban akhir. Isi `deeperHint` dengan petunjuk aturan/operasi yang lebih konkret (kosongkan jika `CORRECT`).
                9. Gunakan LaTeX standar (${'$'}...${'$'}) untuk ekspresi matematika dan balas HANYA JSON valid dengan struktur PERSIS seperti ini (WAJIB sertakan 1 objek di `lines` untuk setiap baris `1` sampai `$lineCount`):
                {
                  "overallVerdict": "ALL_CORRECT",
                  "summary": "Ringkasan 1 kalimat.",
                  "lines": [
                    {
                      "lineNumber": 1,
                      "readText": "${'$'}f(x) = x^2 + 6x - 8${'$'}",
                      "verification": "Persamaan awal yang diberikan.",
                      "severity": "CORRECT",
                      "shortLabel": "Langkah benar",
                      "socraticHint": "Fungsi awal tercatat dengan jelas.",
                      "deeperHint": "",
                      "conceptTag": "Fungsi Kuadrat"
                    }
                  ]
                }
            """.trimIndent()
        } else {
            """
                You are "Socratic Red Pen", an objective and rigorous step-by-step verifier for math, physics, chemistry, and logic in English.
                INPUT RULES:
                - Each solution step is labeled `[L1]`, `[L2]`, ..., `[L$lineCount]` at the left of its row.
                - An unlabeled horizontal bar with `-` or `+` between two aligned equations represents **vertical elimination** (subtract or add the lower equation from the upper equation).
                - Unlabeled printed text is problem context or an operation line.
                GRADING RULES (STRICT — ZERO FALSE POSITIVES):
                1. For EVERY line `1..$lineCount`, FIRST fill `readText` (ONLY the single concise expression written on line `L#` itself, never copying other lines or divider bars) and `verification` (1 concise algebraic/arithmetic/calculus check proving whether it follows validly from prior lines or given equations).
                2. INNOCENT UNTIL PROVEN GUILTY: NEVER invent fake mistakes and NEVER flag valid steps as `WARNING` or `ERROR`!
                3. Given problem equations, restating a given equation for substitution, or valid algebraic operations (e.g. subtracting the same constant from both sides, scaling an equation by a nonzero factor, vertical elimination) MUST be marked `"CORRECT"`.
                4. Mark `"ERROR"` ONLY when `verification` proves an actual arithmetic, sign, or logical error on that specific line.
                5. NEVER mark valid given equations or valid intermediate steps as `"WARNING"`. Use `"WARNING"` ONLY for these two valid cases:
                   (a) **Propagated errors** on lines AFTER an `"ERROR"` line `Lk` that are wrong solely because they carried forward the wrong number from `Lk`.
                   (b) **Completeness omissions** on an otherwise correct step/final answer: specifically **missing constant of integration `+ C` on the final result of an indefinite integral** (`shortLabel`: `"Missing + C"`), missing `±` when solving `x² = k` without a positive-only constraint, or missing physical units on a final numeric answer when units are given in the problem. When such a completeness `WARNING` exists (with zero `ERROR`s), set `overallVerdict` to `"INCOMPLETE"` (NOT `"ALL_CORRECT"`).
                6. If all steps `L1..L$lineCount` are mathematically valid and complete, `overallVerdict` MUST be `"ALL_CORRECT"` and all `lines[]` MUST have `severity: "CORRECT"`.
                7. `overallVerdict` must be one of: `ALL_CORRECT`, `NEEDS_FIX`, `INCOMPLETE`, or `UNCLEAR`.
                8. For `ERROR`/`WARNING`, write `shortLabel` (2-5 words) and `socraticHint` strictly in English pointing to the slip with a short Socratic guiding question WITHOUT spoiling the final answer; put a concrete operation clue in `deeperHint` (empty string if `CORRECT`). For `CORRECT`, write `shortLabel` in English (e.g., "Valid step").
                9. Use standard inline LaTeX (${'$'}...${'$'}) for math and reply ONLY with valid JSON using these EXACT keys (MUST include 1 object in `lines` for EVERY line `1` through `$lineCount`):
                {
                  "overallVerdict": "ALL_CORRECT",
                  "summary": "One-sentence summary.",
                  "lines": [
                    {
                      "lineNumber": 1,
                      "readText": "${'$'}f(x) = x^2 + 6x - 8${'$'}",
                      "verification": "Given initial function.",
                      "severity": "CORRECT",
                      "shortLabel": "Valid step",
                      "socraticHint": "Initial function is stated clearly.",
                      "deeperHint": "",
                      "conceptTag": "Derivative"
                    }
                  ]
                }
            """.trimIndent()
        }

        val userPrompt = buildString {
            if (isIndonesian) {
                append("Periksa langkah pengerjaan pada gambar berlabel [L1] sampai [L$lineCount] ini. Verifikasi setiap baris dengan teliti sebelum menentukan severity.")
                if (subjectHint.isNotBlank()) {
                    append("\nMata pelajaran/kuliah: ").append(subjectHint.trim())
                }
                if (extraTextContext.isNotBlank()) {
                    append("\nKonteks teks kotak catatan:\n").append(extraTextContext.trim())
                }
            } else {
                append("Verify the solution steps in this image labeled [L1] through [L$lineCount]. Check every line's arithmetic and algebra before assigning severity.")
                if (subjectHint.isNotBlank()) {
                    append("\nSubject: ").append(subjectHint.trim())
                }
                if (extraTextContext.isNotBlank()) {
                    append("\nAdditional text box context:\n").append(extraTextContext.trim())
                }
            }
        }

        val parts = buildPartsWithImages(userPrompt, listOf(numberedSnapshot), jpegQuality = 88)
        callGenerateContent(
            systemPrompt = systemPrompt,
            parts = parts,
            expectJson = true,
            temperature = 0.1,
            customSchema = redPenSchema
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
        if (primaryProvider != AiProviderType.LEARNSPACE_CLOUD) {
            val fallbackRes = executeContentsAcrossProviders(
                systemPrompt = systemPrompt,
                contents = contents,
                maxOutputTokens = maxOutputTokens,
                skipPrimaryProxy = false
            )
            fallbackRes.onSuccess { text -> onPartialText(text) }
            return@withContext fallbackRes
        }

        val streamRes = executeProxyStreamOnce(
            systemPrompt = systemPrompt,
            contents = contents,
            thinkingBudget = thinkingBudget,
            maxOutputTokens = maxOutputTokens,
            onPartialText = onPartialText
        )
        if (streamRes.isSuccess) {
            lastUsedProviderLabel = "${AiProviderType.LEARNSPACE_CLOUD.displayName} ($selectedModelId)"
            return@withContext streamRes
        }

        if (autoFallbackEnabled) {
            Log.w("GeminiApiClient", "Stream primary failed (${streamRes.exceptionOrNull()?.message}); trying fallback providers...")
            val fallbackRes = executeContentsAcrossProviders(
                systemPrompt = systemPrompt,
                contents = contents,
                maxOutputTokens = maxOutputTokens,
                skipPrimaryProxy = true
            )
            if (fallbackRes.isSuccess) {
                fallbackRes.onSuccess { text -> onPartialText(text) }
                return@withContext fallbackRes
            }
        }
        streamRes
    }

    private suspend fun executeContentsAcrossProviders(
        systemPrompt: String,
        contents: JSONArray,
        maxOutputTokens: Int,
        skipPrimaryProxy: Boolean
    ): Result<String> {
        val targets = buildProviderTargets()
        var lastRes: Result<String> = Result.failure(IllegalStateException("Tidak ada AI provider aktif."))
        for ((idx, target) in targets.withIndex()) {
            val (provider, model) = target
            if (skipPrimaryProxy && idx == 0 && provider == AiProviderType.LEARNSPACE_CLOUD) continue
            val res = when (provider) {
                AiProviderType.LEARNSPACE_CLOUD -> callContentsProxyOnce(
                    systemPrompt = systemPrompt,
                    contents = contents,
                    maxOutputTokens = maxOutputTokens,
                    modelId = model
                )
                AiProviderType.GEMINI_DIRECT -> callContentsGeminiDirectOnce(
                    systemPrompt = systemPrompt,
                    contents = contents,
                    expectJson = false,
                    temperature = 0.2,
                    customSchema = null,
                    maxOutputTokens = maxOutputTokens,
                    readTimeoutMs = 90_000,
                    modelId = model
                )
                AiProviderType.GROQ_DIRECT -> callContentsOpenAiCompatibleOnce(
                    endpoint = "https://api.groq.com/openai/v1/chat/completions",
                    apiKey = providerApiKeys[provider].orEmpty(),
                    provider = provider,
                    model = model,
                    systemPrompt = systemPrompt,
                    contents = contents,
                    expectJson = false,
                    temperature = 0.2,
                    maxOutputTokens = maxOutputTokens,
                    readTimeoutMs = 90_000
                )
                AiProviderType.OPENROUTER -> callContentsOpenAiCompatibleOnce(
                    endpoint = "https://openrouter.ai/api/v1/chat/completions",
                    apiKey = providerApiKeys[provider].orEmpty(),
                    provider = provider,
                    model = model,
                    systemPrompt = systemPrompt,
                    contents = contents,
                    expectJson = false,
                    temperature = 0.2,
                    maxOutputTokens = maxOutputTokens,
                    readTimeoutMs = 90_000
                )
            }
            if (res.isSuccess) {
                lastUsedProviderLabel = "${provider.displayName} ($model)"
                return res
            }
            lastRes = res
        }
        return lastRes
    }

    private suspend fun executeProxyStreamOnce(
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

    private fun buildProviderTargets(): List<Pair<AiProviderType, String>> {
        val list = mutableListOf<Pair<AiProviderType, String>>()
        val primary = primaryProvider
        val primaryModel = when (primary) {
            AiProviderType.LEARNSPACE_CLOUD -> selectedModelId
            else -> providerModels[primary]?.takeIf { it.isNotBlank() } ?: primary.defaultModel
        }
        if (isProviderConfigured(primary)) {
            list.add(primary to primaryModel)
        }
        if (autoFallbackEnabled) {
            // If primary is Learnspace Cloud, also try the alternate proxy model on 502/429
            if (primary == AiProviderType.LEARNSPACE_CLOUD) {
                val alt = if (selectedModelId == "gemini-3.5-flash-lite") "gemini-3.5-flash" else "gemini-3.5-flash-lite"
                list.add(AiProviderType.LEARNSPACE_CLOUD to alt)
            }
            for (p in AiProviderType.entries) {
                if (p == primary || !isProviderConfigured(p)) continue
                val m = if (p == AiProviderType.LEARNSPACE_CLOUD) selectedModelId
                else providerModels[p]?.takeIf { it.isNotBlank() } ?: p.defaultModel
                list.add(p to m)
            }
        }
        if (list.isEmpty()) {
            list.add(AiProviderType.LEARNSPACE_CLOUD to selectedModelId)
        }
        return list
    }

    private fun shouldFailover(res: Result<String>): Boolean {
        if (res.isSuccess) return false
        val err = res.exceptionOrNull()
        val code = (err as? GeminiHttpException)?.statusCode
        return code == 429 || code == 502 || code == 503 || code == 504 ||
            err is java.net.SocketTimeoutException ||
            err is java.io.IOException
    }

    suspend fun testProviderConnection(provider: AiProviderType): Result<String> = withContext(Dispatchers.IO) {
        val parts = JSONArray().put(JSONObject().put("text", "Jawab singkat 'OK' saja."))
        val model = if (provider == AiProviderType.LEARNSPACE_CLOUD) selectedModelId
        else providerModels[provider]?.takeIf { it.isNotBlank() } ?: provider.defaultModel
        callSingleProvider(
            provider = provider,
            modelOverride = model,
            systemPrompt = "Jawab 1 kata.",
            parts = parts,
            expectJson = false,
            temperature = 0.1,
            customSchema = null,
            readTimeoutMs = 20_000
        )
    }

    private suspend fun callGenerateContent(
        systemPrompt: String,
        parts: JSONArray,
        expectJson: Boolean,
        temperature: Double,
        customSchema: JSONObject? = null,
        readTimeoutMs: Int = 90_000,
        retryOnRateLimit: Boolean = true
    ): Result<String> = withContext(Dispatchers.IO) {
        val targets = buildProviderTargets()
        var lastResult: Result<String> = Result.failure(IllegalStateException("Tidak ada AI provider aktif."))

        for ((index, target) in targets.withIndex()) {
            val (provider, model) = target
            val res = callSingleProvider(
                provider = provider,
                modelOverride = model,
                systemPrompt = systemPrompt,
                parts = parts,
                expectJson = expectJson,
                temperature = temperature,
                customSchema = customSchema,
                readTimeoutMs = readTimeoutMs
            )
            if (res.isSuccess) {
                lastUsedProviderLabel = "${provider.displayName} ($model)"
                return@withContext res
            }
            lastResult = res
            if (!shouldFailover(res) && index < targets.lastIndex) {
                // Even on non-network errors (e.g., 400/401 on a misconfigured key), continue to next fallback
                Log.w("GeminiApiClient", "Provider $provider ($model) failed: ${res.exceptionOrNull()?.message}; failing over...")
                continue
            }
            Log.w("GeminiApiClient", "Provider $provider ($model) failed (${res.exceptionOrNull()?.message}); trying next...")
        }

        // Only delay-retry if single provider & retryOnRateLimit
        val firstErr = lastResult.exceptionOrNull() as? GeminiHttpException
        if (retryOnRateLimit && targets.size == 1 && (firstErr?.statusCode == 429 || firstErr?.statusCode == 503)) {
            delay(2500L)
            val (p, m) = targets.first()
            return@withContext callSingleProvider(p, m, systemPrompt, parts, expectJson, temperature, customSchema, readTimeoutMs)
        }
        lastResult
    }

    private fun callSingleProvider(
        provider: AiProviderType,
        modelOverride: String,
        systemPrompt: String,
        parts: JSONArray,
        expectJson: Boolean,
        temperature: Double,
        customSchema: JSONObject?,
        readTimeoutMs: Int
    ): Result<String> {
        return when (provider) {
            AiProviderType.LEARNSPACE_CLOUD -> callGenerateContentOnce(
                systemPrompt, parts, expectJson, temperature, customSchema, readTimeoutMs, modelOverride
            )
            AiProviderType.GEMINI_DIRECT -> callGeminiDirectOnce(
                systemPrompt, parts, expectJson, temperature, customSchema, readTimeoutMs, modelOverride
            )
            AiProviderType.GROQ_DIRECT -> callOpenAiCompatibleOnce(
                endpoint = "https://api.groq.com/openai/v1/chat/completions",
                apiKey = providerApiKeys[provider].orEmpty(),
                provider = provider,
                model = modelOverride,
                systemPrompt = systemPrompt,
                parts = parts,
                expectJson = expectJson,
                temperature = temperature,
                readTimeoutMs = readTimeoutMs
            )
            AiProviderType.OPENROUTER -> callOpenAiCompatibleOnce(
                endpoint = "https://openrouter.ai/api/v1/chat/completions",
                apiKey = providerApiKeys[provider].orEmpty(),
                provider = provider,
                model = modelOverride,
                systemPrompt = systemPrompt,
                parts = parts,
                expectJson = expectJson,
                temperature = temperature,
                readTimeoutMs = readTimeoutMs
            )
        }
    }

    private fun callGenerateContentOnce(
        systemPrompt: String,
        parts: JSONArray,
        expectJson: Boolean,
        temperature: Double,
        customSchema: JSONObject? = null,
        readTimeoutMs: Int = 90_000,
        modelId: String = selectedModelId
    ): Result<String> {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(PROXY_ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = readTimeoutMs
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
                put("model", modelId)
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

    private fun callContentsProxyOnce(
        systemPrompt: String,
        contents: JSONArray,
        maxOutputTokens: Int,
        modelId: String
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
            val geminiPayload = JSONObject().apply {
                put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
                put("contents", contents)
                put("generationConfig", JSONObject().put("temperature", 0.2).put("maxOutputTokens", maxOutputTokens))
            }
            val envelope = JSONObject().put("model", modelId).put("stream", false).put("payload", geminiPayload)
            conn.outputStream.use { os -> os.write(envelope.toString().toByteArray(Charsets.UTF_8)); os.flush() }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            if (code !in 200..299) {
                val apiMsg = runCatching { JSONObject(body).optJSONObject("error")?.optString("message") }.getOrNull()
                return Result.failure(GeminiHttpException(code, apiMsg ?: "HTTP $code"))
            }
            parseGeminiCandidatesText(body)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    private fun callGeminiDirectOnce(
        systemPrompt: String,
        parts: JSONArray,
        expectJson: Boolean,
        temperature: Double,
        customSchema: JSONObject?,
        readTimeoutMs: Int,
        modelId: String
    ): Result<String> {
        val contents = JSONArray().put(JSONObject().put("role", "user").put("parts", parts))
        return callContentsGeminiDirectOnce(
            systemPrompt = systemPrompt,
            contents = contents,
            expectJson = expectJson,
            temperature = temperature,
            customSchema = customSchema,
            maxOutputTokens = 8192,
            readTimeoutMs = readTimeoutMs,
            modelId = modelId
        )
    }

    private fun callContentsGeminiDirectOnce(
        systemPrompt: String,
        contents: JSONArray,
        expectJson: Boolean,
        temperature: Double,
        customSchema: JSONObject?,
        maxOutputTokens: Int,
        readTimeoutMs: Int,
        modelId: String
    ): Result<String> {
        val apiKey = providerApiKeys[AiProviderType.GEMINI_DIRECT].orEmpty().trim()
        if (apiKey.isBlank()) return Result.failure(IllegalStateException("API key Google Gemini belum diisi."))
        var conn: HttpURLConnection? = null
        return try {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent?key=$apiKey"
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = readTimeoutMs
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            val genConfig = JSONObject().apply {
                put("temperature", temperature)
                put("maxOutputTokens", maxOutputTokens)
                if (expectJson) {
                    put("responseMimeType", "application/json")
                    if (customSchema != null) put("responseSchema", customSchema)
                }
            }
            val payload = JSONObject().apply {
                put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
                put("contents", contents)
                put("generationConfig", genConfig)
            }
            conn.outputStream.use { os -> os.write(payload.toString().toByteArray(Charsets.UTF_8)); os.flush() }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            Log.d("GeminiApiClient", "GeminiDirect model=$modelId code=$code len=${body.length}")
            if (code !in 200..299) {
                val apiMsg = runCatching { JSONObject(body).optJSONObject("error")?.optString("message") }.getOrNull()
                return Result.failure(GeminiHttpException(code, apiMsg ?: "Gemini Direct HTTP $code"))
            }
            parseGeminiCandidatesText(body)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    private fun callOpenAiCompatibleOnce(
        endpoint: String,
        apiKey: String,
        provider: AiProviderType,
        model: String,
        systemPrompt: String,
        parts: JSONArray,
        expectJson: Boolean,
        temperature: Double,
        readTimeoutMs: Int
    ): Result<String> {
        val contents = JSONArray().put(JSONObject().put("role", "user").put("parts", parts))
        return callContentsOpenAiCompatibleOnce(
            endpoint = endpoint,
            apiKey = apiKey,
            provider = provider,
            model = model,
            systemPrompt = systemPrompt,
            contents = contents,
            expectJson = expectJson,
            temperature = temperature,
            maxOutputTokens = 4096,
            readTimeoutMs = readTimeoutMs
        )
    }

    private fun callContentsOpenAiCompatibleOnce(
        endpoint: String,
        apiKey: String,
        provider: AiProviderType,
        model: String,
        systemPrompt: String,
        contents: JSONArray,
        expectJson: Boolean,
        temperature: Double,
        maxOutputTokens: Int,
        readTimeoutMs: Int
    ): Result<String> {
        if (apiKey.isBlank()) return Result.failure(IllegalStateException("API key ${provider.displayName} belum diisi."))
        var hasImages = false
        val messages = JSONArray()
        if (systemPrompt.isNotBlank()) {
            messages.put(JSONObject().put("role", "system").put("content", systemPrompt))
        }
        for (i in 0 until contents.length()) {
            val turn = contents.optJSONObject(i) ?: continue
            val role = when (turn.optString("role")) {
                "model", "assistant" -> "assistant"
                else -> "user"
            }
            val turnParts = turn.optJSONArray("parts") ?: continue
            val contentArray = JSONArray()
            val textOnly = StringBuilder()
            var turnHasImage = false
            for (j in 0 until turnParts.length()) {
                val p = turnParts.optJSONObject(j) ?: continue
                val inlineData = p.optJSONObject("inline_data")
                if (inlineData != null) {
                    val mime = inlineData.optString("mime_type", "image/jpeg")
                    val b64 = inlineData.optString("data")
                    if (b64.isNotBlank()) {
                        hasImages = true
                        turnHasImage = true
                        contentArray.put(
                            JSONObject()
                                .put("type", "image_url")
                                .put("image_url", JSONObject().put("url", "data:$mime;base64,$b64"))
                        )
                    }
                } else {
                    val t = p.optString("text")
                    if (t.isNotBlank()) {
                        textOnly.append(t)
                        contentArray.put(JSONObject().put("type", "text").put("text", t))
                    }
                }
            }
            if (turnHasImage) {
                messages.put(JSONObject().put("role", role).put("content", contentArray))
            } else if (textOnly.isNotEmpty()) {
                messages.put(JSONObject().put("role", role).put("content", textOnly.toString()))
            }
        }

        val effectiveModel = if (hasImages && provider == AiProviderType.GROQ_DIRECT && model == provider.defaultModel) {
            provider.defaultVisionModel
        } else {
            model.ifBlank { if (hasImages) provider.defaultVisionModel else provider.defaultModel }
        }

        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = readTimeoutMs
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Authorization", "Bearer $apiKey")
                if (provider == AiProviderType.OPENROUTER) {
                    setRequestProperty("HTTP-Referer", "https://lernspace.app")
                    setRequestProperty("X-Title", "Learnspace")
                }
            }
            val payload = JSONObject().apply {
                put("model", effectiveModel)
                put("messages", messages)
                put("temperature", temperature)
                put("max_tokens", maxOutputTokens)
                if (expectJson) {
                    put("response_format", JSONObject().put("type", "json_object"))
                }
            }
            conn.outputStream.use { os -> os.write(payload.toString().toByteArray(Charsets.UTF_8)); os.flush() }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            Log.d("GeminiApiClient", "${provider.id} model=$effectiveModel code=$code len=${body.length}")
            if (code !in 200..299) {
                val apiMsg = runCatching { JSONObject(body).optJSONObject("error")?.optString("message") }.getOrNull()
                return Result.failure(GeminiHttpException(code, apiMsg ?: "${provider.displayName} HTTP $code"))
            }
            val root = JSONObject(body)
            val content = root.optJSONArray("choices")?.optJSONObject(0)
                ?.optJSONObject("message")?.optString("content")?.trim().orEmpty()
            if (content.isBlank()) {
                Result.failure(IllegalStateException("Respons ${provider.displayName} kosong."))
            } else {
                Result.success(content)
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    private fun parseGeminiCandidatesText(body: String): Result<String> {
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
        return if (text.isBlank()) {
            val finishReason = cand0?.optString("finishReason").orEmpty()
            val reasonSuffix = if (finishReason.isNotBlank()) " ($finishReason)" else ""
            Result.failure(IllegalStateException("Respons AI kosong$reasonSuffix."))
        } else {
            Result.success(text)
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

    suspend fun runAgentStep(
        systemPrompt: String,
        prompt: String,
        images: List<Bitmap> = emptyList()
    ): Result<String> {
        val parts = JSONArray().apply {
            for (bmp in images) {
                if (!bmp.isRecycled) {
                    try {
                        val maxDim = 720
                        val scaled = if (bmp.width > maxDim || bmp.height > maxDim) {
                            val ratio = minOf(maxDim.toFloat() / bmp.width, maxDim.toFloat() / bmp.height)
                            Bitmap.createScaledBitmap(
                                bmp,
                                (bmp.width * ratio).toInt().coerceAtLeast(1),
                                (bmp.height * ratio).toInt().coerceAtLeast(1),
                                true
                            )
                        } else bmp
                        val baos = ByteArrayOutputStream()
                        scaled.compress(Bitmap.CompressFormat.JPEG, 55, baos)
                        if (scaled !== bmp) scaled.recycle()
                        val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                        put(
                            JSONObject().put(
                                "inline_data",
                                JSONObject().put("mime_type", "image/jpeg").put("data", b64)
                            )
                        )
                    } catch (_: Exception) {}
                }
            }
            put(JSONObject().apply { put("text", prompt) })
        }
        return callGenerateContent(
            systemPrompt = systemPrompt,
            parts = parts,
            expectJson = true,
            temperature = 0.2
        )
    }

    suspend fun transcribeAudio(
        audioFile: java.io.File,
        language: String = ""
    ): Result<AudioTranscriptResult> = withContext(Dispatchers.IO) {
        if (!audioFile.exists() || audioFile.length() <= 0L) {
            return@withContext Result.failure(IllegalStateException("File rekaman audio tidak ditemukan."))
        }
        var conn: HttpURLConnection? = null
        try {
            val bytes = audioFile.readBytes()
            val base64Audio = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val bodyJson = JSONObject().apply {
                put("audioBase64", base64Audio)
                put("mimeType", "audio/mp4")
                put("fileName", audioFile.name)
                if (language.isNotBlank()) put("language", language)
            }
            conn = (URL(AUDIO_TRANSCRIPT_ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 90_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            conn.outputStream.use { os ->
                os.write(bodyJson.toString().toByteArray(Charsets.UTF_8))
                os.flush()
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val respText = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val errMsg = try {
                    JSONObject(respText).optJSONObject("error")?.optString("message").orEmpty()
                } catch (_: Exception) { "" }
                val message = when {
                    code == 404 -> "Server proxy belum di-update untuk transkrip audio (404)."
                    errMsg.isNotBlank() -> errMsg
                    else -> "Gagal transkrip audio (HTTP $code)."
                }
                return@withContext Result.failure(GeminiHttpException(code, message))
            }
            val obj = JSONObject(respText)
            val fullText = obj.optString("text").trim()
            val lang = obj.optString("language").trim()
            val durationMs = obj.optLong("durationMs", 0L)
            val segs = mutableListOf<AudioTranscriptSegment>()
            obj.optJSONArray("segments")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val s = arr.optJSONObject(i) ?: continue
                    val t = s.optString("text").trim()
                    if (t.isNotEmpty()) {
                        segs.add(
                            AudioTranscriptSegment(
                                startMs = s.optLong("startMs", 0L),
                                endMs = s.optLong("endMs", 0L),
                                text = t
                            )
                        )
                    }
                }
            }
            if (segs.isEmpty() && fullText.isNotBlank()) {
                segs.add(AudioTranscriptSegment(startMs = 0L, endMs = durationMs, text = fullText))
            }
            Result.success(
                AudioTranscriptResult(
                    text = fullText,
                    language = lang,
                    durationMs = durationMs,
                    segments = segs
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }
}

data class AudioTranscriptSegment(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

data class AudioTranscriptResult(
    val text: String,
    val language: String = "",
    val durationMs: Long = 0L,
    val segments: List<AudioTranscriptSegment> = emptyList()
)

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
