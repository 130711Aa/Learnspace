package com.lernspace.app.core.sync

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.lernspace.app.data.local.AcademicDatabaseManager
import com.lernspace.app.data.local.NoteStorageManager
import com.lernspace.app.data.repository.AcademicWorkspaceState
import com.lernspace.app.data.repository.FlashcardDeckUi
import com.lernspace.app.data.repository.FlashcardUi
import com.lernspace.app.data.repository.PlannerItemUi
import com.lernspace.app.data.repository.ScheduleType
import com.lernspace.app.data.repository.TaskUiModel
import com.lernspace.app.data.repository.WeeklyClassUi
import com.lernspace.app.ui.learning.LearningFolderUi
import com.lernspace.app.ui.learning.SubjectUi
import com.lernspace.app.ui.learning.TopicStatus
import com.lernspace.app.ui.learning.TopicUi
import com.lernspace.app.ui.workspace.model.NoteCanvasType
import com.lernspace.app.ui.workspace.model.NotePageData
import com.lernspace.app.ui.workspace.model.NoteUiModel
import com.lernspace.app.ui.workspace.model.PaperColor
import com.lernspace.app.ui.workspace.model.PaperStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Incremental Per-Note Google Drive Sync Engine using Google Drive REST API v3
 * and the private `appDataFolder` space (non-sensitive `drive.appdata` scope).
 *
 * Each user stores their own notes in their own Google Drive (15 GB free),
 * and only notes whose local fingerprint actually changed are uploaded or downloaded.
 */
object GoogleDriveSyncManager {

    private const val PREFS_NAME = "learnspace_gdrive_sync"
    private const val KEY_CONNECTED = "is_connected"
    private const val KEY_EMAIL = "connected_email"
    private const val KEY_LAST_SYNC_AT = "last_sync_at"
    private const val KEY_LAST_SYNC_SUMMARY = "last_sync_summary"
    private const val KEY_SYNCED_COUNT = "synced_note_count"
    private const val KEY_AUTO_SYNC = "auto_sync_enabled"
    private const val KEY_INCLUDE_PDF = "include_pdf_in_sync"
    private const val KEY_FINGERPRINTS = "synced_fingerprints_json"
    private const val KEY_TIMESTAMPS = "synced_timestamps_json"
    private const val KEY_META_FP = "synced_meta_fp"
    private const val KEY_META_TS = "synced_meta_ts"

    private const val MANIFEST_FILE_NAME = "learnspace_sync_manifest.json"
    private const val WORKSPACE_META_FILE_NAME = "learnspace_workspace_meta.json"
    private const val NOTE_FILE_PREFIX = "note_"
    private const val NOTE_FILE_SUFFIX = ".lnote"

    private const val DRIVE_FILES_API = "https://www.googleapis.com/drive/v3/files"
    private const val DRIVE_UPLOAD_API = "https://www.googleapis.com/upload/drive/v3/files"
    private const val USERINFO_API = "https://www.googleapis.com/oauth2/v3/userinfo"

    private const val SCOPE_DRIVE_APPDATA = "https://www.googleapis.com/auth/drive.appdata"
    private const val SCOPE_EMAIL = "https://www.googleapis.com/auth/userinfo.email"

    // Observable Compose UI State
    var isConnected by mutableStateOf(false)
        private set
    var connectedEmail by mutableStateOf<String?>(null)
        private set
    var isSyncing by mutableStateOf(false)
        private set
    var syncProgressText by mutableStateOf<String?>(null)
        private set
    var lastSyncAtMs by mutableLongStateOf(0L)
        private set
    var lastSyncSummary by mutableStateOf<String?>(null)
        private set
    var lastSyncError by mutableStateOf<String?>(null)
        private set
    var syncedNoteCount by mutableIntStateOf(0)
        private set
    var autoSyncEnabled by mutableStateOf(true)
        private set
    var includePdfInSync by mutableStateOf(false)
        private set

    private var isInitialized = false

    fun init(context: Context) {
        if (isInitialized) return
        val prefs = prefs(context)
        isConnected = prefs.getBoolean(KEY_CONNECTED, false)
        connectedEmail = prefs.getString(KEY_EMAIL, null)
        lastSyncAtMs = prefs.getLong(KEY_LAST_SYNC_AT, 0L)
        lastSyncSummary = prefs.getString(KEY_LAST_SYNC_SUMMARY, null)
        syncedNoteCount = prefs.getInt(KEY_SYNCED_COUNT, 0)
        autoSyncEnabled = prefs.getBoolean(KEY_AUTO_SYNC, true)
        includePdfInSync = prefs.getBoolean(KEY_INCLUDE_PDF, false)
        isInitialized = true
    }

    fun setAutoSync(context: Context, enabled: Boolean) {
        autoSyncEnabled = enabled
        prefs(context).edit().putBoolean(KEY_AUTO_SYNC, enabled).apply()
    }

    fun setIncludePdf(context: Context, enabled: Boolean) {
        includePdfInSync = enabled
        prefs(context).edit().putBoolean(KEY_INCLUDE_PDF, enabled).apply()
    }

    fun disconnect(context: Context) {
        isConnected = false
        connectedEmail = null
        lastSyncError = null
        syncProgressText = null
        prefs(context).edit()
            .putBoolean(KEY_CONNECTED, false)
            .remove(KEY_EMAIL)
            .remove(KEY_FINGERPRINTS)
            .remove(KEY_TIMESTAMPS)
            .remove(KEY_META_FP)
            .remove(KEY_META_TS)
            .apply()
    }

    /**
     * Requests Google Drive `appDataFolder` + email OAuth authorization via Google Play Services.
     * If user consent is needed, `result.hasResolution()` is true and caller launches
     * `IntentSenderRequest.Builder(result.pendingIntent!!.intentSender).build()`.
     */
    suspend fun requestAuthorization(context: Context): Result<AuthorizationResult> = runCatching {
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(SCOPE_DRIVE_APPDATA), Scope(SCOPE_EMAIL)))
            .build()
        suspendCancellableCoroutine { cont ->
            Identity.getAuthorizationClient(context)
                .authorize(request)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result)
                }
                .addOnFailureListener { err ->
                    if (cont.isActive) cont.resumeWithException(err)
                }
        }
    }

    fun parseAuthorizationResultFromIntent(context: Context, data: android.content.Intent?): Result<AuthorizationResult> =
        runCatching {
            Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data)
        }

    /**
     * Silent background auto-sync if the user is already connected & auto-sync is enabled.
     * Never prompts UI consent dialogs.
     */
    suspend fun tryAutoSyncSilently(context: Context) {
        init(context)
        if (!isConnected || !autoSyncEnabled || isSyncing) return
        val now = System.currentTimeMillis()
        if (now - lastSyncAtMs < 60_000L) return // 1-minute cooldown
        val authRes = requestAuthorization(context).getOrNull() ?: return
        if (authRes.hasResolution()) return
        val token = authRes.accessToken ?: return
        syncNow(context, token)
    }

    data class SyncRunResult(
        val success: Boolean,
        val uploaded: Int = 0,
        val downloaded: Int = 0,
        val skipped: Int = 0,
        val bytesTransferred: Long = 0L,
        val message: String
    )

    private data class RemoteDriveFile(
        val id: String,
        val name: String,
        val size: Long
    )

    private data class ManifestNoteEntry(
        val noteId: String,
        val title: String,
        val fingerprint: String,
        val updatedAtMs: Long,
        val sizeBytes: Long,
        val driveFileId: String
    )

    private data class RemoteManifestData(
        val notes: LinkedHashMap<String, ManifestNoteEntry> = LinkedHashMap(),
        var metaFingerprint: String = "",
        var metaUpdatedAtMs: Long = 0L,
        var metaDriveFileId: String = ""
    )

    /**
     * Runs a full two-way incremental sync for notes & workspace metadata (subjects, folders,
     * topics, planner, flashcards) between local storage and the user's Google Drive `appDataFolder`.
     */
    suspend fun syncNow(context: Context, accessToken: String): SyncRunResult {
        init(context)
        if (isSyncing) {
            return SyncRunResult(false, message = "Sinkronisasi sedang berjalan...")
        }

        val appCtx = context.applicationContext
        isSyncing = true
        lastSyncError = null
        syncProgressText = "Menghubungkan ke Google Drive..."

        return try {
            val result = withContext(Dispatchers.IO) {
                // 1. Fetch user email if not yet stored
                if (connectedEmail.isNullOrBlank()) {
                    val email = runCatching { fetchUserEmail(accessToken) }.getOrNull()
                    if (!email.isNullOrBlank()) {
                        connectedEmail = email
                        prefs(appCtx).edit().putString(KEY_EMAIL, email).apply()
                    }
                }
                isConnected = true
                prefs(appCtx).edit().putBoolean(KEY_CONNECTED, true).apply()

                // 2. List all files in appDataFolder
                syncProgressText = "Memeriksa indeks catatan di Drive..."
                val remoteFiles = listAppDataFiles(accessToken)
                val remoteByName = remoteFiles.associateBy { it.name }

                // 3. Load remote manifest (if exists)
                val manifestDriveFile = remoteByName[MANIFEST_FILE_NAME]
                val remoteManifestData = if (manifestDriveFile != null) {
                    runCatching {
                        val raw = downloadFileBytes(accessToken, manifestDriveFile.id).toString(Charsets.UTF_8)
                        parseManifest(raw)
                    }.getOrElse { RemoteManifestData() }
                } else {
                    RemoteManifestData()
                }
                val remoteManifest = remoteManifestData.notes

                // 4. Load local sync state
                val syncedFingerprints = loadStringMap(appCtx, KEY_FINGERPRINTS)
                val syncedTimestamps = loadLongMap(appCtx, KEY_TIMESTAMPS)
                val lastSyncedMetaFp = prefs(appCtx).getString(KEY_META_FP, null).orEmpty()
                val lastSyncedMetaTs = prefs(appCtx).getLong(KEY_META_TS, 0L)

                // Snapshot current local notes + workspace metadata on Main thread
                val localNotes = withContext(Dispatchers.Main) {
                    AcademicWorkspaceState.notes.toList()
                }
                val localById = localNotes.associateBy { it.id }
                val localMetaJson = serializeWorkspaceMetaOnMain()
                val localMetaFp = sha256Short(localMetaJson)

                val includePdf = includePdfInSync
                var uploadedCount = 0
                var downloadedCount = 0
                var skippedCount = 0
                var metaStatusLabel: String? = null
                var totalBytesTransferred = 0L
                val justUploadedIds = HashSet<String>()
                var manifestDirty = manifestDriveFile == null

                val tempDir = File(appCtx.cacheDir, "gdrive_sync").apply { if (!exists()) mkdirs() }

                // 4b. Incremental WORKSPACE META Sync (Subjects, Folders, Topics, Tasks, Schedule, Weekly Classes, Flashcards)
                val metaDriveFile = remoteByName[WORKSPACE_META_FILE_NAME]
                val remoteMetaFp = remoteManifestData.metaFingerprint
                val remoteMetaTs = remoteManifestData.metaUpdatedAtMs
                val shouldDownloadMeta = metaDriveFile != null &&
                    remoteMetaFp.isNotBlank() &&
                    remoteMetaFp != lastSyncedMetaFp &&
                    remoteMetaFp != localMetaFp &&
                    (lastSyncedMetaFp.isBlank() || remoteMetaTs > lastSyncedMetaTs)
                val shouldUploadMeta = !shouldDownloadMeta && (
                    metaDriveFile == null ||
                        (localMetaFp != lastSyncedMetaFp && localMetaFp != remoteMetaFp)
                )

                if (shouldDownloadMeta && metaDriveFile != null) {
                    syncProgressText = "Mengunduh subjek, jadwal & flashcards..."
                    val metaBytes = downloadFileBytes(accessToken, metaDriveFile.id)
                    totalBytesTransferred += metaBytes.size
                    val metaStr = metaBytes.toString(Charsets.UTF_8)
                    applyWorkspaceMetaFromJson(metaStr)
                    val refreshedMetaJson = serializeWorkspaceMetaOnMain()
                    val refreshedFp = sha256Short(refreshedMetaJson)
                    prefs(appCtx).edit()
                        .putString(KEY_META_FP, refreshedFp)
                        .putLong(KEY_META_TS, remoteMetaTs.coerceAtLeast(System.currentTimeMillis()))
                        .apply()
                    metaStatusLabel = "↓ workspace"
                } else if (shouldUploadMeta) {
                    syncProgressText = "Mengunggah subjek, jadwal & flashcards..."
                    val metaTemp = File(tempDir, WORKSPACE_META_FILE_NAME)
                    metaTemp.writeText(localMetaJson, Charsets.UTF_8)
                    val metaSize = metaTemp.length()
                    val metaId = if (metaDriveFile != null) {
                        updateFileMedia(accessToken, metaDriveFile.id, metaTemp, "application/json")
                        metaDriveFile.id
                    } else {
                        uploadNewAppDataFile(accessToken, WORKSPACE_META_FILE_NAME, metaTemp, "application/json")
                    }
                    metaTemp.delete()
                    val nowMetaMs = System.currentTimeMillis()
                    remoteManifestData.metaFingerprint = localMetaFp
                    remoteManifestData.metaUpdatedAtMs = nowMetaMs
                    remoteManifestData.metaDriveFileId = metaId
                    prefs(appCtx).edit()
                        .putString(KEY_META_FP, localMetaFp)
                        .putLong(KEY_META_TS, nowMetaMs)
                        .apply()
                    totalBytesTransferred += metaSize
                    manifestDirty = true
                    metaStatusLabel = "↑ workspace"
                } else if (lastSyncedMetaFp.isBlank() && metaDriveFile != null) {
                    prefs(appCtx).edit()
                        .putString(KEY_META_FP, localMetaFp)
                        .putLong(KEY_META_TS, remoteMetaTs.coerceAtLeast(System.currentTimeMillis()))
                        .apply()
                }

                // 5. Incremental UPLOAD: only notes that are new or changed locally
                for (note in localNotes) {
                    val localFp = computeNoteFingerprint(appCtx, note, includePdf)
                    val remoteEntry = remoteManifest[note.id]
                    val lastSyncedFp = syncedFingerprints[note.id]

                    val noteFileName = "$NOTE_FILE_PREFIX${note.id}$NOTE_FILE_SUFFIX"
                    val existingDriveFile = remoteByName[noteFileName]

                    val needsUpload = when {
                        remoteEntry == null || existingDriveFile == null -> true
                        localFp != lastSyncedFp && localFp != remoteEntry.fingerprint -> true
                        else -> false
                    }

                    if (needsUpload) {
                        syncProgressText = "Mengunggah \"${note.title.take(26)}\"..."
                        val tempZip = File(tempDir, noteFileName)
                        packSingleNoteToZip(appCtx, note, tempZip, includePdf)
                        val fileSize = tempZip.length()

                        val fileId = if (existingDriveFile != null) {
                            updateFileMedia(accessToken, existingDriveFile.id, tempZip)
                            existingDriveFile.id
                        } else {
                            uploadNewAppDataFile(accessToken, noteFileName, tempZip)
                        }
                        tempZip.delete()

                        val nowMs = System.currentTimeMillis()
                        remoteManifest[note.id] = ManifestNoteEntry(
                            noteId = note.id,
                            title = note.title,
                            fingerprint = localFp,
                            updatedAtMs = nowMs,
                            sizeBytes = fileSize,
                            driveFileId = fileId
                        )
                        syncedFingerprints[note.id] = localFp
                        syncedTimestamps[note.id] = nowMs
                        justUploadedIds.add(note.id)
                        uploadedCount++
                        totalBytesTransferred += fileSize
                        manifestDirty = true
                    } else {
                        if (lastSyncedFp == null) {
                            syncedFingerprints[note.id] = localFp
                            syncedTimestamps[note.id] = remoteEntry?.updatedAtMs ?: System.currentTimeMillis()
                        }
                        skippedCount++
                    }
                }

                // 6. Incremental DOWNLOAD: remote notes missing locally or newer on Drive
                for ((noteId, remoteEntry) in remoteManifest) {
                    if (justUploadedIds.contains(noteId)) continue
                    val localNote = localById[noteId]
                    val lastSyncedFp = syncedFingerprints[noteId]
                    val lastSyncedTs = syncedTimestamps[noteId] ?: 0L

                    val needsDownload = when {
                        localNote == null -> true
                        remoteEntry.fingerprint != lastSyncedFp && remoteEntry.updatedAtMs > lastSyncedTs -> true
                        else -> false
                    }

                    if (needsDownload) {
                        val noteFileName = "$NOTE_FILE_PREFIX$noteId$NOTE_FILE_SUFFIX"
                        val driveFileId = remoteEntry.driveFileId.ifBlank { remoteByName[noteFileName]?.id.orEmpty() }
                        if (driveFileId.isBlank()) continue

                        syncProgressText = "Mengunduh \"${remoteEntry.title.take(26)}\"..."
                        val tempZip = File(tempDir, "dl_$noteFileName")
                        val bytes = downloadFileBytes(accessToken, driveFileId)
                        tempZip.writeBytes(bytes)
                        totalBytesTransferred += bytes.size

                        val restored = unpackSingleNoteFromZip(appCtx, noteId, tempZip)
                        tempZip.delete()

                        if (restored != null) {
                            withContext(Dispatchers.Main) {
                                val existingIdx = AcademicWorkspaceState.notes.indexOfFirst { it.id == restored.id }
                                if (existingIdx >= 0) {
                                    AcademicWorkspaceState.notes[existingIdx] = restored
                                } else {
                                    AcademicWorkspaceState.notes.add(0, restored)
                                }
                            }
                            AcademicDatabaseManager.persistNote(
                                note = restored,
                                immediate = true,
                                generateThumbnail = true
                            )
                            val newLocalFp = computeNoteFingerprint(appCtx, restored, includePdf)
                            syncedFingerprints[noteId] = newLocalFp
                            syncedTimestamps[noteId] = remoteEntry.updatedAtMs
                            downloadedCount++
                        }
                    }
                }

                // 7. Save updated manifest to Drive if changed
                if (manifestDirty) {
                    syncProgressText = "Memperbarui indeks Drive..."
                    val manifestJson = buildManifestJson(remoteManifestData)
                    val manifestTemp = File(tempDir, MANIFEST_FILE_NAME)
                    manifestTemp.writeText(manifestJson, Charsets.UTF_8)
                    if (manifestDriveFile != null) {
                        updateFileMedia(accessToken, manifestDriveFile.id, manifestTemp, "application/json")
                    } else {
                        uploadNewAppDataFile(accessToken, MANIFEST_FILE_NAME, manifestTemp, "application/json")
                    }
                    manifestTemp.delete()
                }

                // 8. Persist sync metadata locally
                val nowMs = System.currentTimeMillis()
                saveStringMap(appCtx, KEY_FINGERPRINTS, syncedFingerprints)
                saveLongMap(appCtx, KEY_TIMESTAMPS, syncedTimestamps)

                val kbLabel = formatTransferSize(totalBytesTransferred)
                val summary = if (uploadedCount == 0 && downloadedCount == 0 && metaStatusLabel == null) {
                    "Semua $skippedCount catatan & workspace sudah sinkron (0 KB)"
                } else {
                    val parts = mutableListOf<String>()
                    if (uploadedCount > 0) parts.add("↑ $uploadedCount catatan")
                    if (downloadedCount > 0) parts.add("↓ $downloadedCount catatan")
                    if (metaStatusLabel != null) parts.add(metaStatusLabel)
                    if (skippedCount > 0) parts.add("$skippedCount sama")
                    "${parts.joinToString(" • ")} ($kbLabel)"
                }

                lastSyncAtMs = nowMs
                lastSyncSummary = summary
                syncedNoteCount = remoteManifest.size
                prefs(appCtx).edit()
                    .putLong(KEY_LAST_SYNC_AT, nowMs)
                    .putString(KEY_LAST_SYNC_SUMMARY, summary)
                    .putInt(KEY_SYNCED_COUNT, remoteManifest.size)
                    .apply()

                SyncRunResult(
                    success = true,
                    uploaded = uploadedCount,
                    downloaded = downloadedCount,
                    skipped = skippedCount,
                    bytesTransferred = totalBytesTransferred,
                    message = summary
                )
            }
            result
        } catch (e: Exception) {
            val errMsg = e.localizedMessage ?: e.message ?: "Gagal sinkronisasi dengan Google Drive."
            lastSyncError = errMsg
            SyncRunResult(false, message = errMsg)
        } finally {
            isSyncing = false
            syncProgressText = null
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Per-Note Incremental Fingerprint & ZIP Pack / Unpack
    // ─────────────────────────────────────────────────────────────────────────

    private fun computeNoteFingerprint(context: Context, note: NoteUiModel, includePdf: Boolean): String {
        val notesDir = File(context.filesDir, "notes")
        val sb = StringBuilder(256)
        sb.append(note.title).append('|')
            .append(note.subject).append('|')
            .append(note.folderId.orEmpty()).append('|')
            .append(note.topicId.orEmpty()).append('|')
            .append(note.canvasType.name).append('|')
            .append(note.paperStyle.name).append('|')
            .append(note.paperColor.name).append('|')
            .append(note.paperLineSpacing).append('|')
            .append(note.coverStyle).append('|')
            .append(note.coverColorArgb).append('|')
            .append(note.isDarkPaper).append('|')
            .append(note.documentContent.hashCode()).append('|')

        val singleJson = File(notesDir, "${note.id}.json")
        if (singleJson.exists()) {
            sb.append("j:").append(singleJson.length()).append(':').append(singleJson.lastModified()).append('|')
        }

        val pagesDir = File(notesDir, "${note.id}_pages")
        if (pagesDir.exists() && pagesDir.isDirectory) {
            val pageFiles = pagesDir.listFiles()?.sortedBy { it.name }.orEmpty()
            for (pf in pageFiles) {
                sb.append(pf.name).append(':').append(pf.length()).append(':').append(pf.lastModified()).append(',')
            }
        }

        val coverFile = NoteStorageManager.getCoverFile(context, note.id)
        if (coverFile.exists()) {
            sb.append("|c:").append(coverFile.length()).append(':').append(coverFile.lastModified())
        }

        if (includePdf) {
            val pdfFile = File(notesDir, "pdfs/${note.id}.pdf")
            if (pdfFile.exists()) {
                sb.append("|p:").append(pdfFile.length()).append(':').append(pdfFile.lastModified())
            }
        }

        val digest = MessageDigest.getInstance("SHA-256").digest(sb.toString().toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }

    private fun packSingleNoteToZip(
        context: Context,
        note: NoteUiModel,
        outputFile: File,
        includePdf: Boolean
    ) {
        val notesDir = File(context.filesDir, "notes")
        val combinedCanvasJson = NoteStorageManager(context).exportCombinedNoteJson(note.id)
        val imagesDir = File(notesDir, "images")
        val pdfFile = File(notesDir, "pdfs/${note.id}.pdf")
        val coverFile = NoteStorageManager.getCoverFile(context, note.id)

        val metaJson = JSONObject().apply {
            put("formatVersion", 1)
            put("id", note.id)
            put("title", note.title)
            put("subject", note.subject)
            put("date", note.date)
            put("snippet", note.snippet)
            put("folderId", note.folderId ?: JSONObject.NULL)
            put("topicId", note.topicId ?: JSONObject.NULL)
            put("canvasType", note.canvasType.name)
            put("paperStyle", note.paperStyle.name)
            put("paperColor", note.paperColor.name)
            put("paperLineSpacing", note.paperLineSpacing.toDouble())
            put("coverStyle", note.coverStyle)
            put("coverColorArgb", note.coverColorArgb)
            put("isDarkPaper", note.isDarkPaper)
            put("documentContent", note.documentContent)
            put("hasPdf", includePdf && pdfFile.exists())
            put("hasCover", coverFile.exists())
        }

        val imageIds = LinkedHashSet<String>()
        note.pages.forEach { page ->
            page.imageElements.forEach { img -> imageIds.add(img.id) }
        }
        if (combinedCanvasJson != null) {
            runCatching {
                val pagesArr = combinedCanvasJson.optJSONArray("pages")
                if (pagesArr != null) {
                    for (i in 0 until pagesArr.length()) {
                        val imgs = pagesArr.optJSONObject(i)?.optJSONArray("images") ?: continue
                        for (j in 0 until imgs.length()) {
                            val id = imgs.optJSONObject(j)?.optString("id").orEmpty()
                            if (id.isNotBlank()) imageIds.add(id)
                        }
                    }
                }
            }
        }

        ZipOutputStream(FileOutputStream(outputFile)).use { zos ->
            zos.putNextEntry(ZipEntry("note.json"))
            zos.write(metaJson.toString().toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            if (combinedCanvasJson != null) {
                zos.putNextEntry(ZipEntry("canvas.json"))
                zos.write(combinedCanvasJson.toString().toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            imageIds.forEach { imgId ->
                val imgFile = File(imagesDir, "$imgId.png")
                if (imgFile.exists()) {
                    zos.putNextEntry(ZipEntry("images/$imgId.png"))
                    imgFile.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }

            if (includePdf && pdfFile.exists()) {
                zos.putNextEntry(ZipEntry("document.pdf"))
                pdfFile.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()
            }

            if (coverFile.exists()) {
                zos.putNextEntry(ZipEntry("cover.jpg"))
                coverFile.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()
            }
        }
    }

    private fun unpackSingleNoteFromZip(
        context: Context,
        noteId: String,
        zipFile: File
    ): NoteUiModel? {
        return try {
            val notesDir = File(context.filesDir, "notes").apply { if (!exists()) mkdirs() }
            val imagesDir = File(notesDir, "images").apply { if (!exists()) mkdirs() }
            val pdfsDir = File(notesDir, "pdfs").apply { if (!exists()) mkdirs() }

            var metaJson: JSONObject? = null
            var canvasJsonText: String? = null
            var hasPdfFile = false

            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    val name = entry.name
                    if (!entry.isDirectory && !name.contains("..")) {
                        when {
                            name == "note.json" -> {
                                metaJson = JSONObject(zis.readBytes().toString(Charsets.UTF_8))
                            }
                            name == "canvas.json" -> {
                                canvasJsonText = zis.readBytes().toString(Charsets.UTF_8)
                            }
                            name.startsWith("images/") && name.endsWith(".png") -> {
                                val imgId = name.removePrefix("images/").removeSuffix(".png")
                                if (imgId.isNotBlank() && !imgId.contains('/')) {
                                    FileOutputStream(File(imagesDir, "$imgId.png")).use { fos -> zis.copyTo(fos) }
                                }
                            }
                            name == "document.pdf" -> {
                                FileOutputStream(File(pdfsDir, "$noteId.pdf")).use { fos -> zis.copyTo(fos) }
                                hasPdfFile = true
                            }
                            name == "cover.jpg" -> {
                                FileOutputStream(NoteStorageManager.getCoverFile(context, noteId)).use { fos -> zis.copyTo(fos) }
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            val meta = metaJson ?: return null
            if (canvasJsonText != null) {
                // Remove old split page dir so loadNoteWithMeta reads fresh synced canvas.json cleanly
                File(notesDir, "${noteId}_pages").deleteRecursively()
                File(notesDir, "$noteId.json").writeText(canvasJsonText!!, Charsets.UTF_8)
            }

            val storage = NoteStorageManager(context)
            val loaded = storage.loadNoteWithMeta(noteId)

            val canvasType = runCatching {
                NoteCanvasType.valueOf(meta.optString("canvasType", NoteCanvasType.PAGED_NOTE.name))
            }.getOrDefault(NoteCanvasType.PAGED_NOTE)

            val paperStyle = runCatching {
                PaperStyle.valueOf(meta.optString("paperStyle", PaperStyle.RULED.name))
            }.getOrDefault(PaperStyle.RULED)

            val paperColor = runCatching {
                PaperColor.valueOf(meta.optString("paperColor", PaperColor.SOFT_WHITE.name))
            }.getOrDefault(PaperColor.SOFT_WHITE)

            val existingPdf = File(pdfsDir, "$noteId.pdf")
            val pdfUriStr = if (hasPdfFile || existingPdf.exists()) Uri.fromFile(existingPdf).toString() else null
            val timeStr = meta.optString("date").ifBlank {
                "Synced, " + SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()).format(Date())
            }
            val folderId = meta.optString("folderId").takeIf { it.isNotBlank() && it != "null" }
            val topicId = meta.optString("topicId").takeIf { it.isNotBlank() && it != "null" }

            val pages = loaded?.pages?.toMutableList()?.takeIf { it.isNotEmpty() }
                ?: mutableListOf(NotePageData(pageIndex = 0))

            NoteUiModel(
                id = noteId,
                title = meta.optString("title", "Synced Note").ifBlank { "Synced Note" },
                subject = meta.optString("subject", "General").ifBlank { "General" },
                date = timeStr,
                snippet = meta.optString("snippet", ""),
                folderId = folderId,
                topicId = topicId,
                canvasType = canvasType,
                paperStyle = paperStyle,
                paperColor = paperColor,
                paperLineSpacing = meta.optDouble("paperLineSpacing", 60.0).toFloat(),
                coverStyle = meta.optString("coverStyle", "NONE"),
                coverColorArgb = meta.optLong("coverColorArgb", 0xFF1E293B),
                isDarkPaper = meta.optBoolean("isDarkPaper", false),
                pdfUri = pdfUriStr,
                documentContent = meta.optString("documentContent", ""),
                pages = pages
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Google Drive REST API v3 Helpers (Zero Heavyweight SDK Required)
    // ─────────────────────────────────────────────────────────────────────────

    private fun fetchUserEmail(accessToken: String): String? {
        val conn = (URL(USERINFO_API).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 12_000
            setRequestProperty("Authorization", "Bearer $accessToken")
        }
        return try {
            if (conn.responseCode in 200..299) {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                JSONObject(body).optString("email").takeIf { it.isNotBlank() }
            } else null
        } finally {
            conn.disconnect()
        }
    }

    private fun listAppDataFiles(accessToken: String): List<RemoteDriveFile> {
        val result = mutableListOf<RemoteDriveFile>()
        var pageToken: String? = null
        do {
            val fields = URLEncoder.encode("nextPageToken,files(id,name,size)", "UTF-8")
            val urlStr = buildString {
                append("$DRIVE_FILES_API?spaces=appDataFolder&pageSize=1000&fields=$fields")
                if (!pageToken.isNullOrBlank()) {
                    append("&pageToken=${URLEncoder.encode(pageToken, "UTF-8")}")
                }
            }
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("Authorization", "Bearer $accessToken")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    val err = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    throw IllegalStateException("Google Drive API error ($code): ${err.take(180)}")
                }
                val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                val arr = json.optJSONArray("files")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id")
                        val name = obj.optString("name")
                        val size = obj.optString("size", "0").toLongOrNull() ?: 0L
                        if (id.isNotBlank() && name.isNotBlank()) {
                            result.add(RemoteDriveFile(id = id, name = name, size = size))
                        }
                    }
                }
                pageToken = json.optString("nextPageToken").takeIf { it.isNotBlank() }
            } finally {
                conn.disconnect()
            }
        } while (!pageToken.isNullOrBlank())
        return result
    }

    private fun downloadFileBytes(accessToken: String, fileId: String): ByteArray {
        val conn = (URL("$DRIVE_FILES_API/$fileId?alt=media").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 45_000
            setRequestProperty("Authorization", "Bearer $accessToken")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw IllegalStateException("Gagal unduh file Drive ($code): ${err.take(160)}")
            }
            conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }

    private fun uploadNewAppDataFile(
        accessToken: String,
        fileName: String,
        file: File,
        mimeType: String = "application/zip"
    ): String {
        val boundary = "learnspace_sync_${System.currentTimeMillis()}"
        val metaJson = JSONObject().apply {
            put("name", fileName)
            put("parents", org.json.JSONArray().put("appDataFolder"))
        }.toString()

        val conn = (URL("$DRIVE_UPLOAD_API?uploadType=multipart&fields=id").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 20_000
            readTimeout = 60_000
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
        }
        return try {
            conn.outputStream.use { out ->
                out.write("--$boundary\r\n".toByteArray(Charsets.UTF_8))
                out.write("Content-Type: application/json; charset=UTF-8\r\n\r\n".toByteArray(Charsets.UTF_8))
                out.write(metaJson.toByteArray(Charsets.UTF_8))
                out.write("\r\n--$boundary\r\n".toByteArray(Charsets.UTF_8))
                out.write("Content-Type: $mimeType\r\n\r\n".toByteArray(Charsets.UTF_8))
                file.inputStream().use { input -> input.copyTo(out) }
                out.write("\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8))
                out.flush()
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw IllegalStateException("Gagal unggah $fileName ($code): ${err.take(160)}")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            JSONObject(body).getString("id")
        } finally {
            conn.disconnect()
        }
    }

    private fun updateFileMedia(
        accessToken: String,
        fileId: String,
        file: File,
        mimeType: String = "application/zip"
    ) {
        val conn = (URL("$DRIVE_UPLOAD_API/$fileId?uploadType=media").openConnection() as HttpURLConnection).apply {
            requestMethod = "PATCH"
            doOutput = true
            connectTimeout = 20_000
            readTimeout = 60_000
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Content-Type", mimeType)
        }
        try {
            conn.outputStream.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
                out.flush()
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw IllegalStateException("Gagal perbarui file Drive ($code): ${err.take(160)}")
            }
        } finally {
            conn.disconnect()
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Workspace Metadata JSON Serialization & Merge (Subjects, Folders, Topics,
    // Tasks, Schedule Items, Weekly Classes, Flashcard Decks & Cards)
    // ─────────────────────────────────────────────────────────────────────────

    private fun sha256Short(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }

    private suspend fun serializeWorkspaceMetaOnMain(): String = withContext(Dispatchers.Main) {
        val root = JSONObject()
        root.put("version", 1)

        val foldersArr = org.json.JSONArray()
        AcademicWorkspaceState.learningFolders.forEach { f ->
            foldersArr.put(JSONObject().apply {
                put("id", f.id)
                put("name", f.name)
                put("parentFolderId", f.parentFolderId ?: JSONObject.NULL)
                put("subjectId", f.subjectId ?: JSONObject.NULL)
                put("colorArgb", f.color.toArgb())
                put("sortOrder", f.sortOrder)
            })
        }
        root.put("learningFolders", foldersArr)

        val subjectsArr = org.json.JSONArray()
        AcademicWorkspaceState.subjects.forEach { s ->
            subjectsArr.put(JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("code", s.code)
                put("description", s.description)
                put("colorArgb", s.color.toArgb())
                put("folderId", s.folderId ?: JSONObject.NULL)
                put("sortOrder", s.sortOrder)
            })
        }
        root.put("subjects", subjectsArr)

        val topicsArr = org.json.JSONArray()
        AcademicWorkspaceState.topics.forEach { t ->
            topicsArr.put(JSONObject().apply {
                put("id", t.id)
                put("subjectId", t.subjectId)
                put("title", t.title)
                put("description", t.description)
                put("status", t.status.name)
                put("targetDate", t.targetDate ?: JSONObject.NULL)
                put("sortOrder", t.sortOrder)
            })
        }
        root.put("topics", topicsArr)

        val tasksArr = org.json.JSONArray()
        AcademicWorkspaceState.tasks.forEach { task ->
            tasksArr.put(JSONObject().apply {
                put("id", task.id)
                put("title", task.title)
                put("subjectId", task.subjectId ?: JSONObject.NULL)
                put("subjectName", task.subjectName ?: JSONObject.NULL)
                put("topicId", task.topicId ?: JSONObject.NULL)
                put("topicName", task.topicName ?: JSONObject.NULL)
                put("dueDate", task.dueDate)
                put("dueDayNumber", task.dueDayNumber)
                put("dueTime", task.dueTime)
                put("priority", task.priority)
                put("estimatedMinutes", task.estimatedMinutes)
                put("isCompleted", task.isCompleted)
                put("notes", task.notes)
                put("status", task.status)
                put("reminderEnabled", task.reminderEnabled)
                put("reminderLeadMinutes", task.reminderLeadMinutes ?: JSONObject.NULL)
            })
        }
        root.put("tasks", tasksArr)

        val scheduleArr = org.json.JSONArray()
        AcademicWorkspaceState.scheduleItems.forEach { item ->
            scheduleArr.put(JSONObject().apply {
                put("id", item.id)
                put("title", item.title)
                put("type", item.type.name)
                put("startTime", item.startTime)
                put("endTime", item.endTime)
                put("dayOfWeek", item.dayOfWeek)
                put("dayOffset", item.dayOffset)
                put("subjectId", item.subjectId ?: JSONObject.NULL)
                put("subjectName", item.subjectName ?: JSONObject.NULL)
                put("topicId", item.topicId ?: JSONObject.NULL)
                put("topicName", item.topicName ?: JSONObject.NULL)
                put("locationOrRoom", item.locationOrRoom ?: JSONObject.NULL)
                put("isCompleted", item.isCompleted)
                put("aiReason", item.aiReason ?: JSONObject.NULL)
            })
        }
        root.put("scheduleItems", scheduleArr)

        val weeklyArr = org.json.JSONArray()
        AcademicWorkspaceState.weeklyClasses.forEach { wc ->
            weeklyArr.put(JSONObject().apply {
                put("id", wc.id)
                put("subjectId", wc.subjectId)
                put("subjectName", wc.subjectName)
                put("subjectCode", wc.subjectCode)
                put("dayOfWeek", wc.dayOfWeek)
                put("startTime", wc.startTime)
                put("endTime", wc.endTime)
                put("room", wc.room ?: JSONObject.NULL)
                put("lecturer", wc.lecturer ?: JSONObject.NULL)
                put("type", wc.type)
            })
        }
        root.put("weeklyClasses", weeklyArr)

        val decksArr = org.json.JSONArray()
        AcademicWorkspaceState.flashcardDecks.forEach { d ->
            decksArr.put(JSONObject().apply {
                put("id", d.id)
                put("title", d.title)
                put("description", d.description)
                put("subjectId", d.subjectId ?: JSONObject.NULL)
                put("subjectName", d.subjectName)
                put("topicId", d.topicId ?: JSONObject.NULL)
                put("topicName", d.topicName ?: JSONObject.NULL)
                put("sourceNoteId", d.sourceNoteId ?: JSONObject.NULL)
                put("createdAt", d.createdAt)
                put("updatedAt", d.updatedAt)
            })
        }
        root.put("flashcardDecks", decksArr)

        val cardsArr = org.json.JSONArray()
        AcademicWorkspaceState.flashcards.forEach { c ->
            cardsArr.put(JSONObject().apply {
                put("id", c.id)
                put("deckId", c.deckId)
                put("front", c.front)
                put("back", c.back)
                put("hint", c.hint)
                put("repetitions", c.repetitions)
                put("intervalDays", c.intervalDays)
                put("easeFactor", c.easeFactor.toDouble())
                put("nextReviewAt", c.nextReviewAt)
                put("lastReviewedAt", c.lastReviewedAt ?: JSONObject.NULL)
                put("createdAt", c.createdAt)
            })
        }
        root.put("flashcards", cardsArr)

        root.toString()
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() && it != "null" }

    private suspend fun applyWorkspaceMetaFromJson(rawJson: String) {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return

        val folders = mutableListOf<LearningFolderUi>()
        root.optJSONArray("learningFolders")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                folders.add(LearningFolderUi(
                    id = o.optString("id"),
                    name = o.optString("name", "Folder"),
                    parentFolderId = o.optNullableString("parentFolderId"),
                    subjectId = o.optNullableString("subjectId"),
                    color = Color(o.optInt("colorArgb", 0xFF2563EB.toInt())),
                    sortOrder = o.optInt("sortOrder", i)
                ))
            }
        }

        val subjects = mutableListOf<SubjectUi>()
        root.optJSONArray("subjects")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                subjects.add(SubjectUi(
                    id = o.optString("id"),
                    name = o.optString("name", "Subject"),
                    code = o.optString("code", ""),
                    description = o.optString("description", ""),
                    color = Color(o.optInt("colorArgb", 0xFF2563EB.toInt())),
                    folderId = o.optNullableString("folderId"),
                    sortOrder = o.optInt("sortOrder", i)
                ))
            }
        }

        val topics = mutableListOf<TopicUi>()
        root.optJSONArray("topics")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val status = runCatching { TopicStatus.valueOf(o.optString("status")) }.getOrDefault(TopicStatus.NOT_STARTED)
                topics.add(TopicUi(
                    id = o.optString("id"),
                    subjectId = o.optString("subjectId"),
                    title = o.optString("title", "Topic"),
                    description = o.optString("description", ""),
                    status = status,
                    targetDate = o.optNullableString("targetDate"),
                    sortOrder = o.optInt("sortOrder", i)
                ))
            }
        }

        val tasks = mutableListOf<TaskUiModel>()
        root.optJSONArray("tasks")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                tasks.add(TaskUiModel(
                    id = o.optString("id"),
                    title = o.optString("title", "Task"),
                    subjectId = o.optNullableString("subjectId"),
                    subjectName = o.optNullableString("subjectName"),
                    topicId = o.optNullableString("topicId"),
                    topicName = o.optNullableString("topicName"),
                    dueDate = o.optString("dueDate", ""),
                    dueDayNumber = o.optInt("dueDayNumber", 1),
                    dueTime = o.optString("dueTime", "23:59"),
                    priority = o.optString("priority", "MEDIUM"),
                    estimatedMinutes = o.optInt("estimatedMinutes", 60),
                    isCompleted = o.optBoolean("isCompleted", false),
                    notes = o.optString("notes", ""),
                    status = o.optString("status", if (o.optBoolean("isCompleted", false)) "COMPLETED" else "TODO"),
                    reminderEnabled = o.optBoolean("reminderEnabled", true),
                    reminderLeadMinutes = if (o.isNull("reminderLeadMinutes")) null else o.optInt("reminderLeadMinutes")
                ))
            }
        }

        val schedules = mutableListOf<PlannerItemUi>()
        root.optJSONArray("scheduleItems")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val type = runCatching { ScheduleType.valueOf(o.optString("type")) }.getOrDefault(ScheduleType.STUDY_SESSION)
                schedules.add(PlannerItemUi(
                    id = o.optString("id"),
                    title = o.optString("title", "Jadwal"),
                    type = type,
                    startTime = o.optString("startTime", "08:00"),
                    endTime = o.optString("endTime", "09:00"),
                    dayOfWeek = o.optInt("dayOfWeek", 1),
                    dayOffset = o.optInt("dayOffset", 0),
                    subjectId = o.optNullableString("subjectId"),
                    subjectName = o.optNullableString("subjectName"),
                    topicId = o.optNullableString("topicId"),
                    topicName = o.optNullableString("topicName"),
                    locationOrRoom = o.optNullableString("locationOrRoom"),
                    isCompleted = o.optBoolean("isCompleted", false),
                    aiReason = o.optNullableString("aiReason")
                ))
            }
        }

        val weeklyClasses = mutableListOf<WeeklyClassUi>()
        root.optJSONArray("weeklyClasses")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                weeklyClasses.add(WeeklyClassUi(
                    id = o.optString("id"),
                    subjectId = o.optString("subjectId", ""),
                    subjectName = o.optString("subjectName", ""),
                    subjectCode = o.optString("subjectCode", ""),
                    dayOfWeek = o.optInt("dayOfWeek", 1),
                    startTime = o.optString("startTime", "08:00"),
                    endTime = o.optString("endTime", "09:30"),
                    room = o.optNullableString("room"),
                    lecturer = o.optNullableString("lecturer"),
                    type = o.optString("type", "Lecture")
                ))
            }
        }

        val decks = mutableListOf<FlashcardDeckUi>()
        root.optJSONArray("flashcardDecks")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                decks.add(FlashcardDeckUi(
                    id = o.optString("id"),
                    title = o.optString("title", "Deck"),
                    description = o.optString("description", ""),
                    subjectId = o.optNullableString("subjectId"),
                    subjectName = o.optString("subjectName", "General Study"),
                    topicId = o.optNullableString("topicId"),
                    topicName = o.optNullableString("topicName"),
                    sourceNoteId = o.optNullableString("sourceNoteId"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                ))
            }
        }

        val cards = mutableListOf<FlashcardUi>()
        root.optJSONArray("flashcards")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                cards.add(FlashcardUi(
                    id = o.optString("id"),
                    deckId = o.optString("deckId"),
                    front = o.optString("front", ""),
                    back = o.optString("back", ""),
                    hint = o.optString("hint", ""),
                    repetitions = o.optInt("repetitions", 0),
                    intervalDays = o.optInt("intervalDays", 0),
                    easeFactor = o.optDouble("easeFactor", 2.5).toFloat(),
                    nextReviewAt = o.optLong("nextReviewAt", System.currentTimeMillis()),
                    lastReviewedAt = if (o.isNull("lastReviewedAt")) null else o.optLong("lastReviewedAt"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                ))
            }
        }

        withContext(Dispatchers.Main) {
            folders.forEach { f ->
                val idx = AcademicWorkspaceState.learningFolders.indexOfFirst { it.id == f.id }
                if (idx >= 0) AcademicWorkspaceState.learningFolders[idx] = f else AcademicWorkspaceState.learningFolders.add(f)
            }
            subjects.forEach { s ->
                val idx = AcademicWorkspaceState.subjects.indexOfFirst { it.id == s.id }
                if (idx >= 0) AcademicWorkspaceState.subjects[idx] = s else AcademicWorkspaceState.subjects.add(s)
            }
            topics.forEach { t ->
                val idx = AcademicWorkspaceState.topics.indexOfFirst { it.id == t.id }
                if (idx >= 0) AcademicWorkspaceState.topics[idx] = t else AcademicWorkspaceState.topics.add(t)
            }
            tasks.forEach { t ->
                val idx = AcademicWorkspaceState.tasks.indexOfFirst { it.id == t.id }
                if (idx >= 0) AcademicWorkspaceState.tasks[idx] = t else AcademicWorkspaceState.tasks.add(t)
            }
            schedules.forEach { s ->
                val idx = AcademicWorkspaceState.scheduleItems.indexOfFirst { it.id == s.id }
                if (idx >= 0) AcademicWorkspaceState.scheduleItems[idx] = s else AcademicWorkspaceState.scheduleItems.add(s)
            }
            weeklyClasses.forEach { w ->
                val idx = AcademicWorkspaceState.weeklyClasses.indexOfFirst { it.id == w.id }
                if (idx >= 0) AcademicWorkspaceState.weeklyClasses[idx] = w else AcademicWorkspaceState.weeklyClasses.add(w)
            }
            decks.forEach { d ->
                val idx = AcademicWorkspaceState.flashcardDecks.indexOfFirst { it.id == d.id }
                if (idx >= 0) AcademicWorkspaceState.flashcardDecks[idx] = d else AcademicWorkspaceState.flashcardDecks.add(d)
            }
            cards.forEach { c ->
                val idx = AcademicWorkspaceState.flashcards.indexOfFirst { it.id == c.id }
                if (idx >= 0) AcademicWorkspaceState.flashcards[idx] = c else AcademicWorkspaceState.flashcards.add(c)
            }
        }

        // Persist all merged items to Room
        folders.forEach { AcademicDatabaseManager.persistLearningFolder(it) }
        subjects.forEach { AcademicDatabaseManager.persistSubject(it) }
        topics.forEach { AcademicDatabaseManager.persistTopic(it) }
        tasks.forEach { AcademicDatabaseManager.persistTask(it) }
        schedules.forEach { AcademicDatabaseManager.persistPlannerItem(it) }
        weeklyClasses.forEach { wc ->
            val subj = subjects.firstOrNull { it.id == wc.subjectId }
            AcademicDatabaseManager.persistWeeklyClass(wc, subj)
        }
        decks.forEach { AcademicDatabaseManager.persistFlashcardDeck(it) }
        cards.forEach { AcademicDatabaseManager.persistFlashcard(it) }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Manifest & Local SharedPreferences Serialization
    // ─────────────────────────────────────────────────────────────────────────

    private fun parseManifest(rawJson: String): RemoteManifestData {
        val data = RemoteManifestData()
        val root = JSONObject(rawJson)
        data.metaFingerprint = root.optString("metaFingerprint", "")
        data.metaUpdatedAtMs = root.optLong("metaUpdatedAtMs", 0L)
        data.metaDriveFileId = root.optString("metaDriveFileId", "")
        val notesObj = root.optJSONObject("notes") ?: return data
        val keys = notesObj.keys()
        while (keys.hasNext()) {
            val noteId = keys.next()
            val item = notesObj.optJSONObject(noteId) ?: continue
            data.notes[noteId] = ManifestNoteEntry(
                noteId = noteId,
                title = item.optString("title", "Note"),
                fingerprint = item.optString("fingerprint", ""),
                updatedAtMs = item.optLong("updatedAtMs", 0L),
                sizeBytes = item.optLong("sizeBytes", 0L),
                driveFileId = item.optString("driveFileId", "")
            )
        }
        return data
    }

    private fun buildManifestJson(data: RemoteManifestData): String {
        val notesObj = JSONObject()
        for ((id, entry) in data.notes) {
            notesObj.put(
                id,
                JSONObject().apply {
                    put("title", entry.title)
                    put("fingerprint", entry.fingerprint)
                    put("updatedAtMs", entry.updatedAtMs)
                    put("sizeBytes", entry.sizeBytes)
                    put("driveFileId", entry.driveFileId)
                }
            )
        }
        return JSONObject().apply {
            put("version", 2)
            put("device", Build.MODEL ?: "Android")
            put("updatedAtMs", System.currentTimeMillis())
            put("metaFingerprint", data.metaFingerprint)
            put("metaUpdatedAtMs", data.metaUpdatedAtMs)
            put("metaDriveFileId", data.metaDriveFileId)
            put("notes", notesObj)
        }.toString(2)
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun loadStringMap(context: Context, key: String): MutableMap<String, String> {
        val out = LinkedHashMap<String, String>()
        val raw = prefs(context).getString(key, null) ?: return out
        runCatching {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                out[k] = obj.optString(k, "")
            }
        }
        return out
    }

    private fun saveStringMap(context: Context, key: String, map: Map<String, String>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs(context).edit().putString(key, obj.toString()).apply()
    }

    private fun loadLongMap(context: Context, key: String): MutableMap<String, Long> {
        val out = LinkedHashMap<String, Long>()
        val raw = prefs(context).getString(key, null) ?: return out
        runCatching {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                out[k] = obj.optLong(k, 0L)
            }
        }
        return out
    }

    private fun saveLongMap(context: Context, key: String, map: Map<String, Long>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs(context).edit().putString(key, obj.toString()).apply()
    }

    private fun formatTransferSize(bytes: Long): String = when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }
}
