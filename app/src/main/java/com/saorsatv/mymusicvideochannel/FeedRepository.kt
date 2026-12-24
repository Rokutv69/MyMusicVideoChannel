package com.saorsatv.mymusicvideochannel

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object FeedRepository {
    private const val FEED_URL = "https://api.npoint.io/484f82225afad663a9c5.json"
    private const val PREFS_NAME = "mmvc_prefs"
    private const val KEY_MY_LIST = "my_list_ids"

    suspend fun fetchCatalog(): List<VideoItem> = withContext(Dispatchers.IO) {
        val conn = (URL(FEED_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 15000
            requestMethod = "GET"
        }
        val raw = conn.inputStream.bufferedReader().use { it.readText() }
        val root = JSONObject(raw)
        val result = mutableListOf<VideoItem>()

        val arrayKeys = listOf("shortFormVideos", "movies", "series", "tvSpecials", "liveFeeds")
        for (key in arrayKeys) {
            val arr = root.optJSONArray(key) ?: continue
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { "vid_${key}_$i" }
                val title = obj.optString("title").ifBlank { "Untitled Music Video" }
                val parts = title.split(" by ", ignoreCase = true, limit = 2)
                val songName = parts[0].trim()
                val artist = if (parts.size > 1) parts[1].trim() else "Featured Artist"
                val desc = obj.optString("longDescription")
                    .ifBlank { obj.optString("shortDescription") }
                    .ifBlank { title }
                val thumb = obj.optString("thumbnail")
                val releaseDate = obj.optString("releaseDate")
                val year = if (releaseDate.length >= 4) releaseDate.substring(0, 4) else "2026"

                val genresArr = obj.optJSONArray("genres")
                val genre = if (genresArr != null && genresArr.length() > 0) {
                    genresArr.optString(0).replaceFirstChar { it.uppercase() }
                } else {
                    "Music Videos"
                }

                var videoUrl = ""
                var durationSec = 0
                var srtUrl = ""
                val content = obj.optJSONObject("content")
                if (content != null) {
                    durationSec = content.optInt("duration", 0)
                    val videos = content.optJSONArray("videos")
                    if (videos != null && videos.length() > 0) {
                        videoUrl = videos.optJSONObject(0)?.optString("url").orEmpty()
                    }
                    val captions = content.optJSONArray("captions")
                    if (captions != null && captions.length() > 0) {
                        srtUrl = captions.optJSONObject(0)?.optString("url").orEmpty()
                    }
                }
                if (videoUrl.isBlank()) continue

                val mins = durationSec / 60
                val secs = durationSec % 60
                val durationStr = if (durationSec > 0) String.format("%d:%02d", mins, secs) else "3:30"

                result.add(
                    VideoItem(
                        id = id,
                        title = title,
                        artist = artist,
                        songName = songName,
                        description = desc,
                        genre = genre,
                        duration = durationStr,
                        year = year,
                        imageUrl = thumb,
                        videoUrl = videoUrl,
                        srtUrl = srtUrl,
                    )
                )
            }
        }
        result
    }

    fun buildCategories(videos: List<VideoItem>): List<CategoryRow> {
        val grouped = LinkedHashMap<String, MutableList<VideoItem>>()
        for (v in videos) {
            grouped.getOrPut(v.genre) { mutableListOf() }.add(v)
        }
        return grouped.map { (genre, items) -> CategoryRow(title = genre, items = items) }
    }

    fun getMyListIds(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_MY_LIST, emptySet())?.toSet() ?: emptySet()
    }

    fun toggleMyList(context: Context, id: String): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = getMyListIds(context).toMutableSet()
        if (current.contains(id)) current.remove(id) else current.add(id)
        prefs.edit().putStringSet(KEY_MY_LIST, current).apply()
        return current
    }
}
