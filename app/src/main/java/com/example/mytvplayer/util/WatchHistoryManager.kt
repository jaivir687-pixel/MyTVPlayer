package com.example.mytvplayer.util

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class WatchHistoryItem(
    val id: String,
    val title: String,
    val videoUrl: String,
    val thumbnailUrl: String,
    val lastPosition: Long,
    val duration: Long,
    val isSeries: Boolean = false,
    val episodeTitle: String? = null,
    val lastWatchedTime: Long = System.currentTimeMillis()
) {
    val progress: Float
        get() = if (duration > 0) (lastPosition.toFloat() / duration).coerceIn(0f, 1f) else 0f
}

object WatchHistoryManager {
    private const val PREFS_NAME = "mytv_watch_history"
    private const val KEY_HISTORY = "history_list"
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    // वीडियो की प्रोग्रेस सेव करें
    fun saveProgress(
        context: Context,
        videoUrl: String,
        title: String,
        thumbnailUrl: String,
        position: Long,
        duration: Long,
        isSeries: Boolean = false,
        episodeTitle: String? = null
    ) {
        if (duration <= 0 || position < 3000) return

        val currentList = getHistory(context).toMutableList()
        val id = videoUrl.hashCode().toString()

        // 95% से ज्यादा देख ली तो Continue Watching से हटा दें
        if (position > duration * 0.95f) {
            currentList.removeAll { it.id == id || it.videoUrl == videoUrl }
        } else {
            currentList.removeAll { it.id == id || it.videoUrl == videoUrl }
            val item = WatchHistoryItem(
                id = id,
                title = title,
                videoUrl = videoUrl,
                thumbnailUrl = thumbnailUrl,
                lastPosition = position,
                duration = duration,
                isSeries = isSeries,
                episodeTitle = episodeTitle,
                lastWatchedTime = System.currentTimeMillis()
            )
            currentList.add(0, item)
        }

        val trimmed = currentList.take(15) // Max 15 recent items
        getPrefs(context).edit().putString(KEY_HISTORY, json.encodeToString(trimmed)).apply()
    }

    // पिछली छोड़ी हुई पोज़ीशन निकालें
    fun getSavedPosition(context: Context, videoUrl: String): Long {
        val item = getHistory(context).find { it.videoUrl == videoUrl }
        return item?.lastPosition ?: 0L
    }

    // पूरी हिस्ट्री लिस्ट लोड करें
    fun getHistory(context: Context): List<WatchHistoryItem> {
        val raw = getPrefs(context).getString(KEY_HISTORY, null) ?: return emptyList()
        return try {
            json.decodeFromString<List<WatchHistoryItem>>(raw)
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun deleteItem(context: Context, videoUrl: String) {
        val currentList = getHistory(context).toMutableList()
        currentList.removeAll { it.videoUrl == videoUrl }
        getPrefs(context).edit().putString(KEY_HISTORY, json.encodeToString(currentList)).apply()
    }
}