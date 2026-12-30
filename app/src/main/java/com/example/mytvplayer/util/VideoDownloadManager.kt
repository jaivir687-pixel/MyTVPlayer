package com.example.mytvplayer.util

import android.content.Context
import android.content.SharedPreferences
import android.media.MediaScannerConnection
import android.os.Environment
import android.widget.Toast
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile

@Serializable
enum class DownloadStatus {
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED
}

@Serializable
data class DownloadTask(
    val id: String,
    val title: String,
    val videoUrl: String,
    val thumbnailUrl: String = "",
    val filePath: String,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val progress: Float = 0f,
    val status: DownloadStatus = DownloadStatus.DOWNLOADING
)

object VideoDownloadManager {

    private const val PREFS_NAME = "mytv_download_history"
    private const val KEY_SAVED_TASKS = "saved_tasks_json"

    private val client = OkHttpClient()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val activeJobs = mutableMapOf<String, Job>()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val _downloadList = MutableStateFlow<List<DownloadTask>>(emptyList())
    val downloadList: StateFlow<List<DownloadTask>> = _downloadList.asStateFlow()

    private var isLoaded = false

    // 🔄 ऐप शुरू होते ही पुराने डाउनलोड्स लोड करें
    fun init(context: Context) {
        if (!isLoaded) {
            isLoaded = true
            loadFromStorage(context)
        }
    }

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun loadFromStorage(context: Context) {
        val raw = getPrefs(context).getString(KEY_SAVED_TASKS, null)
        if (!raw.isNullOrBlank()) {
            try {
                val list = json.decodeFromString<List<DownloadTask>>(raw)
                // अगर ऐप बंद होने पर कोई डाउनलोड चल रहा था, तो उसे PAUSED सेट करें
                val verifiedList = list.mapNotNull { task ->
                    val file = File(task.filePath)
                    if (task.status == DownloadStatus.COMPLETED && !file.exists()) {
                        null // अगर यूजर ने गैलरी से फाइल डिलीट कर दी
                    } else if (task.status == DownloadStatus.DOWNLOADING) {
                        task.copy(status = DownloadStatus.PAUSED)
                    } else {
                        task
                    }
                }
                _downloadList.value = verifiedList
            } catch (e: Exception) {
                _downloadList.value = emptyList()
            }
        }
    }

    private fun saveToStorage(context: Context) {
        try {
            val raw = json.encodeToString(_downloadList.value)
            getPrefs(context).edit().putString(KEY_SAVED_TASKS, raw).apply()
        } catch (_: Exception) {}
    }

    // 📥 नया डाउनलोड शुरू करें
    fun startDownload(context: Context, videoUrl: String, title: String, thumbnailUrl: String = "") {
        init(context)
        if (videoUrl.isBlank()) {
            Toast.makeText(context, "Download link not available!", Toast.LENGTH_SHORT).show()
            return
        }
        if (videoUrl.substringBefore('?').endsWith(".m3u8", ignoreCase = true)) {
            Toast.makeText(context, "HLS offline downloads are not supported", Toast.LENGTH_LONG).show()
            return
        }

        val id = videoUrl.hashCode().toString()
        val cleanTitle = title.replace("[^a-zA-Z0-9.-]".toRegex(), "_")
        val moviesDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
        val appFolder = File(moviesDir, "MyTVPlayer").apply { if (!exists()) mkdirs() }
        val destinationFile = File(appFolder, "${cleanTitle}_${id}.mp4")

        val existing = _downloadList.value.find { it.id == id }
        if (existing != null && existing.status == DownloadStatus.COMPLETED) {
            Toast.makeText(context, "Already downloaded in MYTV storage!", Toast.LENGTH_SHORT).show()
            return
        }

        val task = DownloadTask(
            id = id,
            title = title,
            videoUrl = videoUrl,
            thumbnailUrl = thumbnailUrl,
            filePath = destinationFile.absolutePath,
            downloadedBytes = if (destinationFile.exists()) destinationFile.length() else 0L,
            status = DownloadStatus.DOWNLOADING
        )

        updateTask(context, task)
        Toast.makeText(context, "📥 Download started!", Toast.LENGTH_SHORT).show()
        val previousJob = activeJobs[id]
        scope.launch(Dispatchers.Main) {
            previousJob?.cancelAndJoin()
            downloadInternal(context, task)
        }
    }

    // ⏸️ पॉज करें
    fun pauseDownload(context: Context, id: String) {
        activeJobs[id]?.cancel()
        val task = _downloadList.value.find { it.id == id } ?: return
        updateTask(context, task.copy(status = DownloadStatus.PAUSED))
    }

    // ▶️ रिज्यूम करें
    fun resumeDownload(context: Context, id: String) {
        val task = _downloadList.value.find { it.id == id } ?: return
        updateTask(context, task.copy(status = DownloadStatus.DOWNLOADING))
        val previousJob = activeJobs[id]
        scope.launch(Dispatchers.Main) {
            previousJob?.cancelAndJoin()
            if (_downloadList.value.any { it.id == id && it.status == DownloadStatus.DOWNLOADING }) {
                downloadInternal(context, task)
            }
        }
    }

    // 🗑️ डिलीट करें
    fun deleteDownload(context: Context, id: String) {
        val previousJob = activeJobs[id]
        previousJob?.cancel()
        val task = _downloadList.value.find { it.id == id } ?: return
        _downloadList.value = _downloadList.value.filter { it.id != id }
        saveToStorage(context)
        scope.launch(Dispatchers.Main) {
            previousJob?.join()
            if (activeJobs[id] === previousJob) {
                activeJobs.remove(id)
                File(task.filePath).delete()
            }
        }
    }

    private fun downloadInternal(context: Context, task: DownloadTask) {
        val job = scope.launch {
            try {
                val file = File(task.filePath)
                var downloadedBytes = if (file.exists()) file.length() else 0L

                val requestBuilder = Request.Builder().url(task.videoUrl)
                if (downloadedBytes > 0) {
                    requestBuilder.addHeader("Range", "bytes=$downloadedBytes-")
                }

                client.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    updateTask(context, task.copy(status = DownloadStatus.FAILED))
                    return@launch
                }

                val contentType = response.header("Content-Type").orEmpty().lowercase()
                if (contentType.contains("text/html") || contentType.contains("mpegurl") ||
                    task.videoUrl.substringBefore('?').endsWith(".m3u8", ignoreCase = true)) {
                    updateTask(context, task.copy(status = DownloadStatus.FAILED))
                    return@launch
                }
                val body = response.body ?: run {
                    updateTask(context, task.copy(status = DownloadStatus.FAILED))
                    return@launch
                }

                // A server can ignore Range and return the entire file; never append that response.
                if (downloadedBytes > 0 && response.code != 206) downloadedBytes = 0L
                val contentLength = body.contentLength()
                val totalBytes = if (contentLength > 0) downloadedBytes + contentLength else -1L

                val inputStream: InputStream = body.byteStream()
                val randomAccessFile = RandomAccessFile(file, "rw")
                if (downloadedBytes == 0L) randomAccessFile.setLength(0L)
                randomAccessFile.seek(downloadedBytes)

                val buffer = ByteArray(8192)
                var bytesRead: Int
                var lastProgressUpdate = System.currentTimeMillis()

                try {
                while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                    ensureActive()
                    randomAccessFile.write(buffer, 0, bytesRead)
                    downloadedBytes += bytesRead

                    val now = System.currentTimeMillis()
                    if (now - lastProgressUpdate > 500) {
                        val progress = if (totalBytes > 0) downloadedBytes.toFloat() / totalBytes else 0f
                        updateTask(context, task.copy(
                            downloadedBytes = downloadedBytes,
                            totalBytes = totalBytes,
                            progress = progress.coerceIn(0f, 1f),
                            status = DownloadStatus.DOWNLOADING
                        ))
                        lastProgressUpdate = now
                    }
                }

                } finally {
                    randomAccessFile.close()
                }

                // गैलरी में वीडियो स्कैन करवाएं
                MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf("video/mp4"), null)

                updateTask(context, task.copy(
                    downloadedBytes = downloadedBytes,
                    totalBytes = if (totalBytes > 0) totalBytes else downloadedBytes,
                    progress = 1f,
                    status = DownloadStatus.COMPLETED
                ))

                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Download saved: ${task.title}", Toast.LENGTH_LONG).show()
                }
                }
            } catch (e: CancellationException) {
                // User paused
            } catch (e: Exception) {
                if (isActive) updateTask(context, task.copy(status = DownloadStatus.FAILED))
            }
        }

        activeJobs[task.id] = job
    }

    private fun updateTask(context: Context, updatedTask: DownloadTask) {
        val currentList = _downloadList.value.toMutableList()
        val index = currentList.indexOfFirst { it.id == updatedTask.id }
        if (index != -1) {
            currentList[index] = updatedTask
        } else {
            currentList.add(0, updatedTask)
        }
        _downloadList.value = currentList
        saveToStorage(context)
    }
}