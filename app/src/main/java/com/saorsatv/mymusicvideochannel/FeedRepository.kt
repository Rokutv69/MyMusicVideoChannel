package com.saorsatv.mymusicvideochannel

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class VideoItem(
    val id: String,
    val title: String,
    val artist: String,
    val description: String,
    val genre: String,
    val genres: List<String>,
    val year: String,
    val duration: String,
    val durationSeconds: Int,
    val imageUrl: String,
    val videoUrl: String,
    val srtUrl: String,
)

data class CategoryRow(
    val title: String,
    val items: List<VideoItem>,
)

object FeedRepository {
    private const val FEED_URL = "https://api.npoint.io/484f82225afad663a9c5.json"

    suspend fun fetchFeed(): Pair<List<VideoItem>, List<CategoryRow>> = withContext(Dispatchers.IO) {
        val connection = (URL(FEED_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 15000
        }
        val raw = connection.inputStream.bufferedReader().use { it.readText() }
        connection.disconnect()

        val root = JSONObject(raw)
        val allVideos = mutableListOf<VideoItem>()
        val seenIds = mutableSetOf<String>()

        fun parseItem(obj: JSONObject, fallbackGenre: String): VideoItem? {
            val id = obj.optString("id").ifBlank { obj.optString("title") }
            val title = obj.optString("title").trim()
            if (title.isBlank()) return null

            var videoUrl = obj.optString("videoUrl").ifBlank { obj.optString("url") }
            var durationSec = obj.optInt("duration", 0)
            val contentObj = obj.optJSONObject("content")
            if (contentObj != null) {
                if (durationSec <= 0) durationSec = contentObj.optInt("duration", 0)
                val videosArr = contentObj.optJSONArray("videos")
                if (videosArr != null && videosArr.length() > 0) {
                    val v0 = videosArr.optJSONObject(0)
                    if (v0 != null && videoUrl.isBlank()) {
                        videoUrl = v0.optString("url")
                    }
                }
            }
            if (videoUrl.isBlank()) return null

            val imageUrl = obj.optString("thumbnail")
                .ifBlank { obj.optString("image") }
                .ifBlank { obj.optString("poster") }
                .ifBlank { obj.optString("hdPosterUrl") }

            val description = obj.optString("shortDescription")
                .ifBlank { obj.optString("longDescription") }
                .ifBlank { obj.optString("description") }
                .ifBlank { "Watch $title in high definition on My Music Video Channel." }

            val releaseDate = obj.optString("releaseDate")
            val year = if (releaseDate.length >= 4) releaseDate.take(4) else "2026"

            val itemGenres = mutableListOf<String>()
            val genresArr = obj.optJSONArray("genres")
            if (genresArr != null) {
                for (i in 0 until genresArr.length()) {
                    val g = genresArr.optString(i).trim()
                    if (g.isNotBlank() && !g.equals("Music", ignoreCase = true) && !g.equals("Music Videos", ignoreCase = true)) {
                        itemGenres.add(g.replaceFirstChar { it.uppercase() })
                    }
                }
            }
            val tagsArr = obj.optJSONArray("tags")
            if (itemGenres.isEmpty() && tagsArr != null) {
                for (i in 0 until tagsArr.length()) {
                    val t = tagsArr.optString(i).trim()
                    if (t.isNotBlank() && !t.equals("Music", ignoreCase = true) && !t.equals("Music Videos", ignoreCase = true)) {
                        itemGenres.add(t.replaceFirstChar { it.uppercase() })
                    }
                }
            }
            val singleGenre = obj.optString("genre").trim()
            if (itemGenres.isEmpty() && singleGenre.isNotBlank() && !singleGenre.equals("Music", ignoreCase = true)) {
                itemGenres.add(singleGenre.replaceFirstChar { it.uppercase() })
            }
            if (itemGenres.isEmpty()) {
                val cleanFallback = if (fallbackGenre.isNotBlank() && !fallbackGenre.equals("Music", ignoreCase = true)) {
                    fallbackGenre.replaceFirstChar { it.uppercase() }
                } else {
                    "Featured Hits"
                }
                itemGenres.add(cleanFallback)
            }

            val artist = if (title.contains(" by ", ignoreCase = true)) {
                title.substringAfterLast(" by ").trim()
            } else {
                obj.optString("artist").trim()
            }

            val srtUrl = obj.optString("srtUrl").ifBlank {
                contentObj?.optJSONArray("captions")?.optJSONObject(0)?.optString("url") ?: ""
            }

            return VideoItem(
                id = id,
                title = title,
                artist = artist,
                description = description,
                genre = itemGenres.first(),
                genres = itemGenres.distinct(),
                year = year,
                duration = formatDuration(durationSec),
                durationSeconds = durationSec,
                imageUrl = imageUrl,
                videoUrl = videoUrl,
                srtUrl = srtUrl,
            )
        }

        val knownKeys = listOf("movies", "shortFormVideos", "musicVideos", "videos", "items")
        for (key in knownKeys) {
            val arr = root.optJSONArray(key)
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val parsed = parseItem(obj, "") ?: continue
                    if (seenIds.add(parsed.id)) {
                        allVideos.add(parsed)
                    }
                }
            }
        }

        val keysIter = root.keys()
        while (keysIter.hasNext()) {
            val key = keysIter.next()
            if (key in knownKeys || key in listOf("providerName", "lastUpdated", "language")) continue
            val arr = root.optJSONArray(key) ?: continue
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val parsed = parseItem(obj, key) ?: continue
                if (seenIds.add(parsed.id)) {
                    allVideos.add(parsed)
                }
            }
        }

        val grouped = linkedMapOf<String, MutableList<VideoItem>>()
        for (video in allVideos) {
            for (g in video.genres) {
                grouped.getOrPut(g) { mutableListOf() }.add(video)
            }
        }

        val categories = grouped.entries
            .sortedByDescending { it.value.size }
            .map { (genreName, list) -> CategoryRow(genreName, list) }

        Pair(allVideos, categories)
    }

    private fun formatDuration(totalSeconds: Int): String {
        if (totalSeconds <= 0) return "3:30"
        val mins = totalSeconds / 60
        val secs = totalSeconds % 60
        return "%d:%02d".format(mins, secs)
    }
}
