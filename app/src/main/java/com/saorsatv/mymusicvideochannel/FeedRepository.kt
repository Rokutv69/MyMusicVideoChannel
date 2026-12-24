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
    val songName: String,
    val description: String,
    val genre: String,
    val duration: String,
    val year: String,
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
        val conn = (URL(FEED_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 15000
            setRequestProperty("Accept", "application/json")
        }
        val raw = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()

        val root = JSONObject(raw)
        val videos = mutableListOf<VideoItem>()
        val seenIds = mutableSetOf<String>()
        val categoryMap = linkedMapOf<String, MutableList<VideoItem>>()

        fun formatDuration(seconds: Int): String {
            if (seconds <= 0) return ""
            val m = seconds / 60
            val s = seconds % 60
            return "${m}m ${s.toString().padStart(2, '0')}s"
        }

        fun extractGenres(obj: JSONObject, fallbackCat: String): List<String> {
            val found = mutableListOf<String>()
            val gArr = obj.optJSONArray("genres")
            if (gArr != null) {
                for (i in 0 until gArr.length()) {
                    val g = gArr.optString(i).trim()
                    if (g.isNotBlank() && !g.equals("Music", ignoreCase = true) && !g.equals("Music Videos", ignoreCase = true)) {
                        found.add(g.replaceFirstChar { it.uppercase() })
                    }
                }
            }
            val tArr = obj.optJSONArray("tags")
            if (found.isEmpty() && tArr != null) {
                for (i in 0 until tArr.length()) {
                    val t = tArr.optString(i).trim()
                    if (t.isNotBlank() && !t.equals("Music", ignoreCase = true) && !t.equals("Music Videos", ignoreCase = true)) {
                        found.add(t.replaceFirstChar { it.uppercase() })
                    }
                }
            }
            if (found.isEmpty()) {
                val singleG = obj.optString("genre").trim()
                if (singleG.isNotBlank() && !singleG.equals("Music", ignoreCase = true)) {
                    found.add(singleG.replaceFirstChar { it.uppercase() })
                }
            }
            if (found.isEmpty()) {
                found.add(if (fallbackCat.isNotBlank()) fallbackCat else "Featured")
            }
            return found.distinct()
        }

        fun parseItem(obj: JSONObject, fallbackCat: String) {
            val id = obj.optString("id").ifBlank { obj.optString("title") }
            val title = obj.optString("title").trim()
            if (title.isBlank()) return

            val parts = title.split(" - ", " – ", limit = 2)
            val artist = if (parts.size == 2) parts[0].trim() else obj.optString("artist", "Featured Artist").trim()
            val songName = if (parts.size == 2) parts[1].trim() else title

            val desc = obj.optString("shortDescription")
                .ifBlank { obj.optString("longDescription") }
                .ifBlank { obj.optString("description") }
                .trim()

            val thumb = obj.optString("thumbnail")
                .ifBlank { obj.optString("hdPosterUrl") }
                .ifBlank { obj.optString("posterUrl") }
                .trim()

            val content = obj.optJSONObject("content")
            var videoUrl = obj.optString("url").trim()
            var durationSec = obj.optInt("duration", 0)
            var srtUrl = ""

            if (content != null) {
                if (durationSec <= 0) durationSec = content.optInt("duration", 0)
                val videosArr = content.optJSONArray("videos")
                if (videosArr != null && videosArr.length() > 0) {
                    val firstVid = videosArr.optJSONObject(0)
                    if (firstVid != null) {
                        videoUrl = firstVid.optString("url").ifBlank { videoUrl }
                    }
                }
                val captionsArr = content.optJSONArray("captions")
                if (captionsArr != null && captionsArr.length() > 0) {
                    val firstCap = captionsArr.optJSONObject(0)
                    if (firstCap != null) {
                        srtUrl = firstCap.optString("url").trim()
                    }
                }
            }

            if (videoUrl.isBlank()) return

            val releaseDate = obj.optString("releaseDate").trim()
            val year = if (releaseDate.length >= 4) releaseDate.substring(0, 4) else ""
            val itemGenres = extractGenres(obj, fallbackCat)
            val primaryGenre = itemGenres.firstOrNull() ?: "Music"

            val item = VideoItem(
                id = id,
                title = title,
                artist = artist,
                songName = songName,
                description = desc,
                genre = primaryGenre,
                duration = formatDuration(durationSec),
                year = year,
                imageUrl = thumb,
                videoUrl = videoUrl,
                srtUrl = srtUrl,
            )

            if (seenIds.add(id)) {
                videos.add(item)
            }
            for (g in itemGenres) {
                val list = categoryMap.getOrPut(g) { mutableListOf() }
                if (list.none { it.id == id }) {
                    list.add(item)
                }
            }
        }

        val arrayKeys = listOf("shortFormVideos", "movies", "videos", "items", "series", "tvSpecials")
        for (key in arrayKeys) {
            val arr: JSONArray? = root.optJSONArray(key)
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val itemObj = arr.optJSONObject(i) ?: continue
                    parseItem(itemObj, "Music")
                }
            }
        }

        val catsArr = root.optJSONArray("categories")
        if (catsArr != null && videos.isEmpty()) {
            for (i in 0 until catsArr.length()) {
                val catObj = catsArr.optJSONObject(i) ?: continue
                val catName = catObj.optString("name").ifBlank { catObj.optString("title") }.trim()
                val itemsArr = catObj.optJSONArray("items") ?: catObj.optJSONArray("videos") ?: continue
                for (j in 0 until itemsArr.length()) {
                    val itemObj = itemsArr.optJSONObject(j) ?: continue
                    parseItem(itemObj, catName)
                }
            }
        }

        val sortedRows = categoryMap.entries
            .sortedByDescending { it.value.size }
            .map { CategoryRow(it.key, it.value) }

        Pair(videos, sortedRows)
    }
}
