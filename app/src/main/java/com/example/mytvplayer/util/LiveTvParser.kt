package com.example.mytvplayer.util

import com.example.mytvplayer.model.Movie
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedReader
import java.io.InputStreamReader

object LiveTvParser {

    private val client = OkHttpClient()

    // 🌐 User provided M3U Index (Global)
    // For better performance in India, we also try to parse specific segments if needed.
    private const val M3U_URL = "https://iptv-org.github.io/iptv/index.m3u"

    // Fallback Indian specific M3U for better reliability if global is too large
    private const val INDIA_M3U_URL = "https://iptv-org.github.io/iptv/countries/in.m3u"

    suspend fun fetchLiveChannels(): List<Movie> = withContext(Dispatchers.IO) {
        val channelList = mutableListOf<Movie>()

        // Try India specific first for better relevance, then global if empty
        val urlsToTry = listOf(INDIA_M3U_URL, M3U_URL)

        for (url in urlsToTry) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .addHeader("Cache-Control", "no-cache")
                    .build()

                val response = client.newCall(request).execute()
                response.use { response ->
                if (response.isSuccessful) {
                    val inputStream = response.body?.byteStream()
                    if (inputStream != null) {
                    val reader = BufferedReader(InputStreamReader(inputStream))

                    var currentLine: String?
                    var channelName = ""
                    var logoUrl = ""
                    var groupTitle = "General"

                    while (reader.readLine().also { currentLine = it } != null) {
                        val line = currentLine!!.trim()

                        if (line.startsWith("#EXTINF:")) {
                            // Extract Name (last part after comma)
                            channelName = line.substringAfterLast(",").trim()

                            // Extract Logo: tvg-logo="url"
                            logoUrl = extractMetadata(line, "tvg-logo")

                            // Extract Group/Category: group-title="category"
                            groupTitle = extractMetadata(line, "group-title").ifEmpty { "Other" }

                        } else if (line.startsWith("http") && channelName.isNotEmpty()) {
                            val streamUrl = line

                            channelList.add(
                                Movie(
                                    id = "live_${streamUrl.hashCode()}",
                                    title = channelName,
                                    description = "$groupTitle Live Stream",
                                    videoUrl = streamUrl,
                                    thumbnailUrl = logoUrl.ifEmpty { "https://via.placeholder.com/300x200?text=${channelName.replace(" ", "+")}" },
                                    category = groupTitle,
                                    isSeries = false
                                )
                            )
                            // Reset for next
                            channelName = ""
                            logoUrl = ""
                            groupTitle = "General"
                        }
                    }
                    // If we found channels in the specific list, we stop and don't load the massive global index
                    }
                }
                }
                if (channelList.isNotEmpty()) break
            } catch (e: Exception) {
                android.util.Log.e("LiveTvParser", "Error parsing M3U from $url: ${e.message}")
            }
        }

        return@withContext channelList.sortedBy { it.title }
    }

    private fun extractMetadata(line: String, key: String): String {
        val searchKey = "$key=\""
        if (!line.contains(searchKey)) return ""
        val start = line.indexOf(searchKey) + searchKey.length
        val end = line.indexOf("\"", start)
        return if (start != -1 && end != -1) line.substring(start, end) else ""
    }
}
