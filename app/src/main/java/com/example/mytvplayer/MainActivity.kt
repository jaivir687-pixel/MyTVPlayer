@file:OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)
package com.example.mytvplayer

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.mytvplayer.data.MovieRepository
import com.example.mytvplayer.model.Episode
import com.example.mytvplayer.model.Movie
import com.example.mytvplayer.ui.MobileHomeScreen
import com.example.mytvplayer.ui.components.HeroSection
import com.example.mytvplayer.ui.components.SideBar
import com.example.mytvplayer.ui.components.TvIptvScreen
import com.example.mytvplayer.ui.components.VideoPlayer
import com.example.mytvplayer.ui.theme.*
import com.example.mytvplayer.util.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val isTv = try { DeviceUtils.isTv(this) } catch (_: Exception) { false }
        setContent {
            MyTVPlayerTheme {
                androidx.compose.material3.Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RectangleShape,
                    color = BgObsidian
                ) {
                    AppNavigation(isTv = isTv)
                }
            }
        }
    }
}

@Composable
fun AppNavigation(isTv: Boolean) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val updateManager = remember { UpdateManager(context) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }

    var selectedMovie by remember { mutableStateOf<Movie?>(null) }
    var selectedEpisode by remember { mutableStateOf<Episode?>(null) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }

    // Preserved TV navigation & IPTV states so Back returns to the exact section
    var tvSelectedNavItem by remember { mutableStateOf("Home") }
    var tvNavFocusTrigger by remember { mutableIntStateOf(0) }
    var tvSearchQuery by remember { mutableStateOf("") }
    var tvIsSearchOpen by remember { mutableStateOf(false) }
    var cachedIptvChannels by remember { mutableStateOf<List<Movie>?>(null) }
    var lastIptvChannelId by remember { mutableStateOf<String?>(null) }

    // Preserved Mobile states
    var mobileSelectedTab by remember { mutableIntStateOf(0) }
    var mobileSelectedFilter by remember { mutableStateOf("All") }
    var mobileSearchQuery by remember { mutableStateOf("") }
    var mobileIsSearchOpen by remember { mutableStateOf(false) }

    val repository = remember { MovieRepository(context) }
    var allMovies by remember { mutableStateOf<List<Movie>?>(null) }

    fun loadMovies() {
        coroutineScope.launch {
            allMovies = null
            allMovies = repository.getMovies()
        }
    }

    fun checkUpdateNow(manualCheck: Boolean = false) {
        coroutineScope.launch {
            val timestamp = System.currentTimeMillis()
            val info = updateManager.checkForUpdates(
                "https://raw.githubusercontent.com/jaivir687-pixel/MyTVPlayer/main/update.json?t=$timestamp"
            )
            if (info != null && info.versionCode > BuildConfig.VERSION_CODE) {
                updateInfo = info
                showUpdateDialog = true
            } else if (manualCheck) {
                Toast.makeText(
                    context,
                    if (info == null) "Couldn't check for updates. Try again later."
                    else "You are already on the latest version (v${BuildConfig.VERSION_NAME})",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    LaunchedEffect(Unit) {
        loadMovies()
        checkUpdateNow(manualCheck = false)
    }

    val isUpdatePopupVisible = showUpdateDialog && updateInfo != null

    Box(modifier = Modifier.fillMaxSize().background(BgObsidian)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .focusProperties { canFocus = !isUpdatePopupVisible }
        ) {
            if (allMovies == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(NetflixRed),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("M", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Black)
                        }
                        Spacer(modifier = Modifier.height(18.dp))
                        CircularProgressIndicator(
                            color = NetflixRed,
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 3.dp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Loading Library...", color = TextSecondary, fontSize = 13.sp)
                    }
                }
            } else if (allMovies!!.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                        Text("Unable to load library", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Check your internet connection and try again.", color = TextSecondary, fontSize = 13.sp)
                        Spacer(modifier = Modifier.height(16.dp))
                        var isRetryFocused by remember { mutableStateOf(false) }
                        androidx.compose.material3.Surface(
                            onClick = { loadMovies() },
                            shape = RoundedCornerShape(8.dp),
                            color = if (isRetryFocused) Color.White else NetflixRed,
                            border = BorderStroke(2.dp, if (isRetryFocused) NetflixRed else Color.Transparent),
                            modifier = Modifier.onFocusChanged { isRetryFocused = it.isFocused }
                        ) {
                            Text(
                                text = "Retry",
                                color = if (isRetryFocused) Color.Black else Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            } else if (selectedEpisode != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                ) {
                    VideoPlayer(
                        videoUrl = selectedEpisode!!.videoUrl,
                        title = "${selectedMovie?.title ?: "Series"} - ${selectedEpisode!!.title}",
                        thumbnailUrl = selectedMovie?.thumbnailUrl ?: "",
                        isSeries = true,
                        episodeTitle = selectedEpisode!!.title,
                        onBackClick = { selectedEpisode = null }
                    )
                }
            } else if (selectedMovie != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(BgObsidian)
                ) {
                    if (selectedMovie!!.isSeries) {
                        SeriesDetailScreen(
                            series = selectedMovie!!,
                            isTv = isTv,
                            onEpisodeClick = { selectedEpisode = it },
                            onBack = { selectedMovie = null }
                        )
                    } else {
                        VideoPlayer(
                            videoUrl = selectedMovie!!.videoUrl,
                            title = selectedMovie!!.title,
                            thumbnailUrl = selectedMovie!!.thumbnailUrl,
                            onBackClick = { selectedMovie = null }
                        )
                    }
                }
            } else {
                if (isTv) {
                    TvMainScreen(
                        allMovies = allMovies!!,
                        selectedNavItem = tvSelectedNavItem,
                        navFocusTrigger = tvNavFocusTrigger,
                        searchQuery = tvSearchQuery,
                        isSearchOpen = tvIsSearchOpen,
                        cachedIptvChannels = cachedIptvChannels,
                        lastIptvChannelId = lastIptvChannelId,
                        onNavItemChange = { item ->
                            if (item != tvSelectedNavItem) {
                                tvIsSearchOpen = false
                                tvSearchQuery = ""
                            }
                            tvSelectedNavItem = item
                            tvNavFocusTrigger++
                        },
                        onSearchQueryChange = { tvSearchQuery = it },
                        onSearchOpenChange = { tvIsSearchOpen = it },
                        onIptvChannelsLoaded = { cachedIptvChannels = it },
                        onIptvChannelSelected = { channel ->
                            lastIptvChannelId = channel.id
                            selectedMovie = channel
                        },
                        onMovieClick = { selectedMovie = it },
                        onContinueClick = { movie, ep ->
                            selectedMovie = movie
                            if (movie.isSeries && ep != null) {
                                selectedEpisode = ep
                            }
                        },
                        onCheckUpdate = { checkUpdateNow(manualCheck = true) }
                    )
                } else {
                    MobileHomeScreen(
                        movies = allMovies!!,
                        selectedTab = mobileSelectedTab,
                        onTabChange = { mobileSelectedTab = it },
                        selectedFilter = mobileSelectedFilter,
                        onFilterChange = { mobileSelectedFilter = it },
                        searchQuery = mobileSearchQuery,
                        onSearchQueryChange = { mobileSearchQuery = it },
                        isSearchOpen = mobileIsSearchOpen,
                        onSearchOpenChange = { mobileIsSearchOpen = it },
                        onMovieClick = { selectedMovie = it },
                        onContinueClick = { movie, ep ->
                            selectedMovie = movie
                            if (movie.isSeries && ep != null) {
                                selectedEpisode = ep
                            }
                        },
                        onCheckUpdate = { checkUpdateNow(manualCheck = true) }
                    )
                }
            }
        }

        // Update Popup Overlay
        if (isUpdatePopupVisible) {
            val laterButtonFocus = remember { FocusRequester() }
            val updateButtonFocus = remember { FocusRequester() }

            BackHandler(enabled = true) {
                if (!isDownloadingUpdate) showUpdateDialog = false
            }

            LaunchedEffect(isUpdatePopupVisible, allMovies != null, isDownloadingUpdate) {
                if (isTv && !isDownloadingUpdate) {
                    delay(120)
                    try { updateButtonFocus.requestFocus() } catch (_: Exception) {}
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(100f)
                    .background(Color.Black.copy(alpha = 0.84f))
                    .pointerInput(isDownloadingUpdate) {
                        detectTapGestures {
                            if (!isDownloadingUpdate) showUpdateDialog = false
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.Surface(
                    modifier = Modifier
                        .fillMaxWidth(0.90f)
                        .widthIn(max = 420.dp)
                        .pointerInput(Unit) {
                            detectTapGestures {}
                        },
                    shape = RoundedCornerShape(18.dp),
                    color = SurfaceDark,
                    border = BorderStroke(1.dp, BorderSubtle),
                    tonalElevation = 8.dp
                ) {
                    Column(modifier = Modifier.padding(24.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(NetflixRedSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.SystemUpdate,
                                    contentDescription = null,
                                    tint = NetflixRed,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "New Update Available",
                                    color = TextPrimary,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME}  →  v${updateInfo!!.versionName}",
                                    color = NetflixRed,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (updateInfo!!.releaseNotes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SurfaceElevated)
                                    .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
                                    .padding(14.dp)
                            ) {
                                Text(
                                    text = updateInfo!!.releaseNotes,
                                    color = TextSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(22.dp))

                        if (isDownloadingUpdate) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                CircularProgressIndicator(
                                    color = NetflixRed,
                                    modifier = Modifier.size(26.dp),
                                    strokeWidth = 3.dp
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Text(
                                    "Downloading update... Please wait.",
                                    color = TextPrimary,
                                    fontSize = 14.sp
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                var isLaterFocused by remember { mutableStateOf(false) }
                                androidx.compose.material3.Surface(
                                    onClick = { showUpdateDialog = false },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isLaterFocused) SurfaceElevated else Color.Transparent,
                                    border = BorderStroke(
                                        width = if (isLaterFocused) 2.dp else 1.dp,
                                        color = if (isLaterFocused) Color.White else BorderSubtle
                                    ),
                                    modifier = Modifier
                                        .focusRequester(laterButtonFocus)
                                        .focusProperties { right = updateButtonFocus }
                                        .onFocusChanged { isLaterFocused = it.isFocused }
                                ) {
                                    Text(
                                        text = "Later",
                                        color = if (isLaterFocused) Color.White else TextSecondary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                var isUpdateFocused by remember { mutableStateOf(false) }
                                androidx.compose.material3.Surface(
                                    onClick = {
                                        isDownloadingUpdate = true
                                        updateManager.downloadAndInstall(
                                            apkUrl = updateInfo!!.apkUrl,
                                            fileName = "MyTVPlayer_${updateInfo!!.versionName}.apk"
                                        ) {
                                            isDownloadingUpdate = false
                                        }
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isUpdateFocused) Color.White else NetflixRed,
                                    border = BorderStroke(
                                        width = 2.dp,
                                        color = if (isUpdateFocused) NetflixRed else Color.Transparent
                                    ),
                                    modifier = Modifier
                                        .focusRequester(updateButtonFocus)
                                        .focusProperties { left = laterButtonFocus }
                                        .onFocusChanged { isUpdateFocused = it.isFocused }
                                ) {
                                    Text(
                                        text = "Update Now",
                                        color = if (isUpdateFocused) Color.Black else Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.sp,
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TvMainScreen(
    allMovies: List<Movie>,
    selectedNavItem: String,
    navFocusTrigger: Int,
    searchQuery: String,
    isSearchOpen: Boolean,
    cachedIptvChannels: List<Movie>?,
    lastIptvChannelId: String?,
    onNavItemChange: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchOpenChange: (Boolean) -> Unit,
    onIptvChannelsLoaded: (List<Movie>) -> Unit,
    onIptvChannelSelected: (Movie) -> Unit,
    onMovieClick: (Movie) -> Unit,
    onContinueClick: (Movie, Episode?) -> Unit = { m, _ -> onMovieClick(m) },
    onCheckUpdate: () -> Unit
) {
    val context = LocalContext.current
    var historyItems by remember { mutableStateOf(WatchHistoryManager.getHistory(context)) }
    var savedIds by remember { mutableStateOf(MyListManager.ids(context)) }
    fun toggleSaved(movie: Movie) { savedIds = MyListManager.toggle(context, movie.id) }

    val contentFirstFocus = remember { FocusRequester() }
    val firstGridCardFocus = remember { FocusRequester() }
    val searchFieldFocus = remember { FocusRequester() }

    LaunchedEffect(selectedNavItem, allMovies) {
        historyItems = WatchHistoryManager.getHistory(context)
        savedIds = MyListManager.ids(context)
    }

    BackHandler(enabled = selectedNavItem != "Home" && !isSearchOpen) {
        onNavItemChange("Home")
    }

    Row(modifier = Modifier.fillMaxSize().background(BgObsidian)) {
        SideBar(
            selectedItem = selectedNavItem,
            contentFocusRequester = contentFirstFocus,
            onNavItemClick = { item ->
                if (item == "Update") {
                    onCheckUpdate()
                } else {
                    onNavItemChange(item)
                }
            }
        )

        val filteredMovies = remember(selectedNavItem, allMovies, searchQuery, savedIds) {
            var list = allMovies
            list = when (selectedNavItem) {
                "Movies" -> list.filter { !it.isSeries }
                "TV Shows" -> list.filter { it.isSeries }
                "My List" -> list.filter { it.id in savedIds }
                else -> list
            }
            if (searchQuery.isNotEmpty()) {
                list = list.filter {
                    it.title.contains(searchQuery, ignoreCase = true) ||
                            it.category.contains(searchQuery, ignoreCase = true)
                }
            }
            list
        }

        if (selectedNavItem == "Settings") {
            LaunchedEffect(selectedNavItem, navFocusTrigger) {
                delay(100)
                try { contentFirstFocus.requestFocus() } catch (_: Exception) {}
            }
            SettingsScreen(
                firstItemFocus = contentFirstFocus,
                onCheckUpdate = onCheckUpdate
            )
        } else if (selectedNavItem == "IPTV") {
            TvIptvScreen(
                cachedChannels = cachedIptvChannels,
                onChannelsLoaded = onIptvChannelsLoaded,
                contentFocusRequester = contentFirstFocus,
                lastSelectedChannelId = lastIptvChannelId,
                onChannelClick = onIptvChannelSelected
            )
        } else {
            val featuredMovie = remember(filteredMovies) { filteredMovies.firstOrNull() }
            val groupedMovies = remember(filteredMovies) { filteredMovies.groupBy { it.category } }
            val heroIsVisible = featuredMovie != null && searchQuery.isEmpty()
            val showContinueRow = historyItems.isNotEmpty() && searchQuery.isEmpty() && selectedNavItem == "Home"
            val scrollState = rememberScrollState()

            LaunchedEffect(selectedNavItem, navFocusTrigger) {
                delay(100)
                try { contentFirstFocus.requestFocus() } catch (_: Exception) {}
            }

            if (isSearchOpen) {
                BackHandler {
                    onSearchOpenChange(false)
                    onSearchQueryChange("")
                }
                LaunchedEffect(Unit) {
                    delay(80)
                    try { searchFieldFocus.requestFocus() } catch (_: Exception) {}
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 28.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (searchQuery.isNotEmpty()) "Search: $searchQuery" else if (selectedNavItem == "Home") "Made for your screen" else selectedNavItem,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Black,
                            color = TextPrimary
                        )
                        Text(
                            text = "${filteredMovies.size} titles available",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (isSearchOpen) {
                            Row(
                                modifier = Modifier
                                    .width(300.dp)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SurfaceDark)
                                    .border(1.5.dp, NetflixRed, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Search, contentDescription = null, tint = NetflixRed, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = onSearchQueryChange,
                                    modifier = Modifier
                                        .weight(1f)
                                        .focusRequester(searchFieldFocus)
                                        .focusProperties {
                                            if (filteredMovies.isNotEmpty()) {
                                                down = if (heroIsVisible) contentFirstFocus else firstGridCardFocus
                                            }
                                        },
                                    textStyle = TextStyle(color = TextPrimary, fontSize = 14.sp),
                                    cursorBrush = SolidColor(NetflixRed),
                                    singleLine = true,
                                    decorationBox = { innerTextField ->
                                        if (searchQuery.isEmpty()) {
                                            Text("Type movie or series...", color = TextMuted, fontSize = 14.sp)
                                        }
                                        innerTextField()
                                    }
                                )
                            }
                        }

                        var isSearchBtnFocused by remember { mutableStateOf(false) }
                        Surface(
                            onClick = {
                                if (isSearchOpen) {
                                    onSearchOpenChange(false)
                                    onSearchQueryChange("")
                                } else {
                                    onSearchOpenChange(true)
                                }
                            },
                            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                            colors = ClickableSurfaceDefaults.colors(
                                containerColor = SurfaceDark,
                                focusedContainerColor = NetflixRed
                            ),
                            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
                            modifier = Modifier
                                .height(42.dp)
                                .then(if (!heroIsVisible && filteredMovies.isEmpty()) Modifier.focusRequester(contentFirstFocus) else Modifier)
                                .onFocusChanged { isSearchBtnFocused = it.isFocused }
                                .border(
                                    width = if (isSearchBtnFocused) 2.dp else 1.dp,
                                    color = if (isSearchBtnFocused) Color.White else BorderSubtle,
                                    shape = RoundedCornerShape(10.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isSearchOpen) Icons.Default.Close else Icons.Default.Search,
                                    contentDescription = "Search",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isSearchOpen) "Close" else "Search",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                if (heroIsVisible) {
                    HeroSection(
                        movie = featuredMovie!!,
                        onPlayClick = { onMovieClick(featuredMovie) },
                        isSaved = featuredMovie.id in savedIds,
                        onToggleSaved = { toggleSaved(featuredMovie) },
                        playFocusRequester = contentFirstFocus,
                        downFocusRequester = firstGridCardFocus
                    )
                }

                if (showContinueRow) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
                            Box(modifier = Modifier.width(4.dp).height(18.dp).clip(RoundedCornerShape(2.dp)).background(NetflixRed))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Continue Watching", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = TextPrimary)
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            items(historyItems, key = { it.id }) { item ->
                                val isFirstContinue = item == historyItems.first()
                                val cardFocusMod = when {
                                    isFirstContinue && heroIsVisible -> Modifier.focusRequester(firstGridCardFocus)
                                    isFirstContinue && !heroIsVisible -> Modifier.focusRequester(contentFirstFocus)
                                    else -> Modifier
                                }
                                TvContinueCard(
                                    item = item,
                                    modifier = cardFocusMod,
                                    onClick = {
                                        val matchedMovie = allMovies.find { m ->
                                            m.videoUrl == item.videoUrl ||
                                                    m.episodes.any { it.videoUrl == item.videoUrl } ||
                                                    m.title.equals(item.title, ignoreCase = true)
                                        }
                                        if (matchedMovie != null) {
                                            val matchedEp = matchedMovie.episodes.find { it.videoUrl == item.videoUrl }
                                            onContinueClick(matchedMovie, matchedEp)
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
                                    }
                                )
                            }
                        }
                    }
                }

                if (filteredMovies.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                        Text(if (selectedNavItem == "My List") "Save titles from Discover to see them here." else "No matching movies or series found.", color = TextSecondary, fontSize = 15.sp)
                    }
                } else {
                    groupedMovies.entries.forEachIndexed { catIndex, (category, movieList) ->
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.width(4.dp).height(18.dp).clip(RoundedCornerShape(2.dp)).background(NetflixRed))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(category, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = TextPrimary)
                                }
                                Text("${movieList.size} titles", color = TextMuted, fontSize = 12.sp)
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                items(movieList.size, key = { index: Int -> movieList[index].id }) { index: Int ->
                                    val movie = movieList[index]
                                    val isFirstGridCard = !showContinueRow && catIndex == 0 && index == 0
                                    val cardMod = when {
                                        isFirstGridCard && heroIsVisible -> Modifier.focusRequester(firstGridCardFocus)
                                        isFirstGridCard && !heroIsVisible -> Modifier.focusRequester(contentFirstFocus)
                                        else -> Modifier
                                    }
                                    MovieCard(
                                        movie = movie,
                                        modifier = cardMod,
                                        onClick = { onMovieClick(movie) },
                                        isSaved = movie.id in savedIds,
                                        onToggleSaved = { toggleSaved(movie) }
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun TvContinueCard(
    item: WatchHistoryItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    var isFocused by remember { mutableStateOf(false) }

    val imageRequest = remember(item.thumbnailUrl) {
        ImageRequest.Builder(context).data(item.thumbnailUrl).size(360, 210).crossfade(150).build()
    }

    androidx.tv.material3.Card(
        onClick = onClick,
        modifier = modifier
            .width(210.dp)
            .height(142.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .border(
                width = if (isFocused) 2.5.dp else 1.dp,
                color = if (isFocused) Color.White else BorderSubtle,
                shape = RoundedCornerShape(10.dp)
            ),
        shape = androidx.tv.material3.CardDefaults.shape(RoundedCornerShape(10.dp)),
        scale = androidx.tv.material3.CardDefaults.scale(focusedScale = 1.06f),
        colors = androidx.tv.material3.CardDefaults.colors(containerColor = SurfaceDark, focusedContainerColor = SurfaceElevated)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(model = imageRequest, contentDescription = item.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, BgObsidian.copy(alpha = 0.85f)))))
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.72f))
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Resume", tint = Color.White, modifier = Modifier.size(24.dp))
            }
            Column(modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color.Black.copy(alpha = 0.88f))) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Text(item.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (!item.episodeTitle.isNullOrBlank()) {
                        Text(item.episodeTitle, color = TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().height(3.dp).background(Color.White.copy(alpha = 0.25f))) {
                    Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(item.progress).background(NetflixRed))
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    firstItemFocus: FocusRequester? = null,
    onCheckUpdate: () -> Unit = {}
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgObsidian)
            .verticalScroll(rememberScrollState())
            .padding(40.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineLarge,
            color = TextPrimary,
            fontWeight = FontWeight.Black
        )
        Spacer(modifier = Modifier.height(8.dp))
        SettingItem(
            title = "Check for Updates",
            subtitle = "Installed: v${BuildConfig.VERSION_NAME}",
            icon = Icons.Default.SystemUpdate,
            modifier = if (firstItemFocus != null) Modifier.focusRequester(firstItemFocus) else Modifier
        ) {
            onCheckUpdate()
        }
        SettingItem(
            title = "Video Quality",
            subtitle = "Auto (Best Available Stream)",
            icon = Icons.Default.HighQuality
        ) {
            Toast.makeText(context, "Quality set to Auto", Toast.LENGTH_SHORT).show()
        }
        SettingItem(
            title = "Playback Engine",
            subtitle = "Hybrid ExoPlayer + LibVLC (MKV Ready)",
            icon = Icons.Default.PlayArrow
        ) {}
        SettingItem(
            title = "App Version",
            subtitle = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
            icon = Icons.Default.Info
        ) {
            Toast.makeText(context, "MyTVPlayer v${BuildConfig.VERSION_NAME}", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
fun SettingItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused }
            .border(if (isFocused) 2.dp else 1.dp, if (isFocused) Color.White else BorderSubtle, RoundedCornerShape(12.dp)),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = SurfaceDark,
            focusedContainerColor = SurfaceElevated
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f)
    ) {
        Row(modifier = Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(NetflixRedSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = NetflixRed, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(18.dp))
            Column {
                Text(text = title, style = MaterialTheme.typography.titleLarge, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
        }
    }
}

@Composable
fun MovieCard(movie: Movie, modifier: Modifier = Modifier, onClick: () -> Unit, isSaved: Boolean = false, onToggleSaved: () -> Unit = {}) {
    val context = LocalContext.current
    var isFocused by remember { mutableStateOf(false) }

    val imageRequest = remember(movie.thumbnailUrl) {
        ImageRequest.Builder(context).data(movie.thumbnailUrl).size(280, 420).crossfade(150).build()
    }

    androidx.tv.material3.Card(
        onClick = onClick,
        modifier = modifier
            .width(148.dp)
            .height(222.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .border(
                width = if (isFocused) 2.5.dp else 1.dp,
                color = if (isFocused) Color.White else BorderSubtle,
                shape = RoundedCornerShape(10.dp)
            ),
        shape = androidx.tv.material3.CardDefaults.shape(RoundedCornerShape(10.dp)),
        scale = androidx.tv.material3.CardDefaults.scale(focusedScale = 1.06f),
        colors = androidx.tv.material3.CardDefaults.colors(
            containerColor = SurfaceDark,
            contentColor = Color.White,
            focusedContainerColor = SurfaceElevated,
            focusedContentColor = Color.White
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = imageRequest,
                contentDescription = movie.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )

            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .size(width = 28.dp, height = 28.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.8f))
                    .clickable { onToggleSaved() },
                contentAlignment = Alignment.Center
            ) {
                Icon(if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = if (isSaved) "Remove from My List" else "Add to My List",
                    tint = Color.White, modifier = Modifier.size(19.dp))
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.80f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (movie.isSeries) "${movie.episodes.size} EP" else "FILM",
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.88f))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    text = movie.title,
                    color = Color.White,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = if (movie.isSeries) "SERIES" else movie.category.uppercase(),
                    color = if (movie.isSeries) NetflixRed else TextSecondary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun SeriesDetailScreen(
    series: Movie,
    isTv: Boolean = false,
    onEpisodeClick: (Episode) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val history = remember(series.id) { WatchHistoryManager.getHistory(context) }
    val backButtonFocusRequester = remember { FocusRequester() }
    val playEp1FocusRequester = remember { FocusRequester() }
    val firstItemFocusRequester = remember { FocusRequester() }
    val scrollState = rememberScrollState()

    val backdropRequest = remember(series.thumbnailUrl) {
        ImageRequest.Builder(context).data(series.thumbnailUrl).size(640, 360).crossfade(150).build()
    }
    val posterRequest = remember(series.thumbnailUrl) {
        ImageRequest.Builder(context).data(series.thumbnailUrl).size(260, 390).crossfade(150).build()
    }

    if (isTv) {
        LaunchedEffect(Unit) {
            delay(100)
            try {
                if (series.episodes.isNotEmpty()) {
                    firstItemFocusRequester.requestFocus()
                } else {
                    backButtonFocusRequester.requestFocus()
                }
            } catch (_: Exception) {}
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(BgObsidian)) {
        AsyncImage(
            model = backdropRequest,
            contentDescription = null,
            modifier = Modifier.fillMaxWidth().height(if (isTv) 180.dp else 260.dp),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isTv) 190.dp else 270.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(BgObsidian.copy(alpha = 0.72f), BgObsidian)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            var isBackFocused by remember { mutableStateOf(false) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                androidx.compose.material3.Surface(
                    onClick = onBack,
                    shape = RoundedCornerShape(10.dp),
                    color = if (isBackFocused) NetflixRed else SurfaceElevated,
                    contentColor = Color.White,
                    border = BorderStroke(if (isBackFocused) 2.dp else 1.dp, if (isBackFocused) Color.White else BorderSubtle),
                    modifier = Modifier
                        .focusRequester(backButtonFocusRequester)
                        .focusProperties {
                            down = if (series.episodes.isNotEmpty()) playEp1FocusRequester else FocusRequester.Default
                        }
                        .onFocusChanged { isBackFocused = it.isFocused }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Back", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .size(width = 18.dp, height = 22.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(NetflixRed),
                    contentAlignment = Alignment.Center
                ) {
                    Text("M", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "S E R I E S",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.8.sp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = posterRequest,
                    contentDescription = series.title,
                    modifier = Modifier
                        .width(if (isTv) 88.dp else 105.dp)
                        .height(if (isTv) 126.dp else 155.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = series.title,
                        color = TextPrimary,
                        fontSize = if (isTv) 20.sp else 22.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("SERIES", color = Color(0xFF46D369), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("•", color = TextMuted)
                        Text("${series.episodes.size} Episodes", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .border(1.dp, TextSecondary, RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text("EPISODES", color = TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (series.description.isNotBlank() && series.description != "Any description") {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = series.description,
                            color = TextSecondary,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (series.episodes.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        var isPlayEp1Focused by remember { mutableStateOf(false) }
                        androidx.compose.material3.Surface(
                            onClick = { onEpisodeClick(series.episodes.first()) },
                            shape = RoundedCornerShape(6.dp),
                            color = if (isPlayEp1Focused) NetflixRed else Color.White,
                            border = BorderStroke(2.dp, if (isPlayEp1Focused) Color.White else Color.Transparent),
                            modifier = Modifier
                                .focusRequester(playEp1FocusRequester)
                                .focusProperties {
                                    up = backButtonFocusRequester
                                    down = firstItemFocusRequester
                                }
                                .onFocusChanged { isPlayEp1Focused = it.isFocused }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = if (isPlayEp1Focused) Color.White else Color.Black,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "Play Episode 1",
                                    color = if (isPlayEp1Focused) Color.White else Color.Black,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
            ) {
                Box(modifier = Modifier.width(4.dp).height(18.dp).clip(RoundedCornerShape(2.dp)).background(NetflixRed))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Episodes (${series.episodes.size})", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }

            if (series.episodes.isEmpty()) {
                Text("No episodes available.", color = TextSecondary, fontSize = 14.sp)
            } else {
                series.episodes.forEachIndexed { index, episode ->
                    val epProgress = history.find { it.videoUrl == episode.videoUrl }?.progress ?: 0f
                    EpisodeItem(
                        index = index + 1,
                        episode = episode,
                        progress = epProgress,
                        onClick = { onEpisodeClick(episode) },
                        modifier = if (index == 0) {
                            Modifier
                                .focusRequester(firstItemFocusRequester)
                                .focusProperties { up = playEp1FocusRequester }
                        } else Modifier
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
fun EpisodeItem(
    index: Int,
    episode: Episode,
    progress: Float = 0f,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }

    androidx.compose.material3.Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (isFocused) SurfaceElevated else SurfaceDark,
        contentColor = TextPrimary,
        border = BorderStroke(if (isFocused) 2.dp else 1.dp, if (isFocused) Color.White else BorderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused }
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp).fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isFocused) NetflixRed else NetflixRedSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = index.toString().padStart(2, '0'),
                            color = if (isFocused) Color.White else NetflixRed,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = episode.title,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (progress > 0f) "Resume (${(progress * 100).toInt()}%)" else "Tap to play episode",
                            color = if (progress > 0f) NetflixRed else TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (isFocused) NetflixRed else Color.Black.copy(alpha = 0.72f))
                        .border(1.5.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Play",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (progress > 0f) {
                Box(modifier = Modifier.fillMaxWidth().height(3.dp).background(BorderSubtle)) {
                    Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(progress).background(NetflixRed))
                }
            }
        }
    }
}