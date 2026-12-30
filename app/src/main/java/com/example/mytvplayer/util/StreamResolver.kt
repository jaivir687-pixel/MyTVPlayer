package com.example.mytvplayer.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

object StreamResolver {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    // 🚀 Google Drive, YouTube और Dailymotion के लिंक को ExoPlayer के लिए डायरेक्ट स्ट्रीम में बदलना
    suspend fun resolveStreamUrl(rawUrl: String): String = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return@withContext trimmed

        try {
            when {
                // 1. Google Drive Link
                trimmed.contains("drive.google.com") -> {
                    val fileId = extractGoogleDriveId(trimmed)
                    if (fileId != null) {
                        return@withContext "https://drive.google.com/uc?export=download&id=$fileId"
                    }
                }

                // 2. YouTube Link
                trimmed.contains("youtube.com") || trimmed.contains("youtu.be") -> {
                    val videoId = extractYouTubeId(trimmed)
                    if (videoId != null) {
                        return@withContext resolveYouTubeStream(videoId) ?: trimmed
                    }
                }

                // 3. Dailymotion Link
                trimmed.contains("dailymotion.com") || trimmed.contains("dai.ly") -> {
                    val videoId = extractDailymotionId(trimmed)
                    if (videoId != null) {
                        return@withContext resolveDailymotionStream(videoId) ?: trimmed
                    }
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("StreamResolver", "Resolve Error: ${e.message}")
        }
        return@withContext trimmed
    }

    private fun extractGoogleDriveId(url: String): String? {
        return when {
            url.contains("/file/d/") -> url.substringAfter("/file/d/").substringBefore("/").substringBefore("?").substringBefore("&")
            url.contains("id=") -> url.substringAfter("id=").substringBefore("&").substringBefore("#")
            else -> null
        }
    }

    // Dailymotion से डायरेक्ट HLS (.m3u8) निकालना
    private fun resolveDailymotionStream(videoId: String): String? {
        try {
            val url = "https://www.dailymotion.com/player/metadata/video/$videoId"
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
            if (response.isSuccessful) {
                val body = response.body?.string() ?: ""
                val root = json.parseToJsonElement(body).jsonObject
                val qualities = root["qualities"]?.jsonObject
                val autoList = qualities?.get("auto")?.jsonArray

                if (autoList != null && autoList.isNotEmpty()) {
                    return autoList[0].jsonObject["url"]?.jsonPrimitive?.content
                }
            }
            }
        } catch (_: Exception) {}
        return null
    }

    // YouTube से डायरेक्ट HLS / MP4 निकालना (Piped Engine)
    private fun resolveYouTubeStream(videoId: String): String? {
        val instances = listOf(
            "https://pipedapi.kavin.rocks",
            "https://api.piped.private.coffee",
            "https://piped-api.lunar.icu"
        )

        for (api in instances) {
            try {
                val url = "$api/streams/$videoId"
                val request = Request.Builder().url(url).build()
                client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string() ?: ""
                    val root = json.parseToJsonElement(body).jsonObject

                    val hlsUrl = root["hls"]?.jsonPrimitive?.content
                    if (!hlsUrl.isNullOrBlank()) return hlsUrl

                    val videoStreams = root["videoStreams"]?.jsonArray
                    if (videoStreams != null && videoStreams.isNotEmpty()) {
                        return videoStreams[0].jsonObject["url"]?.jsonPrimitive?.content
                    }
                }
                }
            } catch (_: Exception) {}
        }
        return null
    }

    private fun extractYouTubeId(url: String): String? {
        return when {
            url.contains("youtu.be/") -> url.substringAfter("youtu.be/").substringBefore("?").substringBefore("&")
            url.contains("v=") -> url.substringAfter("v=").substringBefore("&")
            url.contains("embed/") -> url.substringAfter("embed/").substringBefore("?")
            else -> null
        }
    }

    private fun extractDailymotionId(url: String): String? {
        return when {
            url.contains("dai.ly/") -> url.substringAfter("dai.ly/").substringBefore("?")
            url.contains("video/") -> url.substringAfter("video/").substringBefore("?").substringBefore("_")
            else -> null
        }
    }
}