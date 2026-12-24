package com.saorsatv.mymusicvideochannel

data class VideoItem(
    val id: String,
    val title: String,
    val artist: String,
    val description: String,
    val thumbnail: String,
    val streamUrl: String,
    val srtUrl: String,
    val durationSec: Int,
    val runtime: String,
    val genre: String,
    val releaseDate: String,
    val rating: String,
    val tags: List<String>
)

data class CategoryRow(
    val title: String,
    val items: List<VideoItem>
)

data class FeedResult(
    val allItems: List<VideoItem>,
    val rows: List<CategoryRow>
)
