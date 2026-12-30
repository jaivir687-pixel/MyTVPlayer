package com.example.mytvplayer.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.core.content.FileProvider
import kotlinx.coroutines.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

@Serializable
data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val releaseNotes: String = ""
)

class UpdateManager(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    suspend fun checkForUpdates(jsonUrl: String): UpdateInfo? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(jsonUrl)
                .addHeader("Cache-Control", "no-cache, no-store, must-revalidate")
                .addHeader("Pragma", "no-cache")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string().orEmpty()
                    if (body.isNotBlank()) return@withContext json.decodeFromString<UpdateInfo>(body)
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("UpdateManager", "Check Update Error: ${e.message}")
        }
        return@withContext null
    }

    fun downloadAndInstall(
        apkUrl: String,
        fileName: String = "MyTVPlayer_Update.apk",
        onFinished: (success: Boolean) -> Unit = {}
    ) {
        scope.launch {
            try {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Downloading update... Please wait.", Toast.LENGTH_SHORT).show()
                }

                val request = Request.Builder()
                    .url(apkUrl)
                    .addHeader("User-Agent", "Mozilla/5.0")
                    .build()

                client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Download failed: Server Error ${response.code}", Toast.LENGTH_LONG).show()
                        onFinished(false)
                    }
                    return@launch
                }

                val body = response.body ?: throw Exception("Empty response from server")
                val downloadsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir
                val apkFile = File(downloadsDir, fileName)
                if (apkFile.exists()) apkFile.delete()

                body.byteStream().use { inputStream ->
                    FileOutputStream(apkFile).use { outputStream ->
                        val buffer = ByteArray(8192)
                        var bytesRead: Int
                        while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                            outputStream.write(buffer, 0, bytesRead)
                        }
                        outputStream.flush()
                    }
                }

                withContext(Dispatchers.Main) {
                    onFinished(installApk(apkFile))
                }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    android.util.Log.e("UpdateManager", "Download Error: ${e.message}", e)
                    Toast.makeText(context, "Download failed: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                    onFinished(false)
                }
            }
        }
    }

    private fun installApk(apkFile: File): Boolean {
        try {
            if (!apkFile.exists() || apkFile.length() <= 0) {
                Toast.makeText(context, "Downloaded APK is invalid or empty", Toast.LENGTH_SHORT).show()
                return false
            }

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                if (!context.packageManager.canRequestPackageInstalls()) {
                    Toast.makeText(context, "Please grant 'Install unknown apps' permission", Toast.LENGTH_LONG).show()
                    val permissionIntent = Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                        data = Uri.parse("package:${context.packageName}")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(permissionIntent)
                    return false
                }
            }

            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            return true
        } catch (e: Exception) {
            Toast.makeText(context, "Install launch error: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            return false
        }
    }
}