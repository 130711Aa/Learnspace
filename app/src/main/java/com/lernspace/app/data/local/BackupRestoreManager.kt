package com.lernspace.app.data.local

import android.content.Context
import android.net.Uri
import com.lernspace.app.core.ai.GeminiApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.*
import java.text.SimpleDateFormat
import java.util.*
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupMetadata(
    val appVersion: String,
    val backupTimestamp: Long,
    val noteCount: Int,
    val databaseVersion: Int
)

data class BackupResult(
    val success: Boolean,
    val message: String,
    val filePath: String? = null,
    val sizeBytes: Long = 0L
)

data class RestoreResult(
    val success: Boolean,
    val message: String,
    val restoredNotesCount: Int = 0,
    val safetySnapshotCreated: Boolean = false
)

enum class RestorePointType {
    PRE_RESTORE,
    AUTO
}

data class RestorePointInfo(
    val file: File,
    val fileName: String,
    val type: RestorePointType,
    val createdAt: Long,
    val noteCount: Int,
    val sizeBytes: Long
)

data class BackupPreviewInfo(
    val valid: Boolean,
    val createdAt: Long = 0L,
    val noteCount: Int = 0,
    val currentNoteCount: Int = 0,
    val currentLatestNoteModified: Long = 0L,
    val errorMessage: String? = null
)

/**
 * Robust Backup & Restore Engine for Lernspace.
 * Packages the SQLite Room database, all note strokes/JSON, images, and imported PDFs
 * into a single compressed `.lernspace` (ZIP) archive.
 */
object BackupRestoreManager {

    private const val BACKUP_EXTENSION = ".lernspace"
    private const val METADATA_FILENAME = "backup_metadata.json"
    private const val DB_DIR_NAME = "database"
    private const val NOTES_DIR_NAME = "notes"
    private const val PREFS_DIR_NAME = "preferences"
    private const val RESTORE_POINTS_DIR_NAME = "restore_points"
    private const val PRE_RESTORE_PREFIX = "pre_restore_"
    private const val AUTO_BACKUP_PREFIX = "auto_"
    private const val MAX_PRE_RESTORE_POINTS = 5
    private const val MAX_AUTO_RESTORE_POINTS = 5
    private const val MIN_AUTO_COOLDOWN_MS = 30 * 60 * 1000L // 30 minutes minimum between auto snapshots

    fun generateDefaultBackupFileName(): String {
        val sdf = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
        return "Lernspace_Backup_${sdf.format(Date())}$BACKUP_EXTENSION"
    }

    /**
     * Exports entire workspace to a ZIP stream (written directly to the user-selected Uri).
     */
    suspend fun createBackup(
        context: Context,
        outputUri: Uri
    ): BackupResult = withContext(Dispatchers.IO) {
        try {
            val appCtx = context.applicationContext
            val outputStream = appCtx.contentResolver.openOutputStream(outputUri)
                ?: return@withContext BackupResult(false, "Tidak dapat membuka output storage.")
            writeBackupToStream(appCtx, outputStream)
        } catch (e: Exception) {
            BackupResult(false, "Gagal membuat cadangan: ${e.localizedMessage ?: e.message}")
        }
    }

    private suspend fun writeBackupToStream(
        appCtx: Context,
        outputStream: OutputStream
    ): BackupResult {
        return try {
            // 0. Flush any debounced note saves so the latest strokes/modules are on disk
            AcademicDatabaseManager.awaitAllPendingSaves()

            // 1. Flush any pending SQLite WAL checkpoint
            val db = LernspaceDatabase.getInstance(appCtx)
            try {
                val dbHelper = db.openHelper.writableDatabase
                dbHelper.query("PRAGMA wal_checkpoint(FULL)").close()
            } catch (_: Exception) {
                // Ignore if in-memory or already checkpointed
            }

            var writtenBytes = 0L

            ZipOutputStream(BufferedOutputStream(outputStream)).use { zipOut ->
                // 1. Write Metadata
                val notesDir = File(appCtx.filesDir, "notes")
                val noteJsonFiles = notesDir.listFiles { f -> f.extension == "json" } ?: emptyArray()
                val metaJson = JSONObject().apply {
                    put("app", "Lernspace")
                    put("schema_version", 1)
                    put("database_version", 3)
                    put("created_at", System.currentTimeMillis())
                    put("note_count", noteJsonFiles.size)
                }.toString()

                zipOut.putNextEntry(ZipEntry(METADATA_FILENAME))
                val metaBytes = metaJson.toByteArray(Charsets.UTF_8)
                zipOut.write(metaBytes)
                zipOut.closeEntry()
                writtenBytes += metaBytes.size

                // 2. Backup Database files (lernspace_database, -wal, -shm)
                val dbFile = appCtx.getDatabasePath("lernspace_database")
                if (dbFile.exists()) {
                    addFileToZip(zipOut, dbFile, "$DB_DIR_NAME/${dbFile.name}")
                    writtenBytes += dbFile.length()

                    val walFile = File(dbFile.parentFile, "lernspace_database-wal")
                    if (walFile.exists()) {
                        addFileToZip(zipOut, walFile, "$DB_DIR_NAME/${walFile.name}")
                        writtenBytes += walFile.length()
                    }

                    val shmFile = File(dbFile.parentFile, "lernspace_database-shm")
                    if (shmFile.exists()) {
                        addFileToZip(zipOut, shmFile, "$DB_DIR_NAME/${shmFile.name}")
                        writtenBytes += shmFile.length()
                    }
                }

                // 3. Backup Notes Folder (strokes JSON, images/, pdfs/)
                if (notesDir.exists()) {
                    writtenBytes += addDirectoryToZip(zipOut, notesDir, NOTES_DIR_NAME)
                }

                // 4. Backup Preferences
                val prefsDir = File(appCtx.applicationInfo.dataDir, "shared_prefs")
                if (prefsDir.exists()) {
                    prefsDir.listFiles()?.filter { it.isFile && it.name.endsWith(".xml") }?.forEach { prefFile ->
                        addFileToZip(zipOut, prefFile, "$PREFS_DIR_NAME/${prefFile.name}")
                        writtenBytes += prefFile.length()
                    }
                }
            }

            BackupResult(
                success = true,
                message = "Cadangan berhasil disimpan (${writtenBytes / 1024} KB).",
                sizeBytes = writtenBytes
            )
        } catch (e: Exception) {
            BackupResult(false, "Gagal membuat cadangan: ${e.localizedMessage ?: e.message}")
        }
    }

    private fun getRestorePointsDir(context: Context): File {
        return File(context.applicationContext.filesDir, RESTORE_POINTS_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }
    }

    /**
     * Creates an internal safety snapshot or automatic restore point using atomic temp-file write.
     */
    suspend fun createInternalRestorePoint(
        context: Context,
        type: RestorePointType
    ): RestorePointInfo? = withContext(Dispatchers.IO) {
        try {
            val appCtx = context.applicationContext
            val dir = getRestorePointsDir(appCtx)
            val sdf = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
            val prefix = if (type == RestorePointType.PRE_RESTORE) PRE_RESTORE_PREFIX else AUTO_BACKUP_PREFIX
            val fileName = "$prefix${sdf.format(Date())}$BACKUP_EXTENSION"
            val tempFile = File(dir, "$fileName.tmp")
            val targetFile = File(dir, fileName)
            tempFile.delete()

            val res = FileOutputStream(tempFile).use { fos ->
                writeBackupToStream(appCtx, fos)
            }

            if (res.success && tempFile.exists() && tempFile.length() > 0L) {
                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
                pruneRestorePoints(dir, prefix, if (type == RestorePointType.PRE_RESTORE) MAX_PRE_RESTORE_POINTS else MAX_AUTO_RESTORE_POINTS)
                parseRestorePointInfo(targetFile)
            } else {
                tempFile.delete()
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun pruneRestorePoints(dir: File, prefix: String, maxKeep: Int) {
        val matching = dir.listFiles { f ->
            f.isFile && f.name.startsWith(prefix) && f.name.endsWith(BACKUP_EXTENSION)
        }?.sortedByDescending { it.lastModified() } ?: return
        if (matching.size > maxKeep) {
            matching.drop(maxKeep).forEach { it.delete() }
        }
    }

    suspend fun listRestorePoints(context: Context): List<RestorePointInfo> = withContext(Dispatchers.IO) {
        val dir = getRestorePointsDir(context)
        val files = dir.listFiles { f ->
            f.isFile && f.name.endsWith(BACKUP_EXTENSION)
        } ?: return@withContext emptyList()
        files.mapNotNull { parseRestorePointInfo(it) }
            .sortedByDescending { it.createdAt }
    }

    suspend fun deleteRestorePoint(file: File): Boolean = withContext(Dispatchers.IO) {
        try {
            file.exists() && file.delete()
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Automatically creates a rolling restore point when there are notes and enough time/changes have elapsed.
     */
    suspend fun maybeCreateAutoRestorePoint(
        context: Context,
        minIntervalMs: Long = 6 * 60 * 60 * 1000L
    ): RestorePointInfo? = withContext(Dispatchers.IO) {
        try {
            val appCtx = context.applicationContext
            val notesDir = File(appCtx.filesDir, "notes")
            val noteFiles = notesDir.listFiles { f -> f.isFile && f.extension == "json" } ?: emptyArray()
            if (noteFiles.isEmpty()) return@withContext null

            val latestNoteModified = noteFiles.maxOfOrNull { it.lastModified() } ?: 0L
            val existingAuto = listRestorePoints(appCtx).firstOrNull { it.type == RestorePointType.AUTO }
            val now = System.currentTimeMillis()

            val shouldCreate = if (existingAuto == null) {
                true
            } else {
                val ageMs = now - existingAuto.createdAt
                val hasNewChanges = latestNoteModified > existingAuto.createdAt
                ageMs >= minIntervalMs || (hasNewChanges && ageMs >= MIN_AUTO_COOLDOWN_MS)
            }

            if (shouldCreate) {
                createInternalRestorePoint(appCtx, RestorePointType.AUTO)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Reads metadata from a user-selected `.lernspace` archive without modifying any local data.
     */
    suspend fun inspectBackup(
        context: Context,
        uri: Uri
    ): BackupPreviewInfo = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val notesDir = File(appCtx.filesDir, "notes")
        val currentFiles = notesDir.listFiles { f -> f.isFile && f.extension == "json" } ?: emptyArray()
        val currentCount = currentFiles.size
        val currentLatest = currentFiles.maxOfOrNull { it.lastModified() } ?: 0L

        try {
            val inputStream = appCtx.contentResolver.openInputStream(uri)
                ?: return@withContext BackupPreviewInfo(
                    valid = false,
                    currentNoteCount = currentCount,
                    currentLatestNoteModified = currentLatest,
                    errorMessage = "Tidak dapat membaca file cadangan."
                )

            ZipInputStream(BufferedInputStream(inputStream)).use { zipIn ->
                var entry: ZipEntry? = zipIn.nextEntry
                while (entry != null) {
                    if (entry.name == METADATA_FILENAME) {
                        val jsonStr = zipIn.bufferedReader(Charsets.UTF_8).readText()
                        val obj = JSONObject(jsonStr)
                        return@withContext BackupPreviewInfo(
                            valid = true,
                            createdAt = obj.optLong("created_at", 0L),
                            noteCount = obj.optInt("note_count", 0),
                            currentNoteCount = currentCount,
                            currentLatestNoteModified = currentLatest
                        )
                    }
                    zipIn.closeEntry()
                    entry = zipIn.nextEntry
                }
            }

            BackupPreviewInfo(
                valid = false,
                currentNoteCount = currentCount,
                currentLatestNoteModified = currentLatest,
                errorMessage = "Metadata cadangan tidak ditemukan."
            )
        } catch (e: Exception) {
            BackupPreviewInfo(
                valid = false,
                currentNoteCount = currentCount,
                currentLatestNoteModified = currentLatest,
                errorMessage = e.localizedMessage ?: "File cadangan tidak valid."
            )
        }
    }

    private fun parseRestorePointInfo(file: File): RestorePointInfo? {
        if (!file.exists()) return null
        val type = if (file.name.startsWith(PRE_RESTORE_PREFIX)) {
            RestorePointType.PRE_RESTORE
        } else {
            RestorePointType.AUTO
        }
        var createdAt = file.lastModified()
        var noteCount = 0
        try {
            ZipInputStream(BufferedInputStream(FileInputStream(file))).use { zipIn ->
                var entry: ZipEntry? = zipIn.nextEntry
                while (entry != null) {
                    if (entry.name == METADATA_FILENAME) {
                        val obj = JSONObject(zipIn.bufferedReader(Charsets.UTF_8).readText())
                        createdAt = obj.optLong("created_at", createdAt)
                        noteCount = obj.optInt("note_count", 0)
                        break
                    }
                    zipIn.closeEntry()
                    entry = zipIn.nextEntry
                }
            }
        } catch (_: Exception) {
            // Fall back to file timestamp
        }
        return RestorePointInfo(
            file = file,
            fileName = file.name,
            type = type,
            createdAt = createdAt,
            noteCount = noteCount,
            sizeBytes = file.length()
        )
    }

    /**
     * Restores entire workspace from a user-selected `.lernspace` (ZIP) Uri.
     * Automatically creates a pre-restore safety snapshot before overwriting local data.
     */
    suspend fun restoreBackup(
        context: Context,
        inputUri: Uri,
        createSafetySnapshot: Boolean = true
    ): RestoreResult = withContext(Dispatchers.IO) {
        try {
            val appCtx = context.applicationContext
            val contentResolver = appCtx.contentResolver

            val inputStream = contentResolver.openInputStream(inputUri)
                ?: return@withContext RestoreResult(false, "Tidak dapat membaca file cadangan.")

            val tempExtractDir = File(appCtx.cacheDir, "temp_restore_${System.currentTimeMillis()}")
            if (!tempExtractDir.mkdirs()) {
                return@withContext RestoreResult(false, "Gagal menyiapkan direktori restorasi.")
            }

            try {
                // 1. Unzip everything to tempExtractDir
                ZipInputStream(BufferedInputStream(inputStream)).use { zipIn ->
                    var entry: ZipEntry? = zipIn.nextEntry
                    val buffer = ByteArray(8192)

                    while (entry != null) {
                        val newFile = File(tempExtractDir, entry.name)
                        // Security check: prevent zip slip
                        if (!newFile.canonicalPath.startsWith(tempExtractDir.canonicalPath)) {
                            throw SecurityException("File cadangan mengandung path yang tidak aman: ${entry.name}")
                        }

                        if (entry.isDirectory) {
                            newFile.mkdirs()
                        } else {
                            newFile.parentFile?.mkdirs()
                            FileOutputStream(newFile).use { fos ->
                                var len: Int
                                while (zipIn.read(buffer).also { len = it } > 0) {
                                    fos.write(buffer, 0, len)
                                }
                            }
                        }
                        zipIn.closeEntry()
                        entry = zipIn.nextEntry
                    }
                }

                // 2. Validate metadata
                val metaFile = File(tempExtractDir, METADATA_FILENAME)
                if (!metaFile.exists()) {
                    return@withContext RestoreResult(false, "File cadangan tidak valid (metadata hilang).")
                }

                // 2.5. Create pre-restore safety snapshot BEFORE overwriting any local data!
                val snapshotCreated = if (createSafetySnapshot) {
                    createInternalRestorePoint(appCtx, RestorePointType.PRE_RESTORE) != null
                } else {
                    false
                }

                // 3. Close active Room DB connection and reset singleton instance before replacing files
                LernspaceDatabase.closeAndReset()

                // 4. Replace Database files
                val restoredDbDir = File(tempExtractDir, DB_DIR_NAME)
                if (restoredDbDir.exists()) {
                    val targetDbFile = appCtx.getDatabasePath("lernspace_database")
                    targetDbFile.parentFile?.mkdirs()

                    File(restoredDbDir, "lernspace_database").let {
                        if (it.exists()) it.copyTo(targetDbFile, overwrite = true)
                    }
                    File(restoredDbDir, "lernspace_database-wal").let {
                        val targetWal = File(targetDbFile.parentFile, "lernspace_database-wal")
                        if (it.exists()) it.copyTo(targetWal, overwrite = true) else targetWal.delete()
                    }
                    File(restoredDbDir, "lernspace_database-shm").let {
                        val targetShm = File(targetDbFile.parentFile, "lernspace_database-shm")
                        if (it.exists()) it.copyTo(targetShm, overwrite = true) else targetShm.delete()
                    }
                }

                // 5. Replace Notes directory
                val restoredNotesDir = File(tempExtractDir, NOTES_DIR_NAME)
                val targetNotesDir = File(appCtx.filesDir, "notes")
                if (restoredNotesDir.exists()) {
                    targetNotesDir.mkdirs()
                    restoredNotesDir.copyRecursively(targetNotesDir, overwrite = true)
                }

                // 6. Replace Preferences (if present)
                val restoredPrefsDir = File(tempExtractDir, PREFS_DIR_NAME)
                if (restoredPrefsDir.exists()) {
                    val targetPrefsDir = File(appCtx.applicationInfo.dataDir, "shared_prefs")
                    targetPrefsDir.mkdirs()
                    restoredPrefsDir.listFiles()?.filter { it.isFile && it.name.endsWith(".xml") }?.forEach { prefFile ->
                        prefFile.copyTo(File(targetPrefsDir, prefFile.name), overwrite = true)
                    }
                }

                // Count restored notes
                val noteCount = targetNotesDir.listFiles { f -> f.extension == "json" }?.size ?: 0

                // 7. Re-open fresh Room database connection
                val freshDb = LernspaceDatabase.getInstance(appCtx)

                // 8. Re-initialize and fully reload data into AcademicWorkspaceState
                AcademicDatabaseManager.init(freshDb, appCtx)
                AcademicDatabaseManager.reloadAllFromDatabase()

                // 9. Re-initialize in-memory preferences and Bank Soal attempt states
                AppSettingsManager.init(appCtx)
                com.lernspace.app.core.supabase.BankSoalAttemptManager.init(appCtx)

                RestoreResult(
                    success = true,
                    message = if (snapshotCreated) {
                        "Restorasi berhasil! $noteCount catatan dipulihkan (snapshot keamanan sebelum restore tersimpan)."
                    } else {
                        "Restorasi berhasil! $noteCount catatan telah dipulihkan."
                    },
                    restoredNotesCount = noteCount,
                    safetySnapshotCreated = snapshotCreated
                )
            } finally {
                tempExtractDir.deleteRecursively()
            }
        } catch (e: Exception) {
            RestoreResult(false, "Gagal memulihkan data: ${e.localizedMessage ?: e.message}")
        }
    }

    private fun addFileToZip(zipOut: ZipOutputStream, file: File, entryPath: String) {
        zipOut.putNextEntry(ZipEntry(entryPath))
        FileInputStream(file).use { fis ->
            fis.copyTo(zipOut)
        }
        zipOut.closeEntry()
    }

    private fun addDirectoryToZip(zipOut: ZipOutputStream, folder: File, baseName: String): Long {
        var totalBytes = 0L
        val files = folder.listFiles() ?: return 0L
        for (f in files) {
            val entryPath = "$baseName/${f.name}"
            if (f.isDirectory) {
                totalBytes += addDirectoryToZip(zipOut, f, entryPath)
            } else {
                addFileToZip(zipOut, f, entryPath)
                totalBytes += f.length()
            }
        }
        return totalBytes
    }
}
