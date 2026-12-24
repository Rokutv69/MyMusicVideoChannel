package com.saorsatv.mymusicvideochannel

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object FeedRepository {
    private const val FEED_URL = "https://api.npoint.io/484f82225afad663a9c5.json"

    suspend fun fetchFeed(): FeedResult = withContext(Dispatchers.IO) {
        val conn = (URL(FEED_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 15000
        }
        val raw = conn.inputStream.bufferedReader().use { it.readText() }
        val root = JSONObject(raw)

        val videosArr = JSONArray()
        root.optJSONArray("shortFormVideos")?.let { arr ->
            for (i in 0 until arr.length()) videosArr.put(arr.getJSONObject(i))
        }
        root.optJSONArray("movies")?.let { arr ->
            for (i in 0 until arr.length()) videosArr.put(arr.getJSONObject(i))
        }

        val itemsById = mutableMapOf<String, VideoItem>()
        val parsedList = mutableListOf<VideoItem>()

        for (i in 0 until videosArr.length()) {
            val v = videosArr.optJSONObject(i) ?: continue
            val id = v.optString("id", "")
            val rawTitle = v.optString("title", "")
            if (id.isEmpty() || rawTitle.isEmpty()) continue

            val cleanTitle = cleanStr(rawTitle)
            val longDesc = v.optString("longDescription", "")
            val shortDesc = v.optString("shortDescription", "")
            val cleanDesc = if (longDesc.isNotEmpty() && longDesc != "Long description of the content") {
                cleanStr(longDesc)
            } else {
                cleanStr(shortDesc)
            }

            var streamUrl = ""
            var srtUrl = ""
            var durSec = 0

            v.optJSONObject("content")?.let { c ->
                durSec = c.optInt("duration", 0)
                c.optJSONArray("videos")?.let { vids ->
                    if (vids.length() > 0) {
                        streamUrl = vids.getJSONObject(0).optString("url", "")
                    }
                }
                c.optJSONArray("captions")?.let { caps ->
                    if (caps.length() > 0) {
                        val capUrl = caps.getJSONObject(0).optString("url", "")
                        if (capUrl.lowercase().endsWith(".srt")) srtUrl = capUrl
                    }
                }
            }

            val tags = mutableListOf<String>()
            v.optJSONArray("tags")?.let { tArr ->
                for (t in 0 until tArr.length()) tags.add(tArr.getString(t))
            }

            val genre = tags.firstOrNull() ?: "Music Video"
            val artist = extractArtist(cleanTitle, cleanDesc)
            val rating = v.optJSONObject("rating")?.optString("rating", "G") ?: "G"

            val item = VideoItem(
                id = id,
                title = cleanTitle,
                artist = artist,
                description = cleanDesc,
                thumbnail = v.optString("thumbnail", ""),
                streamUrl = streamUrl,
                srtUrl = srtUrl,
                durationSec = durSec,
                runtime = formatRuntime(durSec),
                genre = genre,
                releaseDate = v.optString("releaseDate", ""),
                rating = rating,
                tags = tags
            )
            itemsById[id] = item
            parsedList.add(item)
        }

        val playlistsMap = mutableMapOf<String, List<String>>()
        root.optJSONArray("playlists")?.let { pArr ->
            for (i in 0 until pArr.length()) {
                val p = pArr.getJSONObject(i)
                val pName = p.optString("name", "")
                val ids = mutableListOf<String>()
                p.optJSONArray("itemIds")?.let { idArr ->
                    for (j in 0 until idArr.length()) ids.add(idArr.getString(j))
                }
                playlistsMap[pName] = ids
            }
        }

        val rows = mutableListOf<CategoryRow>()
        root.optJSONArray("categories")?.let { cArr ->
            for (i in 0 until cArr.length()) {
                val cat = cArr.getJSONObject(i)
                val name = cat.optString("name", "")
                val playlistName = cat.optString("playlistName", "")
                val query = cat.optString("query", "")

                val matched = if (playlistName.isNotEmpty()) {
                    playlistsMap[playlistName]?.mapNotNull { itemsById[it] } ?: emptyList()
                } else if (query.isNotEmpty()) {
                    parsedList.filter { item -> item.tags.any { it.equals(query, ignoreCase = true) } }
                } else {
                    emptyList()
                }

                if (matched.isNotEmpty()) {
                    rows.add(CategoryRow(title = name, items = matched.reversed()))
                }
            }
        }

        FeedResult(allItems = parsedList, rows = rows)
    }

    private fun extractArtist(title: String, desc: String): String {
        val tIdx = title.lowercase().indexOf(" by ")
        if (tIdx >= 0) return title.substring(tIdx + 4).trim()
        val dIdx = desc.lowercase().indexOf(" by ")
        if (dIdx >= 0) return desc.substring(dIdx + 4).trim()
        return ""
    }

    private fun formatRuntime(sec: Int): String {
        if (sec <= 0) return ""
        val mins = sec / 60
        val rem = sec % 60
        return "$mins:${rem.toString().padStart(2, '0')}"
    }

    private fun cleanStr(s: String): String {
        var res = s.trim()
        if (res.startsWith("--")) res = res.drop(2).trim()
        if (res.endsWith("--")) res = res.dropLast(2).trim()
        if (res.startsWith("==")) res = res.drop(2).trim()
        if (res.endsWith("==")) res = res.dropLast(2).trim()
        if (res.startsWith("-")) res = res.drop(1).trim()
        if (res.endsWith("-")) res = res.dropLast(1).trim()
        return res
    }
}

class WatchlistStore(context: Context) {
    private val prefs = context.getSharedPreferences("mmvc_watchlist", Context.MODE_PRIVATE)

    fun getSavedIds(): Set<String> = prefs.getStringSet("ids", emptySet()) ?: emptySet()

    fun isSaved(id: String): Boolean = getSavedIds().contains(id)

    fun toggle(id: String): Set<String> {
        val updated = getSavedIds().toMutableSet()
        if (!updated.add(id)) updated.remove(id)
        prefs.edit().putStringSet("ids", updated).apply()
        return updated
    }
}
