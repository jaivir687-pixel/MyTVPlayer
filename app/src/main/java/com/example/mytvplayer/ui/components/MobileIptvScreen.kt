package com.example.mytvplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.mytvplayer.model.Movie
import com.example.mytvplayer.ui.theme.EpisodeTileBackground
import com.example.mytvplayer.ui.theme.RatingYellow
import com.example.mytvplayer.util.LiveTvParser

@Composable
fun MobileIptvScreen(
    onChannelClick: (Movie) -> Unit
) {
    var liveChannels by remember { mutableStateOf<List<Movie>?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        liveChannels = LiveTvParser.fetchLiveChannels()
        isLoading = false
    }

    if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = RatingYellow)
        }
    } else if (liveChannels.isNullOrEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No Channels Found", style = MaterialTheme.typography.titleMedium, color = Color.Red)
        }
    } else {
        val groupedChannels = remember(liveChannels) { liveChannels!!.groupBy { it.category } }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            contentPadding = PaddingValues(16.dp)
        ) {
            item {
                Text(
                    text = "Live IPTV Channels",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            groupedChannels.forEach { (language, channels) ->
                item {
                    Column {
                        Text(
                            text = "$language Streams",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = RatingYellow,
                            modifier = Modifier.padding(bottom = 10.dp)
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            items(
                                count = channels.size,
                                key = { index -> channels[index].id }
                            ) { index ->
                                val channel = channels[index]
                                MobileChannelCard(channel = channel, onClick = { onChannelClick(channel) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MobileChannelCard(channel: Movie, onClick: () -> Unit) {
    val context = LocalContext.current
    val imageRequest = remember(channel.thumbnailUrl) {
        ImageRequest.Builder(context)
            .data(channel.thumbnailUrl)
            .crossfade(150)
            .build()
    }

    Column(
        modifier = Modifier
            .width(130.dp)
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .width(130.dp)
                .height(85.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(EpisodeTileBackground),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = imageRequest,
                contentDescription = channel.title,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
                contentScale = ContentScale.Fit
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = channel.title,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}
