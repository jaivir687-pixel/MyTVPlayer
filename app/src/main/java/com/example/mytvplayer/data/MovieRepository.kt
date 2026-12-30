package com.example.mytvplayer.data

import android.content.Context
import com.example.mytvplayer.model.Movie
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

class MovieRepository(private val context: Context) {
    private val client = OkHttpClient()
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    // 🌟 आपकी मुख्य Google Drive वाली JSON फ़ाइल
    private val JSON_URL = "https://gist.githubusercontent.com/jaivir687-pixel/c4b386bfa0d56287c74e14942084dfa6/raw/movies.json"
    private val PREFS_NAME = "movie_offline_cache"
    private val KEY_CACHED_JSON = "cached_movies_json"

    suspend fun getMovies(): List<Movie> = withContext(Dispatchers.IO) {
        try {
            val urlWithCacheBuster = "$JSON_URL?t=${System.currentTimeMillis()}"
            val request = Request.Builder()
                .url(urlWithCacheBuster)
                .addHeader("Cache-Control", "no-cache, no-store, must-revalidate")
                .addHeader("Pragma", "no-cache")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string().orEmpty()
                    if (body.isNotBlank()) {
                        val movies = parseAndNormalizeMovies(body)
                        saveToCache(body)
                        return@withContext movies
                    }
                }
            }
            loadFromCache()
        } catch (e: Exception) {
            android.util.Log.e("MovieRepository", "Error fetching movies: ${e.message}")
            loadFromCache()
        }
    }

    private fun parseAndNormalizeMovies(jsonString: String): List<Movie> {
        val movies = json.decodeFromString<List<Movie>>(jsonString)
        return movies.map { movie ->
            if (movie.episodes.isNotEmpty() && !movie.isSeries) {
                movie.copy(isSeries = true)
            } else {
                movie
            }
        }
    }

    private fun saveToCache(jsonString: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CACHED_JSON, jsonString)
            .apply()
    }

    private fun loadFromCache(): List<Movie> {
        val cached = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CACHED_JSON, null)

        if (!cached.isNullOrBlank()) {
            return try {
                parseAndNormalizeMovies(cached)
            } catch (e: Exception) {
                emptyList()
            }
        }
        return emptyList()
    }
}