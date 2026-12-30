package com.example.mytvplayer.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import com.example.mytvplayer.BuildConfig
import com.example.mytvplayer.model.Episode
import com.example.mytvplayer.model.Movie
import com.example.mytvplayer.ui.components.MobileIptvScreen
import com.example.mytvplayer.ui.theme.*
import com.example.mytvplayer.util.DownloadStatus
import com.example.mytvplayer.util.DownloadTask
import com.example.mytvplayer.util.VideoDownloadManager
import com.example.mytvplayer.util.MyListManager
import com.example.mytvplayer.util.WatchHistoryItem
import com.example.mytvplayer.util.WatchHistoryManager

@Composable
fun MobileHomeScreen(
    movies: List<Movie>,
    selectedTab: Int = 0,
    onTabChange: (Int) -> Unit = {},
    selectedFilter: String = "All",
    onFilterChange: (String) -> Unit = {},
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    isSearchOpen: Boolean = false,
    onSearchOpenChange: (Boolean) -> Unit = {},
    onMovieClick: (Movie) -> Unit,
    onContinueClick: ((Movie, Episode?) -> Unit)? = null,
    onCheckUpdate: (() -> Unit)? = null,
    onPlayDownload: (DownloadTask) -> Unit = {}
) {
    val context = LocalContext.current
    var historyItems by remember { mutableStateOf(WatchHistoryManager.getHistory(context)) }
    var savedIds by remember { mutableStateOf(MyListManager.ids(context)) }
    val downloads by VideoDownloadManager.downloadList.collectAsState()
    LaunchedEffect(Unit) { VideoDownloadManager.init(context) }
    fun toggleSaved(movie: Movie) { savedIds = MyListManager.toggle(context, movie.id) }

    LaunchedEffect(selectedTab, movies) {
        historyItems = WatchHistoryManager.getHistory(context)
        savedIds = MyListManager.ids(context)
    }

    BackHandler(enabled = isSearchOpen || selectedTab != 0 || selectedFilter != "All") {
        when {
            isSearchOpen -> {
                onSearchOpenChange(false)
                onSearchQueryChange("")
            }
            selectedTab != 0 -> onTabChange(0)
            selectedFilter != "All" -> onFilterChange("All")
        }
    }

    Scaffold(
        containerColor = BgObsidian,
        bottomBar = {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(BorderSubtle)
                )
                NavigationBar(
                    containerColor = SidebarDark,
                    tonalElevation = 0.dp
                ) {
                    val items = listOf(
                        Triple(0, "Home", Icons.Default.Home),
                        Triple(1, "Live TV", Icons.Default.LiveTv),
                        Triple(2, "My List", Icons.Default.Bookmark),
                        Triple(3, "Downloads", Icons.Default.Download),
                        Triple(4, "Settings", Icons.Default.Settings)
                    )
                    items.forEach { (index, label, icon) ->
                        val isSelected = selectedTab == index
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = { onTabChange(index) },
                            icon = { Icon(icon, contentDescription = label) },
                            label = {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.White,
                                selectedTextColor = Color.White,
                                unselectedIconColor = TextMuted,
                                unselectedTextColor = TextMuted,
                                indicatorColor = NetflixRedSoft
                            )
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (selectedTab) {
                0 -> {
                    val filterOptions = remember(movies) {
                        val cats = movies.map { it.category }.distinct().filter { it.isNotBlank() }
                        listOf("All", "Movies", "Series") + cats.filterNot { it.equals("All Movies", true) }
                    }

                    val filteredMovies = remember(movies, selectedFilter, searchQuery) {
                        movies.filter { movie ->
                            val matchesFilter = when (selectedFilter) {
                                "All" -> true
                                "Movies" -> !movie.isSeries
                                "Series" -> movie.isSeries
                                else -> movie.category.equals(selectedFilter, ignoreCase = true)
                            }
                            val matchesSearch = searchQuery.isBlank() ||
                                    movie.title.contains(searchQuery, ignoreCase = true) ||
                                    movie.category.contains(searchQuery, ignoreCase = true)
                            matchesFilter && matchesSearch
                        }
                    }

                    val featuredMovie = remember(filteredMovies) { filteredMovies.firstOrNull() }
                    val grouped = remember(filteredMovies) { filteredMovies.groupBy { it.category } }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(NetflixRed),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("M", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = "MYTV  /  DISCOVER",
                                            color = TextPrimary,
                                            fontSize = 19.sp,
                                            fontWeight = FontWeight.Black,
                                            letterSpacing = 1.5.sp
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            val next = !isSearchOpen
                                            onSearchOpenChange(next)
                                            if (!next) onSearchQueryChange("")
                                        },
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(SurfaceDark)
                                            .border(1.dp, BorderSubtle, CircleShape)
                                    ) {
                                        Icon(
                                            imageVector = if (isSearchOpen) Icons.Default.Close else Icons.Default.Search,
                                            contentDescription = "Search",
                                            tint = if (isSearchOpen) NetflixRed else Color.White
                                        )
                                    }
                                }

                                if (isSearchOpen) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(46.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(SurfaceDark)
                                            .border(1.dp, NetflixRed.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                            .padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Search, contentDescription = null, tint = NetflixRed, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(10.dp))
                                        BasicTextField(
                                            value = searchQuery,
                                            onValueChange = onSearchQueryChange,
                                            modifier = Modifier.weight(1f),
                                            textStyle = TextStyle(color = TextPrimary, fontSize = 14.sp),
                                            cursorBrush = SolidColor(NetflixRed),
                                            singleLine = true,
                                            decorationBox = { innerTextField ->
                                                if (searchQuery.isEmpty()) {
                                                    Text("Search movies, series...", color = TextMuted, fontSize = 14.sp)
                                                }
                                                innerTextField()
                                            }
                                        )
                                        if (searchQuery.isNotEmpty()) {
                                            IconButton(
                                                onClick = { onSearchQueryChange("") },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(Icons.Default.Close, contentDescription = "Clear", tint = TextSecondary, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(filterOptions) { option ->
                                    val selected = selectedFilter == option
                                    Surface(
                                        onClick = { onFilterChange(option) },
                                        shape = RoundedCornerShape(20.dp),
                                        color = if (selected) Color.White else SurfaceDark,
                                        border = BorderStroke(1.dp, if (selected) Color.White else BorderSubtle)
                                    ) {
                                        Text(
                                            text = option,
                                            color = if (selected) Color.Black else TextSecondary,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (featuredMovie != null && searchQuery.isBlank()) {
                            item {
                                MobileHeroBanner(
                                    movie = featuredMovie,
                                    onClick = { onMovieClick(featuredMovie) },
                                    isSaved = featuredMovie.id in savedIds,
                                    onToggleSaved = { toggleSaved(featuredMovie) }
                                )
                            }
                        }

                        if (historyItems.isNotEmpty() && searchQuery.isBlank() && selectedFilter == "All") {
                            item {
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Continue Watching", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                        Text("${historyItems.size} items", color = TextMuted, fontSize = 12.sp)
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(historyItems, key = { it.id }) { item ->
                                            ContinueWatchingCard(
                                                item = item,
                                                onClick = {
                                                    val matchedMovie = movies.find { m ->
                                                        m.videoUrl == item.videoUrl ||
                                                                m.episodes.any { it.videoUrl == item.videoUrl } ||
                                                                m.title.equals(item.title, ignoreCase = true)
                                                    }
                                                    if (matchedMovie != null) {
                                                        val matchedEp = matchedMovie.episodes.find { it.videoUrl == item.videoUrl }
                                                        if (onContinueClick != null) {
                                                            onContinueClick(matchedMovie, matchedEp)
                                                        } else {
                                                            onMovieClick(matchedMovie)
                                                        }
                                                    } else {
                                                        onMovieClick(
                                                            Movie(
                                                                id = item.id,
                                                                title = item.title,
                                                                videoUrl = item.videoUrl,
                                                                thumbnailUrl = item.thumbnailUrl,
                                                                isSeries = false
                                                            )
                                                        )
                                                    }
                                                },
                                                onDelete = {
                                                    WatchHistoryManager.deleteItem(context, item.videoUrl)
                                                    historyItems = WatchHistoryManager.getHistory(context)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (filteredMovies.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Default.Search, contentDescription = null, tint = TextMuted, modifier = Modifier.size(40.dp))
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text("No movies or series found", color = TextSecondary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                        } else {
                            grouped.forEach { (category, list) ->
                                item {
                                    Column {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(4.dp)
                                                        .height(16.dp)
                                                        .clip(RoundedCornerShape(2.dp))
                                                        .background(NetflixRed)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(category, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                            }
                                            Text("${list.size}", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                        Spacer(modifier = Modifier.height(10.dp))
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = 16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            items(list, key = { it.id }) { movie ->
                                                MobileMovieCard(movie = movie, onClick = { onMovieClick(movie) }, isSaved = movie.id in savedIds, onToggleSaved = { toggleSaved(movie) })
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> MobileIptvScreen(onChannelClick = onMovieClick)

                2 -> {
                    val savedMovies = remember(movies, savedIds) { movies.filter { it.id in savedIds } }
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        item { Text("My List", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Black) }
                        if (savedMovies.isEmpty()) {
                            item { Text("Save movies and series from Discover to find them here.", color = TextSecondary) }
                        } else {
                            items(savedMovies.chunked(2)) { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    row.forEach { movie ->
                                        MobileMovieCard(movie, { onMovieClick(movie) }, true, { toggleSaved(movie) })
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item { Text("Downloads", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Black) }
                        if (downloads.isEmpty()) {
                            item { Text("Downloaded videos will appear here for offline playback.", color = TextSecondary) }
                        }
                        items(downloads, key = { it.id }) { task ->
                            Surface(color = SurfaceDark, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(task.title, color = TextPrimary, fontWeight = FontWeight.Bold, maxLines = 2)
                                    Text(
                                        when (task.status) {
                                            DownloadStatus.COMPLETED -> "Ready to watch offline"
                                            DownloadStatus.DOWNLOADING -> "Downloading ${(task.progress * 100).toInt()}%"
                                            DownloadStatus.PAUSED -> "Paused ${(task.progress * 100).toInt()}%"
                                            DownloadStatus.FAILED -> "Download failed"
                                        },
                                        color = TextSecondary, fontSize = 12.sp
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        when (task.status) {
                                            DownloadStatus.COMPLETED -> TextButton(onClick = { onPlayDownload(task) }) { Text("Play", color = Color.White) }
                                            DownloadStatus.DOWNLOADING -> TextButton(onClick = { VideoDownloadManager.pauseDownload(context, task.id) }) { Text("Pause", color = Color.White) }
                                            DownloadStatus.PAUSED, DownloadStatus.FAILED -> TextButton(onClick = { VideoDownloadManager.resumeDownload(context, task.id) }) { Text("Resume", color = Color.White) }
                                        }
                                        TextButton(onClick = { VideoDownloadManager.deleteDownload(context, task.id) }) { Text("Delete", color = NetflixRed) }
                                    }
                                }
                            }
                        }
                    }
                }

                4 -> {
                    MobileSettingsScreen(
                        onClearHistory = {
                            historyItems.forEach { WatchHistoryManager.deleteItem(context, it.videoUrl) }
                            historyItems = emptyList()
                            Toast.makeText(context, "Watch history cleared", Toast.LENGTH_SHORT).show()
                        },
                        onClearCache = {
                            try { context.imageLoader.memoryCache?.clear() } catch (_: Exception) {}
                            Toast.makeText(context, "Image cache cleared", Toast.LENGTH_SHORT).show()
                        },
                        onCheckUpdate = onCheckUpdate
                    )
                }
            }
        }
    }
}

@Composable
private fun MobileHeroBanner(movie: Movie, onClick: () -> Unit, isSaved: Boolean, onToggleSaved: () -> Unit) {
    val context = LocalContext.current
    val imageRequest = remember(movie.thumbnailUrl) {
        ImageRequest.Builder(context).data(movie.thumbnailUrl).size(720, 540).crossfade(150).build()
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(420.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
            .background(SurfaceDark)
            .clickable { onClick() }
    ) {
        AsyncImage(
            model = imageRequest,
            contentDescription = movie.title,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            BgObsidian.copy(alpha = 0.45f),
                            BgObsidian.copy(alpha = 0.96f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(width = 18.dp, height = 22.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(NetflixRed),
                    contentAlignment = Alignment.Center
                ) {
                    Text("M", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                }
                Text(
                    text = if (movie.isSeries) "S E R I E S" else "F I L M",
                    color = TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = movie.title,
                color = TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("FEATURED", color = Color(0xFF46D369), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("•", color = TextMuted)
                Text(movie.category, color = TextSecondary, fontSize = 11.sp)
                if (movie.isSeries && movie.episodes.isNotEmpty()) {
                    Text("•", color = TextMuted)
                    Text("${movie.episodes.size} Ep", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White)
                        .padding(vertical = 9.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (movie.isSeries) "Play Ep 1" else "Play",
                        color = Color.Black,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White.copy(alpha = 0.16f))
                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                        .clickable { onToggleSaved() }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isSaved) "✓ My List" else "+ My List",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    item: WatchHistoryItem,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val imageRequest = remember(item.thumbnailUrl) {
        ImageRequest.Builder(context).data(item.thumbnailUrl).size(360, 210).crossfade(150).build()
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = SurfaceDark,
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.width(188.dp)
    ) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().height(106.dp)) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = item.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))))
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.72f))
                        .border(1.5.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Resume", tint = Color.White, modifier = Modifier.size(22.dp))
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.75f))
                        .clickable { onDelete() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Remove", tint = Color.White, modifier = Modifier.size(13.dp))
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.White.copy(alpha = 0.28f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(item.progress)
                            .background(NetflixRed)
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.88f))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(item.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!item.episodeTitle.isNullOrBlank()) {
                    Text(item.episodeTitle, color = TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun MobileMovieCard(movie: Movie, onClick: () -> Unit, isSaved: Boolean = false, onToggleSaved: () -> Unit = {}) {
    val context = LocalContext.current
    val imageRequest = remember(movie.thumbnailUrl) {
        ImageRequest.Builder(context).data(movie.thumbnailUrl).size(240, 360).crossfade(150).build()
    }

    Box(
        modifier = Modifier
            .width(122.dp)
            .height(182.dp)
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, BorderSubtle, RoundedCornerShape(8.dp))
            .background(SurfaceDark)
            .clickable { onClick() }
    ) {
        AsyncImage(
            model = imageRequest,
            contentDescription = movie.title,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(6.dp)
                .size(30.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.8f))
                .clickable { onToggleSaved() },
            contentAlignment = Alignment.Center
        ) {
            Icon(if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                contentDescription = if (isSaved) "Remove from My List" else "Add to My List",
                tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.Black.copy(alpha = 0.80f))
                .padding(horizontal = 5.dp, vertical = 2.dp)
        ) {
            Text(
                text = if (movie.isSeries) "${movie.episodes.size} EP" else "FILM",
                color = Color.White,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.88f))
                .padding(horizontal = 8.dp, vertical = 7.dp)
        ) {
            Text(
                text = movie.title,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MobileSettingsScreen(
    onClearHistory: () -> Unit,
    onClearCache: () -> Unit,
    onCheckUpdate: (() -> Unit)?
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Settings", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(vertical = 8.dp))
        }
        item {
            MobileSettingTile(Icons.Default.SystemUpdate, "Check for Updates", "Current Version: v${BuildConfig.VERSION_NAME}") {
                onCheckUpdate?.invoke()
            }
        }
        item {
            MobileSettingTile(Icons.Default.Delete, "Clear Image Cache", "Free up temporary poster memory", onClearCache)
        }
        item {
            MobileSettingTile(Icons.Default.Refresh, "Clear Watch History", "Remove Continue Watching items", onClearHistory)
        }
        item {
            MobileSettingTile(Icons.Default.HighQuality, "Playback Engine", "Hybrid ExoPlayer + LibVLC (MKV Seek Ready)") {}
        }
        item {
            MobileSettingTile(Icons.Default.Info, "App Build Info", "MyTVPlayer • Build ${BuildConfig.VERSION_CODE}") {}
        }
    }
}

@Composable
private fun MobileSettingTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = SurfaceDark,
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(NetflixRedSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = NetflixRed, modifier = Modifier.size(21.dp))
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(2.dp))
                Text(subtitle, color = TextSecondary, fontSize = 12.sp)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextMuted)
        }
    }
}