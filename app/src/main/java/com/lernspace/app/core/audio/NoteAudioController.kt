package com.lernspace.app.core.audio

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AudioRecordingState(
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val elapsedMs: Long = 0L,
    val amplitude: Int = 0 // 0 to 32767
)

data class AudioPlaybackState(
    val isPlaying: Boolean = false,
    val currentPositionMs: Int = 0,
    val totalDurationMs: Int = 0
)

data class AudioRecordingItem(
    val id: String,
    val fileName: String,
    val title: String,
    val createdAtMs: Long,
    val durationMs: Int = 0
)

/**
 * Controller for recording and playing multiple audio lectures tied to a specific note.
 * Stores audio files under files/notes/audio/ (AAC/MP4 compressed for small size & high voice clarity).
 */
class NoteAudioController(
    private val context: Context,
    private val noteId: String
) {
    private val audioDir: File
        get() = File(context.filesDir, "notes/audio").apply { if (!exists()) mkdirs() }

    private val prefs by lazy {
        context.getSharedPreferences("note_audio_recordings_v1", Context.MODE_PRIVATE)
    }

    var recordings by mutableStateOf<List<AudioRecordingItem>>(emptyList())
        private set

    var activeRecordingId by mutableStateOf<String?>(null)
        private set

    val activeRecording: AudioRecordingItem?
        get() = recordings.firstOrNull { it.id == activeRecordingId } ?: recordings.firstOrNull()

    val audioFile: File
        get() {
            val active = activeRecording
            return if (active != null) File(audioDir, active.fileName)
            else File(audioDir, "$noteId.m4a")
        }

    var recordingState by mutableStateOf(AudioRecordingState())
        private set

    var playbackState by mutableStateOf(AudioPlaybackState())
        private set

    /** Lightweight 60fps playback cursor for smooth ink-sync animation without recomposing the top bar. */
    var livePlaybackPosMs by mutableLongStateOf(0L)
        private set

    var hasExistingRecording by mutableStateOf(false)
        private set

    var playbackSpeed by mutableFloatStateOf(1.0f)
        private set

    val currentRecordingElapsedMs: Long
        get() = if (recordingState.isRecording && !recordingState.isPaused) {
            recordingState.elapsedMs
        } else {
            -1L
        }

    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var recordingStartTime = 0L
    private var pausedAccumulatedMs = 0L
    private var pendingRecordingItem: AudioRecordingItem? = null

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var recordingTickerJob: Job? = null
    private var playbackTickerJob: Job? = null

    init {
        loadRecordings()
        checkExistingAudio()
    }

    private fun loadRecordings() {
        val raw = prefs.getString("note_$noteId", null)
        val loaded = mutableListOf<AudioRecordingItem>()
        if (!raw.isNullOrBlank()) {
            try {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val fileName = obj.optString("fileName")
                    val file = File(audioDir, fileName)
                    if (id.isNotBlank() && fileName.isNotBlank() && file.exists() && file.length() > 0L) {
                        loaded.add(
                            AudioRecordingItem(
                                id = id,
                                fileName = fileName,
                                title = obj.optString("title").ifBlank { "Rekaman ${loaded.size + 1}" },
                                createdAtMs = obj.optLong("createdAtMs", file.lastModified()),
                                durationMs = obj.optInt("durationMs", 0)
                            )
                        )
                    }
                }
            } catch (_: Exception) {}
        }

        // Migrate / include legacy single-file <noteId>.m4a if present and not yet listed
        val legacyFile = File(audioDir, "$noteId.m4a")
        if (legacyFile.exists() && legacyFile.length() > 0L && loaded.none { it.fileName == legacyFile.name }) {
            loaded.add(
                0,
                AudioRecordingItem(
                    id = "legacy_$noteId",
                    fileName = legacyFile.name,
                    title = "Rekaman 1",
                    createdAtMs = legacyFile.lastModified(),
                    durationMs = readFileDuration(legacyFile)
                )
            )
        }

        recordings = loaded
        if (activeRecordingId == null || loaded.none { it.id == activeRecordingId }) {
            activeRecordingId = loaded.lastOrNull()?.id
        }
        saveRecordings()
    }

    private fun saveRecordings() {
        val arr = JSONArray()
        recordings.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("fileName", item.fileName)
                    put("title", item.title)
                    put("createdAtMs", item.createdAtMs)
                    put("durationMs", item.durationMs)
                }
            )
        }
        prefs.edit().putString("note_$noteId", arr.toString()).apply()
    }

    private fun readFileDuration(file: File): Int {
        if (!file.exists() || file.length() <= 0L) return 0
        return try {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
            }
            val dur = mp.duration
            mp.release()
            dur
        } catch (_: Exception) {
            0
        }
    }

    fun selectRecording(recordingId: String) {
        if (recordingState.isRecording) return
        if (activeRecordingId == recordingId && hasExistingRecording) return
        stopPlayback()
        activeRecordingId = recordingId
        livePlaybackPosMs = 0L
        playbackState = AudioPlaybackState()
        checkExistingAudio()
    }

    fun renameRecording(recordingId: String, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        recordings = recordings.map { if (it.id == recordingId) it.copy(title = clean) else it }
        saveRecordings()
    }

    fun checkExistingAudio(): Boolean {
        val active = activeRecording
        val file = if (active != null) File(audioDir, active.fileName) else File(audioDir, "$noteId.m4a")
        val exists = file.exists() && file.length() > 0L
        hasExistingRecording = exists
        if (exists && !playbackState.isPlaying && playbackState.totalDurationMs == 0) {
            loadDuration()
        }
        return exists
    }

    private fun loadDuration() {
        val file = audioFile
        if (!file.exists()) return
        val dur = readFileDuration(file)
        if (dur > 0) {
            playbackState = playbackState.copy(totalDurationMs = dur)
            val activeId = activeRecording?.id
            if (activeId != null && activeRecording?.durationMs == 0) {
                recordings = recordings.map { if (it.id == activeId) it.copy(durationMs = dur) else it }
                saveRecordings()
            }
        }
    }

    fun startRecording(): Boolean = startNewRecording()

    fun startNewRecording(): Boolean {
        if (recordingState.isRecording) return true
        stopPlayback()

        val now = System.currentTimeMillis()
        val nextIndex = recordings.size + 1
        val timeLabel = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now))
        val recId = "${noteId}_$now"
        val fileName = "$recId.m4a"
        val targetFile = File(audioDir, fileName)
        val item = AudioRecordingItem(
            id = recId,
            fileName = fileName,
            title = "Rekaman $nextIndex ($timeLabel)",
            createdAtMs = now,
            durationMs = 0
        )

        return try {
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(64000) // 64kbps: clear voice, very small file (~28MB per hour)
            mr.setAudioSamplingRate(44100)
            mr.setOutputFile(targetFile.absolutePath)
            mr.prepare()
            mr.start()

            recorder = mr
            pendingRecordingItem = item
            recordingStartTime = SystemClock.elapsedRealtime()
            pausedAccumulatedMs = 0L
            recordingState = AudioRecordingState(isRecording = true, isPaused = false, elapsedMs = 0L)

            startRecordingTicker()
            true
        } catch (e: Exception) {
            android.util.Log.e("NoteAudioController", "Failed to start recording: ${e.message}", e)
            try {
                recorder?.release()
            } catch (_: Exception) {}
            recorder = null
            pendingRecordingItem = null
            if (targetFile.exists()) targetFile.delete()
            false
        }
    }

    fun pauseRecording() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && recordingState.isRecording && !recordingState.isPaused) {
            try {
                recorder?.pause()
                pausedAccumulatedMs += SystemClock.elapsedRealtime() - recordingStartTime
                recordingState = recordingState.copy(isPaused = true, amplitude = 0)
            } catch (_: Exception) {}
        }
    }

    fun resumeRecording() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && recordingState.isRecording && recordingState.isPaused) {
            try {
                recorder?.resume()
                recordingStartTime = SystemClock.elapsedRealtime()
                recordingState = recordingState.copy(isPaused = false)
            } catch (_: Exception) {}
        }
    }

    fun stopRecording() {
        if (!recordingState.isRecording) return
        recordingTickerJob?.cancel()
        recordingTickerJob = null

        val elapsed = recordingState.elapsedMs.toInt()
        try {
            recorder?.apply {
                stop()
                release()
            }
        } catch (_: Exception) {
        } finally {
            recorder = null
            recordingState = AudioRecordingState(isRecording = false)
            val finishedItem = pendingRecordingItem
            pendingRecordingItem = null
            if (finishedItem != null) {
                val f = File(audioDir, finishedItem.fileName)
                if (f.exists() && f.length() > 0L) {
                    val dur = readFileDuration(f).takeIf { it > 0 } ?: elapsed
                    val finalItem = finishedItem.copy(durationMs = dur)
                    recordings = recordings + finalItem
                    activeRecordingId = finalItem.id
                    saveRecordings()
                    playbackState = AudioPlaybackState(totalDurationMs = dur)
                } else if (f.exists()) {
                    f.delete()
                }
            }
            checkExistingAudio()
        }
    }

    private fun startRecordingTicker() {
        recordingTickerJob?.cancel()
        recordingTickerJob = scope.launch {
            while (isActive && recordingState.isRecording) {
                delay(60) // ~17 fps for silky smooth live waveform rolling
                if (!recordingState.isPaused) {
                    val currentElapsed = pausedAccumulatedMs + (SystemClock.elapsedRealtime() - recordingStartTime)
                    val amp = try { recorder?.maxAmplitude ?: 0 } catch (_: Exception) { 0 }
                    recordingState = recordingState.copy(
                        elapsedMs = currentElapsed,
                        amplitude = amp
                    )
                }
            }
        }
    }

    // ── PLAYBACK ─────────────────────────────────────────────────────────────
    fun togglePlayback() {
        if (playbackState.isPlaying) {
            pausePlayback()
        } else {
            startPlayback()
        }
    }

    fun startPlayback() {
        if (recordingState.isRecording) return
        val file = audioFile
        if (!file.exists()) return

        if (player != null && !playbackState.isPlaying) {
            applyPlaybackSpeed(player)
            player?.start()
            playbackState = playbackState.copy(isPlaying = true)
            startPlaybackTicker()
            return
        }

        try {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    livePlaybackPosMs = 0L
                    playbackState = playbackState.copy(isPlaying = false, currentPositionMs = 0)
                    playbackTickerJob?.cancel()
                }
            }
            player = mp
            applyPlaybackSpeed(mp)
            mp.start()
            livePlaybackPosMs = 0L
            playbackState = AudioPlaybackState(
                isPlaying = true,
                currentPositionMs = 0,
                totalDurationMs = mp.duration
            )
            startPlaybackTicker()
        } catch (_: Exception) {
            stopPlayback()
        }
    }

    fun cyclePlaybackSpeed() {
        val speeds = listOf(1.0f, 1.25f, 1.5f, 2.0f, 0.75f)
        val idx = speeds.indexOfFirst { kotlin.math.abs(it - playbackSpeed) < 0.05f }
        playbackSpeed = speeds[(idx + 1) % speeds.size]
        applyPlaybackSpeed(player)
    }

    private fun applyPlaybackSpeed(mp: MediaPlayer?) {
        val activeMp = mp ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                val params = activeMp.playbackParams
                params.speed = playbackSpeed
                activeMp.playbackParams = params
            } catch (_: Exception) {}
        }
    }

    fun pausePlayback() {
        try {
            player?.pause()
            playbackState = playbackState.copy(isPlaying = false)
            playbackTickerJob?.cancel()
        } catch (_: Exception) {}
    }

    fun seekTo(positionMs: Int) {
        try {
            player?.seekTo(positionMs)
            livePlaybackPosMs = positionMs.toLong()
            playbackState = playbackState.copy(currentPositionMs = positionMs)
        } catch (_: Exception) {}
    }

    fun seekAndPlay(positionMs: Int): Boolean {
        if (recordingState.isRecording || !audioFile.exists()) return false
        if (!playbackState.isPlaying) {
            startPlayback()
        }
        val clamped = positionMs.coerceIn(0, playbackState.totalDurationMs.coerceAtLeast(positionMs))
        seekTo(clamped)
        return true
    }

    fun stopPlayback() {
        playbackTickerJob?.cancel()
        playbackTickerJob = null
        try {
            player?.apply {
                if (isPlaying) stop()
                release()
            }
        } catch (_: Exception) {
        } finally {
            player = null
            livePlaybackPosMs = 0L
            playbackState = playbackState.copy(isPlaying = false, currentPositionMs = 0)
        }
    }

    fun deleteRecording(recordingId: String? = activeRecording?.id) {
        stopPlayback()
        if (recordingState.isRecording) {
            stopRecording()
        }
        val target = recordings.firstOrNull { it.id == recordingId } ?: activeRecording
        if (target != null) {
            val f = File(audioDir, target.fileName)
            if (f.exists()) f.delete()
            recordings = recordings.filterNot { it.id == target.id }
            activeRecordingId = recordings.lastOrNull()?.id
            saveRecordings()
        } else {
            val legacy = File(audioDir, "$noteId.m4a")
            if (legacy.exists()) legacy.delete()
            activeRecordingId = null
        }
        livePlaybackPosMs = 0L
        playbackState = AudioPlaybackState()
        checkExistingAudio()
    }

    private fun startPlaybackTicker() {
        playbackTickerJob?.cancel()
        playbackTickerJob = scope.launch {
            var lastUiSyncPos = -1
            while (isActive && playbackState.isPlaying) {
                delay(16)
                player?.let { mp ->
                    if (mp.isPlaying) {
                        val pos = mp.currentPosition
                        livePlaybackPosMs = pos.toLong()
                        if (lastUiSyncPos < 0 || kotlin.math.abs(pos - lastUiSyncPos) >= 120) {
                            lastUiSyncPos = pos
                            playbackState = playbackState.copy(
                                currentPositionMs = pos,
                                totalDurationMs = mp.duration
                            )
                        }
                    }
                }
            }
        }
    }

    fun release() {
        stopRecording()
        stopPlayback()
        scope.cancel()
    }

    companion object {
        fun formatDuration(ms: Long): String {
            val totalSeconds = (ms / 1000).coerceAtLeast(0)
            val minutes = totalSeconds / 60
            val seconds = totalSeconds % 60
            return String.format("%02d:%02d", minutes, seconds)
        }
    }
}
