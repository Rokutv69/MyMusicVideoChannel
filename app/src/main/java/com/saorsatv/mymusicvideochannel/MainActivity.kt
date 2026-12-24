package com.saorsatv.mymusicvideochannel

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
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
            startIndex = playingIndex,
            onExit = { playingQueue = emptyList() },
        )
        return
    }

    if (detailsVideo != null) {
        val currentDetails = detailsVideo!!
        BackHandler { detailsVideo = null }
        DetailsScreen(
            video = currentDetails,
            allVideos = allVideos,
            isInMyList = myListIds.contains(currentDetails.id),
            onPlay = { startPlayback(currentDetails) },
            onToggleMyList = { toggleMyList(currentDetails) },
            onBack = { detailsVideo = null },
            onSelectRelated = { related -> detailsVideo = related },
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
            onSelectTab = { activeTab = it },
        )

        when {
            isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = BrandPink)
                        Spacer(modifier = Modifier.height(14.dp))
                        Text("Loading Music Videos...", color = Color.White, fontSize = 18.sp)
                    }
                }
            }
            errorMessage != null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(errorMessage ?: "Error loading videos", color = Color.White, fontSize = 18.sp)
                }
            }
            activeTab == NavTab.HOME -> {
                HomeScreen(
                    hero = heroVideo ?: allVideos.firstOrNull(),
                    categories = categories,
                    onOpenDetails = { detailsVideo = it },
                    onFocusItem = { heroVideo = it },
                )
            }
            activeTab == NavTab.MY_LIST -> {
                val saved = allVideos.filter { myListIds.contains(it.id) }
                MyListScreen(
                    items = saved,
                    onOpenDetails = { detailsVideo = it },
                )
            }
            activeTab == NavTab.SEARCH -> {
                SearchScreen(
                    allVideos = allVideos,
                    onOpenDetails = { detailsVideo = it },
                )
            }
        }
    }
}

@Composable
fun TopNavBar(activeTab: NavTab, onSelectTab: (NavTab) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(id = R.drawable.header_emblem),
                contentDescription = "Logo",
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "MY MUSIC VIDEO CHANNEL",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
            )
        }

        Row(
            modifier = Modifier
                .background(Color(0xFF14141F), RoundedCornerShape(10.dp))
                .border(1.dp, Color(0xFF2D2D42), RoundedCornerShape(10.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            NavPill("Home", activeTab == NavTab.HOME) { onSelectTab(NavTab.HOME) }
            NavPill("My List", activeTab == NavTab.MY_LIST) { onSelectTab(NavTab.MY_LIST) }
            NavPill("Search", activeTab == NavTab.SEARCH) { onSelectTab(NavTab.SEARCH) }
        }
    }
}

@Composable
fun NavPill(label: String, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val bgColor = when {
        selected -> BrandPink
        focused -> Color(0xFF2B2B3F)
        else -> Color.Transparent
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = if (focused) Color.White else Color.Transparent,
                shape = RoundedCornerShape(8.dp),
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable { onClick() }
            .padding(horizontal = 18.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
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
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        if (hero != null) {
            item(key = "hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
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
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        0.0f to BgDark,
                                        0.22f to BgDark.copy(alpha = 0.85f),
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
                                        0.20f to Color.Transparent,
                                        0.80f to Color.Transparent,
                                        1.0f to BgDark,
                                    )
                                )
                        )
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxWidth(0.47f)
                            .padding(vertical = 6.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = hero.title,
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 26.sp,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = hero.description,
                            color = TextSecondary,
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
                            color = Color(0xFFD0D0E2),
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
            Spacer(modifier = Modifier.height(10.dp))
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
                .padding(horizontal = 32.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = category.title,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "${category.items.size} videos",
                color = Color(0xFFC2C2D6),
                fontSize = 13.sp,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(category.items, key = { "${category.title}_${it.id}" }) { item ->
                VideoCard(
                    item = item,
                    onClick = { onOpenDetails(item) },
                    onFocus = { onFocusItem(item) },
                )
            }
        }
    }
}

@Composable
fun VideoCard(
    item: VideoItem,
    onClick: () -> Unit,
    onFocus: () -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .width(210.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(BgCard)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) Color.White else Color(0xFF282838),
                shape = RoundedCornerShape(8.dp),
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
                .height(118.dp)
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
                    .background(Color(0xD9000000), RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = item.duration,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Text(
            text = item.title,
            color = if (focused) BrandPink else Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        )
    }
}

@Composable
fun TvActionButton(
    label: String,
    isPrimary: Boolean = false,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val bgColor = when {
        focused -> Color(0xFFFF4D7D)
        isPrimary -> BrandPink
        else -> Color(0xFF242436)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color.White else Color(0xFF454560),
                shape = RoundedCornerShape(8.dp),
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable { onClick() }
            .padding(horizontal = 18.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun DetailsScreen(
    video: VideoItem,
    allVideos: List<VideoItem>,
    isInMyList: Boolean,
    onPlay: () -> Unit,
    onToggleMyList: () -> Unit,
    onBack: () -> Unit,
    onSelectRelated: (VideoItem) -> Unit,
) {
    val byArtist = remember(video, allVideos) {
        if (video.artist.isNotBlank()) {
            allVideos.filter { it.id != video.id && it.artist.equals(video.artist, ignoreCase = true) }
        } else {
            emptyList()
        }
    }
    val relatedVideos = remember(video, allVideos, byArtist) {
        if (byArtist.isNotEmpty()) {
            byArtist
        } else {
            allVideos.filter { it.id != video.id && it.genre.equals(video.genre, ignoreCase = true) }.take(15)
        }
    }
    val relatedHeading = if (byArtist.isNotEmpty()) "More by ${video.artist}" else "More in ${video.genre}"

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark),
        contentPadding = PaddingValues(32.dp),
    ) {
        item(key = "details_top") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    model = video.imageUrl,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(340.dp)
                        .height(192.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(2.dp, Color(0xFF3A3A52), RoundedCornerShape(12.dp)),
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = video.title,
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = listOf(video.year, video.genre, video.duration, "HD 1080p")
                            .filter { it.isNotBlank() }
                            .joinToString("  •  "),
                        color = Color(0xFFD0D0E2),
                        fontSize = 14.sp,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = video.description,
                        color = TextSecondary,
                        fontSize = 14.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 19.sp,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TvActionButton(label = "Play Video", isPrimary = true, onClick = onPlay)
                        TvActionButton(
                            label = if (isInMyList) "✓ In My List" else "+ Add to My List",
                            isPrimary = false,
                            onClick = onToggleMyList,
                        )
                        TvActionButton(label = "Back", isPrimary = false, onClick = onBack)
                    }
                }
            }
        }

        if (relatedVideos.isNotEmpty()) {
            item(key = "related_row") {
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = relatedHeading,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(relatedVideos, key = { "rel_${it.id}" }) { rel ->
                        VideoCard(item = rel, onClick = { onSelectRelated(rel) })
                    }
                }
            }
        }
    }
}

@Composable
fun MyListScreen(
    items: List<VideoItem>,
    onOpenDetails: (VideoItem) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 12.dp)
    ) {
        Text(
            text = "My List (${items.size})",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(14.dp))
        if (items.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Your list is empty. Open any music video and press + Add to My List.",
                    color = TextSecondary,
                    fontSize = 16.sp,
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 210.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(items, key = { "mylist_${it.id}" }) { item ->
                    VideoCard(item = item, onClick = { onOpenDetails(item) })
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
        if (query.isBlank()) {
            allVideos.take(24)
        } else {
            allVideos.filter {
                it.title.contains(query, ignoreCase = true) ||
                    it.artist.contains(query, ignoreCase = true) ||
                    it.genre.contains(query, ignoreCase = true)
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Column(modifier = Modifier.width(320.dp)) {
            Text(
                text = "Search Music Videos",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("Song title, artist, or genre...", color = Color(0xFFB0B0C4)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = BrandPink,
                    unfocusedBorderColor = Color(0xFF454560),
                    focusedContainerColor = BgCard,
                    unfocusedContainerColor = BgCard,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(10.dp))
            if (query.isNotBlank()) {
                TvActionButton(label = "Clear Search", isPrimary = false) { query = "" }
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (query.isBlank()) "Showing ${filtered.size} music videos" else "Found ${filtered.size} match(es) for '$query'",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(10.dp))
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 200.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(filtered, key = { "search_${it.id}" }) { item ->
                    VideoCard(item = item, onClick = { onOpenDetails(item) })
                }
            }
        }
    }
}

@Composable
fun ContinuousPlayerScreen(
    queue: List<VideoItem>,
    startIndex: Int,
    onExit: () -> Unit,
) {
    val context = LocalContext.current
    var currentIndex by remember { mutableIntStateOf(startIndex) }
    var showUpNext by remember { mutableStateOf(false) }

    val currentVideo = queue.getOrNull(currentIndex) ?: return
    val nextVideo = if (queue.size > 1) queue[(currentIndex + 1) % queue.size] else null

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = true
        }
    }

    DisposableEffect(Unit) {
        val activity = context as? ComponentActivity
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && queue.isNotEmpty()) {
                    currentIndex = (currentIndex + 1) % queue.size
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(currentIndex) {
        showUpNext = false
        val item = queue.getOrNull(currentIndex) ?: return@LaunchedEffect
        val mediaBuilder = MediaItem.Builder().setUri(item.videoUrl)
        if (item.srtUrl.isNotBlank()) {
            val subtitle = MediaItem.SubtitleConfiguration.Builder(Uri.parse(item.srtUrl))
                .setMimeType(MimeTypes.APPLICATION_SUBRIP)
                .setLanguage("en")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            mediaBuilder.setSubtitleConfigurations(listOf(subtitle))
        }
        exoPlayer.setMediaItem(mediaBuilder.build())
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    LaunchedEffect(currentIndex) {
        while (true) {
            delay(1000L)
            val dur = exoPlayer.duration
            val pos = exoPlayer.currentPosition
            if (dur > 15000L && pos > 0L && (dur - pos) <= 10000L && nextVideo != null) {
                showUpNext = true
            }
        }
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
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (showUpNext && nextVideo != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(28.dp)
                    .background(Color(0xE6141422), RoundedCornerShape(12.dp))
                    .border(2.dp, BrandPink, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.widthIn(max = 260.dp)) {
                    Text("UP NEXT", color = BrandPink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = nextVideo.title,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TvActionButton(label = "Play Next", isPrimary = true) {
                    currentIndex = (currentIndex + 1) % queue.size
                }
            }
        }
    }
}
