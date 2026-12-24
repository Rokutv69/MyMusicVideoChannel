package com.saorsatv.mymusicvideochannel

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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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

private val BgDark = Color(0xFF0A0A10)
private val SurfaceCard = Color(0xFF161622)
private val BrandPink = Color(0xFFE63462)
private val BrandBurgundy = Color(0xFF3E162B)
private val TextWhite = Color(0xFFFFFFFF)
private val TextSoftWhite = Color(0xFFEAEAF2)
private val TextMeta = Color(0xFFB8B8CC)

enum class AppTab { HOME, MY_LIST, SEARCH }

@OptIn(ExperimentalTvMaterial3Api::class)
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = BgDark,
                    surface = SurfaceCard,
                    primary = BrandPink,
                    onPrimary = TextWhite,
                    onBackground = TextWhite,
                    onSurface = TextWhite,
                )
            ) {
                MyMusicVideoChannelApp()
            }
        }
    }
}

@Composable
fun MyMusicVideoChannelApp() {
    val context = LocalContext.current
    var showSplash by remember { mutableStateOf(true) }
    var allVideos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var categories by remember { mutableStateOf<List<CategoryRow>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var activeTab by remember { mutableStateOf(AppTab.HOME) }
    var heroVideo by remember { mutableStateOf<VideoItem?>(null) }
    var detailsVideo by remember { mutableStateOf<VideoItem?>(null) }
    var playingQueue by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var playingIndex by remember { mutableIntStateOf(0) }
    var myListIds by remember { mutableStateOf(FeedRepository.getMyListIds(context)) }

    LaunchedEffect(Unit) {
        delay(2200)
        showSplash = false
    }

    LaunchedEffect(Unit) {
        try {
            val loaded = FeedRepository.fetchCatalog()
            allVideos = loaded
            categories = FeedRepository.buildCategories(loaded)
            heroVideo = loaded.firstOrNull()
            isLoading = false
        } catch (e: Exception) {
            errorMessage = "Unable to load feed: ${e.message}"
            isLoading = false
        }
    }

    if (showSplash) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BrandBurgundy),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.splash_bg),
                contentDescription = "Splash Screen",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            CircularProgressIndicator(
                color = TextWhite,
                strokeWidth = 3.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 36.dp)
                    .size(30.dp)
            )
        }
        return
    }

    if (playingQueue.isNotEmpty()) {
        BackHandler { playingQueue = emptyList() }
        ContinuousPlayerScreen(
            queue = playingQueue,
            startIndex = playingIndex,
            onClose = { playingQueue = emptyList() },
        )
        return
    }

    if (detailsVideo != null) {
        val selected = detailsVideo!!
        BackHandler { detailsVideo = null }
        DetailsScreen(
            video = selected,
            allVideos = allVideos,
            isInMyList = myListIds.contains(selected.id),
            onToggleMyList = { myListIds = FeedRepository.toggleMyList(context, selected.id) },
            onPlay = { startVideo ->
                val sameGenre = allVideos.filter { it.genre == startVideo.genre }
                val rest = allVideos.filter { it.genre != startVideo.genre }
                val queue = (sameGenre + rest).distinctBy { it.id }
                val idx = queue.indexOfFirst { it.id == startVideo.id }.coerceAtLeast(0)
                playingQueue = queue
                playingIndex = idx
            },
            onSelectRelated = { related -> detailsVideo = related },
            onBack = { detailsVideo = null },
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
    ) {
        when {
            isLoading -> {
                CircularProgressIndicator(
                    color = BrandPink,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            errorMessage != null -> {
                Text(
                    text = errorMessage!!,
                    color = TextWhite,
                    fontSize = 16.sp,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            else -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    TopNavBar(
                        activeTab = activeTab,
                        onSelectTab = { activeTab = it },
                    )
                    when (activeTab) {
                        AppTab.HOME -> HomeScreen(
                            hero = heroVideo,
                            categories = categories,
                            onOpenDetails = { detailsVideo = it },
                            onFocusItem = { heroVideo = it },
                        )
                        AppTab.MY_LIST -> MyListScreen(
                            videos = allVideos.filter { myListIds.contains(it.id) },
                            onOpenDetails = { detailsVideo = it },
                        )
                        AppTab.SEARCH -> SearchScreen(
                            allVideos = allVideos,
                            onOpenDetails = { detailsVideo = it },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TopNavBar(activeTab: AppTab, onSelectTab: (AppTab) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Image(
                painter = painterResource(id = R.drawable.header_emblem),
                contentDescription = "Channel Logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "MY MUSIC VIDEO CHANNEL",
                color = TextWhite,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(SurfaceCard)
                .border(1.dp, Color(0xFF2B2B3D), RoundedCornerShape(10.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            NavPill(label = "Home", selected = activeTab == AppTab.HOME) {
                onSelectTab(AppTab.HOME)
            }
            NavPill(label = "My List", selected = activeTab == AppTab.MY_LIST) {
                onSelectTab(AppTab.MY_LIST)
            }
            NavPill(label = "Search", selected = activeTab == AppTab.SEARCH) {
                onSelectTab(AppTab.SEARCH)
            }
        }
    }
}

@Composable
fun NavPill(label: String, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val bgColor = when {
        selected -> BrandPink
        focused -> Color(0xFF2A2A3E)
        else -> Color.Transparent
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(bgColor)
            .border(
                width = if (focused && !selected) 2.dp else 0.dp,
                color = TextWhite,
                shape = RoundedCornerShape(7.dp),
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable { onClick() }
            .padding(horizontal = 20.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = TextWhite,
            fontSize = 14.sp,
            fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.SemiBold,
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
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        if (hero != null) {
            item(key = "hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .padding(horizontal = 28.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxWidth(0.58f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                    ) {
                        AsyncImage(
                            model = hero.imageUrl,
                            contentDescription = hero.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        0.0f to BgDark,
                                        0.20f to BgDark.copy(alpha = 0.85f),
                                        0.55f to Color.Transparent,
                                        1.0f to Color.Transparent,
                                    )
                                )
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to BgDark.copy(alpha = 0.50f),
                                        0.22f to Color.Transparent,
                                        0.78f to Color.Transparent,
                                        1.0f to BgDark,
                                    )
                                )
                        )
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxWidth(0.46f),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = hero.title,
                            color = TextWhite,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 25.sp,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = hero.description,
                            color = TextSoftWhite,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 17.sp,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = listOf(hero.year, hero.genre.lowercase(), hero.duration)
                                .filter { it.isNotBlank() }
                                .joinToString("  •  "),
                            color = TextMeta,
                            fontSize = 12.sp,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        TvActionButton(
                            label = "More Details",
                            isPrimary = true,
                            onClick = { onOpenDetails(hero) },
                        )
                    }
                }
            }
        }

        items(categories, key = { it.title }) { category ->
            Spacer(modifier = Modifier.height(12.dp))
            GenreRow(
                category = category,
                onOpenDetails = onOpenDetails,
                onFocusItem = onFocusItem,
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = category.title,
                color = TextWhite,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${category.items.size} videos",
                color = TextMeta,
                fontSize = 13.sp,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(category.items, key = { it.id }) { item ->
                VideoThumbnailCard(
                    item = item,
                    onClick = { onOpenDetails(item) },
                    onFocused = { onFocusItem(item) },
                )
            }
        }
    }
}

@Composable
fun VideoThumbnailCard(
    item: VideoItem,
    onClick: () -> Unit,
    onFocused: () -> Unit = {},
) {
    var isFocused by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .width(196.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(SurfaceCard)
            .border(
                width = if (isFocused) 3.dp else 1.dp,
                color = if (isFocused) TextWhite else Color(0xFF262636),
                shape = RoundedCornerShape(8.dp),
            )
            .onFocusChanged {
                isFocused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .focusable()
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(106.dp)
        ) {
            AsyncImage(
                model = item.imageUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xDD000000))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = item.duration,
                    color = TextWhite,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Text(
            text = item.title,
            color = TextWhite,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        )
    }
}

@Composable
fun DetailsScreen(
    video: VideoItem,
    allVideos: List<VideoItem>,
    isInMyList: Boolean,
    onToggleMyList: () -> Unit,
    onPlay: (VideoItem) -> Unit,
    onSelectRelated: (VideoItem) -> Unit,
    onBack: () -> Unit,
) {
    val sameArtist = remember(video, allVideos) {
        allVideos.filter { it.id != video.id && it.artist.equals(video.artist, ignoreCase = true) }
    }
    val relatedVideos = remember(video, allVideos) {
        if (sameArtist.isNotEmpty()) sameArtist
        else allVideos.filter { it.id != video.id && it.genre == video.genre }.ifEmpty {
            allVideos.filter { it.id != video.id }
        }
    }
    val relatedHeading = if (sameArtist.isNotEmpty()) "More by ${video.artist}" else "More in ${video.genre}"

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .padding(horizontal = 28.dp, vertical = 16.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item(key = "header") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = R.drawable.header_emblem),
                    contentDescription = "Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "MY MUSIC VIDEO CHANNEL",
                    color = TextWhite,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        item(key = "main") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = video.imageUrl,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(340.dp)
                        .height(195.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(2.dp, Color(0xFF34344A), RoundedCornerShape(10.dp)),
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = video.title,
                        color = TextWhite,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${video.artist}  •  ${video.genre}  •  ${video.year}  •  ${video.duration}  •  HD 1080p",
                        color = TextMeta,
                        fontSize = 13.sp,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = video.description,
                        color = TextSoftWhite,
                        fontSize = 14.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 19.sp,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TvActionButton(label = "Play Video", isPrimary = true) { onPlay(video) }
                        TvActionButton(
                            label = if (isInMyList) "✓ In My List" else "+ Add to My List",
                            isPrimary = false,
                        ) { onToggleMyList() }
                        TvActionButton(label = "Back", isPrimary = false) { onBack() }
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }

        item(key = "related") {
            Text(
                text = relatedHeading,
                color = TextWhite,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                items(relatedVideos.take(12), key = { it.id }) { rel ->
                    VideoThumbnailCard(item = rel, onClick = { onSelectRelated(rel) })
                }
            }
        }
    }
}

@Composable
fun TvActionButton(label: String, isPrimary: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        focused && isPrimary -> Color(0xFFFF4D79)
        focused -> Color(0xFF32324A)
        isPrimary -> BrandPink
        else -> SurfaceCard
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) TextWhite else if (isPrimary) BrandPink else Color(0xFF3A3A52),
                shape = RoundedCornerShape(8.dp),
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable { onClick() }
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = TextWhite,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun MyListScreen(videos: List<VideoItem>, onOpenDetails: (VideoItem) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 8.dp),
    ) {
        Text(
            text = "My Saved List (${videos.size})",
            color = TextWhite,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(14.dp))
        if (videos.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Your list is empty. Open any video and click '+ Add to My List'.",
                    color = TextSoftWhite,
                    fontSize = 16.sp,
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 190.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(videos, key = { it.id }) { item ->
                    VideoThumbnailCard(item = item, onClick = { onOpenDetails(item) })
                }
            }
        }
    }
}

@Composable
fun SearchScreen(allVideos: List<VideoItem>, onOpenDetails: (VideoItem) -> Unit) {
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
            .padding(horizontal = 28.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Column(modifier = Modifier.width(260.dp)) {
            Text(
                text = "Search Music Videos",
                color = TextWhite,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("Song, artist, or genre...", color = TextMeta) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextWhite,
                    unfocusedTextColor = TextWhite,
                    focusedBorderColor = BrandPink,
                    unfocusedBorderColor = Color(0xFF3A3A52),
                    focusedContainerColor = SurfaceCard,
                    unfocusedContainerColor = SurfaceCard,
                    cursorColor = TextWhite,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            if (query.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                TvActionButton(label = "Clear Search", isPrimary = false) { query = "" }
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (query.isBlank()) "All Music Videos (${filtered.size})" else "Results for '$query' (${filtered.size})",
                color = TextWhite,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(10.dp))
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 185.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(filtered, key = { it.id }) { item ->
                    VideoThumbnailCard(item = item, onClick = { onOpenDetails(item) })
                }
            }
        }
    }
}

@Composable
fun ContinuousPlayerScreen(queue: List<VideoItem>, startIndex: Int, onClose: () -> Unit) {
    val context = LocalContext.current
    var currentIndex by remember { mutableIntStateOf(startIndex) }
    var showUpNext by remember { mutableStateOf(false) }

    val currentVideo = queue.getOrNull(currentIndex) ?: return
    val nextVideo = queue.getOrNull((currentIndex + 1) % queue.size)

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = true
        }
    }

    LaunchedEffect(currentIndex) {
        showUpNext = false
        val mediaBuilder = MediaItem.Builder().setUri(currentVideo.videoUrl)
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

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && queue.isNotEmpty()) {
                    currentIndex = (currentIndex + 1) % queue.size
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(currentIndex) {
        while (true) {
            delay(1000)
            val dur = exoPlayer.duration
            val pos = exoPlayer.currentPosition
            if (dur > 0 && (dur - pos) in 1..10_000) {
                showUpNext = true
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = true
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (showUpNext && nextVideo != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(28.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xEE14141F))
                    .border(2.dp, BrandPink, RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AsyncImage(
                    model = nextVideo.imageUrl,
                    contentDescription = nextVideo.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(120.dp)
                        .height(68.dp)
                        .clip(RoundedCornerShape(6.dp)),
                )
                Column(modifier = Modifier.width(220.dp)) {
                    Text(
                        text = "UP NEXT",
                        color = BrandPink,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = nextVideo.title,
                        color = TextWhite,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
