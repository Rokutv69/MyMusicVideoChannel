package com.saorsatv.mymusicvideochannel

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.tv.material3.ExperimentalTvMaterial3Api
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

val BgDark = Color(0xFF0B0B10)
val BgCard = Color(0xFF151520)
val BrandPink = Color(0xFFE63462)
val BrandBurgundy = Color(0xFF3E1226)
val TextPrimary = Color(0xFFFFFFFF)
val TextSecondary = Color(0xFFE2E2EE)

@OptIn(ExperimentalTvMaterial3Api::class)
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = BgDark, primary = BrandPink)) {
                MyMusicVideoChannelApp()
            }
        }
    }
}

enum class NavTab { HOME, MY_LIST, SEARCH }

@Composable
fun MyMusicVideoChannelApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("mmvc_prefs", Context.MODE_PRIVATE) }

    var allVideos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var categories by remember { mutableStateOf<List<CategoryRow>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var activeTab by remember { mutableStateOf(NavTab.HOME) }
    var heroVideo by remember { mutableStateOf<VideoItem?>(null) }
    var detailsVideo by remember { mutableStateOf<VideoItem?>(null) }
    var playingQueue by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var playingIndex by remember { mutableIntStateOf(0) }

    var myListIds by remember {
        mutableStateOf(prefs.getStringSet("my_list_ids", emptySet())?.toSet() ?: emptySet())
    }

    fun toggleMyList(video: VideoItem) {
        val updated = if (myListIds.contains(video.id)) {
            myListIds - video.id
        } else {
            myListIds + video.id
        }
        myListIds = updated
        prefs.edit().putStringSet("my_list_ids", updated).apply()
    }

    fun startPlayback(video: VideoItem) {
        val sameGenre = allVideos.filter { it.genre.equals(video.genre, ignoreCase = true) }
        val others = allVideos.filterNot { it.genre.equals(video.genre, ignoreCase = true) }
        val queue = (sameGenre + others).distinctBy { it.id }
        val startIdx = queue.indexOfFirst { it.id == video.id }.coerceAtLeast(0)
        playingQueue = queue
        playingIndex = startIdx
    }

    LaunchedEffect(Unit) {
        try {
            val (videos, cats) = FeedRepository.fetchFeed()
            allVideos = videos
            categories = cats
            heroVideo = videos.firstOrNull()
            delay(2200)
            isLoading = false
        } catch (e: Exception) {
            errorMessage = "Unable to load feed: ${e.message}"
            isLoading = false
        }
    }

    if (playingQueue.isNotEmpty()) {
        BackHandler { playingQueue = emptyList() }
        ContinuousPlayerScreen(
            queue = playingQueue,
            initialIndex = playingIndex,
            onClose = { playingQueue = emptyList() }
        )
        return
    }

    if (isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BrandBurgundy),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.splash_bg),
                contentDescription = "My Music Video Channel Splash",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 36.dp)
            ) {
                CircularProgressIndicator(
                    color = BrandPink,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        return
    }

    if (errorMessage != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BgDark),
            contentAlignment = Alignment.Center
        ) {
            Text(text = errorMessage ?: "Error", color = Color.White, fontSize = 18.sp)
        }
        return
    }

    if (detailsVideo != null) {
        val currentDetails = detailsVideo!!
        BackHandler { detailsVideo = null }
        DetailsScreen(
            video = currentDetails,
            allVideos = allVideos,
            isInMyList = myListIds.contains(currentDetails.id),
            onToggleMyList = { toggleMyList(currentDetails) },
            onPlay = { startPlayback(currentDetails) },
            onSelectRelated = { detailsVideo = it },
            onBack = { detailsVideo = null }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
    ) {
        TopNavBar(
            activeTab = activeTab,
            myListCount = myListIds.size,
            onSelectTab = { activeTab = it }
        )

        when (activeTab) {
            NavTab.HOME -> HomeScreen(
                hero = heroVideo,
                categories = categories,
                onOpenDetails = { detailsVideo = it },
                onFocusItem = { heroVideo = it }
            )
            NavTab.MY_LIST -> {
                val savedVideos = allVideos.filter { myListIds.contains(it.id) }
                MyListScreen(
                    videos = savedVideos,
                    onOpenDetails = { detailsVideo = it }
                )
            }
            NavTab.SEARCH -> SearchScreen(
                allVideos = allVideos,
                onOpenDetails = { detailsVideo = it }
            )
        }
    }
}

@Composable
fun TopNavBar(
    activeTab: NavTab,
    myListCount: Int,
    onSelectTab: (NavTab) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(id = R.drawable.header_emblem),
            contentDescription = "Logo",
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = "My Music Video Channel",
            color = Color.White,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.width(28.dp))

        Row(
            modifier = Modifier
                .background(Color(0xFF1A1A26), RoundedCornerShape(50))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            NavPill(
                label = "Home",
                selected = activeTab == NavTab.HOME,
                onClick = { onSelectTab(NavTab.HOME) }
            )
            NavPill(
                label = if (myListCount > 0) "My List ($myListCount)" else "My List",
                selected = activeTab == NavTab.MY_LIST,
                onClick = { onSelectTab(NavTab.MY_LIST) }
            )
            NavPill(
                label = "Search",
                selected = activeTab == NavTab.SEARCH,
                onClick = { onSelectTab(NavTab.SEARCH) }
            )
        }
    }
}

@Composable
fun NavPill(label: String, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        selected -> BrandPink
        focused -> Color(0xFF2B2B3D)
        else -> Color.Transparent
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(
                width = if (focused && !selected) 1.5.dp else 0.dp,
                color = Color.White,
                shape = RoundedCornerShape(50)
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable { onClick() }
            .padding(horizontal = 18.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
        )
    }
}

@Composable
fun HomeScreen(
    hero: VideoItem?,
    categories: List<CategoryRow>,
    onOpenDetails: (VideoItem) -> Unit,
    onFocusItem: (VideoItem) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        if (hero != null) {
            item(key = "hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(235.dp)
                        .padding(horizontal = 32.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxWidth(0.58f)
                            .fillMaxHeight()
                    ) {
                        AsyncImage(
                            model = hero.imageUrl,
                            contentDescription = hero.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        0.0f to BgDark,
                                        0.20f to BgDark.copy(alpha = 0.85f),
                                        0.55f to Color.Transparent,
                                        1.0f to Color.Transparent
                                    )
                                )
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to BgDark.copy(alpha = 0.55f),
                                        0.22f to Color.Transparent,
                                        0.78f to Color.Transparent,
                                        1.0f to BgDark
                                    )
                                )
                        )
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxWidth(0.47f),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = hero.title,
                            color = Color.White,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 25.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = hero.description,
                            color = TextSecondary,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 17.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = listOf(hero.year, hero.genre.lowercase(), hero.duration)
                                .filter { it.isNotBlank() }
                                .joinToString("  •  "),
                            color = Color(0xFFB5B5C8),
                            fontSize = 12.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        TvActionButton(
                            label = "More Details",
                            isPrimary = true,
                            onClick = { onOpenDetails(hero) }
                        )
                    }
                }
            }
        }

        items(categories, key = { it.title }) { category ->
            Spacer(modifier = Modifier.height(10.dp))
            GenreRow(
                category = category,
                onOpenDetails = onOpenDetails,
                onFocusItem = onFocusItem
            )
        }
    }
}

@Composable
fun GenreRow(
    category: CategoryRow,
    onOpenDetails: (VideoItem) -> Unit,
    onFocusItem: (VideoItem) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = category.title,
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "${category.items.size} videos",
                color = Color(0xFFB5B5C8),
                fontSize = 13.sp
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(category.items, key = { "${category.title}_${it.id}" }) { item ->
                VideoPosterCard(
                    item = item,
                    onClick = { onOpenDetails(item) },
                    onFocus = { onFocusItem(item) }
                )
            }
        }
    }
}

@Composable
fun VideoPosterCard(
    item: VideoItem,
    onClick: () -> Unit,
    onFocus: () -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .width(196.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(BgCard)
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) BrandPink else Color(0xFF262636),
                shape = RoundedCornerShape(10.dp)
            )
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocus()
            }
            .focusable()
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
        ) {
            AsyncImage(
                model = item.imageUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (item.duration.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .background(Color.Black.copy(alpha = 0.78f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(text = item.duration, color = Color.White, fontSize = 10.sp)
                }
            }
        }
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = item.title,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.genre,
                color = Color(0xFFB5B5C8),
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
fun DetailsScreen(
    video: VideoItem,
    allVideos: List<VideoItem>,
    isInMyList: Boolean,
    onToggleMyList: () -> Unit,
    onPlay: () -> Unit,
    onSelectRelated: (VideoItem) -> Unit,
    onBack: () -> Unit,
) {
    val moreByArtist = remember(video.id, allVideos) {
        val bySameArtist = allVideos.filter {
            it.id != video.id && it.artist.equals(video.artist, ignoreCase = true)
        }
        if (bySameArtist.isNotEmpty()) bySameArtist
        else allVideos.filter { it.id != video.id && it.genre.equals(video.genre, ignoreCase = true) }.take(12)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        item(key = "details_top") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp)
                    .padding(horizontal = 32.dp, vertical = 18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxWidth(0.55f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    AsyncImage(
                        model = video.imageUrl,
                        contentDescription = video.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0.0f to BgDark,
                                    0.35f to Color.Transparent
                                )
                            )
                    )
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth(0.52f)
                ) {
                    Text(
                        text = video.genre.uppercase(),
                        color = BrandPink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = video.title,
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = listOf(video.year, video.genre, video.duration)
                            .filter { it.isNotBlank() }
                            .joinToString("  •  "),
                        color = Color(0xFFB5B5C8),
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = video.description,
                        color = TextSecondary,
                        fontSize = 14.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 19.sp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TvActionButton(
                            label = "Play Video",
                            isPrimary = true,
                            onClick = onPlay
                        )
                        TvActionButton(
                            label = if (isInMyList) "✓ Saved" else "+ My List",
                            isPrimary = false,
                            onClick = onToggleMyList
                        )
                        TvActionButton(
                            label = "Back",
                            isPrimary = false,
                            onClick = onBack
                        )
                    }
                }
            }
        }

        if (moreByArtist.isNotEmpty()) {
            item(key = "more_by_artist") {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "More by ${video.artist}",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(moreByArtist, key = { it.id }) { item ->
                        VideoPosterCard(
                            item = item,
                            onClick = { onSelectRelated(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MyListScreen(
    videos: List<VideoItem>,
    onOpenDetails: (VideoItem) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 12.dp)
    ) {
        Text(
            text = "My List (${videos.size})",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(14.dp))
        if (videos.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No saved music videos yet. Open any video and click + My List.",
                    color = TextSecondary,
                    fontSize = 15.sp
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 196.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(videos, key = { it.id }) { item ->
                    VideoPosterCard(item = item, onClick = { onOpenDetails(item) })
                }
            }
        }
    }
}

@Composable
fun SearchScreen(
    allVideos: List<VideoItem>,
    onOpenDetails: (VideoItem) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, allVideos) {
        if (query.isBlank()) allVideos
        else allVideos.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.artist.contains(query, ignoreCase = true) ||
                it.genre.contains(query, ignoreCase = true)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Column(modifier = Modifier.width(280.dp)) {
            Text(
                text = "Search Music Videos",
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BgCard, RoundedCornerShape(10.dp))
                    .border(1.5.dp, BrandPink, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, contentDescription = "Search", tint = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text("Type song, artist, or genre...", color = Color(0xFF9A9AB0), fontSize = 14.sp)
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                        cursorBrush = SolidColor(BrandPink),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (query.isBlank()) "Showing ${filtered.size} music videos" else "Found ${filtered.size} match(es) for '$query'",
                color = Color(0xFFB5B5C8),
                fontSize = 13.sp
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 190.dp),
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(filtered, key = { it.id }) { item ->
                VideoPosterCard(item = item, onClick = { onOpenDetails(item) })
            }
        }
    }
}

@Composable
fun TvActionButton(
    label: String,
    isPrimary: Boolean,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        isPrimary -> BrandPink
        focused -> Color(0xFF2D2D42)
        else -> Color(0xFF1F1F2E)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(
                border = BorderStroke(
                    width = if (focused) 2.dp else 1.dp,
                    color = if (focused) Color.White else Color.White.copy(alpha = 0.25f)
                ),
                shape = RoundedCornerShape(8.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable { onClick() }
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ContinuousPlayerScreen(
    queue: List<VideoItem>,
    initialIndex: Int,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var currentIndex by remember { mutableIntStateOf(initialIndex) }
    val currentVideo = queue.getOrNull(currentIndex) ?: return
    val nextVideo = queue.getOrNull(currentIndex + 1)

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    if (currentIndex + 1 < queue.size) {
                        currentIndex += 1
                    } else {
                        onClose()
                    }
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(currentVideo.id) {
        val mediaBuilder = MediaItem.Builder().setUri(Uri.parse(currentVideo.videoUrl))
        if (currentVideo.srtUrl.isNotBlank()) {
            val subConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(currentVideo.srtUrl))
                .setMimeType(MimeTypes.APPLICATION_SUBRIP)
                .setLanguage("en")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            mediaBuilder.setSubtitleConfigurations(listOf(subConfig))
        }
        exoPlayer.setMediaItem(mediaBuilder.build())
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = true
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (nextVideo != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 24.dp, bottom = 74.dp)
                    .background(Color(0xCC151520), RoundedCornerShape(8.dp))
                    .border(1.dp, BrandPink, RoundedCornerShape(8.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "UP NEXT: ${nextVideo.title}",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
