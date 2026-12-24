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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.tv.material3.*
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

val BgDark = Color(0xFF08080C)
val SurfaceDark = Color(0xFF14141E)
val BrandPink = Color(0xFFE63462)
val TextMuted = Color(0xFFC4C4D4)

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

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun MyMusicVideoChannelApp() {
    val context = LocalContext.current
    val watchlistStore = remember { WatchlistStore(context) }

    var isLoading by remember { mutableStateOf(true) }
    var allItems by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var categoryRows by remember { mutableStateOf<List<CategoryRow>>(emptyList()) }
    var savedIds by remember { mutableStateOf(watchlistStore.getSavedIds()) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var heroItem by remember { mutableStateOf<VideoItem?>(null) }
    var detailsItem by remember { mutableStateOf<VideoItem?>(null) }
    var playQueue by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        try {
            val res = FeedRepository.fetchFeed()
            allItems = res.allItems
            categoryRows = res.rows
            heroItem = res.rows.firstOrNull()?.items?.firstOrNull() ?: res.allItems.firstOrNull()
        } catch (_: Exception) {
        } finally {
            isLoading = false
        }
    }

    fun startQueue(start: VideoItem) {
        val sameGenre = allItems.filter { it.id != start.id && it.genre.equals(start.genre, ignoreCase = true) }
        val others = allItems.filter { it.id != start.id && !it.genre.equals(start.genre, ignoreCase = true) }
        playQueue = listOf(start) + sameGenre + others
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
    ) {
        when {
            playQueue.isNotEmpty() -> {
                BackHandler { playQueue = emptyList() }
                ContinuousPlayerScreen(
                    queue = playQueue,
                    onExit = { playQueue = emptyList() }
                )
            }

            detailsItem != null -> {
                val current = detailsItem!!
                BackHandler { detailsItem = null }
                DetailsScreen(
                    item = current,
                    isSaved = savedIds.contains(current.id),
                    allItems = allItems,
                    onPlay = { startQueue(current) },
                    onToggleSave = { savedIds = watchlistStore.toggle(current.id) },
                    onSelectRelated = { detailsItem = it },
                    onBack = { detailsItem = null }
                )
            }

            else -> {
                if (selectedTab != 0) {
                    BackHandler { selectedTab = 0 }
                }
                Column(modifier = Modifier.fillMaxSize()) {
                    TopNavHeader(
                        selectedTab = selectedTab,
                        onSelectTab = { selectedTab = it }
                    )

                    if (isLoading) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Loading Music Videos...", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        when (selectedTab) {
                            0 -> HomeScreen(
                                heroItem = heroItem,
                                rows = categoryRows,
                                onFocusItem = { heroItem = it },
                                onOpenDetails = { detailsItem = it }
                            )
                            1 -> MyListScreen(
                                savedItems = allItems.filter { savedIds.contains(it.id) },
                                onOpenDetails = { detailsItem = it }
                            )
                            2 -> SearchScreen(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                allItems = allItems,
                                onOpenDetails = { detailsItem = it }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TopNavHeader(selectedTab: Int, onSelectTab: (Int) -> Unit) {
    val tabs = listOf("Home", "My List", "Search")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 42.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(id = R.drawable.header_emblem),
            contentDescription = "Logo",
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(19.dp))
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = "MY MUSIC VIDEO CHANNEL",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.weight(1f))

        Row(
            modifier = Modifier
                .background(SurfaceDark, RoundedCornerShape(8.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tabs.forEachIndexed { index, title ->
                val isSelected = selectedTab == index
                Button(
                    onClick = { onSelectTab(index) },
                    colors = ButtonDefaults.colors(
                        containerColor = if (isSelected) BrandPink else Color.Transparent,
                        contentColor = Color.White,
                        focusedContainerColor = Color.White,
                        focusedContentColor = Color.Black
                    ),
                    shape = ButtonDefaults.shape(shape = RoundedCornerShape(6.dp)),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp)
                ) {
                    Text(text = title, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun HomeScreen(
    heroItem: VideoItem?,
    rows: List<CategoryRow>,
    onFocusItem: (VideoItem) -> Unit,
    onOpenDetails: (VideoItem) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (heroItem != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(245.dp)
                    .padding(horizontal = 42.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxWidth(0.62f)
                        .fillMaxHeight()
                ) {
                    AsyncImage(
                        model = heroItem.thumbnail,
                        contentDescription = heroItem.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0.0f to BgDark,
                                    0.38f to Color.Transparent
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.65f to Color.Transparent,
                                    1.0f to BgDark
                                )
                            )
                    )
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth(0.46f)
                ) {
                    Text(
                        text = heroItem.title,
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = heroItem.description,
                        color = TextMuted,
                        fontSize = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val meta = listOfNotNull(
                        heroItem.releaseDate.take(4).takeIf { it.isNotEmpty() },
                        heroItem.genre.lowercase(),
                        heroItem.runtime.takeIf { it.isNotEmpty() }
                    ).joinToString("  •  ")
                    Text(
                        text = meta,
                        color = Color(0xFFA8A8BC),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = { onOpenDetails(heroItem) },
                        colors = ButtonDefaults.colors(
                            containerColor = BrandPink,
                            contentColor = Color.White,
                            focusedContainerColor = Color.White,
                            focusedContentColor = Color.Black
                        ),
                        shape = ButtonDefaults.shape(shape = RoundedCornerShape(6.dp))
                    ) {
                        Text("More Details", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 6.dp),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(rows) { row ->
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 42.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = row.title,
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${row.items.size} videos",
                            color = Color(0xFF9090A4),
                            fontSize = 13.sp
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 42.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(row.items) { video ->
                            VideoCard(
                                item = video,
                                onFocused = { onFocusItem(video) },
                                onClick = { onOpenDetails(video) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun VideoCard(
    item: VideoItem,
    onFocused: () -> Unit = {},
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .width(215.dp)
            .height(142.dp)
            .onFocusChanged { if (it.isFocused) onFocused() },
        colors = CardDefaults.colors(containerColor = SurfaceDark),
        border = CardDefaults.border(
            focusedBorder = Border(BorderStroke(3.dp, Color.White))
        )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
            ) {
                AsyncImage(
                    model = item.thumbnail,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (item.runtime.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .background(Color(0xCC08080C), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(text = item.runtime, color = Color.White, fontSize = 11.sp)
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = item.title,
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

@Composable
fun MyListScreen(
    savedItems: List<VideoItem>,
    onOpenDetails: (VideoItem) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 42.dp, vertical = 12.dp)
    ) {
        Text("My Saved Music Videos", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(14.dp))
        if (savedItems.isEmpty()) {
            Text(
                text = "Your list is empty. Open any music video and select '+ Add to My List'.",
                color = TextMuted,
                fontSize = 16.sp
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                items(savedItems) { video ->
                    VideoCard(item = video, onClick = { onOpenDetails(video) })
                }
            }
        }
    }
}

@Composable
fun SearchScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    allItems: List<VideoItem>,
    onOpenDetails: (VideoItem) -> Unit
) {
    val filtered = remember(query, allItems) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) allItems.take(24)
        else allItems.filter {
            it.title.lowercase().contains(q) ||
                it.description.lowercase().contains(q) ||
                it.genre.lowercase().contains(q)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 42.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(32.dp)
    ) {
        Column(modifier = Modifier.width(340.dp)) {
            Text("Search Music Videos", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Text("Search by song title, artist, or genre", color = TextMuted, fontSize = 14.sp)
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = { Text("Type song or artist...", color = Color.Gray) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = BrandPink,
                    unfocusedBorderColor = Color(0xFF333344),
                    focusedContainerColor = SurfaceDark,
                    unfocusedContainerColor = SurfaceDark
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (query.isBlank()) "Showing ${filtered.size} music videos" else "Found ${filtered.size} match(es) for "$query"",
                color = BrandPink,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(14.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                items(filtered) { video ->
                    VideoCard(item = video, onClick = { onOpenDetails(video) })
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun DetailsScreen(
    item: VideoItem,
    isSaved: Boolean,
    allItems: List<VideoItem>,
    onPlay: () -> Unit,
    onToggleSave: () -> Unit,
    onSelectRelated: (VideoItem) -> Unit,
    onBack: () -> Unit
) {
    val artistMatches = remember(item, allItems) {
        if (item.artist.isBlank()) emptyList()
        else allItems.filter { it.id != item.id && it.artist.equals(item.artist, ignoreCase = true) }
    }
    val relatedItems = remember(item, allItems) {
        val genreMatches = allItems.filter { it.id != item.id && !artistMatches.contains(it) && it.genre.equals(item.genre, ignoreCase = true) }
        (artistMatches + genreMatches).take(4)
    }

    Box(modifier = Modifier.fillMaxSize().background(BgDark)) {
        AsyncImage(
            model = item.thumbnail,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.14f,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 42.dp, vertical = 22.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.header_emblem),
                    contentDescription = null,
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(17.dp))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("MY MUSIC VIDEO CHANNEL", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.weight(1f))
                Text("Continuous Autoplay Enabled  |  Press BACK to return", color = TextMuted, fontSize = 13.sp)
            }

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(28.dp)
            ) {
                AsyncImage(
                    model = item.thumbnail,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(380.dp)
                        .height(215.dp)
                        .border(2.dp, Color.White, RoundedCornerShape(6.dp))
                        .clip(RoundedCornerShape(6.dp))
                )

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .background(BrandPink.copy(alpha = 0.22f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(item.genre.uppercase(), color = BrandPink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        val specs = listOfNotNull(
                            item.runtime.takeIf { it.isNotEmpty() },
                            "Rated ${item.rating}",
                            item.releaseDate.takeIf { it.isNotEmpty() },
                            "HD 1080p"
                        ).joinToString("  |  ")
                        Text(specs, color = TextMuted, fontSize = 13.sp)
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(item.title, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(item.description, color = TextMuted, fontSize = 15.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Spacer(modifier = Modifier.height(18.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Button(
                            onClick = onPlay,
                            colors = ButtonDefaults.colors(
                                containerColor = BrandPink,
                                contentColor = Color.White,
                                focusedContainerColor = Color.White,
                                focusedContentColor = Color.Black
                            ),
                            shape = ButtonDefaults.shape(shape = RoundedCornerShape(6.dp))
                        ) {
                            Text("Play Video", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = onToggleSave,
                            colors = ButtonDefaults.colors(
                                containerColor = SurfaceDark,
                                contentColor = Color.White,
                                focusedContainerColor = BrandPink,
                                focusedContentColor = Color.White
                            ),
                            shape = ButtonDefaults.shape(shape = RoundedCornerShape(6.dp))
                        ) {
                            Text(if (isSaved) "In My List" else "+ Add to My List", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = onBack,
                            colors = ButtonDefaults.colors(
                                containerColor = SurfaceDark,
                                contentColor = Color.White,
                                focusedContainerColor = BrandPink,
                                focusedContentColor = Color.White
                            ),
                            shape = ButtonDefaults.shape(shape = RoundedCornerShape(6.dp))
                        ) {
                            Text("Back", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = if (artistMatches.isNotEmpty()) "More by ${item.artist}" else "More Videos You May Like",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                items(relatedItems) { rel ->
                    VideoCard(item = rel, onClick = { onSelectRelated(rel) })
                }
            }
        }
    }
}

@Composable
fun ContinuousPlayerScreen(
    queue: List<VideoItem>,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    var currentIndex by remember { mutableIntStateOf(0) }
    var showUpNext by remember { mutableStateOf(false) }

    val nextIndex = if (queue.isNotEmpty()) (currentIndex + 1) % queue.size else 0
    val nextItem = queue.getOrNull(nextIndex)

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) {
                    if (queue.isNotEmpty()) {
                        currentIndex = (currentIndex + 1) % queue.size
                    } else {
                        onExit()
                    }
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                if (queue.size > 1) {
                    currentIndex = (currentIndex + 1) % queue.size
                } else {
                    onExit()
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(currentIndex, queue) {
        val item = queue.getOrNull(currentIndex) ?: return@LaunchedEffect
        showUpNext = false
        val builder = MediaItem.Builder().setUri(item.streamUrl)
        if (item.srtUrl.isNotEmpty()) {
            val subConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(item.srtUrl))
                .setMimeType(MimeTypes.APPLICATION_SUBRIP)
                .setLanguage("en")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            builder.setSubtitleConfigurations(listOf(subConfig))
        }
        exoPlayer.setMediaItem(builder.build())
        exoPlayer.prepare()
        exoPlayer.play()
    }

    LaunchedEffect(currentIndex) {
        while (true) {
            val dur = exoPlayer.duration
            val pos = exoPlayer.currentPosition
            showUpNext = (dur > 15000L && (dur - pos) in 1L..10000L && queue.size > 1)
            delay(500L)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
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

        if (showUpNext && nextItem != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 36.dp, bottom = 72.dp)
                    .background(Color(0xE608080C), RoundedCornerShape(6.dp))
                    .border(1.dp, BrandPink, RoundedCornerShape(6.dp))
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                Column {
                    Text("UP NEXT", color = BrandPink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(nextItem.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
