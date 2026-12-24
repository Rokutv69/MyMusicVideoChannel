package com.saorsatv.mymusicvideochannel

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
