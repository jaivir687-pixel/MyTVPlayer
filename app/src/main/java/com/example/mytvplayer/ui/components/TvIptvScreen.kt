package com.example.mytvplayer.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.*
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.mytvplayer.model.Movie
import com.example.mytvplayer.ui.theme.*
import com.example.mytvplayer.util.LiveTvParser
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvIptvScreen(
    cachedChannels: List<Movie>? = null,
    onChannelsLoaded: (List<Movie>) -> Unit = {},
    contentFocusRequester: FocusRequester? = null,
    lastSelectedChannelId: String? = null,
    onChannelClick: (Movie) -> Unit
) {
    val scope = rememberCoroutineScope()
    var liveChannels by remember(cachedChannels) { mutableStateOf(cachedChannels) }
    var isLoading by remember(cachedChannels) { mutableStateOf(cachedChannels == null) }
    val restoreChannelFocus = remember { FocusRequester() }

    fun loadChannels() {
        scope.launch {
            isLoading = true
            val fetched = try {
                LiveTvParser.fetchLiveChannels()
            } catch (_: Exception) {
                emptyList()
            }
            liveChannels = fetched
            onChannelsLoaded(fetched)
            isLoading = false
        }
    }

    LaunchedEffect(cachedChannels) {
        if (cachedChannels == null) {
            loadChannels()
        }
    }

    if (isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BgObsidian)
                .then(if (contentFocusRequester != null) Modifier.focusRequester(contentFocusRequester) else Modifier)
                .focusable(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = NetflixRed)
                Spacer(modifier = Modifier.height(14.dp))
                Text("Loading Live Channels...", color = TextSecondary, fontSize = 15.sp)
            }
        }
    } else if (liveChannels.isNullOrEmpty()) {
        Box(modifier = Modifier.fillMaxSize().background(BgObsidian), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("No Live Channels Available", style = MaterialTheme.typography.titleLarge, color = NetflixRed)
                Spacer(modifier = Modifier.height(14.dp))
                var isRetryFocused by remember { mutableStateOf(false) }
                Button(
                    onClick = { loadChannels() },
                    modifier = Modifier
                        .then(if (contentFocusRequester != null) Modifier.focusRequester(contentFocusRequester) else Modifier)
                        .onFocusChanged { isRetryFocused = it.isFocused }
                        .then(if (isRetryFocused) Modifier.border(BorderStroke(2.dp, Color.White), RoundedCornerShape(8.dp)) else Modifier),
                    colors = ButtonDefaults.colors(containerColor = NetflixRed, contentColor = Color.White),
                    shape = ButtonDefaults.shape(RoundedCornerShape(8.dp))
                ) {
                    Text("Retry", fontWeight = FontWeight.Bold)
                }
            }
        }
    } else {
        val groupedChannels = remember(liveChannels) { liveChannels!!.groupBy { it.category } }

        LaunchedEffect(liveChannels, lastSelectedChannelId) {
            delay(100)
            try {
                if (lastSelectedChannelId != null) {
                    restoreChannelFocus.requestFocus()
                } else {
                    contentFocusRequester?.requestFocus()
                }
            } catch (_: Exception) {
                try { contentFocusRequester?.requestFocus() } catch (_: Exception) {}
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BgObsidian)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(NetflixRed))
                Text(
                    text = "Live TV Channels",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary
                )
            }

            groupedChannels.entries.forEachIndexed { catIndex, (language, channels) ->
                Column {
                    Text(
                        text = "$language Channels (${channels.size})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        items(count = channels.size, key = { index -> channels[index].id }) { index ->
                            val channel = channels[index]
                            val isFirstCard = catIndex == 0 && index == 0
                            val isLastWatched = lastSelectedChannelId == channel.id

                            var cardMod: Modifier = Modifier
                            if (isFirstCard && contentFocusRequester != null) {
                                cardMod = cardMod.focusRequester(contentFocusRequester)
                            }
                            if (isLastWatched) {
                                cardMod = cardMod.focusRequester(restoreChannelFocus)
                            }

                            TvChannelCard(
                                channel = channel,
                                modifier = cardMod,
                                onClick = { onChannelClick(channel) }
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvChannelCard(
    channel: Movie,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    var isFocused by remember { mutableStateOf(false) }

    val imageRequest = remember(channel.thumbnailUrl) {
        ImageRequest.Builder(context).data(channel.thumbnailUrl).size(240, 150).crossfade(150).build()
    }

    Column(
        modifier = Modifier.width(168.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            onClick = onClick,
            modifier = modifier
                .width(168.dp)
                .height(104.dp)
                .onFocusChanged { isFocused = it.isFocused }
                .border(
                    width = if (isFocused) 2.5.dp else 1.dp,
                    color = if (isFocused) Color.White else BorderSubtle,
                    shape = RoundedCornerShape(10.dp)
                ),
            shape = CardDefaults.shape(RoundedCornerShape(10.dp)),
            scale = CardDefaults.scale(focusedScale = 1.07f),
            colors = CardDefaults.colors(
                containerColor = SurfaceDark,
                focusedContainerColor = SurfaceElevated
            )
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = channel.title,
                    modifier = Modifier.fillMaxSize().padding(14.dp),
                    contentScale = ContentScale.Fit
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(NetflixRed)
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text("LIVE", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = channel.title,
            color = if (isFocused) Color.White else TextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}